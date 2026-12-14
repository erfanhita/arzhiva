package com.drdisagree.teledrive.presentation.search

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import com.drdisagree.teledrive.presentation.designsystem.icons.ArzhivaIcons as Icons
import com.drdisagree.teledrive.presentation.designsystem.icons.automirrored.rounded.ArrowBack
import com.drdisagree.teledrive.presentation.designsystem.icons.filled.Close
import com.drdisagree.teledrive.presentation.designsystem.icons.filled.DeleteOutline
import com.drdisagree.teledrive.presentation.designsystem.icons.filled.Download
import com.drdisagree.teledrive.presentation.designsystem.icons.filled.FolderOpen
import com.drdisagree.teledrive.presentation.designsystem.icons.filled.MoreVert
import com.drdisagree.teledrive.presentation.designsystem.icons.filled.OfflinePin
import com.drdisagree.teledrive.presentation.designsystem.icons.filled.SelectAll
import com.drdisagree.teledrive.presentation.designsystem.icons.filled.StarOutline
import com.drdisagree.teledrive.presentation.designsystem.icons.outlined.Search
import com.drdisagree.teledrive.presentation.designsystem.icons.outlined.SearchOff
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.drdisagree.teledrive.domain.model.FileCategory
import com.drdisagree.teledrive.domain.repository.UnifiedSearchHit
import com.drdisagree.teledrive.presentation.common.AppBackHandler
import com.drdisagree.teledrive.presentation.common.Formatters
import com.drdisagree.teledrive.presentation.components.menu.ActionMenu
import com.drdisagree.teledrive.presentation.components.collection.CollectionShortcuts
import com.drdisagree.teledrive.presentation.components.dialog.DeleteChoiceDialog
import com.drdisagree.teledrive.presentation.components.file.FileListItem
import com.drdisagree.teledrive.presentation.components.file.FolderRow
import com.drdisagree.teledrive.presentation.components.scroll.LazyIndexLocator
import com.drdisagree.teledrive.presentation.components.menu.MenuAction
import com.drdisagree.teledrive.presentation.components.pointer.PointerMenu
import com.drdisagree.teledrive.presentation.components.pointer.dpadExit
import com.drdisagree.teledrive.presentation.components.collection.keyboardCollection
import com.drdisagree.teledrive.presentation.components.collection.keyboardCollectionItem
import com.drdisagree.teledrive.presentation.components.file.label
import com.drdisagree.teledrive.presentation.components.pointer.pointerBackground
import com.drdisagree.teledrive.presentation.components.collection.rememberKeyboardCollection
import com.drdisagree.teledrive.presentation.components.pointer.rememberPointerItems
import com.drdisagree.teledrive.presentation.designsystem.LocalArzhivaPalette
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaAmbientCanvas
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaBadgeChip
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaEmptyState
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaFilterChip
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaGlassIconButton
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaGlassSurface
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaGlassVariant
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaMotion
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaResponsiveContainer
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaSearchPill
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaSkeletonList
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaSpacing
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaTone
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaViewportClass
import com.drdisagree.teledrive.presentation.designsystem.rememberArzhivaViewportClass
import com.drdisagree.teledrive.presentation.navigation.LocalBottomBarInset
import com.drdisagree.teledrive.presentation.platform.system.LocalPlatformCapabilities
import com.drdisagree.teledrive.presentation.preview.PreviewSequence
import com.drdisagree.teledrive.resources.Res
import com.drdisagree.teledrive.resources.app_backed_up
import com.drdisagree.teledrive.resources.app_no_results
import com.drdisagree.teledrive.resources.app_not_backed_up
import com.drdisagree.teledrive.resources.app_nothing_matches_search
import com.drdisagree.teledrive.resources.app_search_drive
import com.drdisagree.teledrive.resources.app_search_files
import com.drdisagree.teledrive.resources.app_search_name_filter_type
import com.drdisagree.teledrive.resources.common_actions
import com.drdisagree.teledrive.resources.common_add_favorites
import com.drdisagree.teledrive.resources.common_back
import com.drdisagree.teledrive.resources.common_clear
import com.drdisagree.teledrive.resources.common_confirm_trash_count_title
import com.drdisagree.teledrive.resources.common_download
import com.drdisagree.teledrive.resources.common_make_available_offline
import com.drdisagree.teledrive.resources.common_move_trash
import com.drdisagree.teledrive.resources.common_remove_from_offline
import com.drdisagree.teledrive.resources.common_select_all
import com.drdisagree.teledrive.resources.common_selection_count
import com.drdisagree.teledrive.resources.search_open_folder
import com.drdisagree.teledrive.resources.search_section_files
import com.drdisagree.teledrive.resources.search_section_folders
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun SearchScreen(
    onBack: () -> Unit,
    onOpenFile: (String, PreviewSequence) -> Unit,
    onOpenFolder: (String, String?) -> Unit,
    onOpenUnifiedHit: (UnifiedSearchHit) -> Unit = {},
    viewModel: SearchViewModel = koinViewModel()
) {
    val palette = LocalArzhivaPalette.current
    val viewport = rememberArzhivaViewportClass()
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val listState = rememberLazyListState()
    var showSelectionMenu by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }

    AppBackHandler(enabled = state.selectionMode) { viewModel.clearSelection() }

    val folderStart = if (state.folders.isNotEmpty()) 1 else 0
    val fileStart = if (state.folders.isNotEmpty()) {
        folderStart + state.folders.size + if (state.results.isNotEmpty()) 1 else 0
    } else {
        0
    }
    val fileIdAt: (Int) -> String? = { index -> state.results.getOrNull(index - fileStart)?.id }
    val keyboard = rememberKeyboardCollection(listState) { index ->
        index >= fileStart || index in folderStart until folderStart + state.folders.size
    }
    val selectionActions = if (state.selectionMode) {
        searchSelectionActions(state, viewModel, onOpenFolder, onRequestTrash = { confirmDelete = true })
    } else {
        emptyList()
    }
    val pointer = LocalPlatformCapabilities.current.usesPointerSelection
    val clickSelected by viewModel.clickSelection.collectAsStateWithLifecycle()
    val plainClick = pointer && clickSelected
    var contextMenuAt by remember { mutableStateOf<Offset?>(null) }
    var screenOrigin by remember { mutableStateOf(Offset.Zero) }
    var contextCreatedSelection by remember { mutableStateOf(false) }
    val resultIdAt: (Int) -> String? = { index -> state.results.getOrNull(index)?.id }
    val openResult: (Int) -> Unit = { index ->
        state.results.getOrNull(index)?.let { file ->
            onOpenFile(
                file.id,
                PreviewSequence(
                    nameQuery = state.query.takeIf { it.isNotBlank() },
                    categories = state.filters.category
                        ?.let { category -> listOf(category) }
                        .orEmpty(),
                    sortField = state.filters.sortField,
                    sortDirection = state.filters.sortDirection
                )
            )
        }
    }
    val locator = remember { LazyIndexLocator() }
    val pointerItems = rememberPointerItems(
        resetKey = state.query,
        selectionActive = state.selectionMode,
        itemCount = state.results.size,
        clickSelection = clickSelected,
        isSelected = { index -> resultIdAt(index) in state.selection },
        selectOnly = { index, byClick ->
            resultIdAt(index)?.let { viewModel.selectOnly(it, byClick) }
        },
        toggle = { index -> resultIdAt(index)?.let(viewModel::toggleSelection) },
        selectRange = { range -> viewModel.selectRange(range.mapNotNull(resultIdAt)) },
        open = openResult,
        isSelectable = { resultIdAt(it) != null },
        indexAt = { at -> locator.indexAt(listState, at)?.let { it - fileStart } },
        onContextMenu = { at, created ->
            contextMenuAt = at
            contextCreatedSelection = created
        }
    )
    val pointerItem = pointerItems.item
    val ticks = !pointerItems.clickSelection
    val shortcuts = CollectionShortcuts(
        onToggleSelect = { index -> fileIdAt(index)?.let(viewModel::toggleSelection) },
        onSelectAll = viewModel::selectAll,
        onDelete = { index ->
            if (!state.selectionMode) fileIdAt(index)?.let(viewModel::toggleSelection)
            if (state.selectionMode || fileIdAt(index) != null) confirmDelete = true
        },
        onBack = onBack,
        onClear = if (state.selectionMode) viewModel::clearSelection else null
    )

    val safeTop = WindowInsets.statusBars.union(
        WindowInsets.displayCutout.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
    )
    val safeBottom = WindowInsets.navigationBars.union(
        WindowInsets.displayCutout.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal)
    )
    val showMobileDock = state.selectionMode && !plainClick && viewport == ArzhivaViewportClass.COMPACT
    val bottomClearance = LocalBottomBarInset.current + if (showMobileDock) 84.dp else 16.dp
    val hasActiveFilters = state.query.isNotBlank() ||
        state.filters.category != null ||
        state.filters.backedUpOnly ||
        state.filters.notBackedUpOnly ||
        state.selectedSourceId != null ||
        state.selectedTagId != null

    ArzhivaAmbientCanvas(
        modifier = Modifier
            .fillMaxSize()
            .onGloballyPositioned { screenOrigin = it.positionInRoot() }
    ) {

        PointerMenu(
            at = contextMenuAt?.minus(screenOrigin),
            actions = selectionActions,
            onDismiss = { acted ->
                contextMenuAt = null
                if (!acted && contextCreatedSelection) viewModel.clearSelection()
            }
        )

        Column(modifier = Modifier.fillMaxSize()) {
            // Frosted Glass Search Header & Filter Ribbon
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(listOf(palette.glassChromeTop, palette.glassChromeBottom))
                    )
                    .windowInsetsPadding(safeTop)
            ) {
                if (state.selectionMode && !plainClick && !showMobileDock) {
                    SearchSelectionHeader(
                        count = state.selection.size,
                        menuExpanded = showSelectionMenu,
                        onMenuExpandedChange = { showSelectionMenu = it },
                        onClear = viewModel::clearSelection,
                        onSelectAll = viewModel::selectAll,
                        actions = selectionActions
                    )
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        ArzhivaGlassIconButton(
                            icon = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(Res.string.common_back),
                            onClick = onBack
                        )
                        ArzhivaSearchPill(
                            query = state.query,
                            onQueryChange = viewModel::setQuery,
                            placeholder = stringResource(Res.string.app_search_files),
                            modifier = Modifier
                                .weight(1f)
                                .dpadExit()
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ArzhivaFilterChip(
                        label = stringResource(Res.string.app_backed_up),
                        selected = state.filters.backedUpOnly,
                        onClick = { viewModel.setBackedUpOnly(!state.filters.backedUpOnly) }
                    )
                    ArzhivaFilterChip(
                        label = stringResource(Res.string.app_not_backed_up),
                        selected = state.filters.notBackedUpOnly,
                        onClick = { viewModel.setNotBackedUpOnly(!state.filters.notBackedUpOnly) }
                    )
                    FileCategory.entries.filter { it != FileCategory.OTHER }.forEach { category ->
                        ArzhivaFilterChip(
                            label = category.label(),
                            selected = state.filters.category == category,
                            onClick = {
                                viewModel.setCategory(
                                    if (state.filters.category == category) null else category
                                )
                            }
                        )
                    }
                }

                if (state.sources.size > 1 || state.tags.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(start = 16.dp, end = 16.dp, bottom = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (state.sources.size > 1) {
                            ArzhivaFilterChip(
                                label = "All Sources",
                                selected = state.selectedSourceId == null,
                                onClick = { viewModel.setSourceFilter(null) }
                            )
                            state.sources.forEach { src ->
                                ArzhivaFilterChip(
                                    label = src.displayName,
                                    selected = state.selectedSourceId == src.id,
                                    onClick = {
                                        viewModel.setSourceFilter(
                                            if (state.selectedSourceId == src.id) null else src.id
                                        )
                                    }
                                )
                            }
                        }
                        state.tags.forEach { tag ->
                            ArzhivaFilterChip(
                                label = "#${tag.name}",
                                selected = state.selectedTagId == tag.id,
                                onClick = {
                                    viewModel.setTagFilter(
                                        if (state.selectedTagId == tag.id) null else tag.id
                                    )
                                }
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(palette.glassBorderBottom)
                )
            }

            // Results Canvas
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                when {
                    state.searching -> {
                        ArzhivaResponsiveContainer(maxWidth = ArzhivaSpacing.MaxContentWidth) {
                            ArzhivaSkeletonList(
                                rows = 6,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 16.dp)
                            )
                        }
                    }

                    !state.searched -> {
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
                                    icon = Icons.Outlined.Search,
                                    title = stringResource(Res.string.app_search_drive),
                                    description = stringResource(Res.string.app_search_name_filter_type)
                                )
                            }
                        }
                    }

                    state.results.isEmpty() && state.folders.isEmpty() && state.unifiedHits.isEmpty() -> {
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
                                    icon = Icons.Outlined.SearchOff,
                                    title = stringResource(Res.string.app_no_results),
                                    description = stringResource(Res.string.app_nothing_matches_search),
                                    actionLabel = if (hasActiveFilters) stringResource(Res.string.common_clear) else null,
                                    onAction = if (hasActiveFilters) {
                                        {
                                            viewModel.setQuery("")
                                            viewModel.setCategory(null)
                                            viewModel.setBackedUpOnly(false)
                                            viewModel.setNotBackedUpOnly(false)
                                            viewModel.setSourceFilter(null)
                                            viewModel.setTagFilter(null)
                                        }
                                    } else {
                                        null
                                    }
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
                                    .keyboardCollection(
                                        keyboard,
                                        state.folders.size + state.results.size,
                                        shortcuts
                                    )
                                    .then(locator.modifier)
                                    .pointerBackground(
                                        enabled = pointer,
                                        onClick = viewModel::clearSelection,
                                        onContextMenu = {},
                                        onBack = onBack
                                    ),
                                contentPadding = PaddingValues(
                                    start = 16.dp,
                                    end = 16.dp,
                                    top = 14.dp,
                                    bottom = bottomClearance
                                ),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (state.unifiedHits.isNotEmpty()) {
                                    item(key = "unified_hits_header") {
                                        SearchSectionHeader(
                                            title = "UNIFIED MULTI-SOURCE INDEX (${state.unifiedHits.size})",
                                            modifier = Modifier.animateItem()
                                        )
                                    }
                                    itemsIndexed(
                                        state.unifiedHits,
                                        key = { _, hit -> "unified_${hit.entryId}" }
                                    ) { _, hit ->
                                        ArzhivaGlassSurface(
                                            variant = ArzhivaGlassVariant.SOLID,
                                            onClick = { onOpenUnifiedHit(hit) },
                                            modifier = Modifier.fillMaxWidth().animateItem()
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                                            ) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = hit.name,
                                                        style = MaterialTheme.typography.titleSmall,
                                                        color = palette.inkPrimary
                                                    )
                                                    Text(
                                                        text = "${hit.relativePath} · ${Formatters.bytes(hit.sizeBytes)}",
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = palette.inkSecondary
                                                    )
                                                }
                                                ArzhivaBadgeChip(
                                                    text = hit.sourceName,
                                                    tone = ArzhivaTone.TEAL
                                                )
                                            }
                                        }
                                    }
                                }
                                if (state.folders.isNotEmpty()) {
                                    item(key = "folders_header") {
                                        SearchSectionHeader(
                                            title = stringResource(Res.string.search_section_folders),
                                            modifier = Modifier.animateItem()
                                        )
                                    }
                                    itemsIndexed(state.folders, key = { _, it -> "folder_${it.id}" }) { index, folder ->
                                        FolderRow(
                                            folder = folder,
                                            onClick = { onOpenFolder(folder.id, null) },
                                            modifier = Modifier
                                                .keyboardCollectionItem(keyboard, folderStart + index, index)
                                                .animateItem()
                                        )
                                    }
                                    if (state.results.isNotEmpty()) {
                                        item(key = "files_header") {
                                            SearchSectionHeader(
                                                title = stringResource(Res.string.search_section_files),
                                                modifier = Modifier.animateItem()
                                            )
                                        }
                                    }
                                }
                                itemsIndexed(state.results, key = { _, it -> it.id }) { index, file ->
                                    FileListItem(
                                        file = file,
                                        selected = file.id in state.selection,
                                        checked = file.id in state.selection && ticks,
                                        selectionMode = state.selectionMode,
                                        onClick = {
                                            if (state.selectionMode && !pointer) {
                                                viewModel.toggleSelection(file.id)
                                            } else {
                                                onOpenFile(
                                                    file.id,
                                                    PreviewSequence(
                                                        nameQuery = state.query.takeIf { it.isNotBlank() },
                                                        categories = state.filters.category
                                                            ?.let { category -> listOf(category) }
                                                            .orEmpty(),
                                                        sortField = state.filters.sortField,
                                                        sortDirection = state.filters.sortDirection
                                                    )
                                                )
                                            }
                                        },
                                        onLongClick = { viewModel.toggleSelection(file.id) },
                                        modifier = Modifier
                                            .then(pointerItem(index))
                                            .keyboardCollectionItem(
                                                keyboard,
                                                fileStart + index,
                                                state.folders.size + index
                                            )
                                            .animateItem()
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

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
                        contentDescription = stringResource(Res.string.common_clear),
                        onClick = viewModel::clearSelection
                    )
                    Text(
                        text = "${state.selection.size}",
                        style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                        color = palette.accentPrimary,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                    ArzhivaGlassIconButton(
                        icon = Icons.Filled.SelectAll,
                        contentDescription = stringResource(Res.string.common_select_all),
                        onClick = viewModel::selectAll
                    )
                    ArzhivaGlassIconButton(
                        icon = Icons.Filled.DeleteOutline,
                        contentDescription = stringResource(Res.string.common_move_trash),
                        tone = ArzhivaTone.DANGER,
                        onClick = { confirmDelete = true }
                    )
                    Box {
                        ArzhivaGlassIconButton(
                            icon = Icons.Filled.MoreVert,
                            contentDescription = stringResource(Res.string.common_actions),
                            onClick = { showSelectionMenu = true }
                        )
                        ActionMenu(
                            expanded = showSelectionMenu,
                            onDismissRequest = { showSelectionMenu = false },
                            actions = selectionActions
                        )
                    }
                }
            }
        }
    }

    if (confirmDelete) {
        DeleteChoiceDialog(
            title = stringResource(Res.string.common_confirm_trash_count_title, state.selection.size),
            onMoveToTrash = {
                confirmDelete = false
                viewModel.trashSelected()
            },
            onDeletePermanently = {
                confirmDelete = false
                viewModel.deleteSelectedPermanently()
            },
            onDismiss = { confirmDelete = false }
        )
    }
}

