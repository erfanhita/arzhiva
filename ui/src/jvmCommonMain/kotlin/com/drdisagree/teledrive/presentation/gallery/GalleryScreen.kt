package com.drdisagree.teledrive.presentation.gallery

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import com.drdisagree.teledrive.presentation.designsystem.icons.ArzhivaIcons as Icons
import com.drdisagree.teledrive.presentation.designsystem.icons.automirrored.filled.DriveFileMove
import com.drdisagree.teledrive.presentation.designsystem.icons.automirrored.filled.Sort
import com.drdisagree.teledrive.presentation.designsystem.icons.automirrored.filled.ViewList
import com.drdisagree.teledrive.presentation.designsystem.icons.filled.Archive
import com.drdisagree.teledrive.presentation.designsystem.icons.filled.Close
import com.drdisagree.teledrive.presentation.designsystem.icons.filled.DeleteOutline
import com.drdisagree.teledrive.presentation.designsystem.icons.filled.Deselect
import com.drdisagree.teledrive.presentation.designsystem.icons.filled.Download
import com.drdisagree.teledrive.presentation.designsystem.icons.filled.DriveFileRenameOutline
import com.drdisagree.teledrive.presentation.designsystem.icons.filled.FolderOpen
import com.drdisagree.teledrive.presentation.designsystem.icons.filled.GridView
import com.drdisagree.teledrive.presentation.designsystem.icons.filled.MoreVert
import com.drdisagree.teledrive.presentation.designsystem.icons.filled.OfflinePin
import com.drdisagree.teledrive.presentation.designsystem.icons.filled.Search
import com.drdisagree.teledrive.presentation.designsystem.icons.filled.SelectAll
import com.drdisagree.teledrive.presentation.designsystem.icons.filled.Star
import com.drdisagree.teledrive.presentation.designsystem.icons.filled.StarOutline
import com.drdisagree.teledrive.presentation.designsystem.icons.filled.Storage
import com.drdisagree.teledrive.presentation.designsystem.icons.filled.Tune
import com.drdisagree.teledrive.presentation.designsystem.icons.filled.Upload
import com.drdisagree.teledrive.presentation.designsystem.icons.filled.VisibilityOff
import com.drdisagree.teledrive.presentation.designsystem.icons.outlined.Info
import com.drdisagree.teledrive.presentation.designsystem.icons.outlined.Photo
import com.drdisagree.teledrive.presentation.designsystem.icons.outlined.PhotoLibrary
import com.drdisagree.teledrive.presentation.designsystem.icons.rounded.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.paging.compose.collectAsLazyPagingItems
import androidx.paging.compose.itemKey
import com.drdisagree.teledrive.domain.model.MediaAlbum
import com.drdisagree.teledrive.domain.model.ViewMode
import com.drdisagree.teledrive.presentation.common.AppBackHandler
import com.drdisagree.teledrive.presentation.common.CollectSnackbarMessages
import com.drdisagree.teledrive.presentation.common.DayBucket
import com.drdisagree.teledrive.presentation.common.Formatters
import com.drdisagree.teledrive.presentation.common.add
import com.drdisagree.teledrive.presentation.common.isInitialLoad
import com.drdisagree.teledrive.presentation.common.rememberPosition
import com.drdisagree.teledrive.presentation.components.menu.ActionMenu
import com.drdisagree.teledrive.presentation.components.menu.BottomBarSnackbarHost
import com.drdisagree.teledrive.presentation.components.collection.CollectionShortcuts
import com.drdisagree.teledrive.presentation.components.dialog.ConfirmDialog
import com.drdisagree.teledrive.presentation.components.dialog.DeleteChoiceDialog
import com.drdisagree.teledrive.presentation.components.collection.DesktopSelectionRibbon
import com.drdisagree.teledrive.presentation.components.scroll.FastScroller
import com.drdisagree.teledrive.presentation.components.scroll.FastScrollerGutter
import com.drdisagree.teledrive.presentation.components.file.FileGridItem
import com.drdisagree.teledrive.presentation.components.file.FileListItem
import com.drdisagree.teledrive.presentation.components.file.FolderInfoSheet
import com.drdisagree.teledrive.presentation.components.menu.GALLERY_SORT_FIELDS
import com.drdisagree.teledrive.presentation.components.scroll.LazyIndexLocator
import com.drdisagree.teledrive.presentation.components.scroll.LineModel
import com.drdisagree.teledrive.presentation.components.menu.MenuAction
import com.drdisagree.teledrive.presentation.components.collection.ArzhivaFileInspectorPanel
import com.drdisagree.teledrive.presentation.components.pointer.PointerMenu
import com.drdisagree.teledrive.presentation.components.dialog.RenameDialog
import com.drdisagree.teledrive.presentation.components.menu.SortMenu
import com.drdisagree.teledrive.presentation.components.collection.keyboardCollection
import com.drdisagree.teledrive.presentation.components.collection.keyboardCollectionItem
import com.drdisagree.teledrive.presentation.components.collection.pinchZoom
import com.drdisagree.teledrive.presentation.components.pointer.pointerBackground
import com.drdisagree.teledrive.presentation.components.pointer.pointerSelection
import com.drdisagree.teledrive.presentation.components.pointer.rememberDragSelect
import com.drdisagree.teledrive.presentation.components.collection.rememberKeyboardCollection
import com.drdisagree.teledrive.presentation.components.pointer.rememberPointerItems
import com.drdisagree.teledrive.presentation.components.collection.responsiveGridColumns
import com.drdisagree.teledrive.presentation.components.skeleton.CollectionSkeleton
import com.drdisagree.teledrive.presentation.components.skeleton.GridItemSkeleton
import com.drdisagree.teledrive.presentation.components.skeleton.ListItemSkeleton
import com.drdisagree.teledrive.presentation.components.skeleton.rememberShimmerBrush
import com.drdisagree.teledrive.presentation.designsystem.LocalArzhivaPalette
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaEmptyState
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaFilterChip
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaGlassIconButton
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaGlassSurface
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaGlassVariant
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaMotion
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaSpacing
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaTone
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaTopBar
import com.drdisagree.teledrive.presentation.files.FolderPickerHost
import com.drdisagree.teledrive.presentation.navigation.LocalBottomBarInset
import com.drdisagree.teledrive.presentation.platform.system.LocalPlatformCapabilities
import com.drdisagree.teledrive.presentation.preview.PreviewSequence
import com.drdisagree.teledrive.resources.Res
import com.drdisagree.teledrive.resources.common_actions
import com.drdisagree.teledrive.resources.common_add_favorites
import com.drdisagree.teledrive.resources.common_back
import com.drdisagree.teledrive.resources.common_clear_selection
import com.drdisagree.teledrive.resources.common_confirm_trash_count_title
import com.drdisagree.teledrive.resources.common_deselect_all
import com.drdisagree.teledrive.resources.common_download
import com.drdisagree.teledrive.resources.common_make_available_offline
import com.drdisagree.teledrive.resources.common_move_trash
import com.drdisagree.teledrive.resources.common_organize
import com.drdisagree.teledrive.resources.common_refresh
import com.drdisagree.teledrive.resources.common_remove_from_offline
import com.drdisagree.teledrive.resources.common_rename
import com.drdisagree.teledrive.resources.common_rename_file
import com.drdisagree.teledrive.resources.common_restore_trash_emptied
import com.drdisagree.teledrive.resources.common_select_all
import com.drdisagree.teledrive.resources.common_selection_count
import com.drdisagree.teledrive.resources.common_storage_actions
import com.drdisagree.teledrive.resources.common_upload
import com.drdisagree.teledrive.resources.date_days_ago
import com.drdisagree.teledrive.resources.date_today
import com.drdisagree.teledrive.resources.files_search
import com.drdisagree.teledrive.resources.nav_my_data
import com.drdisagree.teledrive.resources.date_yesterday
import com.drdisagree.teledrive.resources.files_archive
import com.drdisagree.teledrive.resources.files_hide
import com.drdisagree.teledrive.resources.files_move_here
import com.drdisagree.teledrive.resources.files_move_to
import com.drdisagree.teledrive.resources.files_rename_folder
import com.drdisagree.teledrive.resources.files_sort
import com.drdisagree.teledrive.resources.gallery_albums_appear_organise_media
import com.drdisagree.teledrive.resources.gallery_no_albums
import com.drdisagree.teledrive.resources.gallery_no_media
import com.drdisagree.teledrive.resources.gallery_photos_videos_appear_here
import com.drdisagree.teledrive.resources.gallery_title
import com.drdisagree.teledrive.resources.info_details
import com.drdisagree.teledrive.resources.nav_gallery
import com.drdisagree.teledrive.resources.preview_remove_favorites
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

