package dev.ashenarx.git.master.service

import com.intellij.openapi.project.Project
import com.intellij.openapi.vcs.ProjectLevelVcsManager
import com.intellij.openapi.vcs.VcsDirectoryMapping
import com.intellij.testFramework.junit5.fixture.TestFixture
import com.intellij.testFramework.junit5.fixture.projectFixture
import com.intellij.testFramework.junit5.fixture.tempPathFixture
import com.intellij.testFramework.junit5.fixture.testFixture
import git4idea.GitVcs
import git4idea.repo.GitRepository
import git4idea.repo.GitRepositoryManager
import kotlinx.coroutines.delay
import java.nio.file.Path
import java.util.concurrent.TimeUnit
import kotlin.io.path.invariantSeparatorsPathString

internal class GitSandbox(val project: Project, val root: Path, val repository: GitRepository) {

    val branches: GitBranches get() = GitBranches(project, repository)

    suspend fun awaitBranch(name: String) {
        while (repository.currentBranch?.name != name) delay(POLL_MILLIS)
    }
}

internal fun gitSandboxFixture(): TestFixture<GitSandbox> = testFixture {
    val root = repositoryFixture().init()
    val project = projectFixture(testFixture { initialized(root) {} }, openAfterCreation = true).init()

    ProjectLevelVcsManager.getInstance(project)
        .setDirectoryMappings(listOf(VcsDirectoryMapping(root.invariantSeparatorsPathString, GitVcs.NAME)))

    val manager = GitRepositoryManager.getInstance(project)
    while (manager.repositories.isEmpty()) delay(POLL_MILLIS)

    initialized(GitSandbox(project, root, manager.repositories.single())) {}
}

internal fun git(directory: Path, vararg arguments: String, environment: Map<String, String> = emptyMap()): String {
    val command = listOf("git", "-c", "user.name=Test", "-c", "user.email=test@example.com") + arguments
    val process = ProcessBuilder(command)
        .directory(directory.toFile())
        .redirectErrorStream(true)
        .apply {
            environment()["GIT_CONFIG_GLOBAL"] = "/dev/null"
            environment()["GIT_CONFIG_NOSYSTEM"] = "1"
            environment().putAll(environment)
        }
        .start()

    val output = process.inputStream.bufferedReader().readText()
    check(process.waitFor(GIT_TIMEOUT_SECONDS, TimeUnit.SECONDS)) { "git ${arguments.joinToString(" ")} did not finish" }
    check(process.exitValue() == 0) { "git ${arguments.joinToString(" ")} failed: $output" }
    return output
}

private fun repositoryFixture(): TestFixture<Path> = testFixture {
    val root = tempPathFixture(subdirName = "repo").init()

    git(root, "init", "--initial-branch", "main")
    git(root, "commit", "--allow-empty", "--message", "Initial commit", environment = mapOf("GIT_COMMITTER_DATE" to LONG_AGO))
    for (branch in listOf("alpha", "beta")) git(root, "branch", branch)
    git(root, "branch", "untouched", git(root, "commit-tree", "HEAD^{tree}", "-p", "HEAD", "-m", "Later work").trim())
    for (branch in listOf("alpha", "beta", "main")) git(root, "checkout", branch)

    git(root, "remote", "add", "origin", root.resolveSibling("origin.git").invariantSeparatorsPathString)
    for (branch in listOf("main", "fix")) git(root, "update-ref", "refs/remotes/origin/$branch", "HEAD")
    git(root, "symbolic-ref", "refs/remotes/origin/HEAD", "refs/remotes/origin/main")
    git(root, "worktree", "add", "-b", "parked", root.resolveSibling(WORKTREE_DIRECTORY).invariantSeparatorsPathString)

    initialized(root) {}
}

internal const val WORKTREE_DIRECTORY = "repo-parked"

private const val LONG_AGO = "2020-01-01T00:00:00Z"

private const val POLL_MILLIS = 20L

private const val GIT_TIMEOUT_SECONDS = 30L
