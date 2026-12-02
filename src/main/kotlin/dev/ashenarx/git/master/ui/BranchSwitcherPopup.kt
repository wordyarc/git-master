package dev.ashenarx.git.master.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.intellij.openapi.keymap.KeymapUtil
import com.intellij.openapi.util.io.FileUtil
import dev.ashenarx.git.master.GitMasterBundle
import dev.ashenarx.git.master.model.BranchAction
import dev.ashenarx.git.master.model.BranchItem
import dev.ashenarx.git.master.model.BranchRows
import dev.ashenarx.git.master.model.Head
import dev.ashenarx.git.master.model.HeadState
import dev.ashenarx.git.master.model.SwitchOutcome
import org.jetbrains.jewel.foundation.theme.JewelTheme
import org.jetbrains.jewel.ui.component.Icon
import org.jetbrains.jewel.ui.component.Text
import org.jetbrains.jewel.ui.component.TextField
import org.jetbrains.jewel.ui.component.VerticallyScrollableContainer
import org.jetbrains.jewel.ui.icons.AllIconsKeys
import javax.swing.KeyStroke

private const val REMOTE_HEADER_KEY = "header:remote"

@Composable
internal fun BranchSwitcherPopup(
    model: BranchSwitcherModel,
    toggle: List<KeyStroke>,
    onClose: () -> Unit,
    onResult: (SwitchOutcome) -> Unit,
    fetch: List<KeyStroke> = emptyList(),
) {
    val focusRequester = remember { FocusRequester() }
    val listState = rememberLazyListState()
    val keys = remember(toggle, fetch, listState) {
        PopupKeys(toggle = toggle, fetch = fetch, pageSize = { listState.pageSize() })
    }

    LaunchedEffect(Unit) { focusRequester.requestFocus() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = Dimens.PopupPaddingHorizontal, vertical = Dimens.PopupPaddingVertical)
            .onPreviewKeyEvent { event -> handleKeyEvent(event, model, keys, onClose, onResult) },
    ) {
        model.branches.head?.let { head ->
            val fetchStatus = fetchStatusOf(model.fetching, model.branches.fetchedAt, model.openedAt)
            HeadLine(head, fetchStatus = fetchStatus.takeIf { model.branches.canFetch })
            Spacer(Modifier.height(Dimens.SectionSpacing))
        }

        TextField(
            state = model.queryState,
            modifier = Modifier.fillMaxWidth().focusRequester(focusRequester),
            placeholder = { Text(placeholderOf(model.mode)) },
        )

        modeLineOf(model.mode)?.let { ModeLine(it) }

        Spacer(Modifier.height(Dimens.SectionSpacing))

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            if (model.rows.isEmpty) {
                CenteredMessage(emptyMessageOf(model.mode, model.query))
            } else {
                BranchRowList(model = model, listState = listState, onResult = onResult)
            }
        }

        Footer(model.selectedItem, back = backHintOf(model.mode, inFolder = model.folder != null))
    }
}

@Composable
private fun HeadLine(head: Head, fetchStatus: String?) {
    val secondary = JewelTheme.globalColors.text.disabled
    val marks = remember(head) { syncMarksOf(head.hasIncoming, head.hasOutgoing, head.tracking) }

    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = Dimens.TextInset),
        horizontalArrangement = Arrangement.spacedBy(Dimens.BadgeGap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.spacedBy(Dimens.BadgeGap),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(key = AllIconsKeys.Vcs.Branch, contentDescription = null)
            Text(head.name, maxLines = 1, overflow = TextOverflow.StartEllipsis, modifier = Modifier.weight(1f, fill = false))
            SyncMarks(marks, secondary)
            stateLabelOf(head.state)?.let { Text(it, color = secondary, maxLines = 1) }
        }
        head.repository?.let { Text(it, color = secondary, maxLines = 1) }
        fetchStatus?.let { Text(it, color = secondary, maxLines = 1) }
    }
}

private fun backHintOf(mode: PopupMode, inFolder: Boolean): Hint? = when {
    mode != PopupMode.Branches -> RETURN_HINT
    inFolder -> BACK_HINT
    else -> null
}

private fun placeholderOf(mode: PopupMode): String = when (mode) {
    PopupMode.Branches -> GitMasterBundle.message("popup.search.placeholder")
    is PopupMode.Actions -> GitMasterBundle.message("popup.actions.placeholder")
    is PopupMode.Renaming -> ""
    is PopupMode.Branching -> GitMasterBundle.message("popup.branch.placeholder")
}

private fun modeLineOf(mode: PopupMode): String? = when (mode) {
    PopupMode.Branches -> null
    is PopupMode.Actions -> mode.target.name
    is PopupMode.Renaming -> GitMasterBundle.message("popup.rename.title", mode.target.name)
    is PopupMode.Branching -> GitMasterBundle.message("popup.branch.title", mode.base.name)
}

private fun emptyMessageOf(mode: PopupMode, query: String): String = when (mode) {
    PopupMode.Branches -> GitMasterBundle.message(if (query.isBlank()) "popup.empty" else "popup.no.matches")
    is PopupMode.Actions -> GitMasterBundle.message("popup.actions.no.matches")
    is PopupMode.Renaming -> GitMasterBundle.message("popup.rename.prompt")
    is PopupMode.Branching -> GitMasterBundle.message("popup.branch.prompt")
}

@Composable
private fun ModeLine(text: String) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = Dimens.SectionSpacing, start = Dimens.TextInset, end = Dimens.TextInset),
        horizontalArrangement = Arrangement.spacedBy(Dimens.BadgeGap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(key = AllIconsKeys.Vcs.BranchNode, contentDescription = null)
        Text(text, maxLines = 1, overflow = TextOverflow.StartEllipsis)
    }
}

