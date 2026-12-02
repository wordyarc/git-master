package dev.ashenarx.git.master.ui

import dev.ashenarx.git.master.model.BranchItem
import dev.ashenarx.git.master.model.BranchList
import dev.ashenarx.git.master.model.Issue
import dev.ashenarx.git.master.service.GitBranches

internal interface BranchActions {
    fun snapshot(): BranchList

    suspend fun collect(): BranchList

    suspend fun fetch()

    fun newBranchName(query: String): String?

    fun issueOf(branch: String): Issue?

    fun toggleFavorite(branch: BranchItem.Local)
}

internal class PlatformBranchActions(private val branches: GitBranches) : BranchActions {

    override fun snapshot(): BranchList = branches.snapshot()

    override suspend fun collect(): BranchList = branches.collect()

    override suspend fun fetch() = branches.fetch()

    override fun newBranchName(query: String): String? = branches.newBranchName(query)

    override fun issueOf(branch: String): Issue? = branches.issueOf(branch)

    override fun toggleFavorite(branch: BranchItem.Local) = branches.setFavorite(branch.name, !branch.isFavorite)
}
