package dev.ashenarx.git.master.ui

import dev.ashenarx.git.master.model.BranchList
import kotlinx.coroutines.CompletableDeferred

internal class FakeBranchActions(
    private var branches: BranchList,
    private val snapshot: BranchList = branches,
) : BranchActions {

    var collectGate: CompletableDeferred<Unit>? = null
    var failure: Exception? = null
    var collects = 0
        private set

    var fetchGate: CompletableDeferred<Unit>? = null
    var fetched: BranchList? = null
    var fetches = 0
        private set

    override fun snapshot(): BranchList = snapshot

    override suspend fun collect(): BranchList {
        collects++
        collectGate?.await()
        failure?.let { throw it }
        return branches
    }

    override suspend fun fetch() {
        fetches++
        fetchGate?.await()
        fetched?.let(::publish)
    }

    fun publish(branches: BranchList) {
        this.branches = branches
    }

    override fun newBranchName(query: String): String? =
        query.trim().trimEnd('/').replace(' ', '-').takeIf { it.isNotEmpty() && '~' !in it }
}
