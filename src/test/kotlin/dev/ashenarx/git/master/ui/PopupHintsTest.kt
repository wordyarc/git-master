package dev.ashenarx.git.master.ui

import dev.ashenarx.git.master.model.BranchAction
import dev.ashenarx.git.master.model.BranchItem
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class PopupHintsTest {

    @Test
    fun `each kind of row says what enter does to it`() {
        assertEquals("popup.hint.checkout", hintFor(local("feature"))?.labelKey)
        assertEquals("popup.hint.worktree", hintFor(local("feature", worktree = "/work/repo-feature"))?.labelKey)
        assertEquals("popup.hint.track", hintFor(remote("origin/feature"))?.labelKey)
        assertEquals("popup.hint.update", hintFor(remote("origin/feature").copy(hasLocal = true))?.labelKey)
        assertEquals("popup.hint.create", hintFor(BranchItem.New("feature", base = "main"))?.labelKey)
        assertEquals("popup.hint.folder", hintFor(BranchItem.Folder("feature/", size = 3))?.labelKey)
        assertEquals("popup.hint.fetch", hintFor(BranchItem.Fetch)?.labelKey)
    }

    @Test
    fun `a branch also shows where its other actions are and how to branch from it`() {
        assertEquals(listOf("popup.hint.actions", "popup.hint.branch"), secondaryHintsFor(local("feature")).map { it.labelKey })
        assertEquals(listOf("popup.hint.actions", "popup.hint.branch"), secondaryHintsFor(remote("origin/feature")).map { it.labelKey })
        assertEquals(emptyList<Hint>(), secondaryHintsFor(BranchItem.Folder("feature/", size = 3)))
        assertEquals(emptyList<Hint>(), secondaryHintsFor(BranchItem.New("feature", base = "main")))
    }

    @Test
    fun `nothing selected shows no hint`() {
        assertNull(hintFor(null))
    }

    @Test
    fun `the current branch cannot be acted on, so it has no hint`() {
        assertNull(hintFor(BranchItem.Current("main")))
    }

    @Test
    fun `every hint the popup can show is listed for the bundle check`() {
        val shown = listOf(
            local("feature"),
            local("feature", worktree = "/work/repo-feature"),
            remote("origin/feature"),
            remote("origin/feature").copy(hasLocal = true),
            BranchItem.New("feature", base = "main"),
            BranchItem.Folder("feature/", size = 3),
            BranchItem.Fetch,
            BranchItem.Action(BranchAction.DELETE),
            BranchItem.Rename("feature", from = "fix"),
            BranchItem.Cleanup(size = 2),
        ).mapNotNull { hintFor(it)?.labelKey } + secondaryHintsFor(local("feature")).map { it.labelKey } +
            BACK_HINT.labelKey + RETURN_HINT.labelKey

        assertEquals(HINT_LABEL_KEYS, shown)
    }
}
