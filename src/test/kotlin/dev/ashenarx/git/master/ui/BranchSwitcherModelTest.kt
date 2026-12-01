package dev.ashenarx.git.master.ui

import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import com.intellij.testFramework.common.timeoutRunBlocking
import dev.ashenarx.git.master.model.BranchItem
import dev.ashenarx.git.master.model.BranchList
import dev.ashenarx.git.master.model.SwitchOutcome
import kotlinx.coroutines.CompletableDeferred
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

class BranchSwitcherModelTest {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private val previous = local("feature/popup")
    private val older = local("fix/login-redirect")
    private val distant = remote("origin/feature/login-form")
    private val list = branches(previous, older, remote = listOf(distant))

    @AfterEach
    fun cancelScope() {
        scope.cancel("test finished")
    }

    @Test
    fun `the previous branch is selected as soon as the popup opens`() = timeoutRunBlocking {
        val model = modelOver(list)

        assertEquals(previous.id, model.selectedId, "Enter right after opening has to switch back")
    }

    @Test
    fun `the list is there before the checkout history has been read`() = timeoutRunBlocking {
        val actions = FakeBranchActions(branches(older, previous), snapshot = list)
        actions.collectGate = CompletableDeferred()
        val model = BranchSwitcherModel(scope, actions, uiContext = Dispatchers.Unconfined)

        model.load()

        assertEquals(list, model.branches, "the popup must not open empty while git is still running")
    }

    @Test
    fun `the collected list replaces the first one`() = timeoutRunBlocking {
        val collected = branches(older, previous)
        val model = modelOver(FakeBranchActions(collected, snapshot = list))

        await { model.branches == collected }

        assertEquals(older.id, model.selectedId, "the full checkout history decides which branch is the previous one")
    }

    @Test
    fun `a failed collection keeps the first list`() = timeoutRunBlocking {
        val actions = FakeBranchActions(branches(older), snapshot = list)
        actions.failure = IllegalStateException("git is not available")
        val model = modelOver(actions)

        await { actions.collects == 1 }
        delay(50)

        assertEquals(list, model.branches)
    }

    @Test
    fun `a repository change is picked up while the popup is open`() = timeoutRunBlocking {
        val actions = FakeBranchActions(list)
        val model = modelOver(actions)
        await { actions.collects == 1 }

        val fetched = branches(previous, older, remote = listOf(distant, remote("origin/fix/crash")))
        actions.publish(fetched)
        model.refresh()

        await { model.branches == fetched }
    }

    @Test
    fun `an empty repository leaves nothing selected`() = timeoutRunBlocking {
        val model = modelOver(BranchList.EMPTY)

        assertNull(model.selectedId)
        assertTrue(model.rows.isEmpty)
    }

    @Test
    fun `typing brings in remote branches and selects the best match`() = timeoutRunBlocking {
        val model = modelOver(list)

        model.queryState.setTextAndPlaceCursorAtEnd("form")

        assertEquals(listOf<BranchItem>(distant, BranchItem.New("form", base = "main")), model.rows.all)
        assertEquals(distant.id, model.selectedId, "an existing branch is a safer default than creating one")
    }

    @Test
    fun `a name that matches nothing selects the branch to create`() = timeoutRunBlocking {
        val model = modelOver(list)

        model.queryState.setTextAndPlaceCursorAtEnd("hotfix zzz")

        assertEquals(BranchItem.New("hotfix-zzz", base = "main"), model.selectedItem, "the name is cleaned up the way the IDE does it")
    }

    @Test
    fun `highlights follow the query and vanish with it`() = timeoutRunBlocking {
        val model = modelOver(list)

        model.queryState.setTextAndPlaceCursorAtEnd("popup")

        val ranges = checkNotNull(model.highlights[previous.id])
        assertEquals("popup", ranges.joinToString("") { previous.name.substring(it) })

        model.queryState.setTextAndPlaceCursorAtEnd("")

        assertEquals(emptyMap<String, Any>(), model.highlights)
    }

    @Test
    fun `a row chosen with the arrows is forgotten once the query changes`() = timeoutRunBlocking {
        val model = modelOver(list)

        model.moveSelection(+1)
        assertEquals(older.id, model.selectedId)

        model.queryState.setTextAndPlaceCursorAtEnd("popup")

        assertEquals(previous.id, model.selectedId, "the best match for the new query takes over")
    }

    @Test
    fun `the selection wraps around the list`() = timeoutRunBlocking {
        val model = modelOver(list)

        model.moveSelection(-1)

        assertEquals(older.id, model.selectedId)
    }

    @Test
    fun `clearing the query reports whether there was anything to clear`() = timeoutRunBlocking {
        val model = modelOver(list)
        model.queryState.setTextAndPlaceCursorAtEnd("popup")

        assertTrue(model.clearQuery())
        assertEquals("", model.query)
        assertFalse(model.clearQuery(), "the second Escape has nothing to clear, so it closes the popup")
    }

    @Test
    fun `activating a branch reports what to do with it`() = timeoutRunBlocking {
        val model = modelOver(list)
        val outcomes = mutableListOf<SwitchOutcome>()

        model.activate(distant, outcomes::add)

        assertEquals(listOf<SwitchOutcome>(SwitchOutcome.Track(distant)), outcomes)
        assertEquals("", model.query, "a branch is switched to, the search is left alone")
    }

    @Test
    fun `activating a folder lists its branches instead of switching`() = timeoutRunBlocking {
        val model = modelOver(foldedBranches())
        val outcomes = mutableListOf<SwitchOutcome>()
        check(FEATURE_FOLDER in model.rows.folders) { "expected a folder in ${model.rows}" }

        model.activate(FEATURE_FOLDER, outcomes::add)

        assertEquals("feature/", model.query, "the folder is opened as a search, so typing on narrows it")
        assertEquals(FOLDED_FEATURES, model.rows.local)
        assertEquals(FOLDED_FEATURES.first().id, model.selectedId)
        assertEquals(emptyList<SwitchOutcome>(), outcomes)
    }

    @Test
    fun `leaving a folder puts the selection back on it`() = timeoutRunBlocking {
        val model = modelOver(foldedBranches())
        model.activate(FEATURE_FOLDER) {}
        model.moveSelection(+1)

        assertTrue(model.clearQuery())

        assertEquals(FEATURE_FOLDER.id, model.selectedId, "the next folder is a keystroke away, not a walk from the top")
    }

    @Test
    fun `leaving a search that is not a folder selects the previous branch again`() = timeoutRunBlocking {
        val model = modelOver(foldedBranches())
        model.queryState.setTextAndPlaceCursorAtEnd("spike")

        model.clearQuery()

        assertEquals("local:task-1", model.selectedId)
    }

    private fun modelOver(branches: BranchList): BranchSwitcherModel = modelOver(FakeBranchActions(branches))

    private fun modelOver(actions: FakeBranchActions): BranchSwitcherModel =
        BranchSwitcherModel(scope, actions, uiContext = Dispatchers.Unconfined).also { it.load() }

    private suspend fun await(condition: () -> Boolean) {
        while (!condition()) delay(10)
    }
}
