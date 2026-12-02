package dev.ashenarx.git.master.ui

import dev.ashenarx.git.master.GitMasterBundle
import dev.ashenarx.git.master.model.BranchAction
import dev.ashenarx.git.master.model.BranchItem
import dev.ashenarx.git.master.model.Head
import dev.ashenarx.git.master.model.Issue

internal fun actionLabel(action: BranchAction, target: BranchItem.Branch, head: Head?, issue: Issue?): String {
    val current = head?.name.orEmpty()

    return when (action) {
        BranchAction.NEW_BRANCH -> GitMasterBundle.message("action.new.branch", target.name)
        BranchAction.COMPARE -> GitMasterBundle.message("action.compare", current)
        BranchAction.SHOW_DIFF -> GitMasterBundle.message("action.show.diff")
        BranchAction.OPEN_ISSUE -> GitMasterBundle.message("action.open.issue", issue?.id.orEmpty())
        BranchAction.MERGE -> GitMasterBundle.message("action.merge", target.name, current)
        BranchAction.REBASE -> GitMasterBundle.message("action.rebase", current, target.name)
        BranchAction.FAVORITE -> {
            val favorite = (target as? BranchItem.Local)?.isFavorite == true
            GitMasterBundle.message(if (favorite) "action.favorite.remove" else "action.favorite.add")
        }
        BranchAction.RENAME -> GitMasterBundle.message("action.rename")
        BranchAction.DELETE -> GitMasterBundle.message("action.delete")
    }
}
