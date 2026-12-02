package dev.ashenarx.git.master.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import com.intellij.ui.Gray
import com.intellij.ui.JBColor
import com.intellij.util.ui.JBUI
import com.intellij.util.text.DateFormatUtil
import com.intellij.util.ui.UIUtil
import dev.ashenarx.git.master.GitMasterBundle
import dev.ashenarx.git.master.model.BranchAction
import dev.ashenarx.git.master.model.BranchItem
import dev.ashenarx.git.master.model.ageOf
import dev.ashenarx.git.master.model.leafStart
import org.jetbrains.jewel.bridge.toComposeColor
import org.jetbrains.jewel.foundation.theme.JewelTheme
import org.jetbrains.jewel.ui.component.Icon
import org.jetbrains.jewel.ui.component.Text
import org.jetbrains.jewel.ui.icon.IconKey
import org.jetbrains.jewel.ui.icons.AllIconsKeys
import org.jetbrains.jewel.ui.theme.simpleListItemStyle

private const val MILLIS_IN_SECOND = 1000

@Immutable
internal class RowColors(
    val selectedBackground: Color,
    val selectedContent: Color,
    val hoverBackground: Color,
    val matchBackground: Color,
    val matchContent: Color,
) {
    companion object {
        fun fromTheme(): RowColors = RowColors(
            selectedBackground = JBUI.CurrentTheme.List.Selection.background(true).toComposeColor(),
            selectedContent = JBUI.CurrentTheme.List.Selection.foreground(true).toComposeColor(),
            hoverBackground = JBUI.CurrentTheme.List.Hover.background(true).toComposeColor(),
            matchBackground = UIUtil.getSearchMatchGradientStartColor().toComposeColor(),
            matchContent = JBColor(Gray._50, Gray._0).toComposeColor(),
        )
    }
}

