package dev.ashenarx.git.master.service

import dev.ashenarx.git.master.model.Tracking
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class RefsTest {

    @Test
    fun `each branch is read with the time of its last commit, under its full name`() {
        val states = refStates(listOf(line("refs/heads/main", "1764600000"), line("refs/remotes/origin/main", "1764500000")))

        assertEquals(
            mapOf("refs/heads/main" to RefState(1764600000L), "refs/remotes/origin/main" to RefState(1764500000L)),
            states,
            "a local branch may be called origin/main, so the short names of the two kinds can collide",
        )
    }

    @Test
    fun `lines that do not carry a time are skipped`() {
        assertEquals(
            mapOf("refs/heads/main" to RefState(1L)),
            refStates(listOf("", "warning: something", line("refs/heads/broken", "soon"), line("refs/heads/main", "1"))),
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

    private fun line(vararg fields: String): String = (fields.toList() + List(4 - fields.size) { "" }).joinToString("\u001f")
}
