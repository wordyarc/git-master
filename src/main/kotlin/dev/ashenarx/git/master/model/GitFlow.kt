package dev.ashenarx.git.master.model

data class GitFlow(
    val develop: String = "develop",
    val production: String = "master",
    val feature: String = "feature/",
    val hotfix: String = "hotfix/",
)

fun newBranchPrefix(base: String, flow: GitFlow?): String = when {
    flow != null && base == flow.develop -> flow.feature
    flow != null && base == flow.production -> flow.hotfix
    else -> folderOf(base).orEmpty()
}