@Composable
private fun DayHeaderRow(dayStartMillis: Long, modifier: Modifier = Modifier) {
    val palette = LocalArzhivaPalette.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 4.dp, top = 14.dp, bottom = 6.dp)
            .semantics { heading() },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = when (val bucket = Formatters.dayBucket(dayStartMillis)) {
                DayBucket.Today -> stringResource(Res.string.date_today)
                DayBucket.Yesterday -> stringResource(Res.string.date_yesterday)
                is DayBucket.DaysAgo -> stringResource(Res.string.date_days_ago, bucket.days)
                is DayBucket.Absolute -> bucket.text
            },
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
            color = palette.inkPrimary
        )
    }
}

@Composable
private fun GalleryTabSelector(
    selected: GalleryTab,
    onSelect: (GalleryTab) -> Unit,
    exifGeoOnly: Boolean = false,
    onToggleExifGeoOnly: () -> Unit = {},
    onOpenFiles: (() -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (onOpenFiles != null) {
            ArzhivaFilterChip(
                label = stringResource(Res.string.nav_my_data),
                selected = false,
                icon = Icons.Filled.FolderOpen,
                onClick = onOpenFiles
            )
        }
        GalleryTab.entries.forEach { tab ->
            ArzhivaFilterChip(
                label = stringResource(tab.labelRes),
                selected = tab == selected,
                onClick = { onSelect(tab) }
            )
        }
        if (selected != GalleryTab.ALBUMS) {
            ArzhivaFilterChip(
                label = "Geo / Camera",
                selected = exifGeoOnly,
                onClick = onToggleExifGeoOnly
            )
        }
    }
}