private fun stateLabelOf(state: HeadState): String? = when (state) {
    HeadState.BRANCH -> null
    HeadState.DETACHED -> GitMasterBundle.message("popup.head.detached")
    HeadState.REBASING -> GitMasterBundle.message("popup.head.rebasing")
    HeadState.MERGING -> GitMasterBundle.message("popup.head.merging")
    HeadState.CHERRY_PICKING -> GitMasterBundle.message("popup.head.cherry.picking")
    HeadState.REVERTING -> GitMasterBundle.message("popup.head.reverting")
}

@Composable
private fun BranchRowList(model: BranchSwitcherModel, listState: LazyListState, onResult: (SwitchOutcome) -> Unit) {
    val rows = model.rows
    val selectedId = model.selectedId
    val selectedRow = rows.rowIndexOf(selectedId)
    val colors = remember { RowColors.fromTheme() }

    LaunchedEffect(selectedRow, rows) {
        if (selectedRow < 0) return@LaunchedEffect

        withFrameNanos { }
        listState.reveal(first = rows.revealStart(selectedRow), last = selectedRow)
    }

    val context = RowContext(model.highlights, selectedId, colors, model.openedAt, model.fetching, model::labelOf) {
        model.activate(it, onResult)
    }

    VerticallyScrollableContainer(scrollState = listState, modifier = Modifier.fillMaxSize()) {
        LazyColumn(state = listState, modifier = Modifier.fillMaxSize()) {
            branchRows(listOfNotNull(rows.current), context)
            branchRows(rows.local, context)
            branchRows(rows.folders, context, spacing = if (rows.local.isEmpty()) 0.dp else Dimens.SectionSpacing)

            if (rows.remote.isNotEmpty()) {
                item(key = REMOTE_HEADER_KEY) { SectionHeader(GitMasterBundle.message("popup.section.remote")) }

                branchRows(rows.remote, context)
            }

            branchRows(listOfNotNull(rows.fetch, rows.new, rows.rename), context)
            branchRows(listOfNotNull(rows.cleanup), context, spacing = Dimens.SectionSpacing)
            branchRows(rows.actions, context)
        }
    }
}

private class RowContext(
    val highlights: Map<String, List<IntRange>>,
    val selectedId: String?,
    val colors: RowColors,
    val now: Long,
    val fetching: Boolean,
    val labelOf: (BranchAction) -> String,
    val onActivate: (BranchItem) -> Unit,
)

private fun LazyListScope.branchRows(items: List<BranchItem>, context: RowContext, spacing: Dp = 0.dp) {
    itemsIndexed(items, key = { _, item -> item.id }) { index, item ->
        BranchRow(
            item = item,
            highlights = context.highlights[item.id].orEmpty(),
            isSelected = item.id == context.selectedId,
            colors = context.colors,
            now = context.now,
            onClick = { context.onActivate(item) },
            modifier = Modifier.padding(top = if (index == 0) spacing else 0.dp),
            fetching = context.fetching,
            label = (item as? BranchItem.Action)?.let { context.labelOf(it.action) }.orEmpty(),
        )
    }
}

internal fun BranchRows.rowIndexOf(id: String?): Int {
    if (id == null) return -1

    val index = all.indexOfFirst { it.id == id }
    if (index < 0) return -1

    return leading + if (index >= remoteStart && remote.isNotEmpty()) index + 1 else index
}

internal fun BranchRows.revealStart(row: Int): Int = when {
    row == leading -> 0
    remote.isNotEmpty() && row == leading + remoteStart + 1 -> row - 1
    else -> row
}

private val BranchRows.leading: Int get() = if (current == null) 0 else 1

private val BranchRows.remoteStart: Int get() = local.size + folders.size

@Composable
private fun Footer(item: BranchItem?, back: Hint?) {
    val secondary = JewelTheme.globalColors.text.disabled
    val hints = remember(item, back) {
        (listOfNotNull(hintFor(item)) + secondaryHintsFor(item) + listOfNotNull(back)).map(::hintTextOf)
    }
    val location = remember(item) { (item as? BranchItem.Local)?.worktree?.let(FileUtil::getLocationRelativeToUserHome) }
    val summary = remember(item) { summaryTextOf(item) }

    Text(
        text = summary,
        color = secondary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.fillMaxWidth().padding(top = Dimens.SectionSpacing, start = Dimens.TextInset, end = Dimens.TextInset),
    )

    Row(
        modifier = Modifier.fillMaxWidth().padding(top = Dimens.BadgeGap, start = Dimens.TextInset, end = Dimens.TextInset),
        horizontalArrangement = Arrangement.spacedBy(Dimens.HintGap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        for (hint in hints.ifEmpty { listOf("") }) Text(hint, color = secondary, maxLines = 1)

        location?.let {
            Text(
                text = it,
                color = secondary,
                maxLines = 1,
                overflow = TextOverflow.MiddleEllipsis,
                textAlign = TextAlign.End,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

private fun hintTextOf(hint: Hint): String =
    "${KeymapUtil.getKeystrokeText(hint.stroke)} ${GitMasterBundle.message(hint.labelKey)}"

@Composable
private fun SectionHeader(text: String) {
    Column {
        Spacer(Modifier.height(Dimens.SectionSpacing))
        Text(text, color = JewelTheme.globalColors.text.disabled, modifier = Modifier.padding(horizontal = Dimens.TextInset))
        Spacer(Modifier.height(Dimens.BadgeGap))
    }
}

@Composable
private fun CenteredMessage(text: String) {
    Box(modifier = Modifier.fillMaxSize().padding(horizontal = Dimens.SectionSpacing), contentAlignment = Alignment.Center) {
        Text(text, color = JewelTheme.globalColors.text.disabled, textAlign = TextAlign.Center)
    }
}
