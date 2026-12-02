package dev.ashenarx.git.master.service

import com.intellij.openapi.components.Service
import com.intellij.openapi.vfs.VirtualFile
import java.util.concurrent.ConcurrentHashMap

internal data class BranchHistory(
    val recent: List<String>,
    val refs: Map<String, RefState>,
    val fetchedAt: Long? = null,
    val flowConfig: Map<String, String> = emptyMap(),
    val merged: Set<String> = emptySet(),
    val stashes: Map<String, Int> = emptyMap(),
) {
    companion object {
        val UNKNOWN = BranchHistory(recent = emptyList(), refs = emptyMap())
    }
}

@Service(Service.Level.PROJECT)
internal class BranchHistoryCache {

    private val histories = ConcurrentHashMap<String, BranchHistory>()

    operator fun get(root: VirtualFile): BranchHistory = histories[root.path] ?: BranchHistory.UNKNOWN

    operator fun set(root: VirtualFile, history: BranchHistory) {
        histories[root.path] = history
    }
}
