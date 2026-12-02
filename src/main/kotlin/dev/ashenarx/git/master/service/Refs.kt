package dev.ashenarx.git.master.service

import com.intellij.openapi.project.Project
import com.intellij.openapi.vfs.VirtualFile
import dev.ashenarx.git.master.model.CommitSummary
import dev.ashenarx.git.master.model.Tracking
import git4idea.commands.Git
import git4idea.commands.GitCommand
import git4idea.commands.GitLineHandler

internal data class RefState(
    val lastCommit: Long,
    val tracking: Tracking = Tracking.NONE,
    val hash: String = "",
    val summary: CommitSummary? = null,
)

private const val LOCAL_BRANCHES = "refs/heads"

private const val REMOTE_BRANCHES = "refs/remotes"

private const val SEPARATOR = '\u001f'

private const val FORMAT_SEPARATOR = "%1f"

private val FIELDS = listOf(
    "%(refname)",
    "%(committerdate:unix)",
    "%(upstream:track,nobracket)",
    "%(objectname)",
    "%(authorname)",
    "%(contents:subject)",
)

private const val GONE = "gone"

private const val AHEAD = "ahead"

private const val BEHIND = "behind"

internal fun refStates(lines: List<String>): Map<String, RefState> =
    lines.mapNotNull { line ->
        val fields = line.split(SEPARATOR)
        if (fields.size < FIELDS.size) return@mapNotNull null

        val (name, time, track, hash, author) = fields
        val lastCommit = time.toLongOrNull() ?: return@mapNotNull null
        val subject = fields.drop(FIELDS.size - 1).joinToString(SEPARATOR.toString())
        name to RefState(lastCommit, trackingOf(track), hash, CommitSummary(subject, author))
    }.toMap()

internal fun trackingOf(track: String): Tracking {
    if (track == GONE) return Tracking(isGone = true)

    val counts = track.split(", ").associate { it.substringBefore(' ') to (it.substringAfter(' ').toIntOrNull() ?: 0) }
    return Tracking(ahead = counts[AHEAD] ?: 0, behind = counts[BEHIND] ?: 0)
}

internal fun mergedBranches(lines: List<String>): Set<String> =
    lines.filter { it.startsWith("$LOCAL_BRANCHES/") }.mapTo(HashSet()) { it.removePrefix("$LOCAL_BRANCHES/") }

internal fun Set<String>.apartFromTipsOf(bases: List<String>, states: Map<String, RefState>): Set<String> {
    val tips = bases.mapNotNullTo(HashSet()) { states[it]?.hash }
    return filterTo(HashSet()) { states["$LOCAL_BRANCHES/$it"]?.hash !in tips }
}

internal fun readMergedBranches(project: Project, root: VirtualFile, bases: List<String>): Set<String> {
    if (bases.isEmpty()) return emptySet()

    val handler = GitLineHandler(project, root, GitCommand.FOR_EACH_REF).apply {
        setSilent(true)
        addParameters("--format=%(refname)")
        addParameters(bases.map { "--merged=$it" })
        addParameters(LOCAL_BRANCHES)
    }

    val result = Git.getInstance().runCommand(handler)
    return if (result.success()) mergedBranches(result.output) else emptySet()
}

internal fun readRefStates(project: Project, root: VirtualFile): Map<String, RefState> {
    val handler = GitLineHandler(project, root, GitCommand.FOR_EACH_REF).apply {
        setSilent(true)
        addParameters("--format=${FIELDS.joinToString(FORMAT_SEPARATOR)}", LOCAL_BRANCHES, REMOTE_BRANCHES)
    }

    val result = Git.getInstance().runCommand(handler)
    return if (result.success()) refStates(result.output) else emptyMap()
}
