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
    val tracking: Tracking = Tracking.NONE,
)

data class BranchList(
    val head: Head?,
    val local: List<BranchItem.Local>,
    val remote: List<BranchItem.Remote>,
    val grouped: Boolean = true,
    val canFetch: Boolean = false,
    val fetchedAt: Long? = null,
    val flow: GitFlow? = null,
) {
    fun needsFetch(now: Long): Boolean = canFetch && (fetchedAt == null || now - fetchedAt > FRESH_FETCH_SECONDS)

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
    grouped: Boolean = true,
    canFetch: Boolean = false,
    fetchedAt: Long? = null,
    flow: GitFlow? = null,
): BranchList {
    val recency = recent.distinct().withIndex().associate { (index, name) -> name to index }
    val localNames = local.mapTo(HashSet()) { it.name }

    return BranchList(
        head = head,
        local = local
            .filterNot { it.name == current }
            .sortedWith(
                compareBy<BranchItem.Local> { recency[it.name] ?: Int.MAX_VALUE }
                    .thenBy { it.isStale }
                    .thenByDescending { it.lastCommit ?: Long.MIN_VALUE }
                    .thenByDescending { it.isFavorite }
                    .thenBy(String.CASE_INSENSITIVE_ORDER) { it.name },
            ),
        remote = remote
            .filterNot { it.localName == SYMBOLIC_HEAD }
            .map { it.copy(hasLocal = it.localName in localNames) }
            .sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.name }),
        grouped = grouped,
        canFetch = canFetch,
        fetchedAt = fetchedAt,
        flow = flow,
    )
}

data class BranchRows(
    val local: List<BranchItem.Local> = emptyList(),
    val folders: List<BranchItem.Folder> = emptyList(),
    val remote: List<BranchItem.Remote> = emptyList(),
    val new: BranchItem.New? = null,
    val current: BranchItem.Current? = null,
    val fetch: BranchItem.Fetch? = null,
    val rename: BranchItem.Rename? = null,
    val actions: List<BranchItem.Action> = emptyList(),
    val cleanup: BranchItem.Cleanup? = null,
) {
    val all: List<BranchItem> = local + folders + remote + listOfNotNull(fetch, new, rename, cleanup) + actions

    val isEmpty: Boolean get() = all.isEmpty() && current == null
}

internal class Ranking(
    val rows: BranchRows,
    val highlights: Map<String, List<IntRange>>,
    val top: BranchItem?,
    val folder: String? = null,
)

internal fun BranchList.matching(query: String, newName: String?, offerFetch: Boolean = false): Ranking {
    val text = query.trim()
    if (text.isEmpty()) return Ranking(overview(), emptyMap(), top = null)

    val remotePrefix = remote.firstOrNull { text.startsWith(it.prefix) }?.prefix
    val folder = folderOf(text.removePrefix(remotePrefix.orEmpty()))
        ?.let { remotePrefix.orEmpty() + it }
        ?.takeIf { hasFolder(it) }
        ?: remotePrefix
    val scope = folder.orEmpty()
    val matcher = text.removePrefix(scope).takeUnless { it.isBlank() }?.let(::BranchMatcher)
    val highlights = HashMap<String, List<IntRange>>()
    val degrees = HashMap<String, Int>()

    fun <T : BranchItem> List<T>.ranked(searchText: (T) -> String): List<T> = mapNotNull { item ->
        val leaf = searchText(item).takeIf { it.startsWith(scope) }?.substring(scope.length) ?: return@mapNotNull null
        val found = if (matcher == null) WHOLE_FOLDER else matcher.match(leaf) ?: return@mapNotNull null
        val offset = item.name.length - leaf.length
        highlights[item.id] = found.ranges.map { it.first + offset..it.last + offset }
        degrees[item.id] = found.degree
        item
    }.sortedByDescending { degrees.getValue(it.id) }

    val matchedLocal = local.ranked { it.name }
    val matchedRemote = remote.ranked { if (remotePrefix == null) it.localName else it.name }
    val current = listOfNotNull(head?.let { BranchItem.Current(it.name) }).ranked { it.name }.firstOrNull()
    val new = newName?.takeUnless { isTaken(it) }?.let { BranchItem.New(it, base = head?.name) }
    val fetch = BranchItem.Fetch.takeIf { offerFetch && matchedLocal.isEmpty() && matchedRemote.isEmpty() && current == null }

    return Ranking(
        rows = BranchRows(local = matchedLocal, remote = matchedRemote, new = new, current = current, fetch = fetch),
        highlights = highlights,
        top = listOfNotNull(matchedLocal.firstOrNull(), matchedRemote.firstOrNull()).maxByOrNull { degrees.getValue(it.id) },
        folder = folder,
    )
}

private fun BranchList.hasFolder(folder: String): Boolean =
    head?.name?.startsWith(folder) == true ||
        local.any { it.name.startsWith(folder) } ||
        remote.any { it.localName.startsWith(folder) || it.name.startsWith(folder) }

internal fun BranchList.isTaken(name: String): Boolean =
    head?.name?.clashesWith(name) == true ||
        local.any { it.name clashesWith name } ||
        remote.any { it.localName == name || "$name/".startsWith(it.prefix) }

private val WHOLE_FOLDER = Match(degree = 0, ranges = emptyList())

private const val SYMBOLIC_HEAD = "HEAD"

private const val FRESH_FETCH_SECONDS = 10 * 60
