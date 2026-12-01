package dev.ashenarx.git.master.model

sealed interface SwitchOutcome {

    data class Checkout(val branch: BranchItem.Local) : SwitchOutcome

    data class OpenWorktree(val branch: BranchItem.Local, val path: String) : SwitchOutcome

    data class Track(val branch: BranchItem.Remote) : SwitchOutcome

    data class Create(val name: String) : SwitchOutcome

    companion object {
        fun of(item: BranchItem.Switchable): SwitchOutcome = when (item) {
            is BranchItem.Local -> item.worktree?.let { OpenWorktree(item, it) } ?: Checkout(item)
            is BranchItem.Remote -> Track(item)
            is BranchItem.New -> Create(item.name)
        }
    }
}
