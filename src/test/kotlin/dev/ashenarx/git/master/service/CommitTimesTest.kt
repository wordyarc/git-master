package dev.ashenarx.git.master.service

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class CommitTimesTest {

    @Test
    fun `each branch is read with the time of its last commit, under its full name`() {
        val times = commitTimes(listOf("1764600000 refs/heads/main", "1764500000 refs/remotes/origin/main"))

        assertEquals(
            mapOf("refs/heads/main" to 1764600000L, "refs/remotes/origin/main" to 1764500000L),
            times,
            "a local branch may be called origin/main, so the short names of the two kinds can collide",
        )
    }

    @Test
    fun `lines that do not start with a time are skipped`() {
        assertEquals(mapOf("refs/heads/main" to 1L), commitTimes(listOf("", "warning: something", "1 refs/heads/main")))
    }
}
