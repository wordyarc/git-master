package dev.ashenarx.git.master.service

import dev.ashenarx.git.master.model.GitFlow
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class GitFlowConfigTest {

    @Test
    fun `git config lines are read as keys and values`() {
        assertEquals(
            mapOf("gitflow.branch.master" to "main", "gitflow.prefix.feature" to "feature/"),
            gitFlowConfig(listOf("gitflow.branch.master main", "gitflow.prefix.feature feature/", "")),
        )
    }

    @Test
    fun `a repository without git flow settings and without develop is not git flow`() {
        assertNull(gitFlowOf(emptyMap(), setOf("main", "feature/login")))
    }

    @Test
    fun `a develop branch is enough to read the repository as git flow`() {
        assertEquals(GitFlow(), gitFlowOf(emptyMap(), setOf("develop", "master")))
        assertEquals(GitFlow(production = "main"), gitFlowOf(emptyMap(), setOf("develop", "main")))
    }

    @Test
    fun `git flow settings name the branches and prefixes`() {
        val config = mapOf(
            "gitflow.branch.develop" to "dev",
            "gitflow.branch.master" to "prod",
            "gitflow.prefix.feature" to "feat/",
            "gitflow.prefix.hotfix" to "fix/",
        )

        assertEquals(GitFlow(develop = "dev", production = "prod", feature = "feat/", hotfix = "fix/"), gitFlowOf(config, emptySet()))
    }
}
