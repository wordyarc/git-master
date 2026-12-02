package dev.ashenarx.git.master.cleanup

import dev.ashenarx.git.master.GitMasterBundle
import dev.ashenarx.git.master.model.CleanupCandidate

internal fun reasonOf(candidate: CleanupCandidate): String {
    val branch = candidate.branch
    val reasons = listOfNotNull(
        GitMasterBundle.message("cleanup.reason.merged").takeIf { branch.isMerged },
        GitMasterBundle.message("cleanup.reason.gone").takeIf { branch.tracking.isGone },
        GitMasterBundle.message("cleanup.reason.recent").takeIf { !candidate.preselected && !branch.isFavorite },
        GitMasterBundle.message("cleanup.reason.favorite").takeIf { branch.isFavorite },
    )
    return reasons.reduce { joined, reason -> GitMasterBundle.message("cleanup.reason.join", joined, reason) }
}

internal fun descriptionOf(bases: List<String>): String {
    if (bases.isEmpty()) return GitMasterBundle.message("cleanup.description.gone")

    val names = bases.reduce { joined, base -> GitMasterBundle.message("cleanup.bases.join", joined, base) }
    return GitMasterBundle.message("cleanup.description", names)
}
