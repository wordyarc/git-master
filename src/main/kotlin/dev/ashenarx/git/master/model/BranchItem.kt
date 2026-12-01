package dev.ashenarx.git.master.model

sealed interface BranchItem {
    val id: String
    val name: String

    data class Local(
        override val name: String,
        val isFavorite: Boolean = false,
        val hasIncoming: Boolean = false,
        val hasOutgoing: Boolean = false,
        val worktree: String? = null,
    ) : BranchItem {
        override val id: String get() = "local:$name"
    }

    data class Remote(override val name: String, val remote: String) : BranchItem {
        override val id: String get() = "remote:$name"

        val localName: String get() = name.removePrefix("$remote/")
    }

    data class New(override val name: String, val base: String?) : BranchItem {
        override val id: String get() = "new:$name"
    }
}
