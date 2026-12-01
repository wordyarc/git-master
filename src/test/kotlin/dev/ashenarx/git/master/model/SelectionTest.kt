package dev.ashenarx.git.master.model

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class SelectionTest {

    private val alpha = BranchItem.Local("alpha")
    private val beta = BranchItem.Local("beta")
    private val gamma = BranchItem.Remote("origin/gamma", remote = "origin")
    private val rows: List<BranchItem> = listOf(alpha, beta, gamma)

    @Test
    fun `the first row is selected until something else is chosen`() {
        assertEquals(alpha.id, resolveSelection(rows, query = "", choice = null, top = null))
    }

    @Test
    fun `the best match takes the selection while a query is typed`() {
        assertEquals(gamma.id, resolveSelection(rows, query = "gam", choice = null, top = gamma))
    }

    @Test
    fun `a row chosen with the arrows wins over the best match`() {
        assertEquals(beta.id, resolveSelection(rows, query = "a", choice = Choice(beta.id, query = "a"), top = alpha))
    }

    @Test
    fun `a choice made for an earlier query is dropped once the query changes`() {
        assertEquals(alpha.id, resolveSelection(rows, query = "al", choice = Choice(beta.id, query = "a"), top = alpha))
    }

    @Test
    fun `a choice that left the list falls back to the best match`() {
        val choice = Choice(beta.id, query = "a")

        assertEquals(alpha.id, resolveSelection(listOf(alpha, gamma), query = "a", choice = choice, top = alpha))
    }

    @Test
    fun `nothing is selected in an empty list`() {
        assertNull(resolveSelection(emptyList(), query = "", choice = null, top = null))
        assertNull(moveSelection(emptyList(), selectedId = null, delta = 1))
        assertNull(pageSelection(emptyList(), selectedId = null, delta = 1))
    }

    @Test
    fun `arrows wrap around at both ends`() {
        assertEquals(alpha.id, moveSelection(rows, gamma.id, delta = +1))
        assertEquals(gamma.id, moveSelection(rows, alpha.id, delta = -1))
    }

    @Test
    fun `paging stops at the ends instead of wrapping`() {
        assertEquals(gamma.id, pageSelection(rows, alpha.id, delta = +10))
        assertEquals(alpha.id, pageSelection(rows, gamma.id, delta = -10))
    }
}
