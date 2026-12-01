package dev.ashenarx.git.master.ui

import dev.ashenarx.git.master.model.BranchItem
import java.awt.event.KeyEvent
import javax.swing.KeyStroke

internal data class Hint(val stroke: KeyStroke, val labelKey: String)

internal fun hintFor(item: BranchItem?): Hint? = when (item) {
    null -> null
    is BranchItem.Local -> Hint(ENTER, if (item.worktree == null) "popup.hint.checkout" else "popup.hint.worktree")
    is BranchItem.Remote -> Hint(ENTER, "popup.hint.track")
    is BranchItem.New -> Hint(ENTER, "popup.hint.create")
    is BranchItem.Folder -> Hint(ENTER, "popup.hint.folder")
}

internal val HINT_LABEL_KEYS = listOf(
    "popup.hint.checkout",
    "popup.hint.worktree",
    "popup.hint.track",
    "popup.hint.create",
    "popup.hint.folder",
)

private val ENTER = KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0)
