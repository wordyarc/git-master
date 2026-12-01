package dev.ashenarx.git.master.model

data class Choice(val id: String, val query: String)

fun resolveSelection(rows: List<BranchItem>, query: String, choice: Choice?, top: BranchItem?): String? =
    choice?.takeIf { it.query == query && rows.any { row -> row.id == it.id } }?.id
        ?: top?.id
        ?: rows.firstOrNull()?.id

fun moveSelection(items: List<BranchItem>, selectedId: String?, delta: Int): String? {
    if (items.isEmpty()) return null

    val currentIndex = items.indexOfFirst { it.id == selectedId }.coerceAtLeast(0)
    return items[(currentIndex + delta).mod(items.size)].id
}

fun pageSelection(items: List<BranchItem>, selectedId: String?, delta: Int): String? {
    if (items.isEmpty()) return null

    val currentIndex = items.indexOfFirst { it.id == selectedId }.coerceAtLeast(0)
    return items[(currentIndex + delta).coerceIn(items.indices)].id
}
