package dev.ashenarx.git.master.service

import com.intellij.openapi.project.Project
import com.intellij.openapi.vfs.VirtualFile
import git4idea.commands.Git
import git4idea.commands.GitCommand
import git4idea.commands.GitLineHandler

private const val LOCAL_BRANCHES = "refs/heads"

private const val REMOTE_BRANCHES = "refs/remotes"

private const val FIELD_SEPARATOR = ' '

internal fun commitTimes(lines: List<String>): Map<String, Long> =
    lines.mapNotNull { line ->
        val time = line.substringBefore(FIELD_SEPARATOR).toLongOrNull() ?: return@mapNotNull null
        line.substringAfter(FIELD_SEPARATOR) to time
    }.toMap()

internal fun readCommitTimes(project: Project, root: VirtualFile): Map<String, Long> {
    val handler = GitLineHandler(project, root, GitCommand.FOR_EACH_REF).apply {
        setSilent(true)
        addParameters("--format=%(committerdate:unix)$FIELD_SEPARATOR%(refname)", LOCAL_BRANCHES, REMOTE_BRANCHES)
    }

    val result = Git.getInstance().runCommand(handler)
    return if (result.success()) commitTimes(result.output) else emptyMap()
}
