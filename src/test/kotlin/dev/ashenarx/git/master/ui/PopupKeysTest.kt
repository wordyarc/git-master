package dev.ashenarx.git.master.ui

import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import dev.ashenarx.git.master.model.BranchItem
import dev.ashenarx.git.master.model.SwitchOutcome
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.awt.event.InputEvent
import javax.swing.KeyStroke
import java.awt.event.KeyEvent as AwtKeyEvent

class PopupKeysTest {

    private val alpha = local("alpha")
    private val beta = local("beta", worktree = "/work/repo-beta")
    private val gamma = remote("origin/gamma")

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val model = BranchSwitcherModel(
        coroutineScope = scope,
        actions = FakeBranchActions(branches(alpha, beta, remote = listOf(gamma))),
        uiContext = Dispatchers.Unconfined,
    ).also { it.load() }

    private var pageSize = 1
    private val keys = PopupKeys(toggle = listOf(TOGGLE), fetch = listOf(SYNCHRONIZE), pageSize = { pageSize })

    private var closed = 0
    private val outcomes = mutableListOf<SwitchOutcome>()

    @AfterEach
    fun cancelScope() {
        scope.cancel("test finished")
    }

    @Test
    fun `enter right after opening checks out the previous branch`() {
        assertTrue(press(Key.Enter))

        assertEquals(listOf<SwitchOutcome>(SwitchOutcome.Checkout(alpha)), outcomes)
    }

    @Test
    fun `key releases are ignored so one keystroke acts once`() {
        assertFalse(press(Key.Enter, type = KeyEventType.KeyUp), "a key release must fall through unhandled")

        assertEquals(emptyList<SwitchOutcome>(), outcomes)
    }

    @Test
    fun `enter on a branch held by another worktree opens that worktree`() {
        press(Key.DirectionDown)
        press(Key.Enter)

        assertEquals(listOf<SwitchOutcome>(SwitchOutcome.OpenWorktree(beta, "/work/repo-beta")), outcomes)
    }

    @Test
    fun `enter on a remote branch checks it out as a local one`() {
        model.queryState.setTextAndPlaceCursorAtEnd("gamma")

        press(Key.NumPadEnter)

        assertEquals(listOf<SwitchOutcome>(SwitchOutcome.Track(gamma)), outcomes)
    }

    @Test
    fun `enter on a new name creates the branch`() {
        model.queryState.setTextAndPlaceCursorAtEnd("hotfix")

        press(Key.Enter)

        assertEquals(listOf<SwitchOutcome>(SwitchOutcome.Create("hotfix")), outcomes)
    }

    @Test
    fun `enter on a folder opens it and switches nothing`() {
        val folded = foldedModel()
        folded.select(FEATURE_FOLDER.id)

        assertTrue(handle(event(Key.Enter), folded))

        assertEquals("feature/", folded.query)
        assertEquals(emptyList<SwitchOutcome>(), outcomes)
        assertEquals(0, closed, "the popup stays open on the folder's branches")
    }

    @Test
    fun `the right arrow steps into a folder and the left arrow steps back out`() {
        val folded = foldedModel()
        folded.select(FEATURE_FOLDER.id)

        assertTrue(handle(event(Key.DirectionRight), folded))
        assertEquals("feature/", folded.query)

        assertTrue(handle(event(Key.DirectionLeft), folded))
        assertEquals("", folded.query)
        assertEquals(FEATURE_FOLDER.id, folded.selectedId)
        assertEquals(emptyList<SwitchOutcome>(), outcomes)
        assertEquals(0, closed)
    }

    @Test
    fun `the arrows stay with the search field wherever there is no folder to step into or out of`() {
        val folded = foldedModel()

        assertFalse(handle(event(Key.DirectionRight), folded), "a branch is selected")
        assertFalse(handle(event(Key.DirectionLeft), folded), "the list of all branches is the top level")

        folded.queryState.setTextAndPlaceCursorAtEnd("feature/log")
        assertFalse(handle(event(Key.DirectionLeft), folded), "the caret moves through the typed text")
        assertEquals("feature/log", folded.query)
    }

    @Test
    fun `arrows held with a modifier are text editing keys`() {
        val folded = foldedModel()
        folded.select(FEATURE_FOLDER.id)

        assertFalse(handle(event(Key.DirectionRight, shift = true), folded))
        assertEquals("", folded.query)

        folded.queryState.setTextAndPlaceCursorAtEnd("feature/")
        assertFalse(handle(event(Key.DirectionLeft, shift = true), folded), "Shift+Left selects text")
        assertFalse(handle(event(Key.DirectionLeft, alt = true), folded), "Alt+Left jumps over a word")
        assertEquals("feature/", folded.query)
    }

    @Test
    fun `enter with nothing to select does nothing but is still consumed`() {
        model.queryState.setTextAndPlaceCursorAtEnd("zz~")

        assertTrue(press(Key.Enter), "Enter must not reach the search field as a line break")
        assertEquals(emptyList<SwitchOutcome>(), outcomes)
    }

    @Test
    fun `arrow keys wrap around at both ends`() {
        press(Key.DirectionUp)
        assertEquals(beta.id, model.selectedId)

        press(Key.DirectionDown)
        assertEquals(alpha.id, model.selectedId)
    }

