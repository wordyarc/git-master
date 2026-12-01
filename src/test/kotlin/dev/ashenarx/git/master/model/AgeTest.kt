package dev.ashenarx.git.master.model

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class AgeTest {

    private val now = 1_800_000_000L

    @Test
    fun `a commit made within the last minute has no age yet`() {
        assertNull(ago(seconds = 0))
        assertNull(ago(seconds = 59))
    }

    @Test
    fun `a commit dated in the future is treated as just made`() {
        assertNull(ago(seconds = -3600), "clocks of different machines disagree")
    }

    @Test
    fun `the age is counted in the largest unit that fits`() {
        assertEquals(Age(1, AgeUnit.MINUTE), ago(seconds = 60))
        assertEquals(Age(59, AgeUnit.MINUTE), ago(seconds = HOUR - 1))
        assertEquals(Age(1, AgeUnit.HOUR), ago(seconds = HOUR))
        assertEquals(Age(23, AgeUnit.HOUR), ago(seconds = DAY - 1))
        assertEquals(Age(1, AgeUnit.DAY), ago(seconds = DAY))
        assertEquals(Age(6, AgeUnit.DAY), ago(seconds = 7 * DAY - 1))
        assertEquals(Age(1, AgeUnit.WEEK), ago(seconds = 7 * DAY))
        assertEquals(Age(4, AgeUnit.WEEK), ago(seconds = 30 * DAY - 1))
        assertEquals(Age(1, AgeUnit.MONTH), ago(seconds = 30 * DAY))
        assertEquals(Age(12, AgeUnit.MONTH), ago(seconds = 365 * DAY - 1))
        assertEquals(Age(1, AgeUnit.YEAR), ago(seconds = 365 * DAY))
        assertEquals(Age(6, AgeUnit.YEAR), ago(seconds = 6 * 365 * DAY + 40 * DAY))
    }

    private fun ago(seconds: Long): Age? = ageOf(commitSeconds = now - seconds, nowSeconds = now)

    private companion object {
        const val HOUR = 3600L
        const val DAY = 24 * HOUR
    }
}
