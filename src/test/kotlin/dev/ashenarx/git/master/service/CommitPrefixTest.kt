package dev.ashenarx.git.master.service

import com.intellij.openapi.Disposable
import com.intellij.openapi.vcs.changes.ChangeListManager
import com.intellij.testFramework.common.timeoutRunBlocking
import com.intellij.testFramework.junit5.TestApplication
import com.intellij.testFramework.junit5.TestDisposable
import com.intellij.vcs.commit.CommitMessageUi
import dev.ashenarx.git.master.model.BranchItem
import dev.ashenarx.git.master.model.SwitchOutcome
import kotlinx.coroutines.delay
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import kotlin.time.Duration.Companion.seconds

@TestApplication
class CommitPrefixTest {

    private val sandboxFixture = gitSandboxFixture()

    private val sandbox get() = sandboxFixture.get()

    private val settings get() = GitMasterSettings.getInstance(sandbox.project)

    @BeforeEach
    fun useIssueKeys() {
        settings.state.commitPrefix = "{id} "
    }

    @AfterEach
    fun restoreDefaults() {
        settings.loadState(GitMasterSettings.Options())
    }

    @Test
    fun `a new commit message starts with the issue key of the branch`() = timeoutRunBlocking(TIMEOUT) {
        checkout(SwitchOutcome.Create("feature/TASK-123-login"))

        assertEquals("TASK-123 ", IssueCommitMessageProvider().getCommitMessage(defaultChangeList(), sandbox.project))
    }

    @Test
    fun `a draft kept in the changelist wins over the prefix`() = timeoutRunBlocking(TIMEOUT) {
        checkout(SwitchOutcome.Create("feature/TASK-123-login"))
        val changes = ChangeListManager.getInstance(sandbox.project)
        changes.editComment(defaultChangeList().name, "TASK-123 half written")

        assertNull(IssueCommitMessageProvider().getCommitMessage(defaultChangeList(), sandbox.project), "the draft must not be replaced")
    }

    @Test
    fun `an empty template leaves commit messages alone`() = timeoutRunBlocking(TIMEOUT) {
        settings.state.commitPrefix = ""
        checkout(SwitchOutcome.Create("feature/TASK-123-login"))

        assertNull(IssueCommitMessageProvider().getCommitMessage(defaultChangeList(), sandbox.project))
    }

    @Test
    fun `switching branches swaps the prefix in the message being written`(@TestDisposable disposable: Disposable) = timeoutRunBlocking(TIMEOUT) {
        checkout(SwitchOutcome.Create("feature/TASK-123-login"))
        val ui = FakeCommitMessageUi("TASK-123 fix the form")
        CommitPrefixUpdater(sandbox.project, ui).listen(disposable)

        checkout(SwitchOutcome.Create("feature/TASK-456-logout"))
        while (ui.text != "TASK-456 fix the form") delay(POLL)

        checkout(SwitchOutcome.Checkout(BranchItem.Local("main")))
        while (ui.text != "fix the form") delay(POLL)
    }

    @Test
    fun `a message that does not start with the old prefix is not touched`(@TestDisposable disposable: Disposable) = timeoutRunBlocking(TIMEOUT) {
        val ui = FakeCommitMessageUi("Fix the form")
        val updater = CommitPrefixUpdater(sandbox.project, ui)

        updater.update("feature/TASK-456-logout")

        assertEquals("Fix the form", ui.text)
    }

    private suspend fun checkout(outcome: SwitchOutcome) {
        sandbox.branches.perform(outcome)
        val name = when (outcome) {
            is SwitchOutcome.Create -> outcome.name
            is SwitchOutcome.Checkout -> outcome.branch.name
            else -> error("not a checkout: $outcome")
        }
        sandbox.awaitBranch(name)
    }

    private fun defaultChangeList() = ChangeListManager.getInstance(sandbox.project).defaultChangeList

    private class FakeCommitMessageUi(private var message: String) : CommitMessageUi {
        override fun getText(): String = message

        override fun setText(text: String?) {
            message = text.orEmpty()
        }

        override fun focus() = Unit

        override fun startLoading() = Unit

        override fun stopLoading() = Unit
    }

    private companion object {
        val TIMEOUT = 60.seconds
        const val POLL = 50L
    }
}
