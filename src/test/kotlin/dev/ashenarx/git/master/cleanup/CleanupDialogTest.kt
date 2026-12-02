package dev.ashenarx.git.master.cleanup

import com.intellij.testFramework.junit5.TestApplication
import com.intellij.testFramework.runInEdtAndWait
import com.intellij.ui.components.JBCheckBox
import com.intellij.util.ui.UIUtil
import dev.ashenarx.git.master.GitMasterBundle
import dev.ashenarx.git.master.model.BranchItem
import dev.ashenarx.git.master.model.CleanupCandidate
import dev.ashenarx.git.master.model.Tracking
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import javax.swing.JComponent

@TestApplication
class CleanupDialogTest {

    private val merged = CleanupCandidate(BranchItem.Local("feature/merged", isMerged = true), preselected = true)
    private val gone = CleanupCandidate(BranchItem.Local("feature/gone", tracking = Tracking(isGone = true)), preselected = true)
    private val recent = CleanupCandidate(BranchItem.Local("feature/recent", isMerged = true), preselected = false)
    private val candidates = listOf(merged, gone, recent)

    @Test
    fun `the list starts with the preselected branches checked`() = runInEdtAndWait {
        val selection = CleanupSelection(candidates)
        val list = cleanupList(candidates, selection) {}

        assertEquals(listOf(true, true, false), candidates.map { list.checkBox(it.branch.name).isSelected })
        assertEquals(listOf("feature/merged", "feature/gone"), selection.selected)
    }

    @Test
    fun `checking and unchecking changes what is deleted, in the order of the list`() = runInEdtAndWait {
        val selection = CleanupSelection(candidates)
        var changes = 0
        val list = cleanupList(candidates, selection) { changes++ }

        list.checkBox("feature/recent").doClick()
        list.checkBox("feature/merged").doClick()

        assertEquals(listOf("feature/gone", "feature/recent"), selection.selected)
        assertEquals(2, changes, "the dialog renames its button on every change")
    }

    @Test
    fun `select all and select none set every box`() = runInEdtAndWait {
        val selection = CleanupSelection(candidates)
        val list = cleanupList(candidates, selection) {}

        list.setAll(true)
        assertEquals(candidates.map { it.branch.name }, selection.selected)

        list.setAll(false)
        assertEquals(emptyList<String>(), selection.selected)
    }

    @Test
    fun `each branch says why it is offered`() {
        assertEquals("merged", reasonOf(merged))
        assertEquals("gone", reasonOf(gone))
        assertEquals("merged · recently checked out", reasonOf(recent), "the unchecked box explains itself")
    }

    @Test
    fun `the description names the bases the branches were merged into`() {
        assertTrue(descriptionOf(listOf("develop", "master")).startsWith("Local branches merged into develop or master,"))
        assertTrue(descriptionOf(listOf("main")).startsWith("Local branches merged into main,"))
        assertTrue(descriptionOf(emptyList()).startsWith("Local branches whose remote branch was deleted."), "without a base only gone branches are offered")
    }

    @Test
    fun `the delete button counts the branches`() {
        assertEquals("Delete 1 Branch", GitMasterBundle.message("cleanup.delete", 1))
        assertEquals("Delete 7 Branches", GitMasterBundle.message("cleanup.delete", 7))
    }

    private fun JComponent.checkBox(text: String): JBCheckBox =
        UIUtil.findComponentsOfType(this, JBCheckBox::class.java).single { it.text == text }
}
