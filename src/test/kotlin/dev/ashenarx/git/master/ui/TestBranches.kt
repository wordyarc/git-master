package dev.ashenarx.git.master.ui

import dev.ashenarx.git.master.model.BranchItem
import dev.ashenarx.git.master.model.BranchList
import dev.ashenarx.git.master.model.Head

internal fun local(
    name: String,
    isFavorite: Boolean = false,
    hasIncoming: Boolean = false,
    hasOutgoing: Boolean = false,
    worktree: String? = null,
) = BranchItem.Local(name, isFavorite, hasIncoming, hasOutgoing, worktree)

internal fun remote(name: String) = BranchItem.Remote(name, remote = name.substringBefore('/'))

internal fun branches(
    vararg local: BranchItem.Local,
    remote: List<BranchItem.Remote> = emptyList(),
    head: Head? = Head("main"),
) = BranchList(head, local.toList(), remote)
