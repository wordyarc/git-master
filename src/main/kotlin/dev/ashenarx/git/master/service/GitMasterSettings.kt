package dev.ashenarx.git.master.service

import com.intellij.openapi.components.BaseState
import com.intellij.openapi.components.Service
import com.intellij.openapi.components.SimplePersistentStateComponent
import com.intellij.openapi.components.State
import com.intellij.openapi.components.Storage
import com.intellij.openapi.components.service
import com.intellij.openapi.project.Project

@Service(Service.Level.PROJECT)
@State(name = "GitMasterSettings", storages = [Storage("gitMaster.xml")])
class GitMasterSettings : SimplePersistentStateComponent<GitMasterSettings.Options>(Options()) {

    class Options : BaseState() {
        var commitPrefix by string("")
    }

    val commitPrefix: String get() = state.commitPrefix.orEmpty()

    companion object {
        fun getInstance(project: Project): GitMasterSettings = project.service()
    }
}
