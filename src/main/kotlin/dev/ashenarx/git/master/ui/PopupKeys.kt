package dev.ashenarx.git.master.ui

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.nativeKeyCode
import androidx.compose.ui.input.key.type
import dev.ashenarx.git.master.model.SwitchOutcome
import java.awt.event.InputEvent
import javax.swing.KeyStroke

internal class PopupKeys(
    val toggle: List<KeyStroke> = emptyList(),
    val fetch: List<KeyStroke> = emptyList(),
    val pageSize: () -> Int = { 1 },
)

internal fun handleKeyEvent(
    event: KeyEvent,
    model: BranchSwitcherModel,
    keys: PopupKeys,
    onClose: () -> Unit,
    onResult: (SwitchOutcome) -> Unit,
): Boolean {
    if (event.type != KeyEventType.KeyDown) return false

    if (keys.toggle.any(event::matches)) {
        onClose()
        return true
    }

    if (keys.fetch.any(event::matches)) {
        model.fetch()
        return true
    }

    when (event.key) {
        Key.DirectionDown -> model.moveSelection(delta = +1)
        Key.DirectionUp -> model.moveSelection(delta = -1)
        Key.PageDown -> model.moveSelectionByPage(delta = +keys.pageSize())
        Key.PageUp -> model.moveSelectionByPage(delta = -keys.pageSize())
        Key.DirectionRight -> if (event.hasModifiers || !model.enterSelectedFolder()) return false
        Key.DirectionLeft -> if (event.hasModifiers || !model.leaveFolder()) return false
        Key.Enter, Key.NumPadEnter -> when {
            event.isAltPressed -> model.openActions()
            event.isShiftPressed -> model.branchFromSelected()
            else -> model.selectedItem?.let { model.activate(it, onResult) }
        }
        Key.Escape -> if (!model.back()) onClose()
        Key.Tab -> Unit
        else -> return false
    }
    return true
}

internal fun KeyEvent.matches(stroke: KeyStroke): Boolean =
    key.nativeKeyCode == stroke.keyCode &&
        isAltPressed == stroke.has(InputEvent.ALT_DOWN_MASK) &&
        isCtrlPressed == stroke.has(InputEvent.CTRL_DOWN_MASK) &&
        isMetaPressed == stroke.has(InputEvent.META_DOWN_MASK) &&
        isShiftPressed == stroke.has(InputEvent.SHIFT_DOWN_MASK)

private val KeyEvent.hasModifiers: Boolean get() = isAltPressed || isCtrlPressed || isMetaPressed || isShiftPressed

private fun KeyStroke.has(mask: Int): Boolean = modifiers and mask != 0
