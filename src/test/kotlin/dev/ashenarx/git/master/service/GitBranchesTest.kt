package dev.ashenarx.git.master.service

import com.intellij.dvcs.branch.GroupingKey
import com.intellij.notification.Notification
import com.intellij.notification.Notifications
import com.intellij.openapi.Disposable
import com.intellij.openapi.application.EDT
import com.intellij.openapi.ui.Messages
import com.intellij.openapi.ui.TestDialog
import com.intellij.openapi.ui.TestDialogManager
import com.intellij.openapi.vcs.IssueNavigationConfiguration
import com.intellij.openapi.vcs.IssueNavigationLink
import com.intellij.testFramework.common.timeoutRunBlocking
import com.intellij.testFramework.junit5.TestApplication
import com.intellij.testFramework.junit5.TestDisposable
import dev.ashenarx.git.master.model.BranchItem
import dev.ashenarx.git.master.model.CommitSummary
import dev.ashenarx.git.master.model.GitFlow
import dev.ashenarx.git.master.model.Head
import dev.ashenarx.git.master.model.Issue
import dev.ashenarx.git.master.model.SwitchOutcome
import dev.ashenarx.git.master.model.Tracking
import git4idea.config.GitVcsSettings
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.nio.file.Path
import kotlin.io.path.invariantSeparatorsPathString
import kotlin.io.path.writeText
import kotlin.time.Duration.Companion.seconds

@TestApplication
class GitBranchesTest {

    private val sandboxFixture = gitSandboxFixture()

    private val sandbox get() = sandboxFixture.get()

    @Test
    fun `a project with a Git root has branches to switch`() {
        assertTrue(GitBranches.isAvailable(sandbox.project))
    }

    @Test
    fun `local branches are collected from the most recently checked out`() = timeoutRunBlocking(TIMEOUT) {
        val list = sandbox.branches.collect()

        assertEquals(Head("main"), list.head)
        assertEquals(
            listOf("beta", "alpha", "untouched", "parked"),
            list.local.map { it.name },
            "main was reached from beta, and beta from alpha; of the two never checked out here, untouched has the later commit",
        )
    }

    @Test
    fun `local and remote branches carry the time of their last commit`() = timeoutRunBlocking(TIMEOUT) {
        val list = sandbox.branches.collect()
        val initial = git(sandbox.root, "log", "-1", "--format=%ct", "main").trim().toLong()
        val later = git(sandbox.root, "log", "-1", "--format=%ct", "untouched").trim().toLong()
        check(later > initial) { "the fixture needs two commit times to tell apart" }

        assertEquals(initial, list.local.single { it.name == "alpha" }.lastCommit)
        assertEquals(later, list.local.single { it.name == "untouched" }.lastCommit)
        assertEquals(initial, list.remote.single { it.name == "origin/fix" }.lastCommit, "origin/fix points at the first commit")
    }

    @Test
    fun `the list is grouped the way the IDE groups branches`() {
        val settings = GitVcsSettings.getInstance(sandbox.project)
        assertTrue(sandbox.branches.snapshot().grouped, "Group By Directory is on unless the user turns it off")

        settings.setBranchGroupingSettings(GroupingKey.GROUPING_BY_DIRECTORY, false)
        try {
            assertFalse(sandbox.branches.snapshot().grouped)
        } finally {
            settings.setBranchGroupingSettings(GroupingKey.GROUPING_BY_DIRECTORY, true)
        }
    }

    @Test
    fun `the IDE cleans a folder name into a branch name, which is why the list has to refuse it`() {
        assertEquals("feature", sandbox.branches.newBranchName("feature/"))
    }

    @Test
    fun `the list shown first already knows the previous branch`() {
        val list = sandbox.branches.snapshot()

        assertEquals("beta", list.local.first().name, "Enter right after opening must not wait for git")
        assertEquals(setOf("alpha", "beta", "parked", "untouched"), list.local.map { it.name }.toSet())
    }

