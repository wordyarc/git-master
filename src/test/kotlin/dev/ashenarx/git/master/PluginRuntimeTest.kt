package dev.ashenarx.git.master

import com.intellij.notification.NotificationGroupManager
import com.intellij.openapi.actionSystem.ActionManager
import com.intellij.openapi.actionSystem.DefaultActionGroup
import com.intellij.openapi.actionSystem.KeyboardShortcut
import com.intellij.openapi.keymap.KeymapManager
import com.intellij.openapi.vcs.changes.ui.CommitMessageProvider
import com.intellij.testFramework.TestActionEvent
import com.intellij.testFramework.junit5.TestApplication
import dev.ashenarx.git.master.model.Age
import dev.ashenarx.git.master.model.AgeUnit
import dev.ashenarx.git.master.service.IssueCommitMessageProvider
import dev.ashenarx.git.master.service.NOTIFICATION_GROUP
import dev.ashenarx.git.master.ui.HINT_LABEL_KEYS
import dev.ashenarx.git.master.ui.ageText
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.awt.event.InputEvent
import java.awt.event.KeyEvent
import javax.swing.KeyStroke

@TestApplication
class PluginRuntimeTest {

    @Test
    fun `the switch action is registered under the id the popup reads its shortcut by`() {
        val action = ActionManager.getInstance().getAction(BranchSwitchAction.ID)

        assertNotNull(action, "action id in plugin.xml no longer matches BranchSwitchAction.ID")
        assertEquals(BranchSwitchAction::class.java, action.javaClass)
        assertEquals("Switch Branch", action.templateText, "the name comes from the bundle key derived from the id")
    }

    @Test
    fun `the switch action sits in the Git menu next to the built-in Branches action`() {
        val menu = ActionManager.getInstance().getAction("Git.MainMenu") as? DefaultActionGroup
        checkNotNull(menu) { "the Git plugin is not loaded, or its main menu group changed" }

        val ids = menu.childActionsOrStubs.map { ActionManager.getInstance().getId(it) }

        assertTrue(BranchSwitchAction.ID in ids, "expected ${BranchSwitchAction.ID} in $ids")
        assertEquals(ids.indexOf("Git.Branches") + 1, ids.indexOf(BranchSwitchAction.ID))
    }

    @Test
    fun `the clean up action follows the switch action in the Git menu`() {
        val manager = ActionManager.getInstance()
        val menu = checkNotNull(manager.getAction("Git.MainMenu") as? DefaultActionGroup)
        val ids = menu.childActionsOrStubs.map { manager.getId(it) }

        assertEquals(CleanUpBranchesAction::class.java, manager.getAction(CleanUpBranchesAction.ID)?.javaClass)
        assertEquals(ids.indexOf(BranchSwitchAction.ID) + 1, ids.indexOf(CleanUpBranchesAction.ID), "got $ids")
        assertEquals("Clean Up Branches…", manager.getAction(CleanUpBranchesAction.ID).templateText)
    }

    @Test
    fun `the notification group is registered under the id the code uses`() {
        assertNotNull(NotificationGroupManager.getInstance().getNotificationGroup(NOTIFICATION_GROUP))
    }

    @Test
    fun `the commit message provider is registered`() {
        assertTrue(CommitMessageProvider.EXTENSION_POINT_NAME.extensionList.any { it is IssueCommitMessageProvider })
    }

    @Test
    fun `the default keymap binds control-alt-backquote`() {
        assertEquals(
            listOf(KeyStroke.getKeyStroke(KeyEvent.VK_BACK_QUOTE, InputEvent.CTRL_DOWN_MASK or InputEvent.ALT_DOWN_MASK)),
            shortcutsIn("\$default"),
        )
    }

    @Test
    fun `the macOS keymaps bind control-shift-backquote and inherit nothing else`() {
        val expected = listOf(
            KeyStroke.getKeyStroke(KeyEvent.VK_BACK_QUOTE, InputEvent.CTRL_DOWN_MASK or InputEvent.SHIFT_DOWN_MASK),
        )

        assertEquals(expected, shortcutsIn("Mac OS X"))
        assertEquals(expected, shortcutsIn("Mac OS X 10.5+"), "the inherited shortcut would be Cmd+Opt+`, which is taken there")
    }

    @Test
    fun `the popup reads its toggle shortcut from the active keymap`() {
        assertEquals(shortcutsIn(KeymapManager.getInstance().activeKeymap.name), keymapShortcutsOf(BranchSwitchAction.ID))
    }

    @Test
    fun `the switch action is unavailable without a project`() {
        val action = ActionManager.getInstance().getAction(BranchSwitchAction.ID)
        val event = TestActionEvent.createTestEvent(action)

        action.update(event)

        assertFalse(event.presentation.isEnabledAndVisible, "there are no branches to switch outside a Git project")
    }

    @Test
    fun `every bundle key the code asks for exists`() {
        val keys = listOf(
            "popup.search.placeholder",
            "popup.section.remote",
            "popup.empty",
            "popup.no.matches",
            "popup.worktree",
            "popup.favorite",
            "popup.incoming",
            "popup.outgoing",
            "popup.head.detached",
            "popup.head.rebasing",
            "popup.head.merging",
            "popup.head.cherry.picking",
            "popup.head.reverting",
            "popup.current",
            "popup.fetch",
            "popup.fetching",
            "fetch.progress",
            "popup.actions.placeholder",
            "popup.actions.no.matches",
            "popup.rename.prompt",
            "popup.branch.placeholder",
            "popup.branch.prompt",
            "popup.cleanup",
            "popup.merged",
            "popup.merged.description",
            "cleanup.title",
            "cleanup.progress",
            "cleanup.nothing",
            "cleanup.select.all",
            "cleanup.select.none",
            "settings.commit.group",
            "settings.commit.prefix",
            "settings.commit.prefix.comment",
            "stash.notification.unstash",
            "action.show.diff",
            "action.favorite.add",
            "action.favorite.remove",
            "action.rename",
            "action.delete",
        ) + HINT_LABEL_KEYS

        for (key in keys) {
            assertFalse(GitMasterBundle.message(key).startsWith("!"), "missing bundle key: $key")
        }

        assertEquals("Create branch “hotfix”", GitMasterBundle.message("popup.new.branch", "hotfix"))
        assertEquals("from main", GitMasterBundle.message("popup.new.branch.base", "main"))
        assertEquals("3 branches", GitMasterBundle.message("popup.folder.size", 3))
        assertEquals("Last commit Yesterday", GitMasterBundle.message("popup.age.description", "Yesterday"))
        assertEquals(
            listOf("now", "5m", "5h", "5d", "5w", "5mo", "5y"),
            (listOf(null) + AgeUnit.entries.map { Age(5, it) }).map(::ageText),
        )
    }

    private fun shortcutsIn(keymap: String): List<KeyStroke> =
        checkNotNull(KeymapManager.getInstance().getKeymap(keymap)) { "no keymap named $keymap" }
            .getShortcuts(BranchSwitchAction.ID)
            .filterIsInstance<KeyboardShortcut>()
            .map { it.firstKeyStroke }
}
