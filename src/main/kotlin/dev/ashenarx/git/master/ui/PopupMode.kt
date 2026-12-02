package dev.ashenarx.git.master.ui

import dev.ashenarx.git.master.model.BranchItem
import dev.ashenarx.git.master.model.Issue

internal data class Origin(val query: String, val selectedId: String?)

internal sealed interface PopupMode {

    data object Branches : PopupMode

    data class Actions(val target: BranchItem.Branch, val issue: Issue?, val origin: Origin) : PopupMode

    data class Renaming(val target: BranchItem.Local, val previous: Actions) : PopupMode

    data class Branching(val base: BranchItem.Branch, val origin: Origin, val previous: Actions?) : PopupMode
}
