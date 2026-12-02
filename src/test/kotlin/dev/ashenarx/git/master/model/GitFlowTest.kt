package dev.ashenarx.git.master.model

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class GitFlowTest {

    @Test
    fun `in git flow a branch from develop is a feature and a branch from production is a hotfix`() {
        val flow = GitFlow(production = "main", feature = "feat/")

        assertEquals("feat/", newBranchPrefix("develop", flow))
        assertEquals("hotfix/", newBranchPrefix("main", flow))
    }

    @Test
    fun `any other branch passes its folder on to the new one`() {
        assertEquals("release/", newBranchPrefix("release/2.0", GitFlow()))
        assertEquals("feature/", newBranchPrefix("feature/login", flow = null))
        assertEquals("", newBranchPrefix("master", flow = null), "without git flow, master is not a reason to call it a hotfix")
    }
}
