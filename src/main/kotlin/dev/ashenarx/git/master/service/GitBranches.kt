package dev.ashenarx.git.master.service

import com.intellij.dvcs.DvcsUtil
import com.intellij.dvcs.branch.GroupingKey
import com.intellij.dvcs.repo.Repository
import com.intellij.ide.BrowserUtil
import com.intellij.ide.impl.ProjectUtil
import com.intellij.notification.NotificationAction
import com.intellij.notification.NotificationGroupManager
import com.intellij.notification.NotificationType
import com.intellij.openapi.Disposable
import com.intellij.openapi.actionSystem.DataContext
import com.intellij.openapi.components.service
import com.intellij.openapi.progress.ProgressIndicator
import com.intellij.openapi.progress.Task
import com.intellij.openapi.project.Project
import com.intellij.openapi.vcs.IssueNavigationConfiguration
import dev.ashenarx.git.master.GitMasterBundle
import dev.ashenarx.git.master.model.BranchItem
import dev.ashenarx.git.master.model.BranchList
import dev.ashenarx.git.master.model.CleanupCandidate
import dev.ashenarx.git.master.model.GitFlow
import dev.ashenarx.git.master.model.Head
import dev.ashenarx.git.master.model.HeadState
import dev.ashenarx.git.master.model.Issue
import dev.ashenarx.git.master.model.SwitchOutcome
import dev.ashenarx.git.master.model.Tracking
import dev.ashenarx.git.master.model.baseBranchesOf
import dev.ashenarx.git.master.model.branchListOf
import git4idea.branch.GitBranchIncomingOutgoingManager
import git4idea.branch.GitBranchType
import git4idea.branch.GitBranchUtil
import git4idea.branch.GitBrancher
import git4idea.branch.GitBrancher.DeleteOnMergeOption
import git4idea.config.GitVcsSettings
import git4idea.fetch.GitFetchResult
import git4idea.fetch.GitFetchSupport
import git4idea.remote.hosting.GitRemoteBranchesUtil
import git4idea.repo.GitRepository
import git4idea.repo.GitRepositoryChangeListener
import git4idea.repo.GitRepositoryManager
import git4idea.ui.GitUnstashDialog
import git4idea.ui.branch.GitBranchManager
import git4idea.validators.GitRefNameValidator
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import java.nio.file.Path
import java.util.concurrent.TimeUnit
import kotlin.io.path.exists
import kotlin.io.path.getLastModifiedTime

class GitBranches internal constructor(private val project: Project, private val repository: GitRepository) {

    fun snapshot(): BranchList {
        val known = project.service<BranchHistoryCache>()[repository.root]

        return list(known.copy(recent = platformRecent() + known.recent))
    }

    suspend fun collect(): BranchList {
        val root = repository.root
        val history = withContext(Dispatchers.IO) {
            coroutineScope {
                val recent = async { readCheckoutReflog(project, root) }
                val refs = async { readRefStates(project, root) }
                val stashes = async { readStashes(project, root) }
                val flowConfig = readGitFlowConfig(project, root)
                val bases = baseRefsOf(flowConfig)
                val merged = readMergedBranches(project, root, bases).apartFromTipsOf(bases, refs.await())
                BranchHistory(recent.await(), refs.await(), lastFetch(), flowConfig, merged, stashes.await())
            }
        }
        project.service<BranchHistoryCache>()[root] = history

        return list(history.copy(recent = history.recent.ifEmpty(::platformRecent)))
    }

    fun newBranchName(query: String): String? {
        val validator = GitRefNameValidator.getInstance()

        return validator.cleanUpBranchName(query.trim()).takeIf(validator::checkInput)
    }

    suspend fun fetch() {
        val done = CompletableDeferred<Unit>()

        object : Task.Backgroundable(project, GitMasterBundle.message("fetch.progress"), true) {
            private var result: GitFetchResult? = null

            override fun run(indicator: ProgressIndicator) {
                result = GitFetchSupport.fetchSupport(project).fetchAllRemotes(listOf(repository))
            }

            override fun onSuccess() {
                result?.showNotificationIfFailed()
            }

            override fun onFinished() {
                done.complete(Unit)
            }
        }.queue()

        done.await()
    }

    fun delete(names: List<String>) {
        GitBrancher.getInstance(project).deleteBranches(names.associateWith { name -> targets { it.hasLocal(name) } }, null)
    }

    fun issueOf(branch: String): Issue? =
        IssueNavigationConfiguration.getInstance(project).findIssueLinks(branch).firstOrNull()
            ?.let { Issue(id = it.range.substring(branch), url = it.targetUrl) }