@Composable
private fun AlbumGrid(
    albums: List<MediaAlbum>,
    columns: Int,
    bottomPadding: Dp,
    onOpenAlbum: (MediaAlbum) -> Unit,
    onAlbumMenu: (MediaAlbum, Offset) -> Unit,
    onZoomIn: () -> Unit,
    onZoomOut: () -> Unit
) {
    if (albums.isEmpty()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            ArzhivaEmptyState(
                icon = Icons.Outlined.PhotoLibrary,
                title = stringResource(Res.string.gallery_no_albums),
                description = stringResource(Res.string.gallery_albums_appear_organise_media)
            )
        }
        return
    }
    val gridState = rememberLazyGridState()
    val keyboard = rememberKeyboardCollection(gridState, columns)
    val pointer = LocalPlatformCapabilities.current.usesPointerSelection
    var highlighted by remember { mutableStateOf<String?>(null) }

    LazyVerticalGrid(
        state = gridState,
        columns = GridCells.Fixed(columns),
        modifier = Modifier
            .fillMaxSize()
            .keyboardCollection(keyboard, albums.size, label = stringResource(Res.string.nav_gallery))
            .pinchZoom(onZoomIn = onZoomIn, onZoomOut = onZoomOut)
            .pointerBackground(
                enabled = pointer,
                onClick = { highlighted = null },
                onContextMenu = {},
                onBack = null
            ),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 12.dp,
            bottom = 16.dp + bottomPadding
        ),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        itemsIndexed(
            albums,
            key = { _, album -> album.folderId ?: UNFILED_ALBUM_KEY }
        ) { index, album ->
            val key = album.folderId ?: UNFILED_ALBUM_KEY
            AlbumCard(
                album = album,
                onClick = { onOpenAlbum(album) },
                selected = pointer && highlighted == key,
                modifier = Modifier
                    .pointerSelection(
                        enabled = pointer,
                        onClick = { highlighted = key },
                        onOpen = {
                            highlighted = null
                            onOpenAlbum(album)
                        },
                        onDrag = {},
                        onContextMenu = { at ->
                            if (album.folderId != null) {
                                highlighted = key
                                onAlbumMenu(album, at)
                            }
                        }
                    )
                    .keyboardCollectionItem(keyboard, index)
                    .animateItem()
            )
        }
    }
}

private const val UNFILED_ALBUM_KEY = "__unfiled__"

