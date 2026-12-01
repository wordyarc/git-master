package dev.ashenarx.git.master.model

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class BranchMatcherTest {

    @Test
    fun `a blank query matches nothing`() {
        assertNull(BranchMatcher("  ").match("main"))
    }

    @Test
    fun `finds a branch by its ticket number alone`() {
        assertNotNull(BranchMatcher("123").match("feature/GM-123-branch-popup"))
    }

    @Test
    fun `finds a branch by its ticket typed without the dash`() {
        assertNotNull(BranchMatcher("gm123").match("feature/GM-123-branch-popup"))
    }

    @Test
    fun `finds a branch by a word after the prefix`() {
        val match = checkNotNull(BranchMatcher("popup").match("feature/GM-123-branch-popup"))

        assertEquals("popup", match.ranges.joinToString("") { "feature/GM-123-branch-popup".substring(it) })
    }

    @Test
    fun `finds a branch by its prefix and a later word`() {
        assertNotNull(BranchMatcher("feature/popup").match("feature/GM-123-branch-popup"))
    }

    @Test
    fun `tolerates a typo`() {
        assertNotNull(BranchMatcher("reelase").match("release/1.4.0"))
    }

    @Test
    fun `matches a name typed on the wrong keyboard layout`() {
        // "ьфшт" is "main" typed with a Russian layout active.
        assertNotNull(BranchMatcher("ьфшт").match("main"))
    }

    @Test
    fun `leaves unrelated branches out`() {
        assertNull(BranchMatcher("popup").match("fix/login-redirect"))
    }

    @Test
    fun `ranks the exact name above a longer name that contains it`() {
        val matcher = BranchMatcher("main")
        val exact = checkNotNull(matcher.match("main"))
        val longer = checkNotNull(matcher.match("maintenance/main-cleanup"))

        assertTrue(exact.degree >= longer.degree, "typing a whole branch name must select that branch")
    }
}
