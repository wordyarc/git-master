package dev.ashenarx.git.master.model

enum class HeadState {
    BRANCH,
    DETACHED,
    REBASING,
    MERGING,
    CHERRY_PICKING,
    REVERTING,
}

data class Head(
    val name: String,
    val state: HeadState = HeadState.BRANCH,
    val hasIncoming: Boolean = false,
    val hasOutgoing: Boolean = false,
    val repository: String? = null,
)

data class BranchList(
    val head: Head?,
    val local: List<BranchItem.Local>,
    val remote: List<BranchItem.Remote>,
) {
    companion object {
        val EMPTY = BranchList(head = null, local = emptyList(), remote = emptyList())
    }
}

fun branchListOf(
    head: Head?,
    current: String?,
    local: Collection<BranchItem.Local>,
    remote: Collection<BranchItem.Remote>,
    recent: List<String>,
): BranchList {
    val recency = recent.distinct().withIndex().associate { (index, name) -> name to index }
    val localNames = local.mapTo(HashSet()) { it.name }

    return BranchList(
        head = head,
        local = local
            .filterNot { it.name == current }
            .sortedWith(
                compareBy<BranchItem.Local> { recency[it.name] ?: Int.MAX_VALUE }
                    .thenByDescending { it.isFavorite }
                    .thenBy(String.CASE_INSENSITIVE_ORDER) { it.name },
            ),
        remote = remote
            .filterNot { it.localName in localNames || it.localName == SYMBOLIC_HEAD }
            .sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.name }),
    )
}

data class BranchRows(
    val local: List<BranchItem.Local>,
    val remote: List<BranchItem.Remote>,
    val new: BranchItem.New? = null,
) {
    val all: List<BranchItem> = local + remote + listOfNotNull(new)

    val isEmpty: Boolean get() = all.isEmpty()
}

internal class Ranking(val rows: BranchRows, val highlights: Map<String, List<IntRange>>, val top: BranchItem?)

internal fun BranchList.matching(query: String, newName: String?): Ranking {
    if (query.isBlank()) return Ranking(BranchRows(local, remote = emptyList()), emptyMap(), top = null)

    val matcher = BranchMatcher(query)
    val highlights = HashMap<String, List<IntRange>>()
    val degrees = HashMap<String, Int>()

    fun <T : BranchItem> List<T>.ranked(searchText: (T) -> String): List<T> = mapNotNull { item ->
        val text = searchText(item)
        val found = matcher.match(text) ?: return@mapNotNull null
        val offset = item.name.length - text.length
        highlights[item.id] = found.ranges.map { it.first + offset..it.last + offset }
        degrees[item.id] = found.degree
        item
    }.sortedByDescending { degrees.getValue(it.id) }

    val matchedLocal = local.ranked { it.name }
    val matchedRemote = remote.ranked { it.localName }
    val taken = head?.name == newName || local.any { it.name == newName } || remote.any { it.localName == newName }
    val new = newName?.takeUnless { taken }?.let { BranchItem.New(it, base = head?.name) }

    return Ranking(
        rows = BranchRows(matchedLocal, matchedRemote, new),
        highlights = highlights,
        top = listOfNotNull(matchedLocal.firstOrNull(), matchedRemote.firstOrNull()).maxByOrNull { degrees.getValue(it.id) },
    )
}

private const val SYMBOLIC_HEAD = "HEAD"
