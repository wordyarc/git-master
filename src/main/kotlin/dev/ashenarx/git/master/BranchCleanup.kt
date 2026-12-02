package dev.ashenarx.git.master

import com.intellij.notification.NotificationGroupManager
import com.intellij.notification.NotificationType
import com.intellij.openapi.application.EDT
import com.intellij.openapi.components.Service
import com.intellij.openapi.project.Project
import com.intellij.platform.ide.progress.withBackgroundProgress
import dev.ashenarx.git.master.cleanup.CleanupDialog
import dev.ashenarx.git.master.model.BranchList
import dev.ashenarx.git.master.model.CleanupCandidate
import dev.ashenarx.git.master.model.baseBranches
import dev.ashenarx.git.master.model.cleanupCandidates
import dev.ashenarx.git.master.service.GitBranches
import dev.ashenarx.git.master.service.NOTIFICATION_GROUP
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Service(Service.Level.PROJECT)
internal class BranchCleanup(private val project: Project, private val coroutineScope: CoroutineScope) {

    fun show(branches: GitBranches) {
        coroutineScope.launch {
            val list = withBackgroundProgress(project, GitMasterBundle.message("cleanup.progress")) { branches.collect() }
            withContext(Dispatchers.EDT) { show(branches, list, list.cleanupCandidates()) }
        }
    }

    fun show(branches: GitBranches, list: BranchList, candidates: List<CleanupCandidate>) {
        if (candidates.isEmpty()) {
            NotificationGroupManager.getInstance().getNotificationGroup(NOTIFICATION_GROUP)
                .createNotification(GitMasterBundle.message("cleanup.nothing"), NotificationType.INFORMATION)
                .notify(project)
            return
        }

        CleanupDialog(project, candidates, bases = list.baseBranches(), onDelete = branches::delete).show()
    }
}
