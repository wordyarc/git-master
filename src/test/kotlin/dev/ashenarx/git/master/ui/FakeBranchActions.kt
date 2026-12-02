package dev.ashenarx.git.master.ui

import dev.ashenarx.git.master.model.BranchItem
import dev.ashenarx.git.master.model.BranchList
import dev.ashenarx.git.master.model.Issue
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

    var issues: Map<String, Issue> = emptyMap()
    val favorites = mutableListOf<BranchItem.Local>()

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

    override fun issueOf(branch: String): Issue? = issues[branch]

    override fun toggleFavorite(branch: BranchItem.Local) {
        favorites += branch
    }

    override fun newBranchName(query: String): String? =
        query.trim().trimEnd('/').replace(' ', '-').takeIf { it.isNotEmpty() && '~' !in it }
}
