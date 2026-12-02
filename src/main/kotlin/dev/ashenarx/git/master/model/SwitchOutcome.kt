package dev.ashenarx.git.master.model

sealed interface SwitchOutcome {

    data class Checkout(val branch: BranchItem.Local) : SwitchOutcome

    data class OpenWorktree(val branch: BranchItem.Local, val path: String) : SwitchOutcome

    data class Track(val branch: BranchItem.Remote) : SwitchOutcome

    data class Create(val name: String, val startPoint: String? = null) : SwitchOutcome

    data class Compare(val branch: String) : SwitchOutcome

    data class ShowDiff(val branch: String) : SwitchOutcome

    data class Merge(val branch: String, val isLocal: Boolean) : SwitchOutcome

    data class Rebase(val branch: String) : SwitchOutcome

    data class Rename(val branch: String, val name: String) : SwitchOutcome

    data class Delete(val branch: String) : SwitchOutcome

    data class OpenIssue(val url: String) : SwitchOutcome

    data class CleanUp(val candidates: List<CleanupCandidate>) : SwitchOutcome

    companion object {
        fun of(item: BranchItem.Switchable): SwitchOutcome = when (item) {
            is BranchItem.Local -> item.worktree?.let { OpenWorktree(item, it) } ?: Checkout(item)
            is BranchItem.Remote -> Track(item)
            is BranchItem.New -> Create(item.name, item.startPoint)
            is BranchItem.Rename -> Rename(item.from, item.name)
        }

        fun of(action: BranchAction, target: BranchItem.Branch, issue: Issue?): SwitchOutcome? = when (action) {
            BranchAction.COMPARE -> Compare(target.name)
            BranchAction.SHOW_DIFF -> ShowDiff(target.name)
            BranchAction.OPEN_ISSUE -> issue?.let { OpenIssue(it.url) }
            BranchAction.MERGE -> Merge(target.name, isLocal = target is BranchItem.Local)
            BranchAction.REBASE -> Rebase(target.name)
            BranchAction.DELETE -> Delete(target.name)
            BranchAction.NEW_BRANCH, BranchAction.FAVORITE, BranchAction.RENAME -> null
        }
    }
}
