package dev.ashenarx.git.master.ui

import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import com.intellij.testFramework.common.timeoutRunBlocking
import com.intellij.testFramework.junit5.TestApplication
import dev.ashenarx.git.master.model.BranchAction
import dev.ashenarx.git.master.model.BranchItem
import dev.ashenarx.git.master.model.BranchList
import dev.ashenarx.git.master.model.GitFlow
import dev.ashenarx.git.master.model.Issue
import dev.ashenarx.git.master.model.SwitchOutcome
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

@TestApplication
class RowActionsTest {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val outcomes = mutableListOf<SwitchOutcome>()

    private val login = local("feature/TASK-123-login")
    private val logout = local("feature/logout")
    private val fix = remote("origin/fix/crash")
    private val list = branches(login, logout, remote = listOf(fix))

    @AfterEach
    fun cancelScope() {
        scope.cancel("test finished")
    }

    @Test
    fun `alt-enter opens the actions of the selected branch and escape brings the list back as it was`() = timeoutRunBlocking {
        val model = modelOver(list)
        model.queryState.setTextAndPlaceCursorAtEnd("log")
        model.select(logout.id)

        assertTrue(model.openActions())

        assertEquals(PopupMode.Actions(logout, issue = null, Origin("log", logout.id)), model.mode)
        assertEquals("", model.query, "the field now searches the actions")
        assertEquals(BranchItem.Action(BranchAction.NEW_BRANCH).id, model.selectedId)

        assertTrue(model.back())

        assertEquals(PopupMode.Branches, model.mode)
        assertEquals("log", model.query)
        assertEquals(logout.id, model.selectedId, "the branch the actions were opened on is selected again")
    }

    @Test
    fun `only a branch has actions`() = timeoutRunBlocking {
        val model = modelOver(foldedBranches())
        model.select(FEATURE_FOLDER.id)

        assertFalse(model.openActions())
        assertEquals(PopupMode.Branches, model.mode)
    }

    @Test
    fun `typing narrows the actions by their names`() = timeoutRunBlocking {
        val model = modelOver(list)
        model.openActions()

        model.queryState.setTextAndPlaceCursorAtEnd("del")

        assertEquals(listOf(BranchItem.Action(BranchAction.DELETE)), model.rows.actions)
        assertTrue(model.back(), "the first Escape clears the filter")
        assertEquals("", model.query)
        assertTrue(model.mode is PopupMode.Actions, "and the actions stay open")
    }

    @Test
    fun `an action names the branches it works on`() = timeoutRunBlocking {
        val model = modelOver(list)
        model.openActions()

        assertEquals("Compare with main", model.labelOf(BranchAction.COMPARE))
        assertEquals("Merge feature/TASK-123-login into main", model.labelOf(BranchAction.MERGE))
        assertEquals("Rebase main onto feature/TASK-123-login", model.labelOf(BranchAction.REBASE))
    }

    @Test
    fun `enter on an action closes the popup with it`() = timeoutRunBlocking {
        val model = modelOver(list)
        model.openActions()
        model.select(BranchItem.Action(BranchAction.DELETE).id)

        model.activate(checkNotNull(model.selectedItem), outcomes::add)

        assertEquals(listOf<SwitchOutcome>(SwitchOutcome.Delete(login.name)), outcomes)
    }

    @Test
    fun `a branch named after an issue opens it in the browser`() = timeoutRunBlocking {
        val issue = Issue("TASK-123", "https://tracker/TASK-123")
        val actions = FakeBranchActions(list).apply { issues = mapOf(login.name to issue) }
        val model = modelOver(actions)
        model.openActions()

        assertEquals("Open TASK-123 in Browser", model.labelOf(BranchAction.OPEN_ISSUE))
        model.activate(BranchItem.Action(BranchAction.OPEN_ISSUE), outcomes::add)

        assertEquals(listOf<SwitchOutcome>(SwitchOutcome.OpenIssue(issue.url)), outcomes)
    }

    @Test
    fun `a favorite is toggled in place and the list comes back`() = timeoutRunBlocking {
        val actions = FakeBranchActions(list)
        val model = modelOver(actions)
        val collected = actions.collects
        model.openActions()

        model.activate(BranchItem.Action(BranchAction.FAVORITE), outcomes::add)

        assertEquals(listOf(login), actions.favorites)
        assertEquals(PopupMode.Branches, model.mode)
        assertEquals(emptyList<SwitchOutcome>(), outcomes, "the popup stays open to show the star")
        await { actions.collects > collected }
    }