    @Test
    fun `once git has been asked, the list shown first keeps the order it reported`() = timeoutRunBlocking(TIMEOUT) {
        val before = sandbox.branches.snapshot().local.map { it.name }
        val collected = sandbox.branches.collect().local.map { it.name }
        check(before != collected) { "the fixture has to tell the two orders apart, both are $before" }

        assertEquals(collected, sandbox.branches.snapshot().local.map { it.name }, "rows must not jump each time the popup opens")
    }

    @Test
    fun `remote branches say which of them have a local branch and leave out the remote HEAD`() = timeoutRunBlocking(TIMEOUT) {
        val list = sandbox.branches.collect()

        assertEquals(listOf("origin/fix" to false, "origin/main" to true), list.remote.map { it.name to it.hasLocal })
        assertEquals("fix", list.remote.first().localName)
    }

    @Test
    fun `a branch held by another worktree carries the path of that worktree`() = timeoutRunBlocking(TIMEOUT) {
        val expected = sandbox.root.resolveSibling(WORKTREE_DIRECTORY).toRealPath().invariantSeparatorsPathString

        var worktree = worktreeOf("parked")
        while (worktree == null) {
            delay(50)
            worktree = worktreeOf("parked")
        }

        assertEquals(expected, Path.of(worktree).toRealPath().invariantSeparatorsPathString)
        assertNull(worktreeOf("alpha"), "alpha is free to check out here")
    }

    @Test
    fun `checking out a local branch switches the repository to it`() = timeoutRunBlocking(TIMEOUT) {
        sandbox.branches.perform(SwitchOutcome.Checkout(BranchItem.Local("alpha")))

        sandbox.awaitBranch("alpha")
        assertEquals("alpha", git(sandbox.root, "branch", "--show-current").trim())
    }

    @Test
    fun `after a checkout the branch left behind becomes the previous one`() = timeoutRunBlocking(TIMEOUT) {
        sandbox.branches.perform(SwitchOutcome.Checkout(BranchItem.Local("untouched")))
        sandbox.awaitBranch("untouched")

        val list = sandbox.branches.collect()

        assertEquals(listOf("main", "beta", "alpha", "parked"), list.local.map { it.name })
    }

    @Test
    fun `checking out a remote branch creates a local branch that tracks it`() = timeoutRunBlocking(TIMEOUT) {
        track("fix")

        sandbox.awaitBranch("fix")
        assertEquals("origin/fix", git(sandbox.root, "rev-parse", "--abbrev-ref", "fix@{upstream}").trim())
    }

    @Test
    fun `checking out a remote branch moves the local branch that is behind it`() = timeoutRunBlocking(TIMEOUT) {
        remoteBranch("alpha", at = "untouched")

        track("alpha")

        sandbox.awaitBranch("alpha")
        assertEquals(hashOf("origin/alpha"), hashOf("alpha"), "the fetched commits are there without going to the network")
    }

    @Test
    fun `checking out the remote branch of the current one moves the current branch`() = timeoutRunBlocking(TIMEOUT) {
        remoteBranch("main", at = "untouched")

        track("main")

        while (hashOf("main") != hashOf("origin/main")) delay(POLL)
        assertEquals("main", git(sandbox.root, "branch", "--show-current").trim())
    }

    @Test
    fun `local commits the remote branch lacks are not dropped without asking`(@TestDisposable disposable: Disposable) =
        timeoutRunBlocking(TIMEOUT) {
            remoteBranch("untouched", at = "main")
            val before = hashOf("untouched")
            val asked = CompletableDeferred<String>()
            TestDialogManager.setTestDialog(TestDialog { asked.complete(it); Messages.CANCEL }, disposable)

            track("untouched")

            assertTrue("untouched" in asked.await(), "the question names the branch")
            assertEquals(before, hashOf("untouched"))
            assertEquals("main", git(sandbox.root, "branch", "--show-current").trim(), "cancelling leaves everything as it was")
        }