@Composable
private fun searchSelectionActions(
    state: SearchUiState,
    viewModel: SearchViewModel,
    onOpenFolder: (String, String?) -> Unit,
    onRequestTrash: () -> Unit
): List<MenuAction> {
    val selectedFile = state.selectedFiles.singleOrNull()
    val folderId = selectedFile?.folderId
    return buildList {
        if (selectedFile != null && folderId != null && !selectedFile.isArchived) {
            add(
                MenuAction(
                    label = stringResource(Res.string.search_open_folder),
                    icon = Icons.Filled.FolderOpen
                ) {
                    viewModel.clearSelection()
                    onOpenFolder(folderId, selectedFile.id)
                }
            )
        }
        if (state.capabilities.canDownload) {
            add(
                MenuAction(
                    label = stringResource(Res.string.common_download),
                    icon = Icons.Filled.Download
                ) { viewModel.downloadSelected() }
            )
        }
        add(
            MenuAction(
                label = stringResource(Res.string.common_add_favorites),
                icon = Icons.Filled.StarOutline
            ) { viewModel.favoriteSelected() }
        )
        add(
            MenuAction(
                label = stringResource(
                    if (state.allSelectedAvailableOffline) {
                        Res.string.common_remove_from_offline
                    } else {
                        Res.string.common_make_available_offline
                    }
                ),
                icon = Icons.Filled.OfflinePin
            ) { viewModel.setSelectedAvailableOffline(!state.allSelectedAvailableOffline) }
        )
        add(
            MenuAction(
                label = stringResource(Res.string.common_move_trash),
                icon = Icons.Filled.DeleteOutline
            ) { onRequestTrash() }
        )
    }
}

