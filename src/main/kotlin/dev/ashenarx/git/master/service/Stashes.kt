package dev.ashenarx.git.master.service

import com.intellij.openapi.project.Project
import com.intellij.openapi.vfs.VirtualFile
import git4idea.commands.Git
import git4idea.commands.GitCommand
import git4idea.commands.GitLineHandler

private val STASH_SUBJECT = Regex("^(?:WIP on|On) (.+?): ")

private const val NO_BRANCH = "(no branch)"

internal fun stashesPerBranch(subjects: List<String>): Map<String, Int> =
    subjects.mapNotNull { STASH_SUBJECT.find(it)?.groupValues?.get(1) }
        .filter { it != NO_BRANCH }
        .groupingBy { it }
        .eachCount()

internal fun readStashes(project: Project, root: VirtualFile): Map<String, Int> {
    val handler = GitLineHandler(project, root, GitCommand.STASH).apply {
        setSilent(true)
        addParameters("list", "--format=%gs")
    }

    val result = Git.getInstance().runCommand(handler)
    return if (result.success()) stashesPerBranch(result.output) else emptyMap()
}
