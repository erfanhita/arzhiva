package com.arzhiva.presentation.files

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import com.arzhiva.presentation.designsystem.LocalArzhivaPalette
import com.arzhiva.presentation.designsystem.desktopHorizontalLazyWheel
import com.arzhiva.presentation.designsystem.desktopHorizontalScroll
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import com.arzhiva.presentation.designsystem.icons.ArzhivaIcons as Icons
import com.arzhiva.presentation.designsystem.icons.automirrored.filled.KeyboardArrowRight
import com.arzhiva.presentation.designsystem.icons.filled.CreateNewFolder
import com.arzhiva.presentation.designsystem.icons.filled.DriveFolderUpload
import com.arzhiva.presentation.designsystem.icons.filled.EditNote
import com.arzhiva.presentation.designsystem.icons.filled.Movie
import com.arzhiva.presentation.designsystem.icons.filled.Upload
import com.arzhiva.presentation.designsystem.icons.outlined.Archive
import com.arzhiva.presentation.designsystem.icons.outlined.AudioFile
import com.arzhiva.presentation.designsystem.icons.outlined.Description
import com.arzhiva.presentation.designsystem.icons.outlined.Folder
import com.arzhiva.presentation.designsystem.icons.outlined.FolderOpen
import com.arzhiva.presentation.designsystem.icons.outlined.Image
import com.arzhiva.presentation.designsystem.icons.outlined.PhotoLibrary
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.paging.compose.LazyPagingItems
import androidx.paging.compose.itemKey
import com.arzhiva.domain.model.DriveFile
import com.arzhiva.domain.model.DriveFolder
import com.arzhiva.domain.model.ViewMode
import com.arzhiva.presentation.common.add
import com.arzhiva.presentation.common.resolve
import com.arzhiva.presentation.components.collection.CollectionShortcuts
import com.arzhiva.presentation.components.scroll.FastScroller
import com.arzhiva.presentation.components.scroll.FastScrollerGutter
import com.arzhiva.presentation.components.file.FileGridItem
import com.arzhiva.presentation.components.file.FileListItem
import com.arzhiva.presentation.components.menu.ActionMenu
import com.arzhiva.presentation.components.menu.MenuAction
import com.arzhiva.presentation.components.pointer.FocusRingHost
import com.arzhiva.presentation.components.file.FolderGridItem
import com.arzhiva.presentation.components.dialog.FolderPickerDialog
import com.arzhiva.presentation.components.file.FolderRow
import com.arzhiva.presentation.components.scroll.LazyIndexLocator
import com.arzhiva.presentation.components.collection.keyboardCollection
import com.arzhiva.presentation.components.collection.keyboardCollectionItem
import com.arzhiva.presentation.components.collection.pinchZoom
import com.arzhiva.presentation.components.pointer.pointerBackground
import com.arzhiva.presentation.components.pointer.rememberDragSelect
import com.arzhiva.presentation.components.collection.rememberKeyboardCollection
import com.arzhiva.presentation.components.pointer.rememberPointerItems
import com.arzhiva.presentation.components.skeleton.GridItemSkeleton
import com.arzhiva.presentation.components.skeleton.ListItemSkeleton
import com.arzhiva.presentation.components.skeleton.rememberShimmerBrush
import com.arzhiva.presentation.designsystem.LocalArzhivaPalette
import com.arzhiva.presentation.designsystem.ArzhivaFilterChip
import com.arzhiva.presentation.platform.system.LocalPlatformCapabilities
import com.arzhiva.presentation.preview.PreviewSequence
import com.arzhiva.resources.Res
import com.arzhiva.resources.files_add_files
import com.arzhiva.resources.files_add_folder
import com.arzhiva.resources.files_new_folder
import com.arzhiva.resources.nav_files
import com.arzhiva.resources.note_new
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun AddActionsDropdown(
    expanded: Boolean,
    onDismiss: () -> Unit,
    onUploadFiles: () -> Unit,
    onUploadFolder: () -> Unit,
    onNewFolder: () -> Unit,
    onNewNote: () -> Unit
) {
    ActionMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        actions = listOf(
            MenuAction(
                label = stringResource(Res.string.files_add_files),
                icon = Icons.Filled.Upload,
                emphasized = true,
                onClick = onUploadFiles
            ),
            MenuAction(
                label = stringResource(Res.string.files_add_folder),
                icon = Icons.Filled.DriveFolderUpload,
                emphasized = true,
                onClick = onUploadFolder
            ),
            MenuAction(
                label = stringResource(Res.string.files_new_folder),
                icon = Icons.Filled.CreateNewFolder,
                onClick = onNewFolder
            ),
            MenuAction(
                label = stringResource(Res.string.note_new),
                icon = Icons.Filled.EditNote,
                onClick = onNewNote
            )
        )
    )
}

