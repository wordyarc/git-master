package dev.ashenarx.git.master.ui

import dev.ashenarx.git.master.GitMasterBundle
import dev.ashenarx.git.master.model.Age
import dev.ashenarx.git.master.model.AgeUnit
import dev.ashenarx.git.master.model.BranchItem
import java.awt.event.KeyEvent
import javax.swing.KeyStroke

internal data class Hint(val stroke: KeyStroke, val labelKey: String)

internal fun hintFor(item: BranchItem?): Hint? = when (item) {
    null, is BranchItem.Current -> null
    is BranchItem.Local -> Hint(ENTER, if (item.worktree == null) "popup.hint.checkout" else "popup.hint.worktree")
    is BranchItem.Remote -> Hint(ENTER, "popup.hint.track")
    is BranchItem.New -> Hint(ENTER, "popup.hint.create")
    is BranchItem.Folder -> Hint(ENTER, "popup.hint.folder")
}

internal val BACK_HINT = Hint(KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), "popup.hint.back")

internal val HINT_LABEL_KEYS = listOf(
    "popup.hint.checkout",
    "popup.hint.worktree",
    "popup.hint.track",
    "popup.hint.create",
    "popup.hint.folder",
    "popup.hint.back",
)

internal fun ageText(age: Age?): String = when (age?.unit) {
    null -> GitMasterBundle.message("popup.age.now")
    AgeUnit.MINUTE -> GitMasterBundle.message("popup.age.minute", age.count)
    AgeUnit.HOUR -> GitMasterBundle.message("popup.age.hour", age.count)
    AgeUnit.DAY -> GitMasterBundle.message("popup.age.day", age.count)
    AgeUnit.WEEK -> GitMasterBundle.message("popup.age.week", age.count)
    AgeUnit.MONTH -> GitMasterBundle.message("popup.age.month", age.count)
    AgeUnit.YEAR -> GitMasterBundle.message("popup.age.year", age.count)
}

private val ENTER = KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0)
