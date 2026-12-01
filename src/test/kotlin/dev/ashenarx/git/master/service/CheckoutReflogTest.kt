package dev.ashenarx.git.master.service

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class CheckoutReflogTest {

    @Test
    fun `checkout targets are listed newest first, each once`() {
        val targets = checkoutTargets(
            listOf(
                "checkout: moving from feature/popup to main",
                "checkout: moving from main to feature/popup",
                "checkout: moving from fix/login to main",
                "checkout: moving from main to fix/login",
            ),
        )

        assertEquals(listOf("main", "feature/popup", "fix/login"), targets)
    }

    @Test
    fun `entries that are not checkouts are skipped`() {
        val targets = checkoutTargets(
            listOf(
                "commit: Add the popup",
                "rebase (finish): returning to refs/heads/feature/popup",
                "checkout: moving from main to feature/popup",
                "pull: Fast-forward",
            ),
        )

        assertEquals(listOf("feature/popup"), targets, "a commit message may well contain the words \" to \"")
    }

    @Test
    fun `a branch whose name contains the word to is read whole`() {
        assertEquals(listOf("move-to-jewel"), checkoutTargets(listOf("checkout: moving from main to move-to-jewel")))
    }

    @Test
    fun `an empty reflog has no targets`() {
        assertEquals(emptyList<String>(), checkoutTargets(emptyList()))
    }
}
