package dev.ashenarx.git.master

import com.intellij.openapi.actionSystem.ActionUpdateThread
import com.intellij.openapi.actionSystem.AnActionEvent
import com.intellij.openapi.components.service
import com.intellij.openapi.project.DumbAwareAction
import com.intellij.platform.ide.productMode.IdeProductMode
import dev.ashenarx.git.master.service.GitBranches

class CleanUpBranchesAction : DumbAwareAction() {

    override fun getActionUpdateThread(): ActionUpdateThread = ActionUpdateThread.BGT

    override fun update(e: AnActionEvent) {
        val project = e.project
        e.presentation.isEnabledAndVisible = IdeProductMode.isMonolith && project != null && GitBranches.isAvailable(project)
    }

    override fun actionPerformed(e: AnActionEvent) {
        val project = e.project ?: return
        val branches = GitBranches.of(project, e.dataContext) ?: return

        project.service<BranchCleanup>().show(branches)
    }

    companion object {
        const val ID = "GitMaster.CleanUpBranches"
    }
}
