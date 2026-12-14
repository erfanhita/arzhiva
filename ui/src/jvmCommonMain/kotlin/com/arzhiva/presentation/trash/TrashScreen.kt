package com.arzhiva.presentation.trash

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import com.arzhiva.presentation.designsystem.icons.ArzhivaIcons as Icons
import com.arzhiva.presentation.designsystem.icons.filled.Close
import com.arzhiva.presentation.designsystem.icons.filled.DeleteForever
import com.arzhiva.presentation.designsystem.icons.filled.Deselect
import com.arzhiva.presentation.designsystem.icons.filled.ExpandLess
import com.arzhiva.presentation.designsystem.icons.filled.ExpandMore
import com.arzhiva.presentation.designsystem.icons.filled.Folder
import com.arzhiva.presentation.designsystem.icons.filled.RestoreFromTrash
import com.arzhiva.presentation.designsystem.icons.filled.SelectAll
import com.arzhiva.presentation.designsystem.icons.outlined.Delete
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.semantics.collapse
import androidx.compose.ui.semantics.expand
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.arzhiva.domain.model.TrashItem
import com.arzhiva.presentation.common.AppBackHandler
import com.arzhiva.presentation.common.CollectSnackbarMessages
import com.arzhiva.presentation.common.Formatters
import com.arzhiva.presentation.common.resolve
import com.arzhiva.presentation.components.dialog.BlockingProgressDialog
import com.arzhiva.presentation.components.menu.BottomBarSnackbarHost
import com.arzhiva.presentation.components.collection.CollectionShortcuts
import com.arzhiva.presentation.components.dialog.ConfirmDialog
import com.arzhiva.presentation.components.file.FileThumbnail
import com.arzhiva.presentation.components.collection.keyboardCollection
import com.arzhiva.presentation.components.collection.keyboardCollectionItem
import com.arzhiva.presentation.components.pointer.rememberDragSelect
import com.arzhiva.presentation.components.collection.rememberKeyboardCollection
import com.arzhiva.presentation.designsystem.LocalArzhivaPalette
import com.arzhiva.presentation.designsystem.ArzhivaAmbientCanvas
import com.arzhiva.presentation.designsystem.ArzhivaEmptyState
import com.arzhiva.presentation.designsystem.ArzhivaGlassIconButton
import com.arzhiva.presentation.designsystem.ArzhivaGlassSurface
import com.arzhiva.presentation.designsystem.ArzhivaGlassVariant
import com.arzhiva.presentation.designsystem.ArzhivaMotion
import com.arzhiva.presentation.designsystem.ArzhivaResponsiveContainer
import com.arzhiva.presentation.designsystem.ArzhivaSkeletonList
import com.arzhiva.presentation.designsystem.ArzhivaSpacing
import com.arzhiva.presentation.designsystem.ArzhivaTone
import com.arzhiva.presentation.designsystem.ArzhivaTopBar
import com.arzhiva.presentation.designsystem.ArzhivaViewportClass
import com.arzhiva.presentation.designsystem.arzhivaBackdropBlur
import com.arzhiva.presentation.designsystem.rememberArzhivaViewportClass
import com.arzhiva.presentation.navigation.LocalBottomBarInset
import com.arzhiva.resources.Res
import com.arzhiva.resources.common_back
import com.arzhiva.resources.common_clear_selection
import com.arzhiva.resources.common_collapse
import com.arzhiva.resources.common_delete_forever
import com.arzhiva.resources.common_deselect_all
import com.arzhiva.resources.common_expand
import com.arzhiva.resources.common_restore
import com.arzhiva.resources.common_select
import com.arzhiva.resources.common_select_all
import com.arzhiva.resources.common_selection_count
import com.arzhiva.resources.trash
import com.arzhiva.resources.trash_auto_clear_after_days
import com.arzhiva.resources.trash_delete_permanently
import com.arzhiva.resources.trash_delete_selected_message
import com.arzhiva.resources.trash_empty
import com.arzhiva.resources.trash_empty_trash_action
import com.arzhiva.resources.trash_empty_trash_title
import com.arzhiva.resources.trash_items_permanently_deleted_device
import com.arzhiva.resources.trash_kept_until_removed
import com.arzhiva.resources.trash_restores_with_folder
import com.arzhiva.resources.trash_trashed_at
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TrashScreen(
    onBack: () -> Unit,
    viewModel: TrashViewModel = koinViewModel()
) {
    val palette = LocalArzhivaPalette.current
    val viewport = rememberArzhivaViewportClass()
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var confirmEmpty by remember { mutableStateOf(false) }
    var confirmDeleteSelected by remember { mutableStateOf(false) }

    CollectSnackbarMessages(viewModel.messages, snackbarHostState)
    AppBackHandler(enabled = state.selectionMode) { viewModel.clearSelection() }

    val listState = rememberLazyListState()
    val allSelected = state.rows.any { it.selectable } &&
        state.selection.size == state.rows.count { it.selectable }
    val dragSelect = rememberDragSelect(
        listState = listState,
        onStart = viewModel::startRangeSelection,
        onRange = { range ->
            viewModel.extendRangeSelection(
                range.mapNotNull { index ->
                    state.rows.getOrNull(index)?.takeIf { it.selectable }?.item?.id
                }
            )
        },
        onEnd = viewModel::endRangeSelection
    )
    val keyboard = rememberKeyboardCollection(listState)
    val selectableIdAt: (Int) -> String? = { index ->
        state.rows.getOrNull(index)?.takeIf { it.selectable }?.item?.id
    }
    val shortcuts = CollectionShortcuts(
        onToggleSelect = { index -> selectableIdAt(index)?.let(viewModel::toggleSelection) },
        onSelectAll = viewModel::selectAll,
        onDelete = { index ->
            if (!state.selectionMode) selectableIdAt(index)?.let(viewModel::toggleSelection)
            if (state.selectionMode || selectableIdAt(index) != null) confirmDeleteSelected = true
        },
        onExpand = { index ->
            state.rows.getOrNull(index)?.takeIf { it.expandable && !it.expanded }
                ?.let { viewModel.toggleExpanded(it.item.id) }
        },
        onCollapse = { index ->
            state.rows.getOrNull(index)?.takeIf { it.expandable && it.expanded }
                ?.let { viewModel.toggleExpanded(it.item.id) }
        },
        onBack = onBack,
        onClear = if (state.selectionMode) viewModel::clearSelection else null
    )

    val safeBottom = WindowInsets.navigationBars.union(
        WindowInsets.displayCutout.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal)
    )
    val showMobileDock = state.selectionMode && viewport == ArzhivaViewportClass.COMPACT
    val bottomClearance = LocalBottomBarInset.current + if (showMobileDock) 84.dp else 16.dp
    val retentionHint = if (state.autoClearDays > 0) {
        stringResource(Res.string.trash_auto_clear_after_days, state.autoClearDays)
    } else {
        stringResource(Res.string.trash_kept_until_removed)
    }

    ArzhivaAmbientCanvas(
        modifier = Modifier
            .fillMaxSize()
            .arzhivaBackdropBlur(active = confirmEmpty || confirmDeleteSelected || state.working != null)
    ) {

        Column(modifier = Modifier.fillMaxSize()) {
            ArzhivaTopBar(
                title = if (state.selectionMode && !showMobileDock) {
                    stringResource(Res.string.common_selection_count, state.selection.size)
                } else {
                    stringResource(Res.string.trash)
                },
                subtitle = if (!state.selectionMode || showMobileDock) retentionHint else null,
                onBack = {
                    if (state.selectionMode && !showMobileDock) viewModel.clearSelection() else onBack()
                },
                backContentDescription = if (state.selectionMode && !showMobileDock) {
                    stringResource(Res.string.common_clear_selection)
                } else {
                    stringResource(Res.string.common_back)
                },
                actions = {
                    if (state.selectionMode && !showMobileDock) {
                        ArzhivaGlassIconButton(
                            icon = if (allSelected) Icons.Filled.Deselect else Icons.Filled.SelectAll,
                            contentDescription = if (allSelected) {
                                stringResource(Res.string.common_deselect_all)
                            } else {
                                stringResource(Res.string.common_select_all)
                            },
                            onClick = {
                                if (allSelected) viewModel.clearSelection() else viewModel.selectAll()
                            }
                        )
                        ArzhivaGlassIconButton(
                            icon = Icons.Filled.RestoreFromTrash,
                            contentDescription = stringResource(Res.string.common_restore),
                            tone = ArzhivaTone.TEAL,
                            onClick = viewModel::restoreSelected
                        )
                        ArzhivaGlassIconButton(
                            icon = Icons.Filled.DeleteForever,
                            contentDescription = stringResource(Res.string.common_delete_forever),
                            tone = ArzhivaTone.DANGER,
                            onClick = { confirmDeleteSelected = true }
                        )
                    } else if (state.items.isNotEmpty() && !showMobileDock) {
                        ArzhivaGlassIconButton(
                            icon = Icons.Filled.DeleteForever,
                            contentDescription = stringResource(Res.string.trash_empty_trash_action),
                            tone = ArzhivaTone.DANGER,
                            onClick = { confirmEmpty = true }
                        )
                    }
                }
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                when {
                    state.loading -> {
                        ArzhivaResponsiveContainer(maxWidth = ArzhivaSpacing.MaxContentWidth) {
                            ArzhivaSkeletonList(
                                rows = 6,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 16.dp)
                            )
                        }
                    }

                    state.items.isEmpty() -> {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 20.dp)
                                .windowInsetsPadding(safeBottom),
                            contentAlignment = Alignment.Center
                        ) {
                            ArzhivaResponsiveContainer(
                                maxWidth = 540.dp,
                                contentAlignment = Alignment.Center
                            ) {
                                ArzhivaEmptyState(
                                    icon = Icons.Outlined.Delete,
                                    title = stringResource(Res.string.trash_empty),
                                    description = retentionHint
                                )
                            }
                        }
                    }

                    else -> {
                        ArzhivaResponsiveContainer(
                            maxWidth = ArzhivaSpacing.MaxContentWidth,
                            modifier = Modifier.fillMaxSize()
                        ) {
                            LazyColumn(
                                state = listState,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .keyboardCollection(keyboard, state.rows.size, shortcuts)
                                    .then(dragSelect),
                                contentPadding = PaddingValues(
                                    start = 16.dp,
                                    end = 16.dp,
                                    top = 14.dp,
                                    bottom = bottomClearance
                                ),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                itemsIndexed(
                                    state.rows,
                                    key = { _, row -> row.key }
                                ) { index, row ->
                                    val item = row.item
                                    val selected = row.selectable && item.id in state.selection
                                    val expandLabel = stringResource(Res.string.common_expand)
                                    val collapseLabel = stringResource(Res.string.common_collapse)
                                    val rowShape = RoundedCornerShape(ArzhivaSpacing.RadiusCard)

                                    ArzhivaGlassSurface(
                                        variant = if (selected) ArzhivaGlassVariant.TINTED else ArzhivaGlassVariant.SOLID,
                                        shape = rowShape,
                                        accentBorder = selected,
                                        modifier = Modifier
                                            .keyboardCollectionItem(keyboard, index)
                                            .animateItem()
                                            .fillMaxWidth()
                                            .padding(start = (row.depth * 18).dp)
                                            .clip(rowShape)
                                            .semantics {
                                                if (selected) this.selected = true
                                                if (row.expandable) {
                                                    if (row.expanded) {
                                                        collapse(collapseLabel) {
                                                            viewModel.toggleExpanded(item.id)
                                                            true
                                                        }
                                                    } else {
                                                        expand(expandLabel) {
                                                            viewModel.toggleExpanded(item.id)
                                                            true
                                                        }
                                                    }
                                                }
                                            }
                                            .combinedClickable(
                                                onClick = {
                                                    when {
                                                        state.selectionMode && row.selectable ->
                                                            viewModel.toggleSelection(item.id)
                                                        row.expandable ->
                                                            viewModel.toggleExpanded(item.id)
                                                    }
                                                },
                                                onLongClickLabel = if (row.selectable) {
                                                    stringResource(Res.string.common_select)
                                                } else {
                                                    null
                                                },
                                                onLongClick = {
                                                    if (row.selectable) viewModel.toggleSelection(item.id)
                                                }
                                            )
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 14.dp, vertical = 12.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            when (item) {
                                                is TrashItem.File -> FileThumbnail(
                                                    file = item.file,
                                                    contentDescription = null,
                                                    modifier = Modifier
                                                        .size(44.dp)
                                                        .clip(RoundedCornerShape(10.dp))
                                                )

                                                is TrashItem.Folder -> Box(
                                                    modifier = Modifier
                                                        .size(44.dp)
                                                        .clip(RoundedCornerShape(10.dp))
                                                        .background(palette.accentSubtle)
                                                        .border(
                                                            1.dp,
                                                            palette.accentPrimary.copy(alpha = 0.35f),
                                                            RoundedCornerShape(10.dp)
                                                        ),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Filled.Folder,
                                                        contentDescription = null,
                                                        tint = palette.accentPrimary
                                                    )
                                                }
                                            }
                                            Spacer(Modifier.width(14.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = item.name,
                                                    style = MaterialTheme.typography.bodyLarge,
                                                    color = palette.inkPrimary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = if (row.depth == 0) {
                                                        stringResource(
                                                            Res.string.trash_trashed_at,
                                                            Formatters.dateTime(item.trashedAt)
                                                        )
                                                    } else {
                                                        stringResource(Res.string.trash_restores_with_folder)
                                                    },
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = palette.inkSecondary
                                                )
                                            }
                                            if (row.expandable) {
                                                ArzhivaGlassIconButton(
                                                    icon = if (row.expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                                                    contentDescription = if (row.expanded) collapseLabel else expandLabel,
                                                    onClick = { viewModel.toggleExpanded(item.id) },
                                                    modifier = Modifier.focusProperties { canFocus = false }
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Snackbar Host anchored above bottom dock / safe area
        BottomBarSnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .windowInsetsPadding(safeBottom)
                .padding(bottom = bottomClearance)
        )

        // Mobile Thumb-Zone Floating Selection Dock
        AnimatedVisibility(
            visible = showMobileDock,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .windowInsetsPadding(safeBottom)
                .padding(bottom = LocalBottomBarInset.current + 12.dp, start = 16.dp, end = 16.dp),
            enter = slideInVertically(ArzhivaMotion.slideOffsetTween()) { it } + fadeIn(),
            exit = slideOutVertically(ArzhivaMotion.slideOffsetTween()) { it } + fadeOut()
        ) {
            ArzhivaGlassSurface(
                variant = ArzhivaGlassVariant.CHROME,
                shape = CircleShape,
                accentBorder = true,
                shadowElevation = 20.dp
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    ArzhivaGlassIconButton(
                        icon = Icons.Filled.Close,
                        contentDescription = stringResource(Res.string.common_clear_selection),
                        onClick = viewModel::clearSelection
                    )
                    Text(
                        text = "${state.selection.size}",
                        style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                        color = palette.accentPrimary,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                    ArzhivaGlassIconButton(
                        icon = if (allSelected) Icons.Filled.Deselect else Icons.Filled.SelectAll,
                        contentDescription = if (allSelected) {
                            stringResource(Res.string.common_deselect_all)
                        } else {
                            stringResource(Res.string.common_select_all)
                        },
                        onClick = { if (allSelected) viewModel.clearSelection() else viewModel.selectAll() }
                    )
                    ArzhivaGlassIconButton(
                        icon = Icons.Filled.RestoreFromTrash,
                        contentDescription = stringResource(Res.string.common_restore),
                        tone = ArzhivaTone.TEAL,
                        onClick = viewModel::restoreSelected
                    )
                    ArzhivaGlassIconButton(
                        icon = Icons.Filled.DeleteForever,
                        contentDescription = stringResource(Res.string.common_delete_forever),
                        tone = ArzhivaTone.DANGER,
                        onClick = { confirmDeleteSelected = true }
                    )
                }
            }
        }
    }

    state.working?.let { message ->
        BlockingProgressDialog(message = message.resolve())
    }

    if (confirmEmpty) {
        ConfirmDialog(
            title = stringResource(Res.string.trash_empty_trash_title),
            message = stringResource(Res.string.trash_items_permanently_deleted_device),
            confirmLabel = stringResource(Res.string.trash_empty_trash_action),
            destructive = true,
            onConfirm = {
                confirmEmpty = false
                viewModel.emptyTrash()
            },
            onDismiss = { confirmEmpty = false }
        )
    }

    if (confirmDeleteSelected) {
        ConfirmDialog(
            title = stringResource(Res.string.trash_delete_permanently),
            message = stringResource(
                Res.string.trash_delete_selected_message,
                state.selection.size
            ),
            confirmLabel = stringResource(Res.string.common_delete_forever),
            destructive = true,
            onConfirm = {
                confirmDeleteSelected = false
                viewModel.deleteSelectedForever()
            },
            onDismiss = { confirmDeleteSelected = false }
        )
    }
}
