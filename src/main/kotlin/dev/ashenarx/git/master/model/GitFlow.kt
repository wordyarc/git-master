package dev.ashenarx.git.master.model

data class GitFlow(
    val develop: String = "develop",
    val production: String = "master",
    val feature: String = "feature/",
    val hotfix: String = "hotfix/",
)

private val PRODUCTION_NAMES = listOf("master", "main")

fun baseBranchesOf(flow: GitFlow?): List<String> = flow?.let { listOf(it.develop, it.production) } ?: PRODUCTION_NAMES

fun newBranchPrefix(base: String, flow: GitFlow?): String = when {
    flow != null && base == flow.develop -> flow.feature
    flow != null && base == flow.production -> flow.hotfix
    else -> folderOf(base).orEmpty()
}
