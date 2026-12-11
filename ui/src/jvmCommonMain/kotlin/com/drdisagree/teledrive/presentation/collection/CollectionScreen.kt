package com.drdisagree.teledrive.presentation.collection

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import com.drdisagree.teledrive.presentation.designsystem.icons.ArzhivaIcons as Icons
import com.drdisagree.teledrive.presentation.designsystem.icons.filled.Close
import com.drdisagree.teledrive.presentation.designsystem.icons.filled.CloudDownload
import com.drdisagree.teledrive.presentation.designsystem.icons.filled.Delete
import com.drdisagree.teledrive.presentation.designsystem.icons.filled.Deselect
import com.drdisagree.teledrive.presentation.designsystem.icons.filled.RemoveCircleOutline
import com.drdisagree.teledrive.presentation.designsystem.icons.filled.SelectAll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.paging.compose.collectAsLazyPagingItems
import androidx.paging.compose.itemKey
import com.drdisagree.teledrive.presentation.common.AppBackHandler
import com.drdisagree.teledrive.presentation.common.isInitialLoad
import com.drdisagree.teledrive.presentation.components.collection.CollectionShortcuts
import com.drdisagree.teledrive.presentation.components.dialog.ConfirmDialog
import com.drdisagree.teledrive.presentation.components.file.FileListItem
import com.drdisagree.teledrive.presentation.components.file.FolderRow
import com.drdisagree.teledrive.presentation.components.collection.keyboardCollection
import com.drdisagree.teledrive.presentation.components.collection.keyboardCollectionItem
import com.drdisagree.teledrive.presentation.components.pointer.rememberDragSelect
import com.drdisagree.teledrive.presentation.components.collection.rememberKeyboardCollection
import com.drdisagree.teledrive.presentation.designsystem.LocalArzhivaPalette
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaAmbientCanvas
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaEmptyState
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaGlassIconButton
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaGlassSurface
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaGlassVariant
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaMotion
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaResponsiveContainer
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaSkeletonList
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaSpacing
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaTone
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaTopBar
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaViewportClass
import com.drdisagree.teledrive.presentation.designsystem.arzhivaBackdropBlur
import com.drdisagree.teledrive.presentation.designsystem.rememberArzhivaViewportClass
import com.drdisagree.teledrive.presentation.navigation.LocalBottomBarInset
import com.drdisagree.teledrive.presentation.preview.PreviewSequence
import com.drdisagree.teledrive.resources.Res
import com.drdisagree.teledrive.resources.collection_empty_title
import com.drdisagree.teledrive.resources.collection_offline_download_missing
import com.drdisagree.teledrive.resources.collection_remove_from
import com.drdisagree.teledrive.resources.common_back
import com.drdisagree.teledrive.resources.common_clear_selection
import com.drdisagree.teledrive.resources.common_confirm_trash_count_title
import com.drdisagree.teledrive.resources.common_deselect_all
import com.drdisagree.teledrive.resources.common_move_trash
import com.drdisagree.teledrive.resources.common_restore_trash_emptied
import com.drdisagree.teledrive.resources.common_select_all
import com.drdisagree.teledrive.resources.common_selection_count
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun CollectionScreen(
    onBack: () -> Unit,
    onOpenFile: (String, PreviewSequence) -> Unit,
    onOpenFolder: (String) -> Unit,
    viewModel: CollectionViewModel = koinViewModel()
) {
    val palette = LocalArzhivaPalette.current
    val viewport = rememberArzhivaViewportClass()
    val files = viewModel.files.collectAsLazyPagingItems()
    val folders by viewModel.folders.collectAsStateWithLifecycle()
    val selection by viewModel.selection.collectAsStateWithLifecycle()
    val folderSelection by viewModel.folderSelection.collectAsStateWithLifecycle()
    val selectionMode = selection.isNotEmpty() || folderSelection.isNotEmpty()
    val selectionCount = selection.size + folderSelection.size
    val allSelected by viewModel.allSelected.collectAsStateWithLifecycle()
    val downloads by viewModel.downloads.collectAsStateWithLifecycle()
    val missingCount by viewModel.missingCount.collectAsStateWithLifecycle()
    val offline = viewModel.type == CollectionType.AVAILABLE_OFFLINE
    var confirmTrash by remember { mutableStateOf(false) }

    AppBackHandler(enabled = selectionMode) { viewModel.clearSelection() }

    val listState = rememberLazyListState()
    val safeBottom = WindowInsets.navigationBars.union(
        WindowInsets.displayCutout.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal)
    )
    val showMobileDock = selectionMode && viewport == ArzhivaViewportClass.COMPACT
    val bottomClearance = LocalBottomBarInset.current + if (showMobileDock) 84.dp else 16.dp

    ArzhivaAmbientCanvas(
        modifier = Modifier
            .fillMaxSize()
            .arzhivaBackdropBlur(active = confirmTrash)
    ) {

        Column(modifier = Modifier.fillMaxSize()) {
            ArzhivaTopBar(
                title = if (selectionMode && !showMobileDock) {
                    stringResource(Res.string.common_selection_count, selectionCount)
                } else {
                    stringResource(viewModel.type.titleRes)
                },
                subtitle = if (!selectionMode || showMobileDock) {
                    stringResource(viewModel.type.subtitleRes)
                } else {
                    null
                },
                onBack = {
                    if (selectionMode && !showMobileDock) viewModel.clearSelection() else onBack()
                },
                backContentDescription = if (selectionMode && !showMobileDock) {
                    stringResource(Res.string.common_clear_selection)
                } else {
                    stringResource(Res.string.common_back)
                },
                actions = {
                    AnimatedVisibility(
                        visible = !selectionMode && missingCount > 0,
                        enter = fadeIn() + scaleIn(),
                        exit = fadeOut() + scaleOut()
                    ) {
                        ArzhivaGlassIconButton(
                            icon = Icons.Filled.CloudDownload,
                            contentDescription = stringResource(
                                Res.string.collection_offline_download_missing
                            ),
                            tone = ArzhivaTone.TEAL,
                            onClick = viewModel::downloadMissing
                        )
                    }
                    if (selectionMode && !showMobileDock) {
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
                            icon = Icons.Filled.RemoveCircleOutline,
                            contentDescription = stringResource(
                                Res.string.collection_remove_from,
                                stringResource(viewModel.type.titleRes)
                            ),
                            onClick = viewModel::removeFromCollection
                        )
                        ArzhivaGlassIconButton(
                            icon = Icons.Filled.Delete,
                            contentDescription = stringResource(Res.string.common_move_trash),
                            tone = ArzhivaTone.DANGER,
                            onClick = { confirmTrash = true }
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
                    files.isInitialLoad -> {
                        ArzhivaResponsiveContainer(maxWidth = ArzhivaSpacing.MaxContentWidth) {
                            ArzhivaSkeletonList(
                                rows = 6,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 16.dp)
                            )
                        }
                    }

                    files.itemCount == 0 && folders.isEmpty() -> {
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
                                    icon = viewModel.type.icon,
                                    title = stringResource(
                                        Res.string.collection_empty_title,
                                        stringResource(viewModel.type.titleRes).lowercase()
                                    ),
                                    description = stringResource(viewModel.type.emptyMessageRes)
                                )
                            }
                        }
                    }

                    else -> {
                        val dragSelect = rememberDragSelect(
                            listState = listState,
                            onStart = viewModel::startRangeSelection,
                            onRange = { range ->
                                val folderIds = mutableListOf<String>()
                                val fileIds = mutableListOf<String>()
                                for (index in range) {
                                    if (index < folders.size) {
                                        folderIds += folders[index].id
                                    } else {
                                        val fileIndex = index - folders.size
                                        if (fileIndex < files.itemCount) {
                                            files.peek(fileIndex)?.let { fileIds += it.id }
                                        }
                                    }
                                }
                                viewModel.extendRangeSelection(fileIds, folderIds)
                            },
                            onEnd = viewModel::endRangeSelection
                        )
                        val keyboard = rememberKeyboardCollection(listState)
                        val toggleAt: (Int) -> Unit = { index ->
                            if (index < folders.size) {
                                viewModel.toggleFolderSelection(folders[index].id)
                            } else {
                                files.peek(index - folders.size)?.let { viewModel.toggleSelection(it.id) }
                            }
                        }
                        val shortcuts = CollectionShortcuts(
                            onToggleSelect = toggleAt,
                            onSelectAll = viewModel::selectAll,
                            onDelete = { index ->
                                if (!selectionMode) toggleAt(index)
                                confirmTrash = true
                            },
                            onBack = onBack,
                            onClear = if (selectionMode) viewModel::clearSelection else null
                        )

                        ArzhivaResponsiveContainer(
                            maxWidth = ArzhivaSpacing.MaxContentWidth,
                            modifier = Modifier.fillMaxSize()
                        ) {
                            LazyColumn(
                                state = listState,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .keyboardCollection(keyboard, folders.size + files.itemCount, shortcuts)
                                    .then(dragSelect),
                                contentPadding = PaddingValues(
                                    start = 16.dp,
                                    end = 16.dp,
                                    top = 14.dp,
                                    bottom = bottomClearance
                                ),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                itemsIndexed(folders, key = { _, it -> "folder-${it.id}" }) { index, folder ->
                                    FolderRow(
                                        folder = folder,
                                        selected = folder.id in folderSelection,
                                        showFavorite = viewModel.type != CollectionType.FAVORITES,
                                        showAvailableOffline = !offline,
                                        onClick = {
                                            if (selectionMode) viewModel.toggleFolderSelection(folder.id)
                                            else onOpenFolder(folder.id)
                                        },
                                        onLongClick = { viewModel.toggleFolderSelection(folder.id) },
                                        modifier = Modifier
                                            .keyboardCollectionItem(keyboard, index)
                                            .animateItem()
                                    )
                                }
                                items(
                                    count = files.itemCount,
                                    key = files.itemKey { it.id }
                                ) { index ->
                                    val file = files[index] ?: return@items
                                    FileListItem(
                                        file = file,
                                        selected = file.id in selection,
                                        selectionMode = selectionMode,
                                        onClick = {
                                            if (selectionMode) viewModel.toggleSelection(file.id)
                                            else onOpenFile(file.id, viewModel.previewSequence)
                                        },
                                        onLongClick = { viewModel.toggleSelection(file.id) },
                                        showFavorite = viewModel.type != CollectionType.FAVORITES,
                                        showAvailableOffline = !offline,
                                        status = if (offline) {
                                            {
                                                OfflineFileStatus(
                                                    onDevice = file.hasLocalCopy,
                                                    downloading = file.id in downloads,
                                                    progress = downloads[file.id]
                                                )
                                            }
                                        } else {
                                            null
                                        },
                                        modifier = Modifier
                                            .keyboardCollectionItem(keyboard, folders.size + index)
                                            .animateItem()
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Mobile Thumb-Zone Floating Capsule Dock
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
                        text = "$selectionCount",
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
                        icon = Icons.Filled.RemoveCircleOutline,
                        contentDescription = stringResource(
                            Res.string.collection_remove_from,
                            stringResource(viewModel.type.titleRes)
                        ),
                        onClick = viewModel::removeFromCollection
                    )
                    ArzhivaGlassIconButton(
                        icon = Icons.Filled.Delete,
                        contentDescription = stringResource(Res.string.common_move_trash),
                        tone = ArzhivaTone.DANGER,
                        onClick = { confirmTrash = true }
                    )
                }
            }
        }
    }

    if (confirmTrash) {
        ConfirmDialog(
            title = stringResource(Res.string.common_confirm_trash_count_title, selectionCount),
            message = stringResource(Res.string.common_restore_trash_emptied),
            confirmLabel = stringResource(Res.string.common_move_trash),
            destructive = true,
            onConfirm = {
                confirmTrash = false
                viewModel.trashSelected()
            },
            onDismiss = { confirmTrash = false }
        )
    }
}