@Composable
internal fun Breadcrumbs(
    crumbs: List<FolderCrumb>,
    onOpen: (String?) -> Unit
) {
    var showCollapsed by remember { mutableStateOf(false) }
    val inlineCount = INLINE_CRUMBS.coerceAtMost(crumbs.size)
    val collapsed = crumbs.dropLast(inlineCount)
    val inline = crumbs.takeLast(inlineCount)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (collapsed.isNotEmpty()) {
            Box {
                CrumbLabel(text = "…", current = false, onClick = { showCollapsed = true })
                DropdownMenu(expanded = showCollapsed, onDismissRequest = { showCollapsed = false }) {
                    FocusRingHost {
                        collapsed.forEach { crumb ->
                            DropdownMenuItem(
                                text = { Text(crumb.name.resolve()) },
                                onClick = {
                                    showCollapsed = false
                                    onOpen(crumb.id)
                                }
                            )
                        }
                    }
                }
            }
            CrumbSeparator()
        }
        inline.forEachIndexed { index, crumb ->
            if (index > 0) CrumbSeparator()
            CrumbLabel(
                text = crumb.name.resolve(),
                current = index == inline.lastIndex,
                onClick = { if (index != inline.lastIndex) onOpen(crumb.id) }
            )
        }
    }
}

@Composable
private fun CrumbLabel(text: String, current: Boolean, onClick: () -> Unit) {
    val palette = LocalArzhivaPalette.current
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge.copy(
            fontWeight = if (current) FontWeight.SemiBold else FontWeight.Medium
        ),
        color = if (current) palette.accentPrimary else palette.inkSecondary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable(enabled = !current, role = Role.Tab, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 4.dp)
    )
}

