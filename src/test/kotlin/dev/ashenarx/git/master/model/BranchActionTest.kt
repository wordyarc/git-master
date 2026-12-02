package dev.ashenarx.git.master.model

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class BranchActionTest {

    private val head = Head("main")

    @Test
    fun `a local branch can be branched from, compared, merged, rebased onto, kept as a favorite, renamed and deleted`() {
        assertEquals(
            listOf(
                BranchAction.NEW_BRANCH,
                BranchAction.COMPARE,
                BranchAction.SHOW_DIFF,
                BranchAction.MERGE,
                BranchAction.REBASE,
                BranchAction.FAVORITE,
                BranchAction.RENAME,
                BranchAction.DELETE,
            ),
            actionsFor(BranchItem.Local("feature/login"), head, issue = null),
        )
    }

    @Test
    fun `a remote branch is only read and merged from, never renamed or deleted on the server`() {
        assertEquals(
            listOf(BranchAction.NEW_BRANCH, BranchAction.COMPARE, BranchAction.SHOW_DIFF, BranchAction.MERGE, BranchAction.REBASE),
            actionsFor(BranchItem.Remote("origin/feature/login", remote = "origin"), head, issue = null),
        )
    }

    @Test
    fun `a branch named after an issue can open it`() {
        val actions = actionsFor(BranchItem.Local("feature/TASK-123"), head, Issue("TASK-123", "https://tracker/TASK-123"))

        assertEquals(BranchAction.OPEN_ISSUE, actions[3], "the issue sits with the actions that only look")
    }

    @Test
    fun `merge and rebase need a branch to be on`() {
        val actions = actionsFor(BranchItem.Local("feature/login"), Head("4f2a9c1e", HeadState.DETACHED), issue = null)

        assertEquals(false, BranchAction.MERGE in actions || BranchAction.REBASE in actions, "got $actions")
    }

    @Test
    fun `a branch checked out in another worktree cannot be deleted from here`() {
        val actions = actionsFor(BranchItem.Local("release", worktree = "/work/repo-release"), head, issue = null)

        assertEquals(false, BranchAction.DELETE in actions, "git refuses to delete a branch another worktree is on")
    }

    @Test
    fun `an action becomes what the popup asks the IDE to do once it closes`() {
        val local = BranchItem.Local("feature/login")
        val remote = BranchItem.Remote("origin/fix", remote = "origin")
        val issue = Issue("TASK-123", "https://tracker/TASK-123")

        assertEquals(SwitchOutcome.Compare("feature/login"), SwitchOutcome.of(BranchAction.COMPARE, local, issue = null))
        assertEquals(SwitchOutcome.ShowDiff("origin/fix"), SwitchOutcome.of(BranchAction.SHOW_DIFF, remote, issue = null))
        assertEquals(SwitchOutcome.Merge("feature/login", isLocal = true), SwitchOutcome.of(BranchAction.MERGE, local, issue = null))
        assertEquals(SwitchOutcome.Merge("origin/fix", isLocal = false), SwitchOutcome.of(BranchAction.MERGE, remote, issue = null))
        assertEquals(SwitchOutcome.Rebase("feature/login"), SwitchOutcome.of(BranchAction.REBASE, local, issue = null))
        assertEquals(SwitchOutcome.Delete("feature/login"), SwitchOutcome.of(BranchAction.DELETE, local, issue = null))
        assertEquals(SwitchOutcome.OpenIssue(issue.url), SwitchOutcome.of(BranchAction.OPEN_ISSUE, local, issue))
        assertEquals(null, SwitchOutcome.of(BranchAction.RENAME, local, issue = null), "renaming asks for the new name first")
        assertEquals(null, SwitchOutcome.of(BranchAction.NEW_BRANCH, local, issue = null), "so does a new branch")
    }
}
