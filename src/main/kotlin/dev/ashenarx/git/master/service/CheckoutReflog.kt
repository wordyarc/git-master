package dev.ashenarx.git.master.service

import com.intellij.openapi.project.Project
import com.intellij.openapi.vfs.VirtualFile
import git4idea.commands.Git
import git4idea.commands.GitCommand
import git4idea.commands.GitLineHandler

private const val REFLOG_LIMIT = 1000

private const val CHECKOUT_SUBJECT = "checkout: moving from "

private const val TARGET_MARKER = " to "

internal fun checkoutHistory(subjects: List<String>): List<String> =
    subjects
        .filter { it.startsWith(CHECKOUT_SUBJECT) }
        .flatMap { subject ->
            val move = subject.removePrefix(CHECKOUT_SUBJECT)
            listOf(move.substringAfterLast(TARGET_MARKER), move.substringBefore(TARGET_MARKER))
        }
        .distinct()

internal fun readCheckoutReflog(project: Project, root: VirtualFile): List<String> {
    val handler = GitLineHandler(project, root, GitCommand.REF_LOG).apply {
        setSilent(true)
        addParameters("--max-count", REFLOG_LIMIT.toString(), "--grep-reflog", CHECKOUT_SUBJECT.trim(), "--format=%gs")
        endOptions()
    }

    val result = Git.getInstance().runCommand(handler)
    return if (result.success()) checkoutHistory(result.output) else emptyList()
}