    @Test
    fun `renaming takes the new name in the field and refuses a taken one`() = timeoutRunBlocking {
        val model = modelOver(list)
        model.openActions()

        model.activate(BranchItem.Action(BranchAction.RENAME), outcomes::add)

        assertEquals(login.name, model.query, "the old name is there to edit")
        assertNull(model.rows.rename, "a branch cannot be renamed to its own name")

        model.queryState.setTextAndPlaceCursorAtEnd(logout.name)
        assertNull(model.rows.rename, "nor to the name of another branch")

        model.queryState.setTextAndPlaceCursorAtEnd("feature/TASK-123-sign-in")
        model.activate(checkNotNull(model.selectedItem), outcomes::add)

        assertEquals(listOf<SwitchOutcome>(SwitchOutcome.Rename(login.name, "feature/TASK-123-sign-in")), outcomes)
    }

    @Test
    fun `escape while renaming returns to the actions`() = timeoutRunBlocking {
        val model = modelOver(list)
        model.openActions()
        model.activate(BranchItem.Action(BranchAction.RENAME), outcomes::add)

        assertTrue(model.back())

        assertTrue(model.mode is PopupMode.Actions)
        assertEquals("", model.query)
        assertEquals(BranchItem.Action(BranchAction.RENAME).id, model.selectedId)
    }

    @Test
    fun `a remote branch offers no rename or delete`() = timeoutRunBlocking {
        val model = modelOver(list)
        model.queryState.setTextAndPlaceCursorAtEnd("crash")
        model.select(fix.id)

        model.openActions()

        assertEquals(
            listOf(BranchAction.NEW_BRANCH, BranchAction.COMPARE, BranchAction.SHOW_DIFF, BranchAction.MERGE, BranchAction.REBASE),
            model.rows.actions.map { it.action },
        )
    }

    @Test
    fun `shift-enter starts a new branch from the selected one, named next to it`() = timeoutRunBlocking {
        val model = modelOver(list)
        model.select(logout.id)

        assertTrue(model.branchFromSelected())

        assertEquals(PopupMode.Branching(logout, Origin("", logout.id), previous = null), model.mode)
        assertEquals("feature/", model.query, "the new branch goes into the folder of the one it starts from")
        assertNull(model.rows.new, "a folder alone is not a name yet")

        model.queryState.setTextAndPlaceCursorAtEnd("feature/TASK-456")
        model.activate(checkNotNull(model.selectedItem), outcomes::add)

        assertEquals(listOf<SwitchOutcome>(SwitchOutcome.Create("feature/TASK-456", startPoint = logout.name)), outcomes)
    }

    @Test
    fun `a git flow base gets the prefix of its kind of branch`() = timeoutRunBlocking {
        val develop = local("develop")
        val master = local("master")
        val model = modelOver(branches(develop, master).copy(flow = GitFlow()))

        model.select(develop.id)
        model.branchFromSelected()
        assertEquals("feature/", model.query)

        model.back()
        model.select(master.id)
        model.branchFromSelected()
        assertEquals("hotfix/", model.query)
    }

    @Test
    fun `escape from a new branch returns to where it was started`() = timeoutRunBlocking {
        val model = modelOver(list)
        model.queryState.setTextAndPlaceCursorAtEnd("logout")
        model.branchFromSelected()

        assertTrue(model.back())
        assertEquals(PopupMode.Branches, model.mode)
        assertEquals("logout", model.query)
        assertEquals(logout.id, model.selectedId)

        model.openActions()
        model.activate(BranchItem.Action(BranchAction.NEW_BRANCH), outcomes::add)
        assertTrue(model.mode is PopupMode.Branching)

        assertTrue(model.back())
        assertTrue(model.mode is PopupMode.Actions, "opened from the actions, it goes back to them")
        assertEquals(BranchItem.Action(BranchAction.NEW_BRANCH).id, model.selectedId)
        assertEquals(emptyList<SwitchOutcome>(), outcomes)
    }

    @Test
    fun `a branch from a remote one starts at the remote branch and is named without the remote`() = timeoutRunBlocking {
        val model = modelOver(list)
        model.queryState.setTextAndPlaceCursorAtEnd("crash")
        model.select(fix.id)

        model.branchFromSelected()
        model.queryState.setTextAndPlaceCursorAtEnd("fix/crash-again")

        assertEquals(BranchItem.New("fix/crash-again", base = fix.name, startPoint = fix.name), model.rows.new)
    }

    private fun modelOver(branches: BranchList): BranchSwitcherModel = modelOver(FakeBranchActions(branches))

    private fun modelOver(actions: FakeBranchActions): BranchSwitcherModel =
        BranchSwitcherModel(scope, actions, uiContext = Dispatchers.Unconfined).also { it.load() }

    private suspend fun await(condition: () -> Boolean) {
        while (!condition()) delay(10)
    }
}
