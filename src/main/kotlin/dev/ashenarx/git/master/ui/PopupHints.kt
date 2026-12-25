package dev.ashenarx.git.master.ui

import dev.ashenarx.git.master.GitMasterBundle
import dev.ashenarx.git.master.model.Age
import dev.ashenarx.git.master.model.AgeUnit
import dev.ashenarx.git.master.model.BranchItem
import dev.ashenarx.git.master.model.Tracking
import dev.ashenarx.git.master.model.ageOf
import java.awt.event.InputEvent
import java.awt.event.KeyEvent
import javax.swing.KeyStroke

internal data class Hint(val stroke: KeyStroke, val labelKey: String)

internal fun hintFor(item: BranchItem?): Hint? = when (item) {
    null, is BranchItem.Current -> null
    is BranchItem.Local -> Hint(ENTER, if (item.worktree == null) "popup.hint.checkout" else "popup.hint.worktree")
    is BranchItem.Remote -> Hint(ENTER, if (item.hasLocal) "popup.hint.update" else "popup.hint.track")
    is BranchItem.New -> Hint(ENTER, "popup.hint.create")
    is BranchItem.Folder -> Hint(ENTER, "popup.hint.folder")
    is BranchItem.Fetch -> Hint(ENTER, "popup.hint.fetch")
    is BranchItem.Action -> Hint(ENTER, "popup.hint.run")
    is BranchItem.Rename -> Hint(ENTER, "popup.hint.rename")
    is BranchItem.Cleanup -> Hint(ENTER, "popup.hint.cleanup")
}

internal fun secondaryHintsFor(item: BranchItem?): List<Hint> =
    if (item is BranchItem.Branch) BRANCH_HINTS else emptyList()

internal val BACK_HINT = Hint(KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), "popup.hint.back")

internal val RETURN_HINT = Hint(KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), "popup.hint.return")

internal val HINT_LABEL_KEYS = listOf(
    "popup.hint.checkout",
    "popup.hint.worktree",
    "popup.hint.track",
    "popup.hint.update",
    "popup.hint.create",
    "popup.hint.folder",
    "popup.hint.fetch",
    "popup.hint.run",
    "popup.hint.rename",
    "popup.hint.cleanup",
    "popup.hint.actions",
    "popup.hint.branch",
    "popup.hint.back",
    "popup.hint.return",
)

internal data class Mark(val text: String, val description: String)

internal fun syncMarksOf(hasIncoming: Boolean, hasOutgoing: Boolean, tracking: Tracking): List<Mark> = listOfNotNull(
    countedMark(INCOMING_MARK, tracking.behind, hasIncoming, "popup.incoming"),
    countedMark(OUTGOING_MARK, tracking.ahead, hasOutgoing, "popup.outgoing"),
    Mark(GitMasterBundle.message("popup.gone"), GitMasterBundle.message("popup.gone.description")).takeIf { tracking.isGone },
)

internal fun branchMarksOf(branch: BranchItem.Local): List<Mark> =
    syncMarksOf(branch.hasIncoming, branch.hasOutgoing, branch.tracking) + listOfNotNull(
        Mark(
            GitMasterBundle.message("popup.merged"),
            GitMasterBundle.message("popup.merged.description"),
        ).takeIf { branch.isMerged },
        Mark(
            GitMasterBundle.message("popup.stash", branch.stashes),
            GitMasterBundle.message("popup.stash.description", branch.stashes),
        ).takeIf { branch.stashes > 0 },
    )

internal fun summaryTextOf(item: BranchItem?): String {
    val summary = when (item) {
        is BranchItem.Local -> item.summary
        is BranchItem.Remote -> item.summary
        else -> null
    }
    return summary?.let { GitMasterBundle.message("popup.commit", it.subject, it.author) }.orEmpty()
}

private fun countedMark(mark: String, count: Int, flagged: Boolean, key: String): Mark? = when {
    count > 0 -> Mark("$mark$count", GitMasterBundle.message("$key.count", count))
    flagged -> Mark(mark, GitMasterBundle.message(key))
    else -> null
}

internal fun fetchStatusOf(fetching: Boolean, fetchedAt: Long?, now: Long): String = when {
    fetching -> GitMasterBundle.message("popup.fetching")
    fetchedAt == null -> GitMasterBundle.message("popup.fetched.never")
    else -> ageOf(fetchedAt, now)?.let { GitMasterBundle.message("popup.fetched", ageText(it)) }
        ?: GitMasterBundle.message("popup.fetched.now")
}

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

private val ALT_ENTER = KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, InputEvent.ALT_DOWN_MASK)

private val SHIFT_ENTER = KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, InputEvent.SHIFT_DOWN_MASK)

private val BRANCH_HINTS = listOf(Hint(ALT_ENTER, "popup.hint.actions"), Hint(SHIFT_ENTER, "popup.hint.branch"))

private const val INCOMING_MARK = "↓"

private const val OUTGOING_MARK = "↑"