@Composable
private fun CrumbSeparator() {
    Icon(
        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
        contentDescription = null,
        tint = LocalArzhivaPalette.current.inkTertiary,
        modifier = Modifier.size(16.dp)
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun FilesContent(
    onContextMenu: (Offset, Boolean) -> Unit,
    onBackgroundMenu: (Offset) -> Unit,
    highlightedFileId: String?,
    gridState: LazyGridState,
    state: FilesUiState,
    columns: Int,
    files: LazyPagingItems<DriveFile>,
    padding: PaddingValues,
    onOpenFolder: (String) -> Unit,
    onOpenFile: (String, PreviewSequence) -> Unit,
    onRequestTrash: () -> Unit,
    onBack: (() -> Unit)?,
    viewModel: FilesViewModel
) {
    val keyboard = rememberKeyboardCollection(gridState, columns)
    val itemCount = state.folders.size + files.itemCount
    val toggleAt: (Int) -> Unit = { index ->
        if (index < state.folders.size) {
            viewModel.toggleFolderSelection(state.folders[index].id)
        } else {
            files.peek(index - state.folders.size)?.let { viewModel.toggleSelection(it.id) }
        }
    }
    val selectIfNone: (Int) -> Unit = { index -> if (!state.selectionMode) toggleAt(index) }
    val pointer = LocalPlatformCapabilities.current.usesPointerSelection
    val openAt: (Int) -> Unit = { index ->
        if (index < state.folders.size) {
            onOpenFolder(state.folders[index].id)
        } else {
            files.peek(index - state.folders.size)?.let { file ->
                onOpenFile(
                    file.id,
                    PreviewSequence(
                        folderId = state.folderId,
                        filterByFolder = !(state.folderId == null && state.activeFilter.isCategoryScoped),
                        categories = state.activeFilter.categories,
                        sortField = state.sortField,
                        sortDirection = state.sortDirection
                    )
                )
            }
        }
    }
    val selectedAt: (Int) -> Boolean = { index ->
        if (index < state.folders.size) {
            state.folders[index].id in state.folderSelection
        } else {
            files.peek(index - state.folders.size)?.id in state.selection
        }
    }
    val selectOnlyAt: (Int, Boolean) -> Unit = { index, byClick ->
        if (index < state.folders.size) {
            viewModel.selectOnly(null, state.folders[index].id, byClick)
        } else {
            files.peek(index - state.folders.size)?.let {
                viewModel.selectOnly(it.id, null, byClick)
            }
        }
    }
    val locator = remember { LazyIndexLocator() }
    val clickSelection by viewModel.clickSelection.collectAsStateWithLifecycle()
    val pointerItems = rememberPointerItems(
        resetKey = state.folderId,
        selectionActive = state.selectionMode,
        itemCount = itemCount,
        clickSelection = clickSelection,
        isSelected = selectedAt,
        selectOnly = selectOnlyAt,
        toggle = toggleAt,
        selectRange = { range ->
            val folderIds = mutableListOf<String>()
            val fileIds = mutableListOf<String>()
            for (position in range) {
                if (position < state.folders.size) {
                    folderIds += state.folders[position].id
                } else {
                    files.peek(position - state.folders.size)?.let { fileIds += it.id }
                }
            }
            viewModel.selectRange(fileIds, folderIds)
        },
        open = openAt,
        isSelectable = { it < state.folders.size + files.itemCount },
        indexAt = { locator.indexAt(gridState, it) },
        onContextMenu = onContextMenu
    )
    val pointerItem = pointerItems.item
    val ticks = !pointerItems.clickSelection
    val shortcuts = CollectionShortcuts(
        onToggleSelect = toggleAt,
        onSelectAll = viewModel::selectAll,
        onDelete = { index ->
            selectIfNone(index)
            onRequestTrash()
        },
        onRename = { index ->
            if (index < state.folders.size) {
                viewModel.requestRename(null, state.folders[index].id)
            } else {
                files.peek(index - state.folders.size)?.let { viewModel.requestRename(it.id, null) }
            }
        },
        onCut = { index ->
            selectIfNone(index)
            viewModel.cutSelected()
        },
        onPaste = viewModel::paste,
        onBack = onBack,
        onClear = if (state.selectionMode) viewModel::clearSelection else null
    )
    val dragSelect = rememberDragSelect(
        gridState = gridState,
        onStart = viewModel::startRangeSelection,
        onRange = { range ->
            val folderIds = mutableListOf<String>()
            val fileIds = mutableListOf<String>()
            for (index in range) {
                if (index < state.folders.size) {
                    folderIds += state.folders[index].id
                } else {
                    val fileIndex = index - state.folders.size
                    if (fileIndex < files.itemCount) {
                        files.peek(fileIndex)?.let { fileIds += it.id }
                    }
                }
            }
            viewModel.extendRangeSelection(fileIds, folderIds)
        },
        onEnd = viewModel::endRangeSelection
    )

    Box(modifier = Modifier.fillMaxSize()) {
        LazyVerticalGrid(
            state = gridState,
            columns = GridCells.Fixed(columns),
            modifier = Modifier
                .fillMaxSize()
                .keyboardCollection(
                    keyboard,
                    itemCount,
                    shortcuts,
                    label = stringResource(Res.string.nav_files)
                )
                .pinchZoom(onZoomIn = viewModel::zoomIn, onZoomOut = viewModel::zoomOut)
                .then(if (pointer) locator.modifier else dragSelect)
                .pointerBackground(
                    enabled = pointer,
                    onClick = viewModel::clearSelection,
                    onContextMenu = onBackgroundMenu,
                    onBack = onBack
                ),
            contentPadding = padding.add(
                horizontal = 16.dp,
                top = 10.dp,
                bottom = 84.dp,
                end = if (pointer) FastScrollerGutter - 8.dp else 0.dp
            ),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(
                count = state.folders.size,
                key = { "folder-${state.folders[it].id}" },
                span = {
                    if (state.viewMode == ViewMode.GRID) GridItemSpan(1)
                    else GridItemSpan(maxLineSpan)
                }
            ) { index ->
                val folder = state.folders[index]
                val folderSelected = folder.id in state.folderSelection
                if (state.viewMode == ViewMode.GRID) {
                    FolderGridItem(
                        folder = folder,
                        selected = folderSelected,
                        checked = folderSelected && ticks,
                        onClick = {
                            if (state.selectionMode && !pointer) {
                                viewModel.toggleFolderSelection(folder.id)
                            } else {
                                onOpenFolder(folder.id)
                            }
                        },
                        onLongClick = { viewModel.toggleFolderSelection(folder.id) },
                        modifier = Modifier
                            .then(pointerItem(index))
                            .keyboardCollectionItem(keyboard, index)
                            .animateItem()
                    )
                } else {
                    FolderRow(
                        folder = folder,
                        selected = folderSelected,
                        checked = folderSelected && ticks,
                        onClick = {
                            if (state.selectionMode && !pointer) {
                                viewModel.toggleFolderSelection(folder.id)
                            } else {
                                onOpenFolder(folder.id)
                            }
                        },
                        onLongClick = { viewModel.toggleFolderSelection(folder.id) },
                        modifier = Modifier
                            .then(pointerItem(index))
                            .keyboardCollectionItem(keyboard, index)
                            .animateItem()
                    )
                }
            }

            items(
                count = files.itemCount,
                key = files.itemKey { "file-${it.id}" }
            ) { index ->
                val file = files[index]
                if (file == null) {
                    if (state.viewMode == ViewMode.GRID) GridItemSkeleton(rememberShimmerBrush())
                    else ListItemSkeleton(rememberShimmerBrush())
                    return@items
                }
                val selected = file.id in state.selection
                val highlighted = file.id == highlightedFileId
                if (state.viewMode == ViewMode.GRID) {
                    FileGridItem(
                        file = file,
                        selected = selected,
                        checked = selected && ticks,
                        onClick = {
                            if (state.selectionMode && !pointer) viewModel.toggleSelection(file.id)
                            else onOpenFile(
                                file.id,
                                PreviewSequence(
                                    folderId = state.folderId,
                                    filterByFolder = !(state.folderId == null && state.activeFilter.isCategoryScoped),
                                    categories = state.activeFilter.categories,
                                    sortField = state.sortField,
                                    sortDirection = state.sortDirection
                                )
                            )
                        },
                        onLongClick = { viewModel.toggleSelection(file.id) },
                        modifier = Modifier
                            .then(pointerItem(state.folders.size + index))
                            .keyboardCollectionItem(keyboard, state.folders.size + index)
                            .animateItem()
                            .focusHighlight(highlighted)
                    )
                } else {
                    FileListItem(
                        file = file,
                        selected = selected,
                        checked = selected && ticks,
                        selectionMode = state.selectionMode,
                        onClick = {
                            if (state.selectionMode && !pointer) viewModel.toggleSelection(file.id)
                            else onOpenFile(
                                file.id,
                                PreviewSequence(
                                    folderId = state.folderId,
                                    filterByFolder = !(state.folderId == null && state.activeFilter.isCategoryScoped),
                                    categories = state.activeFilter.categories,
                                    sortField = state.sortField,
                                    sortDirection = state.sortDirection
                                )
                            )
                        },
                        onLongClick = { viewModel.toggleSelection(file.id) },
                        modifier = Modifier
                            .then(pointerItem(state.folders.size + index))
                            .keyboardCollectionItem(keyboard, state.folders.size + index)
                            .animateItem()
                            .focusHighlight(highlighted)
                    )
                }
            }
        }
        FastScroller(
            state = gridState,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(
                    top = padding.calculateTopPadding() + 12.dp,
                    bottom = padding.calculateBottomPadding() + 16.dp
                )
        )
    }
}

@Composable
internal fun FolderPickerHost(
    title: String,
    confirmLabel: String,
    loadChildren: suspend (String?) -> List<DriveFolder>,
    createFolder: suspend (String?, String) -> Boolean,
    onConfirm: (String?) -> Unit,
    onDismiss: () -> Unit,
    excludedFolderIds: Set<String> = emptySet()
) {
    val childrenCache = remember { mutableStateMapOf<String, List<DriveFolder>>() }
    val namesCache = remember { mutableStateMapOf<String, String>() }
    val parentsCache = remember { mutableStateMapOf<String, String?>() }
    var requestedLevel by remember { mutableStateOf<String?>(ROOT_KEY) }
    var reloadToken by remember { mutableIntStateOf(0) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(requestedLevel, reloadToken) {
        val level = requestedLevel ?: return@LaunchedEffect
        val parentId = level.takeIf { it != ROOT_KEY }
        val folders = loadChildren(parentId)
        childrenCache[level] = folders
        folders.forEach { folder ->
            namesCache[folder.id] = folder.name
            parentsCache[folder.id] = parentId
        }
    }

    FolderPickerDialog(
        title = title,
        confirmLabel = confirmLabel,
        childrenOf = { parentId ->
            val key = parentId ?: ROOT_KEY
            childrenCache[key] ?: run {
                requestedLevel = key
                emptyList()
            }
        },
        nameOf = { namesCache[it].orEmpty() },
        parentOf = { parentsCache[it] },
        excludedFolderIds = excludedFolderIds,
        onCreateFolder = { parentId, name ->
            scope.launch {
                if (createFolder(parentId, name)) {
                    childrenCache.remove(parentId ?: ROOT_KEY)
                    requestedLevel = parentId ?: ROOT_KEY
                    reloadToken++
                }
            }
        },
        onConfirm = onConfirm,
        onDismiss = onDismiss
    )
}

@Composable
private fun Modifier.focusHighlight(active: Boolean): Modifier {
    val alpha by animateFloatAsState(
        targetValue = if (active) FOCUS_TINT_ALPHA else 0f,
        label = "focusHighlight"
    )
    val tint = LocalArzhivaPalette.current.accentPrimary
    return drawWithContent {
        drawContent()
        if (alpha <= 0f) return@drawWithContent
        val corners = CornerRadius(FOCUS_TINT_RADIUS.toPx())
        drawRoundRect(color = tint, alpha = alpha * FOCUS_FILL_SCALE, cornerRadius = corners)
        drawRoundRect(
            color = tint,
            alpha = alpha,
            cornerRadius = corners,
            style = Stroke(width = FOCUS_OUTLINE_WIDTH.toPx())
        )
    }
}



@Composable
internal fun MyDataFilterStrip(
    selected: MyDataFilter,
    onSelect: (MyDataFilter) -> Unit
) {
    val palette = LocalArzhivaPalette.current
    val listState = rememberLazyListState()
    val filters = remember(selected) {
        if (selected == MyDataFilter.MEDIA) {
            listOf(MyDataFilter.MEDIA) + MyDataFilter.primaryTabs
        } else {
            MyDataFilter.primaryTabs
        }
    }
    LazyRow(
        state = listState,
        modifier = Modifier
            .fillMaxWidth()
            .desktopHorizontalLazyWheel(listState),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        items(filters, key = { it.name }) { filter ->
            val icon = when (filter) {
                MyDataFilter.ALL -> Icons.Outlined.FolderOpen
                MyDataFilter.FOLDERS -> Icons.Outlined.Folder
                MyDataFilter.PHOTOS -> Icons.Outlined.Image
                MyDataFilter.VIDEOS -> Icons.Filled.Movie
                MyDataFilter.MEDIA -> Icons.Outlined.PhotoLibrary
                MyDataFilter.DOCUMENTS -> Icons.Outlined.Description
                MyDataFilter.AUDIO -> Icons.Outlined.AudioFile
                MyDataFilter.ARCHIVES -> Icons.Outlined.Archive
            }
            val accent = if (filter == MyDataFilter.ALL || filter == MyDataFilter.FOLDERS) {
                palette.vaultAmber
            } else {
                palette.accentPrimary
            }
            CategoryFilterPill(
                label = filter.label,
                icon = icon,
                selected = selected == filter,
                accent = accent,
                onClick = { onSelect(filter) }
            )
        }
    }
}
