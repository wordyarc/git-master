package dev.ashenarx.git.master.service

import com.intellij.openapi.project.Project
import com.intellij.openapi.vfs.VirtualFile
import dev.ashenarx.git.master.model.GitFlow
import git4idea.commands.Git
import git4idea.commands.GitCommand
import git4idea.commands.GitLineHandler

private const val SECTION = "gitflow."

private const val DEVELOP = "gitflow.branch.develop"

private const val PRODUCTION = "gitflow.branch.master"

private const val FEATURE = "gitflow.prefix.feature"

private const val HOTFIX = "gitflow.prefix.hotfix"

private const val MAIN = "main"

internal fun gitFlowConfig(lines: List<String>): Map<String, String> =
    lines.filter { ' ' in it }.associate { it.substringBefore(' ').lowercase() to it.substringAfter(' ') }

internal fun gitFlowOf(config: Map<String, String>, branches: Set<String>): GitFlow? {
    val defaults = GitFlow()
    val configured = config.keys.any { it.startsWith(SECTION) }
    if (!configured && defaults.develop !in branches) return null

    val production = config[PRODUCTION] ?: if (defaults.production !in branches && MAIN in branches) MAIN else defaults.production
    return GitFlow(
        develop = config[DEVELOP] ?: defaults.develop,
        production = production,
        feature = config[FEATURE] ?: defaults.feature,
        hotfix = config[HOTFIX] ?: defaults.hotfix,
    )
}

internal fun readGitFlowConfig(project: Project, root: VirtualFile): Map<String, String> {
    val handler = GitLineHandler(project, root, GitCommand.CONFIG).apply {
        setSilent(true)
        addParameters("--get-regexp", "^gitflow\\.")
    }

    val result = Git.getInstance().runCommand(handler)
    return if (result.success()) gitFlowConfig(result.output) else emptyMap()
}
