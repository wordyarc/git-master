package dev.ashenarx.git.master.service

import dev.ashenarx.git.master.model.CommitSummary
import dev.ashenarx.git.master.model.Tracking
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class RefsTest {

    @Test
    fun `each branch is read with the time of its last commit, under its full name`() {
        val states = refStates(listOf(line("refs/heads/main", "1764600000"), line("refs/remotes/origin/main", "1764500000")))

        assertEquals(
            mapOf("refs/heads/main" to 1764600000L, "refs/remotes/origin/main" to 1764500000L),
            states.mapValues { it.value.lastCommit },
            "a local branch may be called origin/main, so the short names of the two kinds can collide",
        )
    }

    @Test
    fun `lines that do not carry a time are skipped`() {
        assertEquals(
            setOf("refs/heads/main"),
            refStates(listOf("", "warning: something", line("refs/heads/broken", "soon"), line("refs/heads/main", "1"))).keys,
        )
    }

    @Test
    fun `a branch is read with how far it is from its upstream`() {
        val states = refStates(listOf(line("refs/heads/feature", "1", "ahead 2, behind 3"), line("refs/heads/fix", "1", "behind 1")))

        assertEquals(Tracking(ahead = 2, behind = 3), states.getValue("refs/heads/feature").tracking)
        assertEquals(Tracking(behind = 1), states.getValue("refs/heads/fix").tracking)
    }

    @Test
    fun `a branch whose upstream was deleted is gone, and one in sync or without upstream is neither`() {
        assertEquals(Tracking(isGone = true), trackingOf("gone"))
        assertEquals(Tracking.NONE, trackingOf(""), "git prints nothing for a branch level with its upstream or without one")
        assertEquals(Tracking(ahead = 4), trackingOf("ahead 4"))
    }

    @Test
    fun `a branch is read with the commit it points at`() {
        assertEquals("4f2a9c1e", refStates(listOf(line("refs/heads/main", "1", "", "4f2a9c1e"))).getValue("refs/heads/main").hash)
    }

    @Test
    fun `merged branches are read by their short names`() {
        assertEquals(setOf("feature/login", "main"), mergedBranches(listOf("refs/heads/feature/login", "refs/heads/main", "")))
    }

    @Test
    fun `a merged branch at the tip of a base has nothing of its own and is not counted`() {
        val states = mapOf(
            "refs/heads/develop" to RefState(1, hash = "aaa"),
            "refs/remotes/origin/develop" to RefState(1, hash = "bbb"),
            "refs/heads/fresh" to RefState(1, hash = "bbb"),
            "refs/heads/done" to RefState(1, hash = "ccc"),
        )

        assertEquals(
            setOf("done"),
            setOf("develop", "fresh", "done").apartFromTipsOf(listOf("refs/heads/develop", "refs/remotes/origin/develop"), states),
            "develop is a base itself, and fresh was just created from origin/develop",
        )
    }

    @Test
    fun `a branch is read with the subject and author of its last commit`() {
        val state = refStates(listOf(line("refs/heads/main", "1", "", "4f2a9c1e", "Anna Petrova", "TASK-123: fix token refresh"))).getValue("refs/heads/main")

        assertEquals(CommitSummary("TASK-123: fix token refresh", "Anna Petrova"), state.summary)
    }

    private fun line(vararg fields: String): String = (fields.toList() + List(6 - fields.size) { "" }).joinToString("\u001f")
}
