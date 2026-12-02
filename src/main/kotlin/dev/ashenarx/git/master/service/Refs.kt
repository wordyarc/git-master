package dev.ashenarx.git.master.service

import com.intellij.openapi.project.Project
import com.intellij.openapi.vfs.VirtualFile
import dev.ashenarx.git.master.model.Tracking
import git4idea.commands.Git
import git4idea.commands.GitCommand
import git4idea.commands.GitLineHandler

internal data class RefState(val lastCommit: Long, val tracking: Tracking = Tracking.NONE)

private const val LOCAL_BRANCHES = "refs/heads"

private const val REMOTE_BRANCHES = "refs/remotes"

private const val SEPARATOR = '\u001f'

private const val FORMAT_SEPARATOR = "%1f"

private val FIELDS = listOf("%(refname)", "%(committerdate:unix)", "%(upstream:track,nobracket)")

private const val GONE = "gone"

private const val AHEAD = "ahead"

private const val BEHIND = "behind"

internal fun refStates(lines: List<String>): Map<String, RefState> =
    lines.mapNotNull { line ->
        val fields = line.split(SEPARATOR)
        if (fields.size < FIELDS.size) return@mapNotNull null

        val (name, time, track) = fields
        val lastCommit = time.toLongOrNull() ?: return@mapNotNull null
        name to RefState(lastCommit, trackingOf(track))
    }.toMap()

internal fun trackingOf(track: String): Tracking {
    if (track == GONE) return Tracking(isGone = true)

    val counts = track.split(", ").associate { it.substringBefore(' ') to (it.substringAfter(' ').toIntOrNull() ?: 0) }
    return Tracking(ahead = counts[AHEAD] ?: 0, behind = counts[BEHIND] ?: 0)
}

internal fun readRefStates(project: Project, root: VirtualFile): Map<String, RefState> {
    val handler = GitLineHandler(project, root, GitCommand.FOR_EACH_REF).apply {
        setSilent(true)
        addParameters("--format=${FIELDS.joinToString(FORMAT_SEPARATOR)}", LOCAL_BRANCHES, REMOTE_BRANCHES)
    }

    val result = Git.getInstance().runCommand(handler)
    return if (result.success()) refStates(result.output) else emptyMap()
}
