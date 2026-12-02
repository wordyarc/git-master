package dev.ashenarx.git.master.ui

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.intellij.openapi.application.EDT
import com.intellij.openapi.application.ModalityState
import com.intellij.openapi.application.asContextElement
import com.intellij.openapi.diagnostic.thisLogger
import dev.ashenarx.git.master.model.BranchItem
import dev.ashenarx.git.master.model.BranchList
import dev.ashenarx.git.master.model.BranchRows
import dev.ashenarx.git.master.model.Choice
import dev.ashenarx.git.master.model.Ranking
import dev.ashenarx.git.master.model.SwitchOutcome
import dev.ashenarx.git.master.model.matching
import dev.ashenarx.git.master.model.moveSelection
import dev.ashenarx.git.master.model.pageSelection
import dev.ashenarx.git.master.model.resolveSelection
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.coroutines.CoroutineContext

@Stable
internal class BranchSwitcherModel(
    private val coroutineScope: CoroutineScope,
    private val actions: BranchActions,
    // any(): the popup blocks the default modality.
    private val uiContext: CoroutineContext = Dispatchers.EDT + ModalityState.any().asContextElement(),
    val openedAt: Long = System.currentTimeMillis() / MILLIS_IN_SECOND,
) {

    val queryState = TextFieldState()

    val query: String by derivedStateOf { queryState.text.toString() }

    var branches: BranchList by mutableStateOf(BranchList.EMPTY)
        private set

    var fetching: Boolean by mutableStateOf(false)
        private set

    private var choice: Choice? by mutableStateOf(null)

    private val refreshes = MutableSharedFlow<Unit>(extraBufferCapacity = 1, onBufferOverflow = BufferOverflow.DROP_OLDEST)

    private val ranking: Ranking by derivedStateOf {
        val text = query
        branches.matching(text, actions.newBranchName(text), offerFetch = branches.needsFetch(openedAt))
    }

    val rows: BranchRows by derivedStateOf { ranking.rows }

    val highlights: Map<String, List<IntRange>> by derivedStateOf { ranking.highlights }

    val selectedId: String? by derivedStateOf { resolveSelection(rows.all, query, choice, ranking.top) }

    val selectedItem: BranchItem? by derivedStateOf { rows.all.firstOrNull { it.id == selectedId } }

    val folder: String? by derivedStateOf { ranking.folder }

    fun load() {
        branches = actions.snapshot()

        coroutineScope.launch {
            refreshes.onStart { emit(Unit) }.collectLatest { reload() }
        }
    }

    fun refresh() {
        refreshes.tryEmit(Unit)
    }

    fun fetch() {
        if (fetching || !branches.canFetch) return

        fetching = true
        coroutineScope.launch {
            try {
                actions.fetch()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                thisLogger().warn("Cannot fetch", e)
            }

            withContext(uiContext) { fetching = false }
            refresh()
        }
    }

    fun select(id: String?) {
        choice = id?.let { Choice(id = it, query = query) }
    }

    fun moveSelection(delta: Int) {
        select(moveSelection(rows.all, selectedId, delta))
    }

    fun moveSelectionByPage(delta: Int) {
        select(pageSelection(rows.all, selectedId, delta))
    }

    fun selectFirst() {
        select(rows.all.firstOrNull()?.id)
    }

    fun selectLast() {
        select(rows.all.lastOrNull()?.id)
    }

    fun activate(item: BranchItem, onResult: (SwitchOutcome) -> Unit) {
        when (item) {
            is BranchItem.Folder -> queryState.setTextAndPlaceCursorAtEnd(item.name)
            is BranchItem.Switchable -> onResult(SwitchOutcome.of(item))
            is BranchItem.Fetch -> fetch()
            is BranchItem.Current -> Unit
        }
    }

    fun enterSelectedFolder(): Boolean {
        val selected = selectedItem as? BranchItem.Folder ?: return false

        queryState.setTextAndPlaceCursorAtEnd(selected.name)
        return true
    }

    fun leaveFolder(): Boolean {
        val caret = queryState.selection
        val caretAtEnd = caret.collapsed && caret.end == queryState.text.length
        if (folder == null || query.trim() != folder || !caretAtEnd) return false

        return clearQuery()
    }

    fun clearQuery(): Boolean {
        val left = query
        if (left.isEmpty()) return false

        queryState.clearText()
        select(rows.folders.firstOrNull { left.trimStart().startsWith(it.name) }?.id)
        return true
    }

    private suspend fun reload() {
        val loaded = try {
            actions.collect()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            thisLogger().warn("Cannot collect branches", e)
            return
        }

        withContext(uiContext) { branches = loaded }
    }
}

private const val MILLIS_IN_SECOND = 1000
