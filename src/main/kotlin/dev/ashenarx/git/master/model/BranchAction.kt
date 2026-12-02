package dev.ashenarx.git.master.model

enum class BranchAction {
    NEW_BRANCH,
    COMPARE,
    SHOW_DIFF,
    OPEN_ISSUE,
    MERGE,
    REBASE,
    FAVORITE,
    RENAME,
    DELETE,
}

data class Issue(val id: String, val url: String)

fun actionsFor(target: BranchItem.Branch, head: Head?, issue: Issue?): List<BranchAction> {
    val onBranch = head?.state == HeadState.BRANCH
    val local = target as? BranchItem.Local

    return BranchAction.entries.filter { action ->
        when (action) {
            BranchAction.NEW_BRANCH, BranchAction.SHOW_DIFF -> true
            BranchAction.COMPARE -> head != null
            BranchAction.OPEN_ISSUE -> issue != null
            BranchAction.MERGE, BranchAction.REBASE -> onBranch
            BranchAction.FAVORITE, BranchAction.RENAME -> local != null
            BranchAction.DELETE -> local != null && local.worktree == null
        }
    }
}
