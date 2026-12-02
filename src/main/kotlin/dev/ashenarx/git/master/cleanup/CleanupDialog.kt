package dev.ashenarx.git.master.cleanup

import com.intellij.openapi.project.Project
import com.intellij.openapi.ui.DialogPanel
import com.intellij.openapi.ui.DialogWrapper
import com.intellij.ui.components.JBCheckBox
import com.intellij.ui.components.JBScrollPane
import com.intellij.ui.dsl.builder.AlignX
import com.intellij.ui.dsl.builder.panel
import com.intellij.util.ui.JBUI
import com.intellij.util.ui.UIUtil
import dev.ashenarx.git.master.GitMasterBundle
import dev.ashenarx.git.master.model.CleanupCandidate
import javax.swing.JComponent

internal class CleanupDialog(
    project: Project,
    private val candidates: List<CleanupCandidate>,
    private val bases: List<String>,
    private val onDelete: (List<String>) -> Unit,
) : DialogWrapper(project) {

    val selection = CleanupSelection(candidates)

    init {
        title = GitMasterBundle.message("cleanup.title")
        init()
        updateOkAction()
    }

    override fun createCenterPanel(): JComponent {
        val list = cleanupList(candidates, selection) { updateOkAction() }

        return panel {
            row { text(descriptionOf(bases)) }
            row {
                link(GitMasterBundle.message("cleanup.select.all")) { list.setAll(true) }
                link(GitMasterBundle.message("cleanup.select.none")) { list.setAll(false) }
            }
            row {
                cell(JBScrollPane(list).apply { preferredSize = JBUI.size(LIST_WIDTH, LIST_HEIGHT) }).align(AlignX.FILL)
            }
        }
    }

    override fun doOKAction() {
        onDelete(selection.selected)
        super.doOKAction()
    }

    private fun updateOkAction() {
        setOKButtonText(GitMasterBundle.message("cleanup.delete", selection.selected.size))
        isOKActionEnabled = selection.selected.isNotEmpty()
    }
}

internal class CleanupSelection(candidates: List<CleanupCandidate>) {

    private val order = candidates.map { it.branch.name }
    private val chosen = candidates.filter { it.preselected }.mapTo(HashSet()) { it.branch.name }

    val selected: List<String> get() = order.filter { it in chosen }

    fun isSelected(branch: String): Boolean = branch in chosen

    fun set(branch: String, selected: Boolean) {
        if (selected) chosen += branch else chosen -= branch
    }
}

internal fun cleanupList(candidates: List<CleanupCandidate>, selection: CleanupSelection, onChange: () -> Unit): DialogPanel =
    panel {
        for (candidate in candidates) {
            val name = candidate.branch.name
            row {
                checkBox(name)
                    .applyToComponent {
                        isSelected = selection.isSelected(name)
                        addItemListener {
                            selection.set(name, isSelected)
                            onChange()
                        }
                    }
                label(reasonOf(candidate)).applyToComponent { foreground = UIUtil.getContextHelpForeground() }
            }
        }
    }

internal fun DialogPanel.setAll(selected: Boolean) {
    UIUtil.findComponentsOfType(this, JBCheckBox::class.java).forEach { it.isSelected = selected }
}

private const val LIST_WIDTH = 480

private const val LIST_HEIGHT = 320
