package dev.ashenarx.git.master.service

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class CommitTimesTest {

    @Test
    fun `each local branch is read with the time of its last commit`() {
        val times = commitTimes(listOf("1764600000 refs/heads/main", "1764500000 refs/heads/feature/popup"))

        assertEquals(mapOf("main" to 1764600000L, "feature/popup" to 1764500000L), times)
    }

    @Test
    fun `lines that do not start with a time are skipped`() {
        assertEquals(mapOf("main" to 1L), commitTimes(listOf("", "warning: something", "1 refs/heads/main")))
    }
}
