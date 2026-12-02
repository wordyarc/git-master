package dev.ashenarx.git.master.model

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class CleanupTest {

    @Test
    fun `merged and gone branches are offered, live ones are not`() {
        val merged = BranchItem.Local("feature/merged", isMerged = true)
        val gone = BranchItem.Local("feature/gone", tracking = Tracking(isGone = true))
        val list = BranchList(Head("main"), listOf(BranchItem.Local("feature/live"), merged, gone), emptyList())

        assertEquals(listOf(merged, gone), list.cleanupCandidates().map { it.branch })
    }

    @Test
    fun `recent and favorite branches are offered but left unselected`() {
        val recent = (1..RECENT_LIMIT).map { BranchItem.Local("recent-$it", isMerged = true) }
        val favorite = BranchItem.Local("release", isFavorite = true, isMerged = true)
        val old = BranchItem.Local("old", isMerged = true)
        val list = BranchList(Head("main"), recent + favorite + old, emptyList())

        val preselected = list.cleanupCandidates().filter { it.preselected }.map { it.branch }

        assertEquals(listOf(old), preselected, "a branch just used or starred is more likely kept on purpose")
    }

    @Test
    fun `a branch held by another worktree is not offered, git would refuse to delete it`() {
        val held = BranchItem.Local("release", worktree = "/work/repo-release", isMerged = true)

        assertEquals(emptyList<CleanupCandidate>(), BranchList(Head("main"), listOf(held), emptyList()).cleanupCandidates())
    }

    @Test
    fun `only the base branches the repository has are named`() {
        val list = BranchList(Head("main"), listOf(BranchItem.Local("develop")), emptyList(), flow = GitFlow(production = "main"))

        assertEquals(listOf("develop", "main"), list.baseBranches())
        assertEquals(listOf("main"), BranchList(Head("main"), emptyList(), emptyList()).baseBranches(), "no master here")
    }
}
