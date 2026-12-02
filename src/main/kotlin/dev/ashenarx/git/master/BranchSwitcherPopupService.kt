@file:Suppress("UnstableApiUsage")

package dev.ashenarx.git.master

import androidx.compose.ui.awt.ComposePanel
import com.intellij.openapi.actionSystem.DataContext
import com.intellij.openapi.actionSystem.IdeActions
import com.intellij.openapi.actionSystem.KeyboardShortcut
import com.intellij.openapi.components.Service
import com.intellij.openapi.components.service
import com.intellij.openapi.keymap.KeymapManager
import com.intellij.openapi.project.Project
import com.intellij.openapi.ui.popup.JBPopup
import com.intellij.openapi.ui.popup.JBPopupFactory
import com.intellij.openapi.util.Disposer
import com.intellij.openapi.wm.WindowManager
import com.intellij.platform.util.coroutines.childScope
import com.intellij.util.ui.UIUtil
import dev.ashenarx.git.master.model.SwitchOutcome
import dev.ashenarx.git.master.service.GitBranches
import dev.ashenarx.git.master.ui.BranchSwitcherModel
import dev.ashenarx.git.master.ui.BranchSwitcherPopup
import dev.ashenarx.git.master.ui.DEFAULT_POPUP_SIZE
import dev.ashenarx.git.master.ui.PlatformBranchActions
import dev.ashenarx.git.master.ui.popupSizeFor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.cancel
import org.jetbrains.jewel.bridge.JewelComposePanel
import java.awt.Dimension
import javax.swing.JComponent
import javax.swing.KeyStroke

@Service(Service.Level.PROJECT)
internal class BranchSwitcherPopupService(private val project: Project, private val coroutineScope: CoroutineScope) {

    private val tracker = BranchSwitcherPopupTracker()

    fun toggle(context: DataContext) {
        if (tracker.closeIfOpen()) return

        GitBranches.of(project, context)?.let(::show)
    }

    private fun show(branches: GitBranches) {
        val popupScope = coroutineScope.childScope("Git Master popup")
        val model = BranchSwitcherModel(popupScope, PlatformBranchActions(branches))
        model.load()
        val toggle = keymapShortcutsOf(BranchSwitchAction.ID)
        val fetch = keymapShortcutsOf(IdeActions.ACTION_SYNCHRONIZE)

        var popup: JBPopup? = null

        // Acting before the popup closes makes the checkout dialogs fight the popup for focus.
        var outcome: SwitchOutcome? = null

        val panel = JewelComposePanel {
            BranchSwitcherPopup(
                model = model,
                toggle = toggle,
                onClose = { popup?.cancel() },
                onResult = { result ->
                    outcome = result
                    popup?.cancel()
                },
                fetch = fetch,
            )
        }.apply {
            preferredSize = preferredPopupSize()
        }

        popup = createPopup(panel).also {
            Disposer.register(it) { popupScope.cancel("Git Master popup disposed") }
            it.setFinalRunnable {
                val cleanup = project.service<BranchCleanup>()
                outcome?.let { result ->
                    branches.perform(result) { candidates -> cleanup.show(branches, model.branches, candidates) }
                }
            }
            tracker.register(it)
            branches.onChange(it) { model.refresh() }
            it.showCenteredInCurrentWindow(project)
        }
    }

    private fun preferredPopupSize(): Dimension {
        val windowManager = WindowManager.getInstance()
        val window = windowManager.mostRecentFocusedWindow ?: windowManager.getFrame(project)

        return window?.size?.let(::popupSizeFor) ?: DEFAULT_POPUP_SIZE
    }

    private fun createPopup(panel: JComponent): JBPopup =
        JBPopupFactory.getInstance()
            .createComponentPopupBuilder(panel, panel.composeFocusTarget())
            .setRequestFocus(true)
            .setFocusable(true)
            // The first Escape clears the query, the next one closes the popup.
            .setCancelKeyEnabled(false)
            .setCancelOnClickOutside(true)
            .setCancelOnOtherWindowOpen(true)
            .setMovable(false)
            .setResizable(false)
            .createPopup()
}

internal fun JComponent.composeFocusTarget(): JComponent =
    UIUtil.findComponentOfType(this, ComposePanel::class.java) ?: this

internal fun keymapShortcutsOf(actionId: String): List<KeyStroke> =
    KeymapManager.getInstance().activeKeymap.getShortcuts(actionId)
        .filterIsInstance<KeyboardShortcut>()
        .filter { it.secondKeyStroke == null }
        .map { it.firstKeyStroke }
