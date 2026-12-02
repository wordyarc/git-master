package dev.ashenarx.git.master.ui

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import com.intellij.openapi.application.EDT
import com.intellij.openapi.application.ModalityState
import com.intellij.openapi.application.asContextElement
import com.intellij.openapi.diagnostic.thisLogger
import dev.ashenarx.git.master.model.BranchAction
import dev.ashenarx.git.master.model.BranchItem
import dev.ashenarx.git.master.model.BranchList
import dev.ashenarx.git.master.model.BranchMatcher
import dev.ashenarx.git.master.model.BranchRows
import dev.ashenarx.git.master.model.Choice
import dev.ashenarx.git.master.model.Ranking
import dev.ashenarx.git.master.model.SwitchOutcome
import dev.ashenarx.git.master.model.actionsFor
import dev.ashenarx.git.master.model.cleanupCandidates
import dev.ashenarx.git.master.model.isTaken
import dev.ashenarx.git.master.model.matching
import dev.ashenarx.git.master.model.moveSelection
import dev.ashenarx.git.master.model.newBranchPrefix
import dev.ashenarx.git.master.model.pageSelection
import dev.ashenarx.git.master.model.resolveSelection
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.receiveAsFlow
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

    var mode: PopupMode by mutableStateOf(PopupMode.Branches)
        private set

    private var choice: Choice? by mutableStateOf(null)

    private val refreshes = Channel<Unit>(Channel.CONFLATED)

    private val ranking: Ranking by derivedStateOf {
        val text = query
        when (val current = mode) {
            PopupMode.Branches -> branches.matching(text, actions.newBranchName(text), offerFetch = branches.needsFetch(openedAt))
            is PopupMode.Actions -> Ranking(BranchRows(actions = current.actionsMatching(text)), emptyMap(), top = null)
            is PopupMode.Renaming -> Ranking(BranchRows(rename = renaming(current.target, text)), emptyMap(), top = null)
            is PopupMode.Branching -> Ranking(BranchRows(new = branching(current.base, text)), emptyMap(), top = null)
        }
    }

    val rows: BranchRows by derivedStateOf { ranking.rows }

    val highlights: Map<String, List<IntRange>> by derivedStateOf { ranking.highlights }

    val selectedId: String? by derivedStateOf { resolveSelection(rows.all, query, choice, ranking.top) }

    val selectedItem: BranchItem? by derivedStateOf { rows.all.firstOrNull { it.id == selectedId } }

    val folder: String? by derivedStateOf { ranking.folder }

    fun load() {
        branches = actions.snapshot()

        refresh()
        coroutineScope.launch {
            refreshes.receiveAsFlow().collectLatest { reload() }
        }
    }

    fun refresh() {
        refreshes.trySend(Unit)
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

            withContext(uiContext) { Snapshot.withMutableSnapshot { fetching = false } }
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
            is BranchItem.Action -> run(item.action, onResult)
            is BranchItem.Cleanup -> onResult(SwitchOutcome.CleanUp(branches.cleanupCandidates()))
            is BranchItem.Current -> Unit
        }
    }

    fun openActions(): Boolean {
        if (mode != PopupMode.Branches) return false
        val target = selectedItem as? BranchItem.Branch ?: return false

        mode = PopupMode.Actions(target, actions.issueOf(target.name), Origin(query, selectedId))
        queryState.clearText()
        return true
    }

    fun branchFromSelected(): Boolean {
        if (mode != PopupMode.Branches) return false
        val base = selectedItem as? BranchItem.Branch ?: return false

        branchFrom(base, Origin(query, selectedId), previous = null)
        return true
    }

    fun labelOf(action: BranchAction): String {
        val current = mode as? PopupMode.Actions ?: return action.name
        return actionLabel(action, current.target, branches.head, current.issue)
    }

    fun back(): Boolean = when (val current = mode) {
        PopupMode.Branches -> clearQuery()

        is PopupMode.Actions -> {
            if (query.isNotEmpty()) queryState.clearText() else returnTo(current.origin)
            true
        }

        is PopupMode.Renaming -> {
            returnTo(current.previous, BranchAction.RENAME)
            true
        }

        is PopupMode.Branching -> {
            current.previous?.let { returnTo(it, BranchAction.NEW_BRANCH) } ?: returnTo(current.origin)
            true
        }
    }

    private fun run(action: BranchAction, onResult: (SwitchOutcome) -> Unit) {
        val current = mode as? PopupMode.Actions ?: return
        val target = current.target

        when (action) {
            BranchAction.NEW_BRANCH -> branchFrom(target, current.origin, previous = current)
            BranchAction.FAVORITE -> (target as? BranchItem.Local)?.let { toggleFavorite(it, current.origin) }
            BranchAction.RENAME -> (target as? BranchItem.Local)?.let { rename(it, current) }
            else -> SwitchOutcome.of(action, target, current.issue)?.let(onResult)
        }
    }

    private fun toggleFavorite(branch: BranchItem.Local, origin: Origin) {
        actions.toggleFavorite(branch)
        returnTo(origin)
        refresh()
    }

    private fun rename(branch: BranchItem.Local, from: PopupMode.Actions) {
        mode = PopupMode.Renaming(branch, previous = from)
        queryState.setTextAndPlaceCursorAtEnd(branch.name)
    }

    private fun branchFrom(base: BranchItem.Branch, origin: Origin, previous: PopupMode.Actions?) {
        mode = PopupMode.Branching(base, origin, previous)
        queryState.setTextAndPlaceCursorAtEnd(newBranchPrefix(base.localName, branches.flow))
    }

    private fun returnTo(actions: PopupMode.Actions, action: BranchAction) {
        mode = actions
        queryState.clearText()
        select(BranchItem.Action(action).id)
    }

    private fun returnTo(origin: Origin) {
        mode = PopupMode.Branches
        queryState.setTextAndPlaceCursorAtEnd(origin.query)
        select(origin.selectedId)
    }

    private fun PopupMode.Actions.actionsMatching(text: String): List<BranchItem.Action> {
        val matcher = text.takeIf { it.isNotBlank() }?.let(::BranchMatcher)

        return actionsFor(target, branches.head, issue)
            .filter { matcher == null || matcher.match(actionLabel(it, target, branches.head, issue)) != null }
            .map(BranchItem::Action)
    }

    private fun branching(base: BranchItem.Branch, text: String): BranchItem.New? =
        actions.newBranchName(text)?.takeUnless { branches.isTaken(it) }
            ?.let { BranchItem.New(it, base = base.name, startPoint = base.name) }

    private fun renaming(branch: BranchItem.Local, text: String): BranchItem.Rename? =
        actions.newBranchName(text)?.takeUnless { branches.isTaken(it) }?.let { BranchItem.Rename(it, from = branch.name) }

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

        withContext(uiContext) { Snapshot.withMutableSnapshot { branches = loaded } }
    }
}

private const val MILLIS_IN_SECOND = 1000
