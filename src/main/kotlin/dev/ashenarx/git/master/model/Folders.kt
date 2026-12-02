package dev.ashenarx.git.master.model

internal const val RECENT_LIMIT = 7

internal const val FOLDER_MIN_SIZE = 3

private const val SEPARATOR = '/'

internal fun folderOf(name: String): String? {
    val end = name.indexOf(SEPARATOR)
    return if (end > 0) name.substring(0, end + 1) else null
}

internal fun leafStart(name: String): Int = name.lastIndexOf(SEPARATOR) + 1

internal infix fun String.clashesWith(other: String): Boolean =
    this == other || startsWith("$other$SEPARATOR") || other.startsWith("$this$SEPARATOR")

internal fun BranchList.overview(): BranchRows {
    val rest = local.drop(RECENT_LIMIT)
    val folded = if (grouped) rest.foldable() else emptySet()
    val cleanup = cleanupCandidates().size.takeIf { it > 0 }?.let(BranchItem::Cleanup)
    if (folded.isEmpty()) return BranchRows(local, cleanup = cleanup)

    return BranchRows(
        local = local.take(RECENT_LIMIT) + rest.filterNot { folderOf(it.name) in folded },
        folders = folded.sortedWith(String.CASE_INSENSITIVE_ORDER).map { folder ->
            BranchItem.Folder(folder, size = (local.map { it.name } + listOfNotNull(head?.name)).count { it.startsWith(folder) })
        },
        cleanup = cleanup,
    )
}

private fun List<BranchItem.Local>.foldable(): Set<String> =
    mapNotNull { folderOf(it.name) }
        .groupingBy { it }
        .eachCount()
        .filterValues { it >= FOLDER_MIN_SIZE }
        .keys
