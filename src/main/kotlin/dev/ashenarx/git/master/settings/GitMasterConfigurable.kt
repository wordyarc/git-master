package dev.ashenarx.git.master.settings

import com.intellij.openapi.options.BoundConfigurable
import com.intellij.openapi.project.Project
import com.intellij.openapi.ui.DialogPanel
import com.intellij.ui.dsl.builder.AlignX
import com.intellij.ui.dsl.builder.bindText
import com.intellij.ui.dsl.builder.panel
import dev.ashenarx.git.master.GitMasterBundle
import dev.ashenarx.git.master.model.commitPrefixOf
import dev.ashenarx.git.master.service.GitMasterSettings
import dev.ashenarx.git.master.service.currentBranchOf
import javax.swing.JLabel

internal class GitMasterConfigurable(private val project: Project) :
    BoundConfigurable(GitMasterBundle.message("settings.display.name")) {

    override fun createPanel(): DialogPanel {
        val options = GitMasterSettings.getInstance(project).state
        val branch = currentBranchOf(project)
        lateinit var preview: JLabel

        return panel {
            group(GitMasterBundle.message("settings.commit.group")) {
                row(GitMasterBundle.message("settings.commit.prefix")) {
                    textField()
                        .bindText({ options.commitPrefix.orEmpty() }, { options.commitPrefix = it })
                        .align(AlignX.FILL)
                        .comment(GitMasterBundle.message("settings.commit.prefix.comment"))
                        .onChanged { preview.text = previewOf(it.text, branch) }
                }
                row {
                    preview = label(previewOf(options.commitPrefix.orEmpty(), branch)).component
                }
            }
        }
    }

    companion object {
        const val ID = "dev.ashenarx.git.master.settings"
    }
}

internal fun previewOf(template: String, branch: String?): String = when {
    template.isEmpty() -> GitMasterBundle.message("settings.commit.preview.off")
    branch == null -> GitMasterBundle.message("settings.commit.preview.detached")
    else -> commitPrefixOf(template, branch)?.let { GitMasterBundle.message("settings.commit.preview", branch, it) }
        ?: GitMasterBundle.message("settings.commit.preview.none", branch)
}
