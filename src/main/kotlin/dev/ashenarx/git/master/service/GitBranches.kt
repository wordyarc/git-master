package dev.ashenarx.git.master.service

import com.intellij.dvcs.DvcsUtil
import com.intellij.dvcs.branch.GroupingKey
import com.intellij.dvcs.repo.Repository
import com.intellij.ide.impl.ProjectUtil
import com.intellij.openapi.Disposable
import com.intellij.openapi.actionSystem.DataContext
import com.intellij.openapi.components.service
import com.intellij.openapi.project.Project
import dev.ashenarx.git.master.model.BranchItem
import dev.ashenarx.git.master.model.BranchList
import dev.ashenarx.git.master.model.Head
import dev.ashenarx.git.master.model.HeadState
import dev.ashenarx.git.master.model.SwitchOutcome
import dev.ashenarx.git.master.model.branchListOf
import git4idea.branch.GitBranchIncomingOutgoingManager
import git4idea.branch.GitBranchType
import git4idea.branch.GitBranchUtil
import git4idea.branch.GitBrancher
import git4idea.config.GitVcsSettings
import git4idea.repo.GitRepository
import git4idea.repo.GitRepositoryChangeListener
import git4idea.repo.GitRepositoryManager
import git4idea.ui.branch.GitBranchManager
import git4idea.validators.GitRefNameValidator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import java.nio.file.Path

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
                val committed = async { readCommitTimes(project, root) }
                BranchHistory(recent.await(), committed.await())
            }
        }
        project.service<BranchHistoryCache>()[root] = history

        return list(history.copy(recent = history.recent.ifEmpty(::platformRecent)))
    }

    fun newBranchName(query: String): String? {
        val validator = GitRefNameValidator.getInstance()

        return validator.cleanUpBranchName(query.trim()).takeIf(validator::checkInput)
    }

    fun onChange(parent: Disposable, listener: () -> Unit) {
        project.messageBus.connect(parent).subscribe(
            GitRepository.GIT_REPO_CHANGE,
            GitRepositoryChangeListener { changed -> if (changed == repository) listener() },
        )
    }

    fun perform(outcome: SwitchOutcome) {
        val brancher = GitBrancher.getInstance(project)

        when (outcome) {
            is SwitchOutcome.Checkout -> {
                val name = outcome.branch.name
                brancher.checkout(name, false, targets { it.hasLocal(name) }, null)
            }

            is SwitchOutcome.Track -> {
                val branch = outcome.branch
                val targets = targets { it.branches.findRemoteBranch(branch.name) != null && !it.hasLocal(branch.localName) }
                brancher.checkoutNewBranchStartingFrom(branch.localName, branch.name, targets, null)
            }

            is SwitchOutcome.Create -> brancher.checkoutNewBranch(outcome.name, targets { !it.hasLocal(outcome.name) })

            is SwitchOutcome.OpenWorktree -> openWorktree(Path.of(outcome.path))
        }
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
            head = head(),
            current = repository.currentBranch?.name,
            local = branches.localBranches.map { branch ->
                BranchItem.Local(
                    name = branch.name,
                    isFavorite = favorites.isFavorite(GitBranchType.LOCAL, repository, branch.name),
                    hasIncoming = hasIncoming(branch.name),
                    hasOutgoing = hasOutgoing(branch.name),
                    worktree = worktrees[branch.name],
                    lastCommit = history.committed[branch.fullName],
                )
            },
            remote = branches.remoteBranches.map { branch ->
                BranchItem.Remote(branch.nameForLocalOperations, branch.remote.name, history.committed[branch.fullName])
            },
            recent = history.recent,
            grouped = GitVcsSettings.getInstance(project).branchSettings.isGroupingEnabled(GroupingKey.GROUPING_BY_DIRECTORY),
        )
    }

    private fun head(): Head? {
        val branch = repository.currentBranch?.name
        val name = branch ?: repository.currentRevision?.let(DvcsUtil::getShortHash) ?: return null

        return Head(
            name = name,
            state = headState(onBranch = branch != null),
            hasIncoming = branch != null && hasIncoming(branch),
            hasOutgoing = branch != null && hasOutgoing(branch),
            repository = DvcsUtil.getShortRepositoryName(repository)
                .takeIf { GitRepositoryManager.getInstance(project).repositories.size > 1 },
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