    fun setFavorite(branch: String, favorite: Boolean) {
        project.service<GitBranchManager>().setFavorite(GitBranchType.LOCAL, repository, branch, favorite)
    }

    fun onChange(parent: Disposable, listener: () -> Unit) {
        project.messageBus.connect(parent).subscribe(
            GitRepository.GIT_REPO_CHANGE,
            GitRepositoryChangeListener { changed -> if (changed == repository) listener() },
        )
    }

    fun perform(outcome: SwitchOutcome, onCleanUp: (List<CleanupCandidate>) -> Unit = {}) {
        val brancher = GitBrancher.getInstance(project)

        when (outcome) {
            is SwitchOutcome.Checkout -> {
                val branch = outcome.branch
                val afterCheckout = Runnable { offerStashes(branch) }.takeIf { branch.stashes > 0 }
                brancher.checkout(branch.name, false, targets { it.hasLocal(branch.name) }, afterCheckout)
            }

            is SwitchOutcome.Track -> repository.branches.findRemoteBranch(outcome.branch.name)?.let { remote ->
                val targets = targets { it.branches.findRemoteBranch(remote.name) != null }
                GitRemoteBranchesUtil.checkoutRemoteBranch(project, targets, remote.name)
            }

            is SwitchOutcome.Create -> create(outcome.name, outcome.startPoint)

            is SwitchOutcome.OpenWorktree -> openWorktree(Path.of(outcome.path))

            is SwitchOutcome.Compare -> brancher.compare(outcome.branch, targets { it.hasBranch(outcome.branch) })

            is SwitchOutcome.ShowDiff -> brancher.showDiffWithLocal(outcome.branch, targets { it.hasBranch(outcome.branch) })

            is SwitchOutcome.Merge -> repository.branches.findBranchByName(outcome.branch)?.let { reference ->
                val deleteOnMerge = if (outcome.isLocal) DeleteOnMergeOption.PROPOSE else DeleteOnMergeOption.NOTHING
                brancher.merge(reference, deleteOnMerge, targets { it.hasBranch(outcome.branch) })
            }

            is SwitchOutcome.Rebase -> brancher.rebase(targets { it.hasBranch(outcome.branch) }, outcome.branch)

            is SwitchOutcome.Rename -> {
                brancher.renameBranch(outcome.branch, outcome.name, targets { it.hasLocal(outcome.branch) })
            }

            is SwitchOutcome.Delete -> brancher.deleteBranch(outcome.branch, targets { it.hasLocal(outcome.branch) })

            is SwitchOutcome.OpenIssue -> BrowserUtil.browse(outcome.url)

            is SwitchOutcome.CleanUp -> onCleanUp(outcome.candidates)
        }
    }

    private fun create(name: String, startPoint: String?) {
        val brancher = GitBrancher.getInstance(project)
        val remote = startPoint?.let(repository.branches::findRemoteBranch)

        when {
            startPoint == null -> brancher.checkoutNewBranch(name, targets { !it.hasLocal(name) })

            remote == null -> {
                val targets = targets { it.hasLocal(startPoint) && !it.hasLocal(name) }
                brancher.checkoutNewBranchStartingFrom(name, startPoint, targets, null)
            }

            else -> repository.branches.getHash(remote)?.let { commit ->
                brancher.checkoutNewBranchStartingFrom(name, commit.asString(), listOf(repository), null)
            }
        }
    }

    private fun offerStashes(branch: BranchItem.Local) {
        if (repository.currentBranch?.name != branch.name) return

        val message = GitMasterBundle.message("stash.notification", branch.stashes, branch.name)
        NotificationGroupManager.getInstance().getNotificationGroup(NOTIFICATION_GROUP)
            .createNotification(message, NotificationType.INFORMATION)
            .addAction(
                NotificationAction.createSimpleExpiring(GitMasterBundle.message("stash.notification.unstash")) {
                    GitUnstashDialog.showUnstashDialog(project, listOf(repository.root), repository.root)
                },
            )
            .notify(project)
    }

    private fun openWorktree(path: Path) {
        ProjectUtil.findAndFocusExistingProjectForPath(path) ?: ProjectUtil.openOrImport(path, project, false)
    }

    private fun targets(accepts: (GitRepository) -> Boolean): List<GitRepository> {
        if (!GitVcsSettings.getInstance(project).shouldExecuteOperationsOnAllRoots()) return listOf(repository)

        return GitRepositoryManager.getInstance(project).repositories.filter { it == repository || accepts(it) }
    }

    private fun platformRecent(): List<String> = repository.branches.recentCheckoutBranches.map { it.name }

