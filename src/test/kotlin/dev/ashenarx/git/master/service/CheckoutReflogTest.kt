package dev.ashenarx.git.master.service

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class CheckoutReflogTest {

    @Test
    fun `checked out branches are listed newest first, each once`() {
        val targets = checkoutHistory(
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
        val targets = checkoutHistory(
            listOf(
                "commit: Add the popup",
                "rebase (finish): returning to refs/heads/feature/popup",
                "checkout: moving from main to feature/popup",
                "pull: Fast-forward",
            ),
        )

        assertEquals(listOf("feature/popup", "main"), targets, "a commit message may well contain the words \" to \"")
    }

    @Test
    fun `a branch whose name contains the word to is read whole`() {
        assertEquals(
            listOf("move-to-jewel", "main"),
            checkoutHistory(listOf("checkout: moving from main to move-to-jewel")),
        )
    }

    @Test
    fun `an empty reflog has no targets`() {
        assertEquals(emptyList<String>(), checkoutHistory(emptyList()))
    }

    @Test
    fun `the branch the history starts from is part of it`() {
        val history = checkoutHistory(
            listOf(
                "checkout: moving from develop to feature/popup",
                "checkout: moving from main to develop",
            ),
        )

        assertEquals(
            listOf("feature/popup", "develop", "main"),
            history,
            "main was never switched to, yet it is where the first switch started",
        )
    }
}
