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
    lastCommit: Long? = null,
) = BranchItem.Local(name, isFavorite, hasIncoming, hasOutgoing, worktree, lastCommit)

internal fun remote(name: String, lastCommit: Long? = null) =
    BranchItem.Remote(name, remote = name.substringBefore('/'), lastCommit = lastCommit)

internal fun branches(
    vararg local: BranchItem.Local,
    remote: List<BranchItem.Remote> = emptyList(),
    head: Head? = Head("main"),
) = BranchList(head, local.toList(), remote)

internal val FOLDED_FEATURES = listOf(local("feature/login"), local("feature/logout"), local("feature/search"))

internal val FEATURE_FOLDER = BranchItem.Folder("feature/", size = FOLDED_FEATURES.size)

internal fun foldedBranches(): BranchList =
    branches(*((1..7).map { local("task-$it") } + FOLDED_FEATURES + local("spike")).toTypedArray())