    private fun list(history: BranchHistory): BranchList {
        val branches = repository.branches
        val favorites = project.service<GitBranchManager>()
        val worktrees = repository.workingTreeHolder.getWorkingTrees()
            .filterNot { it.isCurrent }
            .mapNotNull { tree -> tree.currentBranch?.let { it.name to tree.path.path } }
            .toMap()

        return branchListOf(
            head = head(history),
            current = repository.currentBranch?.name,
            local = branches.localBranches.map { branch ->
                BranchItem.Local(
                    name = branch.name,
                    isFavorite = favorites.isFavorite(GitBranchType.LOCAL, repository, branch.name),
                    hasIncoming = hasIncoming(branch.name),
                    hasOutgoing = hasOutgoing(branch.name),
                    worktree = worktrees[branch.name],
                    lastCommit = history.refs[branch.fullName]?.lastCommit,
                    tracking = history.refs[branch.fullName]?.tracking ?: Tracking.NONE,
                    isMerged = branch.name in history.merged,
                    summary = history.refs[branch.fullName]?.summary,
                    stashes = history.stashes[branch.name] ?: 0,
                )
            },
            remote = branches.remoteBranches.map { branch ->
                val state = history.refs[branch.fullName]
                BranchItem.Remote(branch.nameForLocalOperations, branch.remote.name, state?.lastCommit, state?.summary)
            },
            recent = history.recent,
            grouped = GitVcsSettings.getInstance(project).branchSettings.isGroupingEnabled(GroupingKey.GROUPING_BY_DIRECTORY),
            canFetch = repository.remotes.isNotEmpty(),
            fetchedAt = history.fetchedAt,
            flow = flowOf(history),
        )
    }

    private fun flowOf(history: BranchHistory): GitFlow? = gitFlowOf(history.flowConfig, branchNames())

    private fun branchNames(): Set<String> = with(repository.branches) {
        localBranches.mapTo(HashSet()) { it.name } + remoteBranches.map { it.nameForRemoteOperations }
    }

    private fun baseRefsOf(flowConfig: Map<String, String>): List<String> {
        val bases = baseBranchesOf(gitFlowOf(flowConfig, branchNames()))
        val local = bases.mapNotNull { repository.branches.findLocalBranch(it)?.fullName }
        val remote = repository.branches.remoteBranches.filter { it.nameForRemoteOperations in bases }.map { it.fullName }
        return local + remote
    }

    private fun lastFetch(): Long? =
        with(repository.repositoryFiles) { listOf(rootDir, worktreeGitDir) }
            .map { it.toNioPath().resolve(FETCH_HEAD) }
            .filter { it.exists() }
            .maxOfOrNull { it.getLastModifiedTime().to(TimeUnit.SECONDS) }

    private fun head(history: BranchHistory): Head? {
        val branch = repository.currentBranch?.name
        val name = branch ?: repository.currentRevision?.let(DvcsUtil::getShortHash) ?: return null

        return Head(
            name = name,
            state = headState(onBranch = branch != null),
            hasIncoming = branch != null && hasIncoming(branch),
            hasOutgoing = branch != null && hasOutgoing(branch),
            repository = DvcsUtil.getShortRepositoryName(repository)
                .takeIf { GitRepositoryManager.getInstance(project).repositories.size > 1 },
            tracking = repository.currentBranch?.let { history.refs[it.fullName]?.tracking } ?: Tracking.NONE,
        )
    }

    private fun headState(onBranch: Boolean): HeadState = when (repository.state) {
        Repository.State.REBASING -> HeadState.REBASING
        Repository.State.MERGING -> HeadState.MERGING
        Repository.State.GRAFTING -> HeadState.CHERRY_PICKING
        Repository.State.REVERTING -> HeadState.REVERTING
        Repository.State.DETACHED -> HeadState.DETACHED
        Repository.State.NORMAL -> if (onBranch) HeadState.BRANCH else HeadState.DETACHED
    }

    private fun hasIncoming(branch: String): Boolean =
        GitBranchIncomingOutgoingManager.getInstance(project).hasIncomingFor(repository, branch)

    private fun hasOutgoing(branch: String): Boolean =
        GitBranchIncomingOutgoingManager.getInstance(project).hasOutgoingFor(repository, branch)

    companion object {
        fun isAvailable(project: Project): Boolean = GitRepositoryManager.getInstance(project).repositories.isNotEmpty()

        fun of(project: Project, context: DataContext): GitBranches? =
            GitBranchUtil.guessWidgetRepository(project, context)?.let { GitBranches(project, it) }
    }
}

private fun GitRepository.hasLocal(branch: String): Boolean = branches.findLocalBranch(branch) != null

private fun GitRepository.hasBranch(branch: String): Boolean = branches.findBranchByName(branch) != null

private const val FETCH_HEAD = "FETCH_HEAD"
