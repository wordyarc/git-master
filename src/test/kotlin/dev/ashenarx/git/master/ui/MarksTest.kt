package dev.ashenarx.git.master.ui

import com.intellij.testFramework.junit5.TestApplication
import dev.ashenarx.git.master.model.Tracking
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

@TestApplication
class MarksTest {

    @Test
    fun `counts from the upstream replace the bare arrows`() {
        assertEquals(
            listOf(Mark("↓3", "3 incoming commits"), Mark("↑1", "1 outgoing commit")),
            syncMarksOf(hasIncoming = true, hasOutgoing = true, tracking = Tracking(ahead = 1, behind = 3)),
        )
    }

    @Test
    fun `the IDE's own check still marks commits that are not fetched yet`() {
        assertEquals(
            listOf(Mark("↓", "Incoming commits")),
            syncMarksOf(hasIncoming = true, hasOutgoing = false, tracking = Tracking.NONE),
            "the remote has commits the last fetch did not bring, so there is nothing to count yet",
        )
    }

    @Test
    fun `a branch whose upstream was deleted is marked as gone`() {
        assertEquals(
            listOf(Mark("gone", "The branch it tracks was deleted from the remote")),
            syncMarksOf(hasIncoming = false, hasOutgoing = false, tracking = Tracking(isGone = true)),
        )
    }

    @Test
    fun `the fetch status says how long ago the last fetch was`() {
        assertEquals("fetched 3h ago", fetchStatusOf(fetching = false, fetchedAt = NOW - 3 * HOUR, now = NOW))
        assertEquals("fetched just now", fetchStatusOf(fetching = false, fetchedAt = NOW + 5, now = NOW), "a fetch made after opening")
        assertEquals("never fetched", fetchStatusOf(fetching = false, fetchedAt = null, now = NOW))
        assertEquals("fetching…", fetchStatusOf(fetching = true, fetchedAt = NOW - HOUR, now = NOW))
    }

    private companion object {
        const val NOW = 1_800_000_000L
        const val HOUR = 3600L
    }
}