    @Test
    fun `creating a branch starts it from the current one and switches to it`() = timeoutRunBlocking(TIMEOUT) {
        sandbox.branches.perform(SwitchOutcome.Create("feature/new"))

        sandbox.awaitBranch("feature/new")
        assertEquals(
            git(sandbox.root, "rev-parse", "main").trim(),
            git(sandbox.root, "rev-parse", "feature/new").trim(),
        )
    }

    @Test
    fun `a repository change reaches the listener`(@TestDisposable disposable: Disposable) = timeoutRunBlocking(TIMEOUT) {
        val changed = CompletableDeferred<Unit>()
        sandbox.branches.onChange(disposable) { changed.complete(Unit) }

        sandbox.branches.perform(SwitchOutcome.Checkout(BranchItem.Local("alpha")))

        changed.await()
    }

    @Test
    fun `a typed name is cleaned up into a branch name the way the IDE does it`() {
        val branches = sandbox.branches

        val name = branches.newBranchName("  fix login  ")

        assertNotNull(name)
        assertTrue(' ' !in name!! && name.startsWith("fix") && name.endsWith("login"), "got '$name'")
        assertEquals("feature/popup", branches.newBranchName("feature/popup"))
    }

    @Test
    fun `text that cannot become a branch name is not offered`() {
        val branches = sandbox.branches

        assertNull(branches.newBranchName(""))
        assertNull(branches.newBranchName("   "))
        assertNull(branches.newBranchName("~^:"), "nothing is left once the forbidden characters are dropped")
    }

    @Test
    fun `a branch is collected with how far it is from its upstream, and as gone once the upstream is deleted`() =
        timeoutRunBlocking(TIMEOUT) {
            git(sandbox.root, "branch", "--track", "ahead", "origin/main")
            git(sandbox.root, "update-ref", "refs/heads/ahead", "untouched")
            git(sandbox.root, "branch", "--track", "orphan", "origin/fix")
            git(sandbox.root, "update-ref", "-d", "refs/remotes/origin/fix")
            sandbox.repository.update()

            val local = sandbox.branches.collect().local.associateBy { it.name }

            assertEquals(Tracking(ahead = 1), local.getValue("ahead").tracking)
            assertEquals(Tracking(isGone = true), local.getValue("orphan").tracking)
            assertEquals(Tracking.NONE, local.getValue("alpha").tracking, "a branch without upstream has nothing to compare with")
        }

    @Test
    fun `the current branch is collected with how far it is from its upstream`() = timeoutRunBlocking(TIMEOUT) {
        git(sandbox.root, "branch", "--set-upstream-to", "origin/fix", "main")
        git(sandbox.root, "update-ref", "refs/remotes/origin/fix", "untouched")
        sandbox.repository.update()

        assertEquals(Tracking(behind = 1), sandbox.branches.collect().head?.tracking)
    }

    @Test
    fun `a fetch brings in a branch pushed by someone else and tells when it happened`() = timeoutRunBlocking(TIMEOUT) {
        git(sandbox.root.parent, "init", "--bare", "--initial-branch", "main", "origin.git")
        git(sandbox.root, "push", "origin", "main:refs/heads/colleague")
        git(sandbox.root, "update-ref", "-d", "refs/remotes/origin/colleague")
        sandbox.repository.update()
        val before = sandbox.branches.collect()
        check(before.remote.none { it.name == "origin/colleague" }) { "the fixture must not know the branch yet" }
        assertTrue(before.canFetch)
        assertNull(before.fetchedAt, "nothing has been fetched in the fixture")

        sandbox.branches.fetch()
        sandbox.repository.update()
        val after = sandbox.branches.collect()

        assertTrue(after.remote.any { it.name == "origin/colleague" }, "got ${after.remote}")
        assertNotNull(after.fetchedAt)
        assertTrue(after.remote.none { it.name == "origin/fix" }, "the fetch prunes what the remote no longer has")
    }