    @Test
    fun `arrow keys walk from local branches into remote ones and the branch to create`() {
        model.queryState.setTextAndPlaceCursorAtEnd("a")
        val rows = model.rows.all
        check(rows.any { it is BranchItem.Remote } && rows.last() is BranchItem.New) { "unexpected rows: $rows" }

        model.select(rows.first().id)
        val visited = rows.drop(1).map {
            press(Key.DirectionDown)
            model.selectedId
        }

        assertEquals(rows.drop(1).map { it.id }, visited)
    }

    @Test
    fun `page keys move a page at a time and stop at the ends`() {
        pageSize = 5

        press(Key.PageDown)
        assertEquals(beta.id, model.selectedId, "there are only two rows, so a page ends at the last one")

        press(Key.PageUp)
        assertEquals(alpha.id, model.selectedId)
    }

    @Test
    fun `list keys never reach the search field`() {
        for (key in listOf(Key.DirectionDown, Key.DirectionUp, Key.PageDown, Key.PageUp, Key.Tab)) {
            assertTrue(press(key), "$key must be handled by the list, not by the search field")
        }
    }

    @Test
    fun `typing and caret keys are left to the search field`() {
        for (key in listOf(Key.A, Key.Backspace, Key.DirectionLeft, Key.MoveHome, Key.MoveEnd)) {
            assertFalse(press(key), "$key belongs to the search field")
        }
    }

    @Test
    fun `escape clears the query first and closes the popup next`() {
        model.queryState.setTextAndPlaceCursorAtEnd("alp")

        assertTrue(press(Key.Escape))
        assertEquals("", model.query)
        assertEquals(0, closed)

        assertTrue(press(Key.Escape))
        assertEquals(1, closed)
    }

    @Test
    fun `the shortcut that opened the popup closes it`() {
        assertTrue(handle(event(Key(TOGGLE.keyCode), ctrl = true, alt = true)))

        assertEquals(1, closed)
        assertEquals(emptyList<SwitchOutcome>(), outcomes)
    }

    @Test
    fun `the same key with other modifiers is not the toggle shortcut`() {
        assertFalse(handle(event(Key(TOGGLE.keyCode), ctrl = true)))
        assertFalse(handle(event(Key(TOGGLE.keyCode), ctrl = true, alt = true, shift = true)))

        assertEquals(0, closed)
    }

    @Test
    fun `the IDE's synchronize shortcut fetches the remote branches`() {
        val actions = FakeBranchActions(branches(alpha).copy(canFetch = true))
        val fetching = BranchSwitcherModel(scope, actions, uiContext = Dispatchers.Unconfined).also { it.load() }

        assertTrue(handle(event(Key(SYNCHRONIZE.keyCode), ctrl = true, alt = true), fetching))

        assertTrue(fetching.fetching || actions.fetches == 1, "the fetch must have started")
        assertEquals(0, closed, "the popup stays open to show what the fetch brings in")
    }

    @Test
    fun `alt-enter opens the actions of the selected branch instead of checking it out`() {
        assertTrue(handle(event(Key.Enter, alt = true)))

        assertTrue(model.mode is PopupMode.Actions, "got ${model.mode}")
        assertEquals(emptyList<SwitchOutcome>(), outcomes)

        assertTrue(press(Key.Escape))
        assertEquals(PopupMode.Branches, model.mode)
        assertEquals(0, closed, "Escape steps back out of the actions before it closes anything")
    }

    @Test
    fun `shift-enter starts a new branch from the selected one instead of checking it out`() {
        assertTrue(handle(event(Key.Enter, shift = true)))

        assertTrue(model.mode is PopupMode.Branching, "got ${model.mode}")
        assertEquals(emptyList<SwitchOutcome>(), outcomes)
    }

    private fun foldedModel(): BranchSwitcherModel =
        BranchSwitcherModel(scope, FakeBranchActions(foldedBranches()), uiContext = Dispatchers.Unconfined).also { it.load() }

    private fun press(key: Key, type: KeyEventType = KeyEventType.KeyDown): Boolean = handle(event(key, type))

    private fun event(
        key: Key,
        type: KeyEventType = KeyEventType.KeyDown,
        ctrl: Boolean = false,
        shift: Boolean = false,
        alt: Boolean = false,
    ): KeyEvent = KeyEvent(key = key, type = type, isCtrlPressed = ctrl, isShiftPressed = shift, isAltPressed = alt)

    private fun handle(event: KeyEvent, model: BranchSwitcherModel = this.model): Boolean = handleKeyEvent(
        event = event,
        model = model,
        keys = keys,
        onClose = { closed++ },
        onResult = { outcomes += it },
    )

    private companion object {
        val TOGGLE: KeyStroke = KeyStroke.getKeyStroke(
            AwtKeyEvent.VK_BACK_QUOTE,
            InputEvent.CTRL_DOWN_MASK or InputEvent.ALT_DOWN_MASK,
        )

        val SYNCHRONIZE: KeyStroke = KeyStroke.getKeyStroke(AwtKeyEvent.VK_Y, InputEvent.CTRL_DOWN_MASK or InputEvent.ALT_DOWN_MASK)
    }
}