@Composable
private fun SearchSelectionHeader(
    count: Int,
    menuExpanded: Boolean,
    onMenuExpandedChange: (Boolean) -> Unit,
    onClear: () -> Unit,
    onSelectAll: () -> Unit,
    actions: List<MenuAction>
) {
    val palette = LocalArzhivaPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        ArzhivaGlassIconButton(
            icon = Icons.Filled.Close,
            contentDescription = stringResource(Res.string.common_clear),
            onClick = onClear
        )
        Text(
            text = stringResource(Res.string.common_selection_count, count),
            style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
            color = palette.inkPrimary,
            modifier = Modifier.weight(1f)
        )
        ArzhivaGlassIconButton(
            icon = Icons.Filled.SelectAll,
            contentDescription = stringResource(Res.string.common_select_all),
            onClick = onSelectAll
        )
        Box {
            ArzhivaGlassIconButton(
                icon = Icons.Filled.MoreVert,
                contentDescription = stringResource(Res.string.common_actions),
                onClick = { onMenuExpandedChange(true) }
            )
            ActionMenu(
                expanded = menuExpanded,
                onDismissRequest = { onMenuExpandedChange(false) },
                actions = actions
            )
        }
    }
}

@Composable
private fun SearchSectionHeader(title: String, modifier: Modifier = Modifier) {
    val palette = LocalArzhivaPalette.current
    Text(
        text = title,
        style = MaterialTheme.typography.labelLarge,
        color = palette.accentPrimary,
        modifier = modifier
            .padding(start = 4.dp, top = 6.dp, bottom = 2.dp)
            .semantics { heading() }
    )
}
