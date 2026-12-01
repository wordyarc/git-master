package dev.ashenarx.git.master.ui

import dev.ashenarx.git.master.model.BranchList
import dev.ashenarx.git.master.service.GitBranches

internal interface BranchActions {
    fun snapshot(): BranchList

    suspend fun collect(): BranchList

    fun newBranchName(query: String): String?
}

internal class PlatformBranchActions(private val branches: GitBranches) : BranchActions {

    override fun snapshot(): BranchList = branches.snapshot()

    override suspend fun collect(): BranchList = branches.collect()

    override fun newBranchName(query: String): String? = branches.newBranchName(query)
}
