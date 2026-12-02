package dev.ashenarx.git.master.model

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class CommitPrefixTest {

    @Test
    fun `the issue key is the first key-shaped part of the branch name`() {
        assertEquals("TASK-123", issueKeyOf("feature/TASK-123-login-form"))
        assertEquals("AB2-7", issueKeyOf("hotfix/AB2-7"))
        assertNull(issueKeyOf("feature/login-form"))
        assertNull(issueKeyOf("feature/task-123"), "a lowercase key is not how trackers write it")
    }

    @Test
    fun `the template puts the key where it says`() {
        assertEquals("TASK-123 ", commitPrefixOf("{id} ", "feature/TASK-123-login"))
        assertEquals("TASK-123: ", commitPrefixOf("{id}: ", "feature/TASK-123-login"))
        assertEquals("[TASK-123] ", commitPrefixOf("[{id}] ", "feature/TASK-123-login"))
    }

    @Test
    fun `no template, no branch or no key in it means no prefix`() {
        assertNull(commitPrefixOf("", "feature/TASK-123"), "an empty template keeps the feature off")
        assertNull(commitPrefixOf("{id} ", null))
        assertNull(commitPrefixOf("{id} ", "feature/login"))
    }

    @Test
    fun `an empty message gets the prefix`() {
        assertEquals("TASK-123 ", withCommitPrefix("", previous = null, next = "TASK-123 "))
    }

    @Test
    fun `the prefix of the previous branch is swapped, the rest of the message is kept`() {
        assertEquals("TASK-456 fix login", withCommitPrefix("TASK-123 fix login", previous = "TASK-123 ", next = "TASK-456 "))
        assertEquals("fix login", withCommitPrefix("TASK-123 fix login", previous = "TASK-123 ", next = null))
    }

    @Test
    fun `a message written by hand is left alone`() {
        assertNull(withCommitPrefix("Fix login", previous = "TASK-123 ", next = "TASK-456 "))
        assertNull(withCommitPrefix("TASK-123 fix", previous = "TASK-123 ", next = "TASK-123 "), "the same prefix needs no change")
        assertNull(withCommitPrefix("", previous = "TASK-123 ", next = null))
    }
}