    @Test
    fun `deleting a branch removes it from the repository`() = timeoutRunBlocking(TIMEOUT) {
        sandbox.branches.perform(SwitchOutcome.Delete("alpha"))

        while (git(sandbox.root, "branch", "--list", "alpha").isNotBlank()) delay(POLL)
    }

    @Test
    fun `renaming a branch keeps its commits under the new name`() = timeoutRunBlocking(TIMEOUT) {
        val tip = git(sandbox.root, "rev-parse", "untouched").trim()

        sandbox.branches.perform(SwitchOutcome.Rename("untouched", "feature/renamed"))

        while (git(sandbox.root, "branch", "--list", "feature/renamed").isBlank()) delay(POLL)
        assertEquals(tip, git(sandbox.root, "rev-parse", "feature/renamed").trim())
        assertEquals("", git(sandbox.root, "branch", "--list", "untouched").trim())
    }

    @Test
    fun `merging a branch brings its commits into the current one`() = timeoutRunBlocking(TIMEOUT) {
        val tip = git(sandbox.root, "rev-parse", "untouched").trim()

        sandbox.branches.perform(SwitchOutcome.Merge("untouched", isLocal = true))

        while (git(sandbox.root, "rev-parse", "main").trim() != tip) delay(POLL)
    }

    @Test
    fun `a favorite set from the popup is what the IDE shows as favorite`() = timeoutRunBlocking(TIMEOUT) {
        sandbox.branches.setFavorite("alpha", true)

        assertTrue(sandbox.branches.snapshot().local.single { it.name == "alpha" }.isFavorite)

        sandbox.branches.setFavorite("alpha", false)

        assertFalse(sandbox.branches.snapshot().local.single { it.name == "alpha" }.isFavorite)
    }

    @Test
    fun `an issue is found in a branch name the way the IDE links issues in commit messages`() {
        val navigation = IssueNavigationConfiguration.getInstance(sandbox.project)
        navigation.links = listOf(IssueNavigationLink("[A-Z]+-\\d+", "https://tracker/\$0"))

        assertEquals(Issue("TASK-123", "https://tracker/TASK-123"), sandbox.branches.issueOf("feature/TASK-123-login"))
        assertNull(sandbox.branches.issueOf("feature/login"))
    }

    @Test
    fun `a new branch from a local one starts at its tip`() = timeoutRunBlocking(TIMEOUT) {
        sandbox.branches.perform(SwitchOutcome.Create("feature/next", startPoint = "untouched"))

        sandbox.awaitBranch("feature/next")
        assertEquals(git(sandbox.root, "rev-parse", "untouched").trim(), git(sandbox.root, "rev-parse", "feature/next").trim())
    }

    @Test
    fun `a new branch from a remote one starts at its tip without tracking it`() = timeoutRunBlocking(TIMEOUT) {
        git(sandbox.root, "update-ref", "refs/remotes/origin/develop", "untouched")
        sandbox.repository.update()

        sandbox.branches.perform(SwitchOutcome.Create("feature/next", startPoint = "origin/develop"))

        sandbox.awaitBranch("feature/next")
        assertEquals(git(sandbox.root, "rev-parse", "untouched").trim(), git(sandbox.root, "rev-parse", "feature/next").trim())
        assertEquals(
            "",
            git(sandbox.root, "for-each-ref", "--format=%(upstream)", "refs/heads/feature/next").trim(),
            "a feature branch that tracks origin/develop would push into develop",
        )
    }

    @Test
    fun `a repository with a develop branch is read as git flow, and its own git flow settings win`() = timeoutRunBlocking(TIMEOUT) {
        assertNull(sandbox.branches.collect().flow, "the fixture has no develop branch and no git flow settings")

        git(sandbox.root, "branch", "develop")
        sandbox.repository.update()
        assertEquals(GitFlow(production = "main"), sandbox.branches.collect().flow, "without master the production branch is main")

        git(sandbox.root, "config", "gitflow.prefix.feature", "feat/")
        assertEquals("feat/", sandbox.branches.collect().flow?.feature)
    }