@Composable
fun GalleryScreen(
    onOpenFile: (String, PreviewSequence) -> Unit,
    onOpenAlbum: (MediaAlbum) -> Unit = {},
    onOpenFiles: (() -> Unit)? = null,
    onOpenSearch: (() -> Unit)? = null,
    onBack: (() -> Unit)? = null,
    viewModel: GalleryViewModel = koinViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val media = viewModel.pagedMedia.collectAsLazyPagingItems()
    val selectedFiles by viewModel.selectedFiles.collectAsStateWithLifecycle()
    val refreshing by viewModel.refreshing.collectAsStateWithLifecycle()
    val palette = LocalArzhivaPalette.current
    val capabilities = LocalPlatformCapabilities.current

    var confirmTrash by remember { mutableStateOf(false) }
    var showSelectionOverflow by remember { mutableStateOf(false) }
    var showMovePicker by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }
    val renameTarget by viewModel.renameTarget.collectAsStateWithLifecycle()

    CollectSnackbarMessages(viewModel.messages, snackbarHostState)

    if (showMovePicker) {
        FolderPickerHost(
            title = stringResource(Res.string.files_move_to),
            confirmLabel = stringResource(Res.string.files_move_here),
            loadChildren = viewModel::childFolders,
            createFolder = viewModel::createFolderIn,
            onConfirm = { target ->
                showMovePicker = false
                viewModel.moveSelected(target)
            },
            onDismiss = { showMovePicker = false }
        )
    }

    if (confirmTrash) {
        DeleteChoiceDialog(
            title = stringResource(Res.string.common_confirm_trash_count_title, state.selection.size),
            onMoveToTrash = {
                confirmTrash = false
                viewModel.trashSelected()
            },
            onDeletePermanently = {
                confirmTrash = false
                viewModel.deleteSelectedPermanently()
            },
            onDismiss = { confirmTrash = false }
        )
    }

    renameTarget?.let { file ->
        RenameDialog(
            title = stringResource(Res.string.common_rename_file),
            initialValue = file.name,
            confirmLabel = stringResource(Res.string.common_rename),
            onConfirm = viewModel::confirmRename,
            onDismiss = viewModel::dismissRename
        )
    }

    AppBackHandler(enabled = state.selectionMode) { viewModel.clearSelection() }

    val mediaListState = rememberSaveable(state.tab, saver = LazyListState.Saver) { LazyListState() }
    val allSelected by viewModel.allSelected.collectAsStateWithLifecycle()
    val previewSequence by viewModel.previewSequence.collectAsStateWithLifecycle()
    val mediaGridState = rememberSaveable(state.tab, saver = LazyGridState.Saver) { LazyGridState() }
    val scrolled = if (state.viewMode == ViewMode.LIST) mediaListState else mediaGridState
    if (state.viewMode == ViewMode.LIST) {
        mediaListState.rememberPosition(viewModel.listPosition, media.itemCount)
    } else {
        mediaGridState.rememberPosition(viewModel.listPosition, media.itemCount)
    }

    val selectionActions = if (state.selectionMode) {
        val storage = buildList {
            if (state.capabilities.canDownload) {
                add(MenuAction(stringResource(Res.string.common_download), Icons.Filled.Download) { viewModel.downloadSelected() })
            }
            if (state.capabilities.canUpload) {
                add(MenuAction(stringResource(Res.string.common_upload), Icons.Filled.Upload) { viewModel.uploadSelected() })
            }
        }
        val organize = buildList {
            add(
                MenuAction(
                    stringResource(
                        if (state.allSelectedFavorite) Res.string.preview_remove_favorites
                        else Res.string.common_add_favorites
                    ),
                    if (state.allSelectedFavorite) Icons.Filled.Star else Icons.Filled.StarOutline
                ) { viewModel.favoriteSelected(!state.allSelectedFavorite) }
            )
            add(
                MenuAction(
                    stringResource(
                        if (state.allSelectedAvailableOffline) Res.string.common_remove_from_offline
                        else Res.string.common_make_available_offline
                    ),
                    Icons.Filled.OfflinePin
                ) { viewModel.setSelectedAvailableOffline(!state.allSelectedAvailableOffline) }
            )
            add(MenuAction(stringResource(Res.string.files_hide), Icons.Filled.VisibilityOff) { viewModel.hideSelected(true) })
            add(MenuAction(stringResource(Res.string.files_archive), Icons.Filled.Archive) { viewModel.archiveSelected(true) })
        }
        buildList {
            if (state.selection.size == 1) {
                add(MenuAction(stringResource(Res.string.common_rename), Icons.Filled.DriveFileRenameOutline) { viewModel.requestRenameSelected() })
            }
            add(MenuAction(stringResource(Res.string.files_move_to), Icons.AutoMirrored.Filled.DriveFileMove) { showMovePicker = true })
            if (storage.isNotEmpty()) add(MenuAction(stringResource(Res.string.common_storage_actions), Icons.Filled.Storage, children = storage))
            add(MenuAction(stringResource(Res.string.common_organize), Icons.Filled.Tune, children = organize))
            add(MenuAction(stringResource(Res.string.common_move_trash), Icons.Filled.DeleteOutline) { confirmTrash = true })
        }
    } else emptyList()

    val pointer = capabilities.usesPointerSelection
    val clickSelected by viewModel.clickSelection.collectAsStateWithLifecycle()
    val plainClick = pointer && clickSelected
    var contextMenuAt by remember { mutableStateOf<Offset?>(null) }
    var screenOrigin by remember { mutableStateOf(Offset.Zero) }
    var contextCreatedSelection by remember { mutableStateOf(false) }
    var albumMenuAt by remember { mutableStateOf<Offset?>(null) }
    var albumTrashId by remember { mutableStateOf<String?>(null) }
    val albumFolder by viewModel.albumFolder.collectAsStateWithLifecycle()
    val albumRename by viewModel.albumRename.collectAsStateWithLifecycle()
    val albumInfo by viewModel.albumInfo.collectAsStateWithLifecycle()

    val albumActions = albumFolder?.let { folder ->
        val storage = listOf(MenuAction(stringResource(Res.string.common_download), Icons.Filled.Download) { viewModel.downloadAlbum(folder.id) })
        val organize = listOf(
            MenuAction(
                stringResource(if (folder.isFavorite) Res.string.preview_remove_favorites else Res.string.common_add_favorites),
                if (folder.isFavorite) Icons.Filled.Star else Icons.Filled.StarOutline
            ) { viewModel.setAlbumFavorite(folder.id, !folder.isFavorite) },
            MenuAction(
                stringResource(if (folder.isAvailableOffline) Res.string.common_remove_from_offline else Res.string.common_make_available_offline),
                Icons.Filled.OfflinePin
            ) { viewModel.setAlbumAvailableOffline(folder.id, !folder.isAvailableOffline) },
            MenuAction(stringResource(Res.string.files_hide), Icons.Filled.VisibilityOff) { viewModel.setAlbumHidden(folder.id, true) },
            MenuAction(stringResource(Res.string.files_archive), Icons.Filled.Archive) { viewModel.setAlbumArchived(folder.id, true) }
        )
        listOf(
            MenuAction(stringResource(Res.string.common_rename), Icons.Filled.DriveFileRenameOutline) { viewModel.requestAlbumRename(folder) },
            MenuAction(stringResource(Res.string.common_storage_actions), Icons.Filled.Storage, children = storage),
            MenuAction(stringResource(Res.string.common_organize), Icons.Filled.Tune, children = organize),
            MenuAction(stringResource(Res.string.info_details), Icons.Outlined.Info) { viewModel.showAlbumInfo(folder) },
            MenuAction(stringResource(Res.string.common_move_trash), Icons.Filled.DeleteOutline) { albumTrashId = folder.id }
        )
    }.orEmpty()

    albumRename?.let { folder ->
        RenameDialog(
            title = stringResource(Res.string.files_rename_folder),
            initialValue = folder.name,
            confirmLabel = stringResource(Res.string.common_rename),
            onConfirm = viewModel::confirmAlbumRename,
            onDismiss = viewModel::dismissAlbumRename
        )
    }
    albumTrashId?.let { id ->
        DeleteChoiceDialog(
            title = stringResource(Res.string.common_confirm_trash_count_title, 1),
            onMoveToTrash = {
                albumTrashId = null
                viewModel.trashAlbum(id)
            },
            onDeletePermanently = {
                albumTrashId = null
                viewModel.deleteAlbumPermanently(id)
            },
            onDismiss = { albumTrashId = null }
        )
    }
    albumInfo?.let { folder -> FolderInfoSheet(folder = folder, onDismiss = viewModel::dismissAlbumInfo) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .onGloballyPositioned { screenOrigin = it.positionInRoot() }
    ) {
        PointerMenu(
            at = albumMenuAt?.minus(screenOrigin),
            actions = albumActions,
            onDismiss = {
                albumMenuAt = null
                viewModel.dismissAlbumMenu()
            }
        )
        PointerMenu(
            at = contextMenuAt?.minus(screenOrigin),
            actions = selectionActions,
            onDismiss = { acted ->
                contextMenuAt = null
                if (!acted && contextCreatedSelection) viewModel.clearSelection()
            }
        )

        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val isWide = maxWidth >= 720.dp
            val inspectorWidth = if (maxWidth >= 1080.dp) ArzhivaSpacing.InspectorWidth else 276.dp
            val inspectedFile = selectedFiles.singleOrNull()?.takeIf {
                maxWidth >= 900.dp && (state.isAlbumView || state.tab != GalleryTab.ALBUMS)
            }
            val gridAvailableWidth = if (inspectedFile != null) {
                (maxWidth - inspectorWidth).coerceAtLeast(320.dp)
            } else {
                maxWidth
            }
            val effectiveMediaColumns = if (state.viewMode == ViewMode.GRID) {
                responsiveGridColumns(
                    availableWidth = gridAvailableWidth,
                    preferredColumns = state.gridSize,
                    targetBaseDp = 136f,
                    maxColumns = 10
                )
            } else {
                1
            }
            val effectiveAlbumColumns = responsiveGridColumns(
                availableWidth = maxWidth,
                preferredColumns = state.albumGridSize,
                targetBaseDp = 156f,
                maxColumns = 8
            )
            val showMobileSelectionDock = !isWide && state.selectionMode && !plainClick

            Scaffold(
                containerColor = Color.Transparent,
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                snackbarHost = { BottomBarSnackbarHost(hostState = snackbarHostState, applyInset = !state.selectionMode) },
                topBar = {
                    ArzhivaTopBar(
                        title = state.albumTitle ?: stringResource(Res.string.gallery_title),
                        subtitle = if (state.selectionMode && !plainClick) {
                            stringResource(Res.string.common_selection_count, state.selection.size)
                        } else {
                            "Media Timeline & Albums"
                        },
                        onBack = onBack,
                        backContentDescription = stringResource(Res.string.common_back),
                        actions = {
                            if (!capabilities.supportsPullToRefresh) {
                                Box(modifier = Modifier.size(42.dp), contentAlignment = Alignment.Center) {
                                    if (refreshing) {
                                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = palette.accentPrimary)
                                    } else {
                                        ArzhivaGlassIconButton(
                                            icon = Icons.Rounded.Refresh,
                                            contentDescription = stringResource(Res.string.common_refresh),
                                            onClick = viewModel::refresh
                                        )
                                    }
                                }
                            }
                            if (state.isAlbumView || state.tab != GalleryTab.ALBUMS) {
                                ArzhivaGlassIconButton(
                                    icon = if (state.viewMode == ViewMode.GRID) {
                                        Icons.AutoMirrored.Filled.ViewList
                                    } else {
                                        Icons.Filled.GridView
                                    },
                                    contentDescription = "Switch View",
                                    onClick = viewModel::toggleViewMode
                                )
                            }
                            if (onOpenSearch != null) {
                                ArzhivaGlassIconButton(
                                    icon = Icons.Filled.Search,
                                    contentDescription = stringResource(Res.string.files_search),
                                    onClick = onOpenSearch
                                )
                            }
                            if (state.isAlbumView || state.tab != GalleryTab.ALBUMS) {
                                var showSortMenu by remember { mutableStateOf(false) }
                                Box {
                                    ArzhivaGlassIconButton(
                                        icon = Icons.AutoMirrored.Filled.Sort,
                                        contentDescription = stringResource(Res.string.files_sort),
                                        onClick = { showSortMenu = true }
                                    )
                                    SortMenu(
                                        expanded = showSortMenu,
                                        current = state.sortField,
                                        direction = state.sortDirection,
                                        onDismiss = { showSortMenu = false },
                                        onSelect = { field, direction ->
                                            showSortMenu = false
                                            viewModel.setSort(field, direction)
                                        },
                                        fields = GALLERY_SORT_FIELDS
                                    )
                                }
                            }
                        }
                    )
                }
            ) { padding ->
                var tabsVisible by remember { mutableStateOf(true) }
                val mediaScrolls by remember(scrolled) {
                    derivedStateOf { scrolled.canScrollForward || scrolled.canScrollBackward }
                }
                LaunchedEffect(state.tab) { tabsVisible = true }
                LaunchedEffect(mediaScrolls) { if (!mediaScrolls) tabsVisible = true }
                val tabScrollConnection = remember {
                    object : NestedScrollConnection {
                        override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                            if (!mediaScrolls) return Offset.Zero
                            when {
                                available.y < -TAB_SCROLL_THRESHOLD -> tabsVisible = false
                                available.y > TAB_SCROLL_THRESHOLD -> tabsVisible = true
                            }
                            return Offset.Zero
                        }
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(top = padding.calculateTopPadding())
                        .nestedScroll(tabScrollConnection)
                ) {
                    if (!state.isAlbumView) {
                        AnimatedVisibility(
                            visible = tabsVisible,
                            enter = expandVertically() + fadeIn(),
                            exit = shrinkVertically() + fadeOut()
                        ) {
                            GalleryTabSelector(
                                selected = state.tab,
                                onSelect = viewModel::setTab,
                                exifGeoOnly = state.exifGeoOnly,
                                onToggleExifGeoOnly = viewModel::toggleExifGeoOnly,
                                onOpenFiles = onOpenFiles
                            )
                        }
                    }

                    AnimatedVisibility(visible = isWide && state.selectionMode && !plainClick) {
                        DesktopSelectionRibbon(
                            count = state.selection.size,
                            allSelected = allSelected,
                            overflowExpanded = showSelectionOverflow,
                            onOverflowChange = { showSelectionOverflow = it },
                            onClear = viewModel::clearSelection,
                            onToggleSelectAll = { if (allSelected) viewModel.clearSelection() else viewModel.selectAll() },
                            onDownload = viewModel::downloadSelected,
                            onMove = { showMovePicker = true },
                            actions = selectionActions
                        )
                    }

                    if (state.tab == GalleryTab.ALBUMS && !state.isAlbumView) {
                        if (!state.loaded) {
                            CollectionSkeleton(
                                columns = effectiveAlbumColumns,
                                contentPadding = PaddingValues(
                                    start = 16.dp,
                                    end = 16.dp,
                                    top = 12.dp,
                                    bottom = 16.dp + padding.calculateBottomPadding() + LocalBottomBarInset.current
                                ),
                                horizontalSpacing = 10.dp,
                                verticalSpacing = 10.dp,
                                item = { brush -> AlbumCardSkeleton(brush) }
                            )
                        } else {
                            AlbumGrid(
                                albums = state.albums,
                                columns = effectiveAlbumColumns,
                                bottomPadding = padding.calculateBottomPadding() + LocalBottomBarInset.current,
                                onOpenAlbum = onOpenAlbum,
                                onAlbumMenu = { album, at ->
                                    album.folderId?.let { id ->
                                        viewModel.openAlbumMenu(id)
                                        albumMenuAt = at
                                    }
                                },
                                onZoomIn = viewModel::zoomAlbumsIn,
                                onZoomOut = viewModel::zoomAlbumsOut
                            )
                        }
                        return@Column
                    }

                    val mediaIdAt: (Int) -> String? = { index ->
                        (media.peek(index) as? GalleryListItem.Media)?.file?.id
                    }
                    val listDragSelect = rememberDragSelect(
                        listState = mediaListState,
                        onStart = viewModel::startRangeSelection,
                        onRange = { range -> viewModel.extendRangeSelection(range.mapNotNull(mediaIdAt)) },
                        onEnd = viewModel::endRangeSelection
                    )
                    val gridDragSelect = rememberDragSelect(
                        gridState = mediaGridState,
                        onStart = viewModel::startRangeSelection,
                        onRange = { range -> viewModel.extendRangeSelection(range.mapNotNull(mediaIdAt)) },
                        onEnd = viewModel::endRangeSelection
                    )
                    val locator = remember { LazyIndexLocator() }
                    val pointerItems = rememberPointerItems(
                        resetKey = state.tab,
                        selectionActive = state.selectionMode,
                        itemCount = media.itemCount,
                        clickSelection = clickSelected,
                        isSelected = { index -> mediaIdAt(index) in state.selection },
                        selectOnly = { index, byClick -> mediaIdAt(index)?.let { viewModel.selectOnly(it, byClick) } },
                        toggle = { index -> mediaIdAt(index)?.let(viewModel::toggleSelection) },
                        selectRange = { range -> viewModel.selectRange(range.mapNotNull(mediaIdAt)) },
                        open = { index -> mediaIdAt(index)?.let { onOpenFile(it, previewSequence) } },
                        isSelectable = { index -> mediaIdAt(index) != null },
                        indexAt = { at ->
                            if (state.viewMode == ViewMode.LIST) locator.indexAt(mediaListState, at)
                            else locator.indexAt(mediaGridState, at)
                        },
                        onContextMenu = { at, created ->
                            contextMenuAt = at
                            contextCreatedSelection = created
                        }
                    )
                    val pointerItem = pointerItems.item
                    val ticks = !pointerItems.clickSelection
                    val background = Modifier.pointerBackground(
                        enabled = pointer,
                        onClick = viewModel::clearSelection,
                        onContextMenu = {},
                        onBack = onBack
                    )
                    val days by viewModel.days.collectAsStateWithLifecycle()
                    val lineModel = remember(days, state.viewMode, effectiveMediaColumns) {
                        days.takeIf { it.isNotEmpty() }?.let { list ->
                            LineModel.days(list.map { it.count }, effectiveMediaColumns)
                        }
                    }
                    val dayStarts = remember(days) {
                        var next = 0
                        IntArray(days.size) { day -> next.also { next += days[day].count + 1 } }
                    }
                    val dateLabel: (Int) -> String? = { index ->
                        var low = 0
                        var high = dayStarts.lastIndex
                        while (low < high) {
                            val mid = (low + high + 1) / 2
                            if (dayStarts[mid] <= index) low = mid else high = mid - 1
                        }
                        days.getOrNull(low)?.let { Formatters.date(it.dayStartMillis) }
                    }
                    val isMedia: (Int) -> Boolean = { index ->
                        index < media.itemCount && media.peek(index) is GalleryListItem.Media
                    }
                    val listKeyboard = rememberKeyboardCollection(mediaListState, isItem = isMedia)
                    val gridKeyboard = rememberKeyboardCollection(mediaGridState, effectiveMediaColumns, isMedia)
                    val selectIfNone: (Int) -> Unit = { index ->
                        if (!state.selectionMode) mediaIdAt(index)?.let(viewModel::toggleSelection)
                    }
                    val shortcuts = CollectionShortcuts(
                        onToggleSelect = { index -> mediaIdAt(index)?.let(viewModel::toggleSelection) },
                        onSelectAll = viewModel::selectAll,
                        onDelete = { index ->
                            selectIfNone(index)
                            if (viewModel.hasSelection()) confirmTrash = true
                        },
                        onRename = { index -> mediaIdAt(index)?.let(viewModel::requestRename) },
                        onCut = { index ->
                            selectIfNone(index)
                            viewModel.cutSelected()
                        },
                        onBack = onBack,
                        onClear = if (state.selectionMode) viewModel::clearSelection else null
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        ) {
                            com.drdisagree.teledrive.presentation.components.status.RefreshableContent(
                                isRefreshing = refreshing,
                                onRefresh = viewModel::refresh,
                                modifier = Modifier.fillMaxSize()
                            ) {
                                val bottomReserve = padding.calculateBottomPadding() +
                                    LocalBottomBarInset.current +
                                    if (showMobileSelectionDock) 74.dp else 16.dp
                                when {
                                    media.isInitialLoad || !state.loaded -> {
                                        val list = state.viewMode == ViewMode.LIST
                                        val edge = if (list) 12.dp else 16.dp
                                        GallerySkeleton(
                                            columns = effectiveMediaColumns,
                                            list = list,
                                            contentPadding = PaddingValues(start = edge, end = edge, top = edge, bottom = edge + bottomReserve)
                                        )
                                    }

                                    media.itemCount == 0 -> Box(
                                        modifier = Modifier.fillMaxSize().padding(24.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        ArzhivaEmptyState(
                                            icon = Icons.Outlined.Photo,
                                            title = stringResource(Res.string.gallery_no_media),
                                            description = stringResource(Res.string.gallery_photos_videos_appear_here)
                                        )
                                    }

                                    state.viewMode == ViewMode.LIST -> Box(Modifier.fillMaxSize()) {
                                        LazyColumn(
                                            state = mediaListState,
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .keyboardCollection(listKeyboard, media.itemCount, shortcuts, label = stringResource(Res.string.nav_gallery))
                                                .pinchZoom(onZoomIn = viewModel::zoomIn, onZoomOut = viewModel::zoomOut)
                                                .then(if (pointer) locator.modifier else listDragSelect)
                                                .then(background),
                                            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = bottomReserve)
                                                .add(end = if (pointer) FastScrollerGutter - 8.dp else 0.dp),
                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            items(count = media.itemCount, key = media.itemKey { it.key }) { index ->
                                                when (val item = media[index]) {
                                                    is GalleryListItem.DayHeader -> DayHeaderRow(item.dayStartMillis, Modifier.animateItem())
                                                    is GalleryListItem.Media -> {
                                                        val file = item.file
                                                        FileListItem(
                                                            file = file,
                                                            selected = file.id in state.selection,
                                                            checked = file.id in state.selection && ticks,
                                                            selectionMode = state.selectionMode,
                                                            onClick = {
                                                                if (state.selectionMode && !pointer) viewModel.toggleSelection(file.id)
                                                                else onOpenFile(file.id, previewSequence)
                                                            },
                                                            onLongClick = { viewModel.toggleSelection(file.id) },
                                                            modifier = Modifier
                                                                .then(pointerItem(index))
                                                                .keyboardCollectionItem(listKeyboard, index)
                                                                .animateItem()
                                                        )
                                                    }
                                                    null -> ListItemSkeleton(rememberShimmerBrush())
                                                }
                                            }
                                        }
                                        FastScroller(
                                            state = mediaListState,
                                            model = lineModel,
                                            label = dateLabel,
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                                .padding(top = 8.dp, bottom = bottomReserve)
                                        )
                                    }

                                    else -> Box(Modifier.fillMaxSize()) {
                                        LazyVerticalGrid(
                                            state = mediaGridState,
                                            columns = GridCells.Fixed(effectiveMediaColumns),
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .keyboardCollection(gridKeyboard, media.itemCount, shortcuts, label = stringResource(Res.string.nav_gallery))
                                                .pinchZoom(onZoomIn = viewModel::zoomIn, onZoomOut = viewModel::zoomOut)
                                                .then(if (pointer) locator.modifier else gridDragSelect)
                                                .then(background),
                                            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = bottomReserve)
                                                .add(end = if (pointer) FastScrollerGutter - 8.dp else 0.dp),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            items(
                                                count = media.itemCount,
                                                key = media.itemKey { it.key },
                                                span = { index ->
                                                    if (media.peek(index) is GalleryListItem.DayHeader) GridItemSpan(maxLineSpan)
                                                    else GridItemSpan(1)
                                                }
                                            ) { index ->
                                                when (val item = media[index]) {
                                                    is GalleryListItem.DayHeader -> DayHeaderRow(item.dayStartMillis, Modifier.animateItem())
                                                    is GalleryListItem.Media -> {
                                                        val file = item.file
                                                        FileGridItem(
                                                            file = file,
                                                            selected = file.id in state.selection,
                                                            checked = file.id in state.selection && ticks,
                                                            compact = true,
                                                            onClick = {
                                                                if (state.selectionMode && !pointer) viewModel.toggleSelection(file.id)
                                                                else onOpenFile(file.id, previewSequence)
                                                            },
                                                            onLongClick = { viewModel.toggleSelection(file.id) },
                                                            modifier = Modifier
                                                                .then(pointerItem(index))
                                                                .keyboardCollectionItem(gridKeyboard, index)
                                                                .animateItem()
                                                        )
                                                    }
                                                    null -> GridItemSkeleton(rememberShimmerBrush(), compact = true)
                                                }
                                            }
                                        }
                                        FastScroller(
                                            state = mediaGridState,
                                            model = lineModel,
                                            label = dateLabel,
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                                .padding(top = 8.dp, bottom = bottomReserve)
                                        )
                                    }
                                }
                            }
                        }

                        if (inspectedFile != null) {
                            ArzhivaFileInspectorPanel(
                                file = inspectedFile,
                                onOpenPreview = { onOpenFile(inspectedFile.id, previewSequence) },
                                onDownload = viewModel::downloadSelected,
                                onRename = viewModel::requestRenameSelected,
                                onTrash = { confirmTrash = true },
                                onDismiss = viewModel::clearSelection,
                                modifier = Modifier
                                    .width(inspectorWidth)
                                    .fillMaxHeight()
                                    .padding(top = 10.dp, bottom = 12.dp, end = 12.dp)
                            )
                        }
                    }
                }
            }

            AnimatedVisibility(
                visible = showMobileSelectionDock,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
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
                            contentDescription = stringResource(if (allSelected) Res.string.common_deselect_all else Res.string.common_select_all),
                            onClick = { if (allSelected) viewModel.clearSelection() else viewModel.selectAll() }
                        )
                        ArzhivaGlassIconButton(
                            icon = Icons.AutoMirrored.Filled.DriveFileMove,
                            contentDescription = stringResource(Res.string.files_move_to),
                            onClick = { showMovePicker = true }
                        )
                        ArzhivaGlassIconButton(
                            icon = Icons.Filled.DeleteOutline,
                            contentDescription = stringResource(Res.string.common_move_trash),
                            onClick = { confirmTrash = true },
                            tone = ArzhivaTone.DANGER
                        )
                        Box {
                            ArzhivaGlassIconButton(
                                icon = Icons.Filled.MoreVert,
                                contentDescription = stringResource(Res.string.common_actions),
                                onClick = { showSelectionOverflow = true }
                            )
                            ActionMenu(
                                expanded = showSelectionOverflow,
                                onDismissRequest = { showSelectionOverflow = false },
                                actions = selectionActions
                            )
                        }
                    }
                }
            }
        }
    }
}

private const val TAB_SCROLL_THRESHOLD = 6f
