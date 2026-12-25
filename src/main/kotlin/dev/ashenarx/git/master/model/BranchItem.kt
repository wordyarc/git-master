package dev.ashenarx.git.master.model

data class CommitSummary(val subject: String, val author: String)

data class Tracking(val ahead: Int = 0, val behind: Int = 0, val isGone: Boolean = false) {
    companion object {
        val NONE = Tracking()
    }
}

sealed interface BranchItem {
    val id: String
    val name: String

    sealed interface Switchable : BranchItem

    sealed interface Branch : Switchable {
        val localName: String
    }

    data class Local(
        override val name: String,
        val isFavorite: Boolean = false,
        val hasIncoming: Boolean = false,
        val hasOutgoing: Boolean = false,
        val worktree: String? = null,
        val lastCommit: Long? = null,
        val tracking: Tracking = Tracking.NONE,
        val isMerged: Boolean = false,
        val summary: CommitSummary? = null,
        val stashes: Int = 0,
    ) : Branch {
        override val id: String get() = "local:$name"

        override val localName: String get() = name

        val isStale: Boolean get() = isMerged || tracking.isGone
    }

    data class Remote(
        override val name: String,
        val remote: String,
        val lastCommit: Long? = null,
        val summary: CommitSummary? = null,
        val hasLocal: Boolean = false,
    ) : Branch {
        override val id: String get() = "remote:$name"

        override val localName: String get() = name.removePrefix(prefix)

        internal val prefix: String get() = "$remote/"
    }

    data class New(override val name: String, val base: String?, val startPoint: String? = null) : Switchable {
        override val id: String get() = "new:$name"
    }

    data class Rename(override val name: String, val from: String) : Switchable {
        override val id: String get() = "rename:$name"
    }

    data class Action(val action: BranchAction) : BranchItem {
        override val id: String get() = "action:$action"
        override val name: String get() = action.name
    }

    data class Folder(override val name: String, val size: Int) : BranchItem {
        override val id: String get() = "folder:$name"
    }

    data class Cleanup(val size: Int) : BranchItem {
        override val id: String get() = "cleanup"
        override val name: String get() = ""
    }

    data class Current(override val name: String) : BranchItem {
        override val id: String get() = "current:$name"
    }

    data object Fetch : BranchItem {
        override val id: String get() = "fetch"
        override val name: String get() = ""
    }
}