    @Test
    fun `a branch merged into the production branch is marked merged, a fresh one and an unmerged one are not`() =
        timeoutRunBlocking(TIMEOUT) {
            git(sandbox.root, "branch", "done", "untouched")
            git(sandbox.root, "branch", "fresh", "main")
            val merge = git(sandbox.root, "commit-tree", "main^{tree}", "-p", "main", "-p", "done", "-m", "Merge done").trim()
            git(sandbox.root, "update-ref", "refs/heads/main", merge)
            git(sandbox.root, "branch", "-f", "fresh", "main")
            git(sandbox.root, "branch", "unmerged", git(sandbox.root, "commit-tree", "main^{tree}", "-p", "main", "-m", "Own work").trim())
            sandbox.repository.update()

            val local = sandbox.branches.collect().local.associateBy { it.name }

            assertTrue(local.getValue("done").isMerged, "its commit is in main through the merge commit")
            assertFalse(local.getValue("fresh").isMerged, "a branch just created from main has nothing of its own yet")
            assertFalse(local.getValue("unmerged").isMerged)
        }

    @Test
    fun `several branches are deleted at once`() = timeoutRunBlocking(TIMEOUT) {
        sandbox.branches.delete(listOf("alpha", "beta"))

        while (git(sandbox.root, "branch", "--list", "alpha", "beta").isNotBlank()) delay(POLL)
    }

    @Test
    fun `a branch is collected with the stashes made on it and its last commit`() = timeoutRunBlocking(TIMEOUT) {
        stashOn("alpha")
        sandbox.repository.update()

        val alpha = sandbox.branches.collect().local.single { it.name == "alpha" }

        assertEquals(1, alpha.stashes)
        assertEquals(CommitSummary("Initial commit", "Test"), alpha.summary)
    }

    @Test
    fun `checking out a branch with a stash on it offers to unstash`(@TestDisposable disposable: Disposable) = timeoutRunBlocking(TIMEOUT) {
        stashOn("alpha")
        sandbox.repository.update()
        val offered = CompletableDeferred<Notification>()
        sandbox.project.messageBus.connect(disposable).subscribe(
            Notifications.TOPIC,
            object : Notifications {
                override fun notify(notification: Notification) {
                    if (notification.groupId == NOTIFICATION_GROUP) offered.complete(notification)
                }
            },
        )
        val alpha = sandbox.branches.collect().local.single { it.name == "alpha" }

        sandbox.branches.perform(SwitchOutcome.Checkout(alpha))

        val notification = offered.await()
        assertEquals("A stash was saved on alpha", notification.content)
        assertEquals(listOf("Unstash…"), notification.actions.map { it.templateText })
    }

    private suspend fun track(branch: String) = withContext(Dispatchers.EDT) {
        sandbox.branches.perform(SwitchOutcome.Track(BranchItem.Remote("origin/$branch", remote = "origin")))
    }

    private fun remoteBranch(name: String, at: String) {
        git(sandbox.root, "update-ref", "refs/remotes/origin/$name", at)
        sandbox.repository.update()
    }

    private fun hashOf(ref: String): String = git(sandbox.root, "rev-parse", ref).trim()

    private fun stashOn(branch: String) {
        git(sandbox.root, "checkout", branch)
        sandbox.root.resolve("draft.txt").writeText("half done")
        git(sandbox.root, "stash", "push", "--include-untracked", "--message", "half done")
        git(sandbox.root, "checkout", "main")
    }

    private suspend fun worktreeOf(branch: String): String? =
        sandbox.branches.collect().local.single { it.name == branch }.worktree

    private companion object {
        val TIMEOUT = 60.seconds
        const val POLL = 50L
    }
}
