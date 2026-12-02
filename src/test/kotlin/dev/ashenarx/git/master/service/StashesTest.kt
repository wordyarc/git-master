package dev.ashenarx.git.master.service

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class StashesTest {

    @Test
    fun `stashes are counted per branch they were made on`() {
        val subjects = listOf(
            "WIP on feature/login: 4f2a9c1 Fix the form",
            "On feature/login: before the rebase",
            "On main: experiment",
            "WIP on (no branch): 4f2a9c1 Detached work",
            "something else",
        )

        assertEquals(mapOf("feature/login" to 2, "main" to 1), stashesPerBranch(subjects), "a stash made on a detached head belongs to no branch")
    }

    @Test
    fun `a stash message with a colon of its own still names its branch`() {
        assertEquals(mapOf("feature/TASK-123" to 1), stashesPerBranch(listOf("On feature/TASK-123: TASK-123: half done")))
    }
}
