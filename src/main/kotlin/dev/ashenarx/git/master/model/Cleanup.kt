package dev.ashenarx.git.master.model

data class CleanupCandidate(val branch: BranchItem.Local, val preselected: Boolean)

fun BranchList.cleanupCandidates(): List<CleanupCandidate> {
    val recent = local.take(RECENT_LIMIT).toSet()

    return local
        .filter { it.isStale && it.worktree == null }
        .map { CleanupCandidate(it, preselected = !it.isFavorite && it !in recent) }
}

fun BranchList.baseBranches(): List<String> {
    val names = local.map { it.name } + remote.map { it.localName } + listOfNotNull(head?.name)
    return baseBranchesOf(flow).filter { it in names }
}
