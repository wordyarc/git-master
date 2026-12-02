package dev.ashenarx.git.master.service

import com.intellij.openapi.Disposable
import com.intellij.openapi.actionSystem.DataContext
import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.application.ModalityState
import com.intellij.openapi.project.Project
import com.intellij.openapi.vcs.changes.LocalChangeList
import com.intellij.vcs.commit.CommitMessageUi
import com.intellij.vcs.commit.DelayedCommitMessageProvider
import dev.ashenarx.git.master.model.commitPrefixOf
import dev.ashenarx.git.master.model.withCommitPrefix
import git4idea.branch.GitBranchUtil
import git4idea.repo.GitRepository
import git4idea.repo.GitRepositoryChangeListener

class IssueCommitMessageProvider : DelayedCommitMessageProvider {

    override fun getCommitMessage(forChangelist: LocalChangeList, project: Project): String? {
        if (!forChangelist.comment.isNullOrBlank()) return null

        return commitPrefixOf(GitMasterSettings.getInstance(project).commitPrefix, currentBranchOf(project))
    }

    override fun init(project: Project, commitUi: CommitMessageUi, disposable: Disposable) {
        CommitPrefixUpdater(project, commitUi).listen(disposable)
    }
}

internal class CommitPrefixUpdater(private val project: Project, private val commitUi: CommitMessageUi) {

    private var branch: String? = currentBranchOf(project)

    fun listen(disposable: Disposable) {
        project.messageBus.connect(disposable).subscribe(
            GitRepository.GIT_REPO_CHANGE,
            GitRepositoryChangeListener {
                ApplicationManager.getApplication()
                    .invokeLater({ update(currentBranchOf(project)) }, ModalityState.any()) { project.isDisposed }
            },
        )
    }

    fun update(current: String?) {
        val previous = branch
        if (current == previous) return

        branch = current
        val template = GitMasterSettings.getInstance(project).commitPrefix
        val message = withCommitPrefix(commitUi.text, commitPrefixOf(template, previous), commitPrefixOf(template, current))
        message?.let { commitUi.text = it }
    }
}

internal fun currentBranchOf(project: Project): String? =
    GitBranchUtil.guessWidgetRepository(project, DataContext.EMPTY_CONTEXT)?.currentBranch?.name