@Composable
internal fun BranchRow(
    item: BranchItem,
    highlights: List<IntRange>,
    isSelected: Boolean,
    colors: RowColors,
    now: Long,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    fetching: Boolean = false,
    label: String = "",
) {
    val style = JewelTheme.simpleListItemStyle
    val isInteractive = item !is BranchItem.Current
    val interactionSource = remember { MutableInteractionSource() }
    val isHovered by interactionSource.collectIsHoveredAsState()

    val background = when {
        isSelected -> colors.selectedBackground
        isHovered -> colors.hoverBackground
        else -> Color.Transparent
    }
    val primary = if (isSelected) colors.selectedContent else Color.Unspecified
    val secondary = with(JewelTheme.globalColors.text) { if (isSelected) disabledSelected else disabled }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(JewelTheme.globalMetrics.rowHeight)
            .padding(style.metrics.outerPadding)
            .background(background, RoundedCornerShape(style.metrics.selectionBackgroundCornerSize))
            .semantics(mergeDescendants = true) { selected = isSelected }
            .hoverable(interactionSource, enabled = isInteractive)
            .focusProperties { canFocus = false }
            .clickable(interactionSource = interactionSource, indication = null, enabled = isInteractive, onClick = onClick)
            .padding(style.metrics.innerPadding),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val icon = iconOf(item)
        if (icon != null) {
            Icon(key = icon, contentDescription = iconDescriptionOf(item))
        } else {
            Spacer(Modifier.width(Dimens.IconSize))
        }
        Spacer(Modifier.width(Dimens.IconGap))

        when (item) {
            is BranchItem.New -> NewBranchLabel(item, primary, secondary, Modifier.weight(1f))

            is BranchItem.Local -> {
                BranchName(item.name, highlights, primary, secondary, colors, Modifier.weight(1f))
                LocalMetadata(item, secondary)
                AgeLabel(item.lastCommit, now, secondary)
            }

            is BranchItem.Remote -> {
                BranchName(item.name, highlights, primary, secondary, colors, Modifier.weight(1f))
                AgeLabel(item.lastCommit, now, secondary)
            }

            is BranchItem.Folder -> FolderLabel(item, primary, secondary, Modifier.weight(1f))

            is BranchItem.Current -> {
                BranchName(item.name, highlights, secondary, secondary, colors, Modifier.weight(1f))
                Spacer(Modifier.width(Dimens.MetadataGap))
                Text(GitMasterBundle.message("popup.current"), color = secondary, maxLines = 1)
            }

            is BranchItem.Action -> {
                Text(label, color = primary, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            }

            is BranchItem.Rename -> Text(
                text = GitMasterBundle.message("popup.rename.to", item.from, item.name),
                color = primary,
                maxLines = 1,
                overflow = TextOverflow.MiddleEllipsis,
                modifier = Modifier.weight(1f),
            )

            is BranchItem.Cleanup -> CleanupLabel(item, primary, secondary, Modifier.weight(1f))

            is BranchItem.Fetch -> Text(
                text = GitMasterBundle.message(if (fetching) "popup.fetching" else "popup.fetch"),
                color = if (fetching) secondary else primary,
                maxLines = 1,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun BranchName(
    name: String,
    highlights: List<IntRange>,
    leaf: Color,
    folders: Color,
    colors: RowColors,
    modifier: Modifier,
) {
    Text(
        text = remember(name, highlights, folders, colors) { name.styled(highlights, folders, colors) },
        color = leaf,
        maxLines = 1,
        overflow = TextOverflow.StartEllipsis,
        modifier = modifier,
    )
}

@Composable
private fun FolderLabel(folder: BranchItem.Folder, primary: Color, secondary: Color, modifier: Modifier) {
    val size = remember(folder.size) { GitMasterBundle.message("popup.folder.size", folder.size) }

    Text(folder.name, color = primary, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = modifier)
    Spacer(Modifier.width(Dimens.MetadataGap))
    Text(
        text = folder.size.toString(),
        color = secondary,
        maxLines = 1,
        modifier = Modifier.semantics { contentDescription = size },
    )
    Spacer(Modifier.width(Dimens.BadgeGap))
    Icon(key = AllIconsKeys.General.ChevronRight, contentDescription = null)
}

@Composable
private fun CleanupLabel(item: BranchItem.Cleanup, primary: Color, secondary: Color, modifier: Modifier) {
    val size = remember(item.size) { GitMasterBundle.message("popup.cleanup.size", item.size) }

    Text(
        text = GitMasterBundle.message("popup.cleanup"),
        color = primary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier,
    )
    Spacer(Modifier.width(Dimens.MetadataGap))
    Text(item.size.toString(), color = secondary, maxLines = 1, modifier = Modifier.semantics { contentDescription = size })
}

@Composable
private fun AgeLabel(lastCommit: Long?, now: Long, color: Color) {
    if (lastCommit == null) return

    val age = remember(lastCommit, now) { ageText(ageOf(lastCommit, now)) }
    val description = remember(lastCommit) {
        GitMasterBundle.message("popup.age.description", DateFormatUtil.formatPrettyDateTime(lastCommit * MILLIS_IN_SECOND))
    }

    Spacer(Modifier.width(Dimens.MetadataGap))
    Text(age, color = color, maxLines = 1, modifier = Modifier.semantics { contentDescription = description })
}

@Composable
private fun NewBranchLabel(item: BranchItem.New, primary: Color, secondary: Color, modifier: Modifier) {
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = GitMasterBundle.message("popup.new.branch", item.name),
            color = primary,
            maxLines = 1,
            overflow = TextOverflow.MiddleEllipsis,
            modifier = Modifier.weight(1f, fill = false),
        )

        item.base?.let { base ->
            Spacer(Modifier.width(Dimens.MetadataGap))
            Text(GitMasterBundle.message("popup.new.branch.base", base), color = secondary, maxLines = 1)
        }
    }
}

@Composable
private fun LocalMetadata(item: BranchItem.Local, color: Color) {
    val marks = remember(item) { branchMarksOf(item) }
    if (marks.isEmpty() && item.worktree == null) return

    Spacer(Modifier.width(Dimens.MetadataGap))
    Row(
        horizontalArrangement = Arrangement.spacedBy(Dimens.BadgeGap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SyncMarks(marks, color)

        item.worktree?.let { path ->
            Icon(key = BranchIcons.Worktree, contentDescription = GitMasterBundle.message("popup.worktree"))
            Text(
                text = path.substringAfterLast('/'),
                color = color,
                maxLines = 1,
                overflow = TextOverflow.MiddleEllipsis,
                modifier = Modifier.widthIn(max = Dimens.MaxWorktreeWidth),
            )
        }
    }
}

@Composable
internal fun SyncMarks(marks: List<Mark>, color: Color) {
    for (mark in marks) {
        Text(mark.text, color = color, maxLines = 1, modifier = Modifier.semantics { contentDescription = mark.description })
    }
}

private fun iconOf(item: BranchItem): IconKey? = when (item) {
    is BranchItem.Local -> if (item.isFavorite) AllIconsKeys.Nodes.Favorite else AllIconsKeys.Vcs.BranchNode
    is BranchItem.Remote, is BranchItem.Current -> AllIconsKeys.Vcs.BranchNode
    is BranchItem.New -> AllIconsKeys.General.Add
    is BranchItem.Folder -> AllIconsKeys.Nodes.Folder
    is BranchItem.Fetch -> AllIconsKeys.Vcs.Fetch
    is BranchItem.Rename -> AllIconsKeys.Actions.Edit
    is BranchItem.Action -> iconOf(item.action)
    is BranchItem.Cleanup -> AllIconsKeys.Actions.GC
}

private fun iconOf(action: BranchAction): IconKey? = when (action) {
    BranchAction.NEW_BRANCH -> AllIconsKeys.General.Add
    BranchAction.COMPARE -> AllIconsKeys.Vcs.History
    BranchAction.SHOW_DIFF -> AllIconsKeys.Actions.Diff
    BranchAction.OPEN_ISSUE -> AllIconsKeys.General.Web
    BranchAction.MERGE -> AllIconsKeys.Vcs.Merge
    BranchAction.REBASE -> null
    BranchAction.FAVORITE -> AllIconsKeys.Nodes.Favorite
    BranchAction.RENAME -> AllIconsKeys.Actions.Edit
    BranchAction.DELETE -> AllIconsKeys.General.Delete
}

private fun iconDescriptionOf(item: BranchItem): String? =
    if (item is BranchItem.Local && item.isFavorite) GitMasterBundle.message("popup.favorite") else null

private fun String.styled(highlights: List<IntRange>, folders: Color, colors: RowColors): AnnotatedString {
    val leaf = leafStart(this)
    if (leaf == 0 && highlights.isEmpty()) return AnnotatedString(this)

    val match = SpanStyle(color = colors.matchContent, background = colors.matchBackground, fontWeight = FontWeight.Bold)
    return buildAnnotatedString {
        append(this@styled)
        if (leaf > 0) addStyle(SpanStyle(color = folders), 0, leaf)
        highlights.forEach { addStyle(match, it.first, it.last + 1) }
    }
}
