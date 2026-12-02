package dev.ashenarx.git.master.settings

import com.intellij.openapi.components.State
import com.intellij.openapi.options.Configurable
import com.intellij.testFramework.junit5.TestApplication
import com.intellij.testFramework.junit5.fixture.projectFixture
import com.intellij.testFramework.runInEdtAndWait
import com.intellij.ui.components.JBTextField
import com.intellij.util.ui.UIUtil
import dev.ashenarx.git.master.GitMasterBundle
import dev.ashenarx.git.master.service.GitMasterSettings
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

@TestApplication
class GitMasterConfigurableTest {

    private val project by projectFixture()

    private val settings get() = GitMasterSettings.getInstance(project)

    @Test
    fun `the settings page sits under Version Control`() {
        val page = Configurable.PROJECT_CONFIGURABLE.getExtensions(project).single { it.id == GitMasterConfigurable.ID }

        assertEquals("project.propVCSSupport.Mappings", page.parentId)
        assertEquals("Git Master", page.getDisplayName())
    }

    @Test
    fun `the prefix starts empty, so commit messages are left alone until it is set`() {
        assertEquals("", settings.commitPrefix)
    }

    @Test
    fun `the typed prefix is stored on apply`() = runInEdtAndWait {
        val configurable = GitMasterConfigurable(project)
        try {
            val panel = checkNotNull(configurable.createComponent())
            configurable.reset()
            val field = UIUtil.findComponentsOfType(panel, JBTextField::class.java).single()

            field.text = "{id}: "
            assertTrue(configurable.isModified)
            configurable.apply()

            assertEquals("{id}: ", settings.commitPrefix)
            assertFalse(configurable.isModified)
        } finally {
            configurable.disposeUIResources()
            settings.loadState(GitMasterSettings.Options())
        }
    }

    @Test
    fun `the prefix is kept with the project in the idea directory, so the team shares it`() {
        val storage = GitMasterSettings::class.java.getAnnotation(State::class.java).storages.single()

        assertEquals("gitMaster.xml", storage.value, "a project-level file name lands in .idea")
    }

    @Test
    fun `the field explains the placeholder literally`() {
        assertTrue(GitMasterBundle.message("settings.commit.prefix.comment").startsWith("{id} stands for the issue key"))
    }

    @Test
    fun `the preview shows what a commit message on a branch would start with`() {
        assertEquals("On feature/TASK-123-login, a new commit message starts with “TASK-123: ”", previewOf("{id}: ", "feature/TASK-123-login"))
        assertEquals("feature/login has no issue key, so the commit message is left as it is", previewOf("{id} ", "feature/login"))
        assertEquals("Commit messages are left as they are", previewOf("", "feature/TASK-123-login"))
        assertEquals("Not on a branch now", previewOf("{id} ", null))
    }
}
