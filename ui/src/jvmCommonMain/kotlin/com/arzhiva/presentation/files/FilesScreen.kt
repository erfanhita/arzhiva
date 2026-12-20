package com.arzhiva.presentation.files

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import com.arzhiva.presentation.designsystem.icons.ArzhivaIcons as Icons
import com.arzhiva.presentation.designsystem.icons.automirrored.filled.DriveFileMove
import com.arzhiva.presentation.designsystem.icons.automirrored.filled.Sort
import com.arzhiva.presentation.designsystem.icons.automirrored.filled.ViewList
import com.arzhiva.presentation.designsystem.icons.filled.Add
import com.arzhiva.presentation.designsystem.icons.filled.Archive
import com.arzhiva.presentation.designsystem.icons.filled.CleaningServices
import com.arzhiva.presentation.designsystem.icons.filled.Close
import com.arzhiva.presentation.designsystem.icons.filled.ContentCopy
import com.arzhiva.presentation.designsystem.icons.filled.CreateNewFolder
import com.arzhiva.presentation.designsystem.icons.filled.DeleteOutline
import com.arzhiva.presentation.designsystem.icons.filled.Deselect
import com.arzhiva.presentation.designsystem.icons.filled.Download
import com.arzhiva.presentation.designsystem.icons.filled.DriveFileRenameOutline
import com.arzhiva.presentation.designsystem.icons.filled.DriveFolderUpload
import com.arzhiva.presentation.designsystem.icons.filled.CleaningServices
import com.arzhiva.presentation.designsystem.icons.filled.EditNote
import com.arzhiva.presentation.designsystem.icons.filled.FolderOpen
import com.arzhiva.presentation.designsystem.icons.filled.GridView
import com.arzhiva.presentation.designsystem.icons.filled.MoreVert
import com.arzhiva.presentation.designsystem.icons.filled.OfflinePin
import com.arzhiva.presentation.designsystem.icons.filled.Search
import com.arzhiva.presentation.designsystem.icons.filled.SelectAll
import com.arzhiva.presentation.designsystem.icons.filled.Share
import com.arzhiva.presentation.designsystem.icons.filled.Star
import com.arzhiva.presentation.designsystem.icons.filled.StarOutline
import com.arzhiva.presentation.designsystem.icons.filled.Storage
import com.arzhiva.presentation.designsystem.icons.filled.Tune
import com.arzhiva.presentation.designsystem.icons.filled.Upload
import com.arzhiva.presentation.designsystem.icons.filled.VisibilityOff
import com.arzhiva.presentation.designsystem.icons.outlined.CloudUpload
import com.arzhiva.presentation.designsystem.icons.outlined.DeleteOutline
import com.arzhiva.presentation.designsystem.icons.outlined.FolderOff
import com.arzhiva.presentation.designsystem.icons.outlined.Info
import com.arzhiva.presentation.designsystem.icons.rounded.Close
import com.arzhiva.presentation.designsystem.icons.rounded.Refresh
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
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.paging.LoadState
import androidx.paging.compose.collectAsLazyPagingItems
import com.arzhiva.domain.downloader.MediaDownloadStatus
import com.arzhiva.domain.model.ViewMode
import com.arzhiva.domain.repository.StorageSourceRepository
import com.arzhiva.domain.storage.DeviceFileCategory
import com.arzhiva.domain.storage.StorageProviderType
import com.arzhiva.presentation.channels.AddSourceDialog
import com.arzhiva.presentation.downloader.DownloaderViewModel
import com.arzhiva.presentation.downloader.MediaFormatPickerSheet
import com.arzhiva.presentation.common.AppBackHandler
import com.arzhiva.presentation.common.CollectSnackbarMessages
import com.arzhiva.presentation.common.Formatters
import com.arzhiva.presentation.common.add
import com.arzhiva.presentation.common.isInitialLoad
import com.arzhiva.presentation.common.rememberPosition
import com.arzhiva.presentation.common.resolve
import com.arzhiva.presentation.components.menu.ActionMenu
import com.arzhiva.presentation.components.menu.BottomBarSnackbarHost
import com.arzhiva.presentation.components.dialog.BlockingProgressDialog
import com.arzhiva.presentation.components.dialog.ConfirmDialog
import com.arzhiva.presentation.components.dialog.DeleteChoiceDialog
import com.arzhiva.presentation.components.dialog.UploadReviewDialog
import com.arzhiva.presentation.components.file.FileInfoSheet
import com.arzhiva.presentation.components.file.FolderInfoSheet
import com.arzhiva.presentation.components.menu.MenuAction
import com.arzhiva.presentation.components.pointer.PointerMenu
import com.arzhiva.presentation.components.dialog.RenameDialog
import com.arzhiva.presentation.components.menu.SortMenu
import com.arzhiva.presentation.components.collection.DesktopSelectionRibbon
import com.arzhiva.presentation.components.collection.ArzhivaFileInspectorPanel
import com.arzhiva.presentation.components.collection.responsiveGridColumns
import com.arzhiva.presentation.components.skeleton.CollectionSkeleton
import com.arzhiva.presentation.designsystem.LocalArzhivaPalette
import com.arzhiva.presentation.designsystem.ArzhivaActionDivider
import com.arzhiva.presentation.designsystem.ArzhivaActionPill
import com.arzhiva.presentation.designsystem.ArzhivaActionSegment
import com.arzhiva.presentation.designsystem.ArzhivaEmptyState
import com.arzhiva.presentation.designsystem.ArzhivaGlassDialog
import com.arzhiva.presentation.designsystem.ArzhivaGlassIconButton
import com.arzhiva.presentation.designsystem.ArzhivaGlassSurface
import com.arzhiva.presentation.designsystem.ArzhivaGlassVariant
import com.arzhiva.presentation.designsystem.ArzhivaInlineBanner
import com.arzhiva.presentation.designsystem.ArzhivaMotion
import com.arzhiva.presentation.designsystem.ArzhivaPrimaryButton
import com.arzhiva.presentation.designsystem.ArzhivaSecondaryButton
import com.arzhiva.presentation.designsystem.ArzhivaSpacing
import com.arzhiva.presentation.designsystem.ArzhivaTone
import com.arzhiva.presentation.designsystem.ArzhivaTopBar
import com.arzhiva.presentation.navigation.LocalBottomBarInset
import com.arzhiva.presentation.platform.picker.FileDropArea
import com.arzhiva.presentation.platform.system.LocalDeleteConsentLauncher
import com.arzhiva.presentation.platform.system.LocalFileRevealer
import com.arzhiva.presentation.platform.system.LocalFileSharer
import com.arzhiva.presentation.platform.picker.LocalFolderPicker
import com.arzhiva.presentation.platform.picker.LocalMultiFilePicker
import com.arzhiva.presentation.platform.system.LocalPlatformCapabilities
import com.arzhiva.presentation.platform.picker.PickResult
import com.arzhiva.presentation.preview.PreviewSequence
import com.arzhiva.resources.Res
import com.arzhiva.resources.common_actions
import com.arzhiva.resources.common_add
import com.arzhiva.resources.common_add_cloud
import com.arzhiva.resources.common_add_favorites
import com.arzhiva.resources.common_back
import com.arzhiva.resources.common_cancel
import com.arzhiva.resources.common_clear_selection
import com.arzhiva.resources.common_confirm_trash_count_title
import com.arzhiva.resources.common_create
import com.arzhiva.resources.common_delete
import com.arzhiva.resources.common_delete_count_title
import com.arzhiva.resources.common_delete_count_title_plural
import com.arzhiva.resources.common_deselect_all
import com.arzhiva.resources.common_download
import com.arzhiva.resources.common_free_space
import com.arzhiva.resources.common_free_space_short
import com.arzhiva.resources.common_make_available_offline
import com.arzhiva.resources.common_move_trash
import com.arzhiva.resources.common_organize
import com.arzhiva.resources.common_refresh
import com.arzhiva.resources.common_remove_from_offline
import com.arzhiva.resources.common_rename
import com.arzhiva.resources.common_restore_trash_emptied
import com.arzhiva.resources.common_select_all
import com.arzhiva.resources.common_selection_count
import com.arzhiva.resources.common_share
import com.arzhiva.resources.common_show_free_space
import com.arzhiva.resources.common_sign_in
import com.arzhiva.resources.common_sign_in_telegram
import com.arzhiva.resources.common_storage_actions
import com.arzhiva.resources.common_switch_view
import com.arzhiva.resources.common_upload
import com.arzhiva.resources.files_connect_tg_desc
import com.arzhiva.resources.files_free_device_subtitle_alt
import com.arzhiva.resources.home_connect_tg_title
import com.arzhiva.resources.home_free_confirm_title
import com.arzhiva.resources.nav_trash
import com.arzhiva.resources.files_add_files
import com.arzhiva.resources.files_add_folder
import com.arzhiva.resources.files_archive
import com.arzhiva.resources.files_back_import_appear
import com.arzhiva.resources.files_copy
import com.arzhiva.resources.files_copy_here
import com.arzhiva.resources.files_copy_to
import com.arzhiva.resources.files_delete_local
import com.arzhiva.resources.files_delete_local_copies
import com.arzhiva.resources.files_file_exists_message
import com.arzhiva.resources.files_file_keep_both
import com.arzhiva.resources.files_file_replace
import com.arzhiva.resources.files_files_exist_message
import com.arzhiva.resources.files_files_exist_title
import com.arzhiva.resources.files_folder_exists_message
import com.arzhiva.resources.files_folder_exists_title
import com.arzhiva.resources.files_folder_keep_both
import com.arzhiva.resources.files_folder_merge
import com.arzhiva.resources.files_folders_exist_message
import com.arzhiva.resources.files_folders_exist_title
import com.arzhiva.resources.files_hide
import com.arzhiva.resources.files_move
import com.arzhiva.resources.files_move_here
import com.arzhiva.resources.files_move_to
import com.arzhiva.resources.files_new_folder
import com.arzhiva.resources.files_nothing_here_yet
import com.arzhiva.resources.files_only_files_verified_telegram
import com.arzhiva.resources.files_rename_file
import com.arzhiva.resources.files_rename_folder
import com.arzhiva.resources.files_search
import com.arzhiva.resources.files_share_destination_confirm
import com.arzhiva.resources.files_share_destination_title
import com.arzhiva.resources.files_show_in_file_manager
import com.arzhiva.resources.files_sort
import com.arzhiva.resources.info_details
import com.arzhiva.presentation.common.extractedAccountEmail
import com.arzhiva.presentation.common.localizedDisplayName
import com.arzhiva.presentation.common.localizedShortName
import com.arzhiva.resources.files_item_count_one
import com.arzhiva.resources.files_item_count_other
import com.arzhiva.resources.files_selected_count
import com.arzhiva.resources.files_tg_not_connected_sub
import com.arzhiva.resources.nav_my_data
import com.arzhiva.resources.note_edit_action
import com.arzhiva.resources.note_new
import com.arzhiva.resources.preview_remove_favorites
import com.arzhiva.resources.preview_share_chooser_title
import java.io.File
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

/**
 * MyData — ARZHIVA Pro File Workspace:
 * Dedicated hierarchical file & folder browser with:
 * - Breadcrumb navigation & category filters
 * - Switchable Grid & List layouts
 * - Desktop persistent Frosted Inspector Panel, right-click context menu, drag-drop, shortcuts
 * - Mobile thumb-zone floating multi-select Glass Action Dock & modal Glass Info Sheets
 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun FilesScreen(
    focusFileId: String? = null,
    onOpenFolder: (String) -> Unit,
    onOpenCrumb: (String?) -> Unit,
    onOpenFile: (String, PreviewSequence) -> Unit,
    onOpenSearch: () -> Unit,
    onNewNote: (String?) -> Unit,
    onEditNote: (String, String) -> Unit,
    onBack: (() -> Unit)?,
    onOpenGallery: () -> Unit = {},
    onOpenLocalFile: (String) -> Unit = {},
    onOpenNearby: () -> Unit = {},
    onOpenTrash: () -> Unit = {},
    onOpenDeviceTrash: () -> Unit = onOpenTrash,
    onConnectTelegram: () -> Unit = {},
    downloaderViewModel: DownloaderViewModel? = null,
    viewModel: FilesViewModel = koinViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val renameTarget by viewModel.renameTarget.collectAsStateWithLifecycle()
    val files = viewModel.pagedFiles.collectAsLazyPagingItems()
    val infoTarget by viewModel.infoTarget.collectAsStateWithLifecycle()
    val refreshing by viewModel.refreshing.collectAsStateWithLifecycle()
    val allSelected by viewModel.allSelected.collectAsStateWithLifecycle()
    val storageSources by viewModel.storageSources.collectAsStateWithLifecycle()
    val activeChannelId by viewModel.activeChannelId.collectAsStateWithLifecycle()
    val reclaimableBytes by viewModel.reclaimableBytes.collectAsStateWithLifecycle()
    val hideFreeSpaceBanner by viewModel.hideFreeSpaceBanner.collectAsStateWithLifecycle()
    val nearbyPeers by viewModel.nearbyPeers.collectAsStateWithLifecycle()
    val multiSourceState by viewModel.multiSourceState.collectAsStateWithLifecycle()
    val browsingExternalSource = multiSourceState.activeSource != null &&
        multiSourceState.activeSource?.type != StorageProviderType.TELEGRAM
    val isDownloadsDrive = multiSourceState.activeSource?.id == StorageSourceRepository.LOCAL_DOWNLOADS_SOURCE_ID
    val downloaderState = downloaderViewModel?.uiState?.collectAsStateWithLifecycle()?.value
    val snackbarHostState = remember { SnackbarHostState() }

    if (downloaderViewModel != null) {
        CollectSnackbarMessages(downloaderViewModel.messages, snackbarHostState)
        val completedIds = remember(downloaderState?.tasks) {
            downloaderState?.tasks
                ?.filter { it.status == MediaDownloadStatus.COMPLETED }
                ?.map { it.id }
                ?.toSet()
                .orEmpty()
        }
        var lastCompletedIds by remember { mutableStateOf(completedIds) }
        LaunchedEffect(completedIds, isDownloadsDrive) {
            val hasNewCompletion = completedIds.any { it !in lastCompletedIds }
            lastCompletedIds = completedIds
            if (isDownloadsDrive && hasNewCompletion) {
                viewModel.refreshSource(silent = true)
            }
        }
        downloaderState?.extractedInfo?.let { info ->
            MediaFormatPickerSheet(
                info = info,
                state = downloaderState,
                onDismiss = downloaderViewModel::dismissPicker,
                onModeChange = downloaderViewModel::setAdvancedMode,
                onSelectPreset = downloaderViewModel::selectPreset,
                onSelectFormat = downloaderViewModel::selectFormat,
                onToggleAutoUpload = downloaderViewModel::setAutoUploadToCloud,
                onSelectRemoteSource = downloaderViewModel::selectRemoteSource,
                onRemoteFolderChanged = downloaderViewModel::setRemoteFolderPath,
                onConfirmDownload = downloaderViewModel::enqueueSelectedDownload
            )
        }
        downloaderState?.pendingDuplicate?.let { duplicate ->
            DuplicateDownloadDialog(
                conflict = duplicate,
                onOpenExisting = duplicate.existingLocalPath?.let { existingPath ->
                    {
                        downloaderViewModel.dismissDuplicate()
                        onOpenLocalFile(existingPath)
                    }
                },
                onResolve = downloaderViewModel::resolveDuplicate,
                onDismiss = downloaderViewModel::dismissDuplicate
            )
        }
    }
    val palette = LocalArzhivaPalette.current
    val capabilities = LocalPlatformCapabilities.current

    var showCreateFolder by remember { mutableStateOf(false) }
    var confirmDeleteLocal by remember { mutableStateOf(false) }
    var confirmFreeAllSpace by remember { mutableStateOf(false) }
    var showSortMenu by remember { mutableStateOf(false) }
    var showAddMenu by remember { mutableStateOf(false) }
    var showMovePicker by remember { mutableStateOf(false) }
    var showCopyPicker by remember { mutableStateOf(false) }
    var showSelectionOverflow by remember { mutableStateOf(false) }
    var confirmTrash by remember { mutableStateOf(false) }
    var showAddCloudDialog by remember { mutableStateOf(false) }

    val uploadPicker = LocalMultiFilePicker.current
    val onPickUploads: () -> Unit = {
        if (browsingExternalSource && multiSourceState.activeSource?.type != StorageProviderType.LOCAL) {
            uploadPicker.pick { references ->
                if (references.isNotEmpty()) viewModel.uploadPickedToActiveSource(references)
            }
        } else if (!state.isTelegramConfigured) {
            onConnectTelegram()
        } else {
            uploadPicker.pick { references ->
                if (references.isNotEmpty()) viewModel.requestVaultUploadReview(references)
            }
        }
    }
    val folderUploadPicker = LocalFolderPicker.current
    val onPickUploadFolder: () -> Unit = {
        if (browsingExternalSource && multiSourceState.activeSource?.type != StorageProviderType.LOCAL) {
            folderUploadPicker.pick { result ->
                if (result is PickResult.Picked) viewModel.uploadPickedToActiveSource(listOf(result.path))
            }
        } else if (!state.isTelegramConfigured) {
            onConnectTelegram()
        } else {
            folderUploadPicker.pick { result ->
                if (result is PickResult.Picked) viewModel.requestVaultUploadReview(listOf(result.path))
            }
        }
    }

    val deleteConsentLauncher = LocalDeleteConsentLauncher.current
    CollectSnackbarMessages(viewModel.messages, snackbarHostState)
    LaunchedEffect(Unit) {
        viewModel.deleteConsentRequests.collect { request ->
            deleteConsentLauncher.launch(request) { granted ->
                if (granted) viewModel.retryLocalCopyRemoval()
            }
        }
    }

    val working by viewModel.working.collectAsStateWithLifecycle()
    val workingCancellable by viewModel.workingCancellable.collectAsStateWithLifecycle()
    working?.let {
        BlockingProgressDialog(
            message = it.resolve(),
            cancelLabel = if (workingCancellable) "Cancel & Clean Up" else null,
            onCancel = if (workingCancellable) viewModel::cancelActiveBatchAndCleanup else null
        )
    }

    val uploadReview by viewModel.uploadReview.collectAsStateWithLifecycle()
    uploadReview?.let { review ->
        UploadReviewDialog(
            state = review,
            onConfirm = viewModel::confirmPendingUpload,
            onDismiss = viewModel::dismissUploadReview,
            onDeleteAfterUploadChange = viewModel::setUploadDeleteAfterUpload
        )
    }

    AppBackHandler(
        enabled = state.selectionMode ||
            (browsingExternalSource && (
                multiSourceState.selectionMode ||
                    multiSourceState.deviceCategory != DeviceFileCategory.FOLDERS ||
                    multiSourceState.currentPath.isNotBlank()
                ))
    ) {
        when {
            browsingExternalSource && multiSourceState.selectionMode -> viewModel.clearSourceSelection()
            browsingExternalSource && multiSourceState.deviceCategory != DeviceFileCategory.FOLDERS ->
                viewModel.selectDeviceCategory(DeviceFileCategory.FOLDERS)
            browsingExternalSource && multiSourceState.currentPath.isNotBlank() -> viewModel.navigateSourceUp()
            state.selectionMode -> viewModel.clearSelection()
        }
    }
    val clickSelected by viewModel.clickSelection.collectAsStateWithLifecycle()
    val plainClick = capabilities.usesPointerSelection && clickSelected

    val selectionActions = if (state.selectionMode) {
        val fileRevealer = LocalFileRevealer.current
        val revealPath = state.capabilities.soleLocalPath
            ?.takeIf { path -> remember(path) { File(path).exists() } }
        val editableNote = state.capabilities.canEditNote &&
            state.selectionCount == 1 &&
            state.folderSelection.isEmpty()
        val filesOnly = !state.folderInSelection

        val organize = buildList {
            add(
                MenuAction(
                    label = stringResource(
                        if (state.allSelectedFavorite) Res.string.preview_remove_favorites
                        else Res.string.common_add_favorites
                    ),
                    icon = if (state.allSelectedFavorite) Icons.Filled.Star else Icons.Filled.StarOutline
                ) { viewModel.favoriteSelected(!state.allSelectedFavorite) }
            )
            add(
                MenuAction(
                    label = stringResource(
                        if (state.allSelectedAvailableOffline) Res.string.common_remove_from_offline
                        else Res.string.common_make_available_offline
                    ),
                    icon = Icons.Filled.OfflinePin
                ) { viewModel.setSelectedAvailableOffline(!state.allSelectedAvailableOffline) }
            )
            add(
                MenuAction(
                    label = stringResource(Res.string.files_hide),
                    icon = Icons.Filled.VisibilityOff
                ) { viewModel.hideSelected(true) }
            )
            add(
                MenuAction(
                    label = stringResource(Res.string.files_archive),
                    icon = Icons.Filled.Archive
                ) { viewModel.archiveSelected(true) }
            )
        }

        val storage = buildList {
            if (state.folderInSelection || state.capabilities.canDownload) {
                add(
                    MenuAction(
                        label = stringResource(Res.string.common_download),
                        icon = Icons.Filled.Download
                    ) { viewModel.downloadSelected() }
                )
            }
            if (filesOnly && state.capabilities.canUpload) {
                add(
                    MenuAction(
                        label = stringResource(Res.string.common_upload),
                        icon = Icons.Filled.Upload
                    ) {
                        if (!state.isTelegramConfigured) onConnectTelegram()
                        else viewModel.uploadSelected()
                    }
                )
            }
            if (filesOnly && state.capabilities.canFreeUpSpace) {
                add(
                    MenuAction(
                        label = stringResource(Res.string.common_free_space),
                        icon = Icons.Filled.CleaningServices
                    ) { confirmDeleteLocal = true }
                )
            }
            if (fileRevealer != null && revealPath != null) {
                add(
                    MenuAction(
                        label = stringResource(Res.string.files_show_in_file_manager),
                        icon = Icons.Filled.FolderOpen
                    ) { fileRevealer.reveal(revealPath) }
                )
            }
        }

        buildList {
            if (filesOnly) {
                add(
                    MenuAction(
                        label = stringResource(Res.string.common_share),
                        icon = Icons.Filled.Share
                    ) { viewModel.shareSelected() }
                )
            }
            if (state.selectionCount == 1) {
                add(
                    MenuAction(
                        label = stringResource(Res.string.common_rename),
                        icon = Icons.Filled.DriveFileRenameOutline
                    ) { viewModel.requestRenameSelected() }
                )
            }
            if (filesOnly) {
                add(
                    MenuAction(
                        label = stringResource(Res.string.files_copy),
                        icon = Icons.Filled.ContentCopy
                    ) { showCopyPicker = true }
                )
            }
            if (storage.isNotEmpty()) {
                add(
                    MenuAction(
                        label = stringResource(Res.string.common_storage_actions),
                        icon = Icons.Filled.Storage,
                        children = storage
                    )
                )
            }
            add(
                MenuAction(
                    label = stringResource(Res.string.common_organize),
                    icon = Icons.Filled.Tune,
                    children = organize
                )
            )
            if (editableNote) {
                add(
                    MenuAction(
                        label = stringResource(Res.string.note_edit_action),
                        icon = Icons.Filled.EditNote
                    ) { viewModel.editSelectedNote() }
                )
            }
            if (state.selectionCount == 1) {
                add(
                    MenuAction(
                        label = stringResource(Res.string.info_details),
                        icon = Icons.Outlined.Info
                    ) { viewModel.showInfoForSelection() }
                )
            }
            add(
                MenuAction(
                    label = stringResource(Res.string.common_move_trash),
                    icon = Icons.Filled.DeleteOutline
                ) { confirmTrash = true }
            )
        }
    } else {
        emptyList()
    }

    var contextMenuAt by remember { mutableStateOf<Offset?>(null) }
    var backgroundMenuAt by remember { mutableStateOf<Offset?>(null) }
    var screenOrigin by remember { mutableStateOf(Offset.Zero) }
    var contextCreatedSelection by remember { mutableStateOf(false) }

    val backgroundActions = listOf(
        MenuAction(
            label = stringResource(Res.string.files_new_folder),
            icon = Icons.Filled.CreateNewFolder
        ) { showCreateFolder = true },
        MenuAction(
            label = stringResource(Res.string.files_add_files),
            icon = Icons.Filled.Upload
        ) { onPickUploads() },
        MenuAction(
            label = stringResource(Res.string.files_add_folder),
            icon = Icons.Filled.DriveFolderUpload
        ) { onPickUploadFolder() },
        MenuAction(
            label = stringResource(Res.string.note_new),
            icon = Icons.Filled.EditNote
        ) { onNewNote(state.folderId) }
    )

    val gridState = rememberLazyGridState()
    gridState.rememberPosition(viewModel.listPosition, state.folders.size + files.itemCount)

    var fabVisible by remember { mutableStateOf(true) }
    val listScrolls by remember {
        derivedStateOf { gridState.canScrollForward || gridState.canScrollBackward }
    }
    LaunchedEffect(listScrolls) { if (!listScrolls) fabVisible = true }
    val fabScrollConnection = remember {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (!listScrolls) return Offset.Zero
                when {
                    available.y < -FAB_SCROLL_THRESHOLD -> fabVisible = false
                    available.y > FAB_SCROLL_THRESHOLD -> fabVisible = true
                }
                return Offset.Zero
            }
        }
    }

    var highlightedFileId by remember(focusFileId) { mutableStateOf<String?>(null) }
    LaunchedEffect(focusFileId) {
        val target = focusFileId ?: return@LaunchedEffect
        snapshotFlow { files.itemCount to files.loadState.refresh }
            .first { (count, refresh) -> count > 0 && refresh !is LoadState.Loading }

        var start = 0
        var rounds = 0
        while (start < files.itemCount && rounds++ < FOCUS_PAGE_LIMIT) {
            val end = minOf(start + FOCUS_WINDOW, files.itemCount)
            val missing = (start until end).firstOrNull { files.peek(it) == null }
            if (missing != null) {
                files[missing]
                withTimeoutOrNull(FOCUS_PAGE_WAIT_MS.milliseconds) {
                    snapshotFlow { files.peek(missing) }.first { it != null }
                } ?: return@LaunchedEffect
            }
            val index = (start until end).firstOrNull { files.peek(it)?.id == target }
            if (index != null) {
                gridState.animateScrollToItem(state.folders.size + index)
                highlightedFileId = target
                delay(FOCUS_HIGHLIGHT_MS.milliseconds)
                highlightedFileId = null
                return@LaunchedEffect
            }
            start = end
        }
    }

    val density = LocalDensity.current
    var snackbarHeight by remember { mutableStateOf(0.dp) }
    val fabLift by animateDpAsState(targetValue = snackbarHeight, label = "fabLift")

    FileDropArea(onDropped = { references -> viewModel.requestVaultUploadReview(references) }) {
        Box(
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
            PointerMenu(
                at = backgroundMenuAt?.minus(screenOrigin),
                actions = backgroundActions,
                onDismiss = { backgroundMenuAt = null }
            )

            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val isDesktopWide = maxWidth >= 720.dp
                val singleSelectedId = state.selection.singleOrNull()?.takeIf {
                    state.folderSelection.isEmpty()
                }
                val inspectedFile = infoTarget ?: singleSelectedId?.let { id ->
                    files.itemSnapshotList.items.firstOrNull { it.id == id }
                }
                val inspectorWidth = if (maxWidth >= 1080.dp) ArzhivaSpacing.InspectorWidth else 276.dp
                val inspectorFile = inspectedFile?.takeIf { maxWidth >= 900.dp }
                val gridAvailableWidth = if (inspectorFile != null) {
                    (maxWidth - inspectorWidth).coerceAtLeast(320.dp)
                } else {
                    maxWidth
                }
                val responsiveColumns = if (state.viewMode == ViewMode.GRID) {
                    responsiveGridColumns(
                        availableWidth = gridAvailableWidth,
                        preferredColumns = state.gridSize,
                        targetBaseDp = 156f,
                        maxColumns = 8
                    )
                } else {
                    1
                }
                val showMobileSelectionDock = !isDesktopWide && state.selectionMode && !plainClick

                Scaffold(
                    containerColor = Color.Transparent,
                    contentWindowInsets = WindowInsets(0, 0, 0, 0),
                    snackbarHost = {},
                    topBar = {
                        ArzhivaTopBar(
                            title = when {
                                browsingExternalSource && multiSourceState.deviceCategory != DeviceFileCategory.FOLDERS ->
                                    multiSourceState.activeSource?.localizedShortName() ?: stringResource(Res.string.nav_my_data)
                                browsingExternalSource && multiSourceState.currentPath.isNotBlank() ->
                                    multiSourceState.currentLabel.ifBlank {
                                        multiSourceState.activeSource?.localizedShortName() ?: stringResource(Res.string.nav_my_data)
                                    }
                                browsingExternalSource ->
                                    multiSourceState.activeSource?.localizedShortName() ?: stringResource(Res.string.nav_my_data)
                                state.folderId != null -> state.folderName.resolve()
                                else -> stringResource(Res.string.nav_my_data)
                            },
                            subtitle = if (browsingExternalSource) {
                                val source = multiSourceState.activeSource
                                val email = source?.extractedAccountEmail()
                                val sourceMeta = if (!email.isNullOrBlank()) {
                                    "\u2066$email\u2069"
                                } else {
                                    source?.localizedShortName() ?: stringResource(Res.string.nav_my_data)
                                }
                                when {
                                    multiSourceState.selectionMode ->
                                        stringResource(Res.string.files_selected_count, multiSourceState.selectionCount)
                                    multiSourceState.loading -> sourceMeta
                                    else -> {
                                        val count = multiSourceState.entries.size
                                        val countText = if (count == 1) {
                                            stringResource(Res.string.files_item_count_one, count)
                                        } else {
                                            stringResource(Res.string.files_item_count_other, count)
                                        }
                                        "$sourceMeta · $countText"
                                    }
                                }
                            } else if (!state.isTelegramConfigured) {
                                stringResource(Res.string.files_tg_not_connected_sub)
                            } else {
                                val count = state.folders.size + files.itemCount
                                buildString {
                                    append(state.activeFilter.label)
                                    if (state.selectionMode && !plainClick) {
                                        append(" · ")
                                        append(stringResource(Res.string.common_selection_count, state.selectionCount))
                                    } else if (count > 0) {
                                        append(" · ")
                                        append(
                                            if (count == 1) {
                                                stringResource(Res.string.files_item_count_one, count)
                                            } else {
                                                stringResource(Res.string.files_item_count_other, count)
                                            }
                                        )
                                    }
                                }
                            },
                            onBack = when {
                                browsingExternalSource && multiSourceState.deviceCategory != DeviceFileCategory.FOLDERS -> {
                                    { viewModel.selectDeviceCategory(DeviceFileCategory.FOLDERS) }
                                }
                                browsingExternalSource && multiSourceState.currentPath.isNotBlank() ->
                                    viewModel::navigateSourceUp
                                else -> onBack
                            },
                            backContentDescription = stringResource(Res.string.common_back),
                            actions = {
                                if (browsingExternalSource) {
                                    if (reclaimableBytes > 0L && hideFreeSpaceBanner) {
                                        ArzhivaGlassIconButton(
                                            icon = Icons.Filled.CleaningServices,
                                            contentDescription = stringResource(Res.string.common_show_free_space),
                                            tone = ArzhivaTone.TEAL,
                                            onClick = { viewModel.setHideFreeSpaceBanner(false) }
                                        )
                                    }
                                    ArzhivaGlassIconButton(
                                        icon = Icons.Filled.Search,
                                        contentDescription = stringResource(Res.string.files_search),
                                        onClick = onOpenSearch
                                    )
                                    if (isDesktopWide) {
                                        ArzhivaPrimaryButton(
                                            text = stringResource(Res.string.common_add_cloud),
                                            icon = Icons.Filled.Add,
                                            onClick = { showAddCloudDialog = true },
                                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                                        )
                                    }
                                } else if (!state.isTelegramConfigured) {
                                    ArzhivaGlassIconButton(
                                        icon = Icons.Filled.Search,
                                        contentDescription = stringResource(Res.string.files_search),
                                        onClick = onOpenSearch
                                    )
                                    ArzhivaPrimaryButton(
                                        text = stringResource(Res.string.common_sign_in),
                                        onClick = onConnectTelegram,
                                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                                    )
                                } else {
                                    ArzhivaActionPill(height = 38.dp) {
                                        if (!capabilities.supportsPullToRefresh) {
                                            if (refreshing) {
                                                Box(
                                                    modifier = Modifier.size(38.dp),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    CircularProgressIndicator(
                                                        modifier = Modifier.size(16.dp),
                                                        strokeWidth = 2.dp,
                                                        color = palette.accentPrimary
                                                    )
                                                }
                                            } else {
                                                ArzhivaActionSegment(
                                                    icon = Icons.Rounded.Refresh,
                                                    contentDescription = stringResource(Res.string.common_refresh),
                                                    size = 38.dp,
                                                    onClick = viewModel::refresh
                                                )
                                            }
                                            ArzhivaActionDivider()
                                        }
                                        ArzhivaActionSegment(
                                            icon = if (state.viewMode == ViewMode.GRID) {
                                                Icons.AutoMirrored.Filled.ViewList
                                            } else {
                                                Icons.Filled.GridView
                                            },
                                            contentDescription = stringResource(Res.string.common_switch_view),
                                            size = 38.dp,
                                            onClick = viewModel::toggleViewMode
                                        )
                                        if (reclaimableBytes > 0L && hideFreeSpaceBanner) {
                                            ArzhivaActionDivider()
                                            ArzhivaActionSegment(
                                                icon = Icons.Filled.CleaningServices,
                                                contentDescription = stringResource(Res.string.common_show_free_space),
                                                tone = ArzhivaTone.TEAL,
                                                size = 38.dp,
                                                onClick = { viewModel.setHideFreeSpaceBanner(false) }
                                            )
                                        }
                                        ArzhivaActionDivider()
                                        ArzhivaActionSegment(
                                            icon = Icons.Filled.Search,
                                            contentDescription = stringResource(Res.string.files_search),
                                            size = 38.dp,
                                            onClick = onOpenSearch
                                        )
                                        if (!isDesktopWide) {
                                            ArzhivaActionDivider()
                                            ArzhivaActionSegment(
                                                icon = Icons.Outlined.DeleteOutline,
                                                contentDescription = stringResource(Res.string.nav_trash),
                                                size = 38.dp,
                                                onClick = onOpenTrash
                                            )
                                        }
                                        ArzhivaActionDivider()
                                        Box {
                                            ArzhivaActionSegment(
                                                icon = Icons.AutoMirrored.Filled.Sort,
                                                contentDescription = stringResource(Res.string.files_sort),
                                                size = 38.dp,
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
                                                }
                                            )
                                        }
                                    }
                                    if (isDesktopWide) {
                                        Box {
                                            ArzhivaPrimaryButton(
                                                text = stringResource(Res.string.common_add),
                                                icon = Icons.Filled.Add,
                                                onClick = { showAddMenu = true },
                                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                                            )
                                            AddActionsDropdown(
                                                expanded = showAddMenu,
                                                onDismiss = { showAddMenu = false },
                                                onUploadFiles = onPickUploads,
                                                onUploadFolder = onPickUploadFolder,
                                                onNewFolder = { showCreateFolder = true },
                                                onNewNote = { onNewNote(state.folderId) }
                                            )
                                        }
                                    }
                                }
                            }
                        )
                    },
                    floatingActionButton = {
                        if (!isDesktopWide && !browsingExternalSource) {
                            AnimatedVisibility(
                                visible = fabVisible && (!state.selectionMode || plainClick),
                                enter = scaleIn() + fadeIn(),
                                exit = scaleOut() + fadeOut()
                            ) {
                                Box(
                                    modifier = Modifier
                                        .navigationBarsPadding()
                                        .padding(
                                            bottom = fabLift + if (LocalBottomBarInset.current > 0.dp) {
                                                LocalBottomBarInset.current
                                            } else {
                                                10.dp
                                            }
                                        )
                                ) {
                                    ArzhivaPrimaryButton(
                                        text = stringResource(Res.string.common_add),
                                        icon = Icons.Filled.Add,
                                        onClick = { showAddMenu = true },
                                        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 12.dp)
                                    )
                                    AddActionsDropdown(
                                        expanded = showAddMenu,
                                        onDismiss = { showAddMenu = false },
                                        onUploadFiles = onPickUploads,
                                        onUploadFolder = onPickUploadFolder,
                                        onNewFolder = { showCreateFolder = true },
                                        onNewNote = { onNewNote(state.folderId) }
                                    )
                                }
                            }
                        }
                    }
                ) { padding ->
                    var everLoaded by remember(state.folderId) { mutableStateOf(false) }
                    val loadingNow = !state.loaded || files.isInitialLoad
                    LaunchedEffect(loadingNow) {
                        if (!loadingNow) everLoaded = true
                    }
                    val isLoading = loadingNow && !everLoaded
                    val isEmpty = files.itemCount == 0 && state.folders.isEmpty() && !loadingNow

                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(top = padding.calculateTopPadding())
                            .nestedScroll(fabScrollConnection)
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        ) {
                            if (storageSources.isNotEmpty()) {
                                val selectedSourceId = multiSourceState.activeSource?.id
                                    ?: if (state.isTelegramConfigured) {
                                        activeChannelId?.let { "tg:$it" }
                                            ?: storageSources.firstOrNull { it.type == StorageProviderType.TELEGRAM }?.id
                                    } else null
                                SourceSwitcherStrip(
                                    sources = storageSources,
                                    selectedSourceId = selectedSourceId,
                                    isTelegramConfigured = state.isTelegramConfigured,
                                    onSelectSource = { source ->
                                        if (!state.isTelegramConfigured &&
                                            (source.type == StorageProviderType.TELEGRAM || source.id.startsWith("telegram"))
                                        ) {
                                            onConnectTelegram()
                                        } else {
                                            viewModel.selectSource(source)
                                        }
                                    },
                                    onAddCloud = { showAddCloudDialog = true }
                                )
                            }

                            if (browsingExternalSource) {
                                MultiSourceFilesBrowser(
                                    browserState = multiSourceState,
                                    allSources = storageSources,
                                    nearbyPeers = nearbyPeers,
                                    bottomPadding = padding.calculateBottomPadding() + LocalBottomBarInset.current,
                                    onNavigatePath = viewModel::navigateSourcePath,
                                    onNavigateUp = viewModel::navigateSourceUp,
                                    onNavigateBreadcrumb = viewModel::navigateSourceBreadcrumb,
                                    onRefresh = viewModel::refreshSource,
                                    onOpenFile = { entry ->
                                        viewModel.openExternalEntry(entry, onOpenLocalFile)
                                    },
                                    onRequestThumbnail = viewModel::requestExternalThumbnail,
                                    onCreateFolder = viewModel::createSourceFolder,
                                    onRenameEntry = viewModel::renameSourceEntry,
                                    onDeleteEntry = { entry -> viewModel.deleteSourceEntry(entry) },
                                    onTransferEntry = viewModel::transferEntryToSource,
                                    onUploadEntries = { entries, dest, mode ->
                                        if (!state.isTelegramConfigured &&
                                            (dest.type == StorageProviderType.TELEGRAM || dest.id.startsWith("telegram"))
                                        ) {
                                            onConnectTelegram()
                                        } else {
                                            viewModel.uploadEntriesToSource(entries, dest, mode)
                                        }
                                    },
                                    onRequestUploadReview = { entries, dest, mode, multi ->
                                        if (!state.isTelegramConfigured &&
                                            (dest.type == StorageProviderType.TELEGRAM || dest.id.startsWith("telegram"))
                                        ) {
                                            onConnectTelegram()
                                        } else {
                                            viewModel.requestCrossSourceUploadReview(entries, dest, mode, multi)
                                        }
                                    },
                                    onToggleSelect = viewModel::toggleSourceSelection,
                                    onToggleSelectAll = viewModel::toggleSelectAllSourceEntries,
                                    onClearSelection = viewModel::clearSourceSelection,
                                    onDeleteSelected = { viewModel.deleteSelectedSourceEntries() },
                                    onToggleShowHidden = viewModel::toggleSourceShowHidden,
                                    onSelectDeviceCategory = viewModel::selectDeviceCategory,
                                    onSelectCloudCategory = viewModel::selectCloudCategory,
                                    onToggleCategoryGridView = viewModel::toggleCategoryGridView,
                                    onPickSystemFiles = onPickUploads,
                                    onPickSystemFolder = onPickUploadFolder,
                                    onSendViaLocalSend = viewModel::sendEntryViaLocalSend,
                                    onSendMultipleViaLocalSend = viewModel::sendEntriesViaLocalSend,
                                    onOpenNearby = onOpenNearby,
                                    onAddCloud = { showAddCloudDialog = true },
                                    onOpenDeviceTrash = onOpenDeviceTrash,
                                    reclaimableLocalBytes = reclaimableBytes,
                                    hideFreeSpaceBanner = hideFreeSpaceBanner,
                                    onDismissFreeSpaceBanner = { viewModel.setHideFreeSpaceBanner(true) },
                                    onFreeUpBackedUpSpace = { confirmFreeAllSpace = true },
                                    onChangeSort = viewModel::setSourceSort,
                                    onCopyEntries = viewModel::copySourceEntries,
                                    onCutEntries = viewModel::cutSourceEntries,
                                    onPasteClipboard = viewModel::pasteLocalClipboard,
                                    onClearClipboard = viewModel::clearLocalClipboard,
                                    onShareEntries = viewModel::shareSourceEntries,
                                    onCompressEntries = viewModel::compressSourceEntries,
                                    onExtractZipEntry = viewModel::extractZipEntry,
                                    onComputeEntrySha256 = viewModel::computeEntrySha256,
                                    downloadsHubContent = if (downloaderViewModel != null && downloaderState != null) {
                                        {
                                            DownloadsHubSection(
                                                state = downloaderState,
                                                viewModel = downloaderViewModel,
                                                onOpenLocalFile = onOpenLocalFile
                                            )
                                        }
                                    } else null
                                )
                            } else if (!state.isTelegramConfigured) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(
                                            start = 24.dp,
                                            end = 24.dp,
                                            bottom = padding.calculateBottomPadding() + LocalBottomBarInset.current
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    ArzhivaEmptyState(
                                        icon = Icons.Outlined.CloudUpload,
                                        title = stringResource(Res.string.home_connect_tg_title),
                                        description = stringResource(Res.string.files_connect_tg_desc),
                                        actionLabel = stringResource(Res.string.common_sign_in_telegram),
                                        onAction = onConnectTelegram
                                    )
                                }
                            } else {
                            MyDataFilterStrip(
                                selected = state.activeFilter,
                                onSelect = viewModel::setFilter
                            )

                            if (reclaimableBytes > 0L && !hideFreeSpaceBanner) {
                                ArzhivaInlineBanner(
                                    title = "${Formatters.bytes(reclaimableBytes)} already backed up in Telegram",
                                    subtitle = stringResource(Res.string.files_free_device_subtitle_alt),
                                    icon = Icons.Filled.CleaningServices,
                                    tone = ArzhivaTone.TEAL,
                                    actionLabel = stringResource(Res.string.common_free_space_short),
                                    onAction = { confirmFreeAllSpace = true },
                                    onDismiss = { viewModel.setHideFreeSpaceBanner(true) },
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                                )
                            }

                            if (state.breadcrumbs.size > 1) {
                                ArzhivaGlassSurface(
                                    variant = ArzhivaGlassVariant.ELEVATED,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 4.dp)
                                ) {
                                    Breadcrumbs(crumbs = state.breadcrumbs, onOpen = onOpenCrumb)
                                }
                            }

                            AnimatedVisibility(visible = isDesktopWide && state.selectionMode && !plainClick) {
                                DesktopSelectionRibbon(
                                    count = state.selectionCount,
                                    allSelected = allSelected,
                                    overflowExpanded = showSelectionOverflow,
                                    onOverflowChange = { showSelectionOverflow = it },
                                    onClear = viewModel::clearSelection,
                                    onToggleSelectAll = {
                                        if (allSelected) viewModel.clearSelection() else viewModel.selectAll()
                                    },
                                    onDownload = if (state.selection.isNotEmpty() || state.folderSelection.isNotEmpty()) {
                                        viewModel::downloadSelected
                                    } else null,
                                    onMove = { showMovePicker = true },
                                    actions = selectionActions
                                )
                            }

                            com.arzhiva.presentation.components.status.RefreshableContent(
                                isRefreshing = refreshing,
                                onRefresh = viewModel::refresh,
                                modifier = Modifier.fillMaxSize()
                            ) {
                                when {
                                    isLoading -> {
                                        CollectionSkeleton(
                                            columns = responsiveColumns,
                                            contentPadding = PaddingValues(
                                                start = 16.dp,
                                                end = 16.dp,
                                                top = 12.dp,
                                                bottom = 110.dp + padding.calculateBottomPadding() +
                                                    LocalBottomBarInset.current
                                            ),
                                            horizontalSpacing = 10.dp,
                                            verticalSpacing = 10.dp
                                        )
                                    }
                                    isEmpty -> {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .padding(
                                                    start = 24.dp,
                                                    end = 24.dp,
                                                    bottom = LocalBottomBarInset.current
                                                ),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            ArzhivaEmptyState(
                                                icon = Icons.Outlined.FolderOff,
                                                title = stringResource(Res.string.files_nothing_here_yet),
                                                description = stringResource(Res.string.files_back_import_appear),
                                                actionLabel = stringResource(Res.string.files_add_files),
                                                onAction = onPickUploads
                                            )
                                        }
                                    }
                                    else -> {
                                        FilesContent(
                                            onContextMenu = { at, created ->
                                                contextMenuAt = at
                                                contextCreatedSelection = created
                                            },
                                            onBackgroundMenu = { backgroundMenuAt = it },
                                            highlightedFileId = highlightedFileId,
                                            gridState = gridState,
                                            state = state,
                                            columns = responsiveColumns,
                                            files = files,
                                            padding = PaddingValues(
                                                bottom = padding.calculateBottomPadding() +
                                                    LocalBottomBarInset.current +
                                                    if (showMobileSelectionDock) 74.dp else 0.dp
                                            ),
                                            onOpenFolder = onOpenFolder,
                                            onOpenFile = onOpenFile,
                                            onRequestTrash = { confirmTrash = true },
                                            onBack = onBack,
                                            viewModel = viewModel
                                        )
                                    }
                                }
                            }
                            }
                        }

                        if (!browsingExternalSource && inspectorFile != null) {
                            ArzhivaFileInspectorPanel(
                                file = inspectorFile,
                                onOpenPreview = {
                                    onOpenFile(
                                        inspectorFile.id,
                                        PreviewSequence(
                                            folderId = state.folderId,
                                            filterByFolder = !(state.folderId == null && state.activeFilter.isCategoryScoped),
                                            categories = state.activeFilter.categories,
                                            sortField = state.sortField,
                                            sortDirection = state.sortDirection
                                        )
                                    )
                                },
                                onDownload = viewModel::downloadSelected,
                                onRename = viewModel::requestRenameSelected,
                                onTrash = { confirmTrash = true },
                                onDismiss = {
                                    viewModel.dismissInfo()
                                    viewModel.clearSelection()
                                },
                                modifier = Modifier
                                    .width(inspectorWidth)
                                    .fillMaxHeight()
                                    .padding(top = 10.dp, bottom = 12.dp, end = 12.dp)
                            )
                        }
                    }
                }

                // Mobile Floating Thumb-Zone Liquid Glass Multi-Select Dock
                AnimatedVisibility(
                    visible = showMobileSelectionDock,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(
                            bottom = LocalBottomBarInset.current + 12.dp,
                            start = 16.dp,
                            end = 16.dp
                        ),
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
                                text = "${state.selectionCount}",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontFeatureSettings = "tnum"
                                ),
                                color = palette.accentPrimary,
                                modifier = Modifier.padding(horizontal = 4.dp)
                            )
                            ArzhivaGlassIconButton(
                                icon = if (allSelected) Icons.Filled.Deselect else Icons.Filled.SelectAll,
                                contentDescription = stringResource(
                                    if (allSelected) Res.string.common_deselect_all else Res.string.common_select_all
                                ),
                                onClick = {
                                    if (allSelected) viewModel.clearSelection() else viewModel.selectAll()
                                }
                            )
                            ArzhivaGlassIconButton(
                                icon = Icons.AutoMirrored.Filled.DriveFileMove,
                                contentDescription = stringResource(Res.string.files_move),
                                onClick = { showMovePicker = true }
                            )
                            if (state.capabilities.canDownload) {
                                ArzhivaGlassIconButton(
                                    icon = Icons.Filled.Download,
                                    contentDescription = stringResource(Res.string.common_download),
                                    onClick = viewModel::downloadSelected
                                )
                            }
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

            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
            ) {
                BottomBarSnackbarHost(
                    hostState = snackbarHostState,
                    modifier = Modifier.onSizeChanged { size ->
                        snackbarHeight = with(density) { size.height.toDp() }
                    }
                )
            }
        }
    }

    val folderConflict by viewModel.folderConflict.collectAsStateWithLifecycle()
    folderConflict?.let { conflict ->
        val single = conflict.names.singleOrNull()
        ArzhivaGlassDialog(
            onDismissRequest = viewModel::cancelFolderImport,
            title = if (single != null) {
                stringResource(Res.string.files_folder_exists_title, single)
            } else {
                stringResource(Res.string.files_folders_exist_title)
            },
            actions = {
                ArzhivaSecondaryButton(
                    text = stringResource(Res.string.common_cancel),
                    onClick = viewModel::cancelFolderImport
                )
                Spacer(Modifier.width(8.dp))
                ArzhivaSecondaryButton(
                    text = stringResource(Res.string.files_folder_keep_both),
                    onClick = viewModel::keepBothFolders
                )
                Spacer(Modifier.width(8.dp))
                ArzhivaPrimaryButton(
                    text = stringResource(Res.string.files_folder_merge),
                    onClick = viewModel::mergeIntoExistingFolders
                )
            }
        ) {
            Text(
                text = if (single != null) {
                    stringResource(
                        Res.string.files_folder_exists_message,
                        conflict.renamed.getValue(single)
                    )
                } else {
                    stringResource(Res.string.files_folders_exist_message)
                },
                style = MaterialTheme.typography.bodyMedium,
                color = palette.inkSecondary
            )
        }
    }

    val fileConflict by viewModel.fileConflict.collectAsStateWithLifecycle()
    fileConflict?.let { conflict ->
        val single = conflict.pending.singleOrNull()
        ArzhivaGlassDialog(
            onDismissRequest = viewModel::cancelFileImport,
            title = if (single != null) {
                stringResource(Res.string.files_folder_exists_title, single.file.name)
            } else {
                stringResource(Res.string.files_files_exist_title)
            },
            actions = {
                ArzhivaSecondaryButton(
                    text = stringResource(Res.string.common_cancel),
                    onClick = viewModel::cancelFileImport
                )
                Spacer(Modifier.width(8.dp))
                ArzhivaSecondaryButton(
                    text = stringResource(Res.string.files_file_keep_both),
                    onClick = viewModel::keepBothFiles
                )
                Spacer(Modifier.width(8.dp))
                ArzhivaPrimaryButton(
                    text = stringResource(Res.string.files_file_replace),
                    onClick = viewModel::replaceExistingFiles
                )
            }
        ) {
            Text(
                text = stringResource(
                    if (single != null) Res.string.files_file_exists_message
                    else Res.string.files_files_exist_message
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = palette.inkSecondary
            )
        }
    }

    if (showMovePicker || showCopyPicker) {
        val moving = showMovePicker
        FolderPickerHost(
            title = stringResource(if (moving) Res.string.files_move_to else Res.string.files_copy_to),
            confirmLabel = stringResource(if (moving) Res.string.files_move_here else Res.string.files_copy_here),
            loadChildren = viewModel::childFolders,
            createFolder = viewModel::createFolderIn,
            excludedFolderIds = state.folderSelection,
            onConfirm = { target ->
                showMovePicker = false
                showCopyPicker = false
                if (moving) viewModel.moveSelected(target) else viewModel.copySelected(target)
            },
            onDismiss = {
                showMovePicker = false
                showCopyPicker = false
            }
        )
    }

    if (showCreateFolder) {
        RenameDialog(
            title = stringResource(Res.string.files_new_folder),
            initialValue = "",
            confirmLabel = stringResource(Res.string.common_create),
            onConfirm = {
                showCreateFolder = false
                viewModel.createFolder(it)
            },
            onDismiss = { showCreateFolder = false }
        )
    }

    renameTarget?.let { target ->
        RenameDialog(
            title = if (target.isFolder) {
                stringResource(Res.string.files_rename_folder)
            } else {
                stringResource(Res.string.files_rename_file)
            },
            initialValue = target.name,
            confirmLabel = stringResource(Res.string.common_rename),
            onConfirm = viewModel::confirmRename,
            onDismiss = viewModel::dismissRename
        )
    }

    if (confirmTrash) {
        val anyRemote = state.folderSelection.isNotEmpty() || state.capabilities.anyHasRemoteCopy
        if (anyRemote) {
            DeleteChoiceDialog(
                title = stringResource(Res.string.common_confirm_trash_count_title, state.selectionCount),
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
        } else {
            ConfirmDialog(
                title = stringResource(
                    if (state.selectionCount == 1) Res.string.common_delete_count_title else Res.string.common_delete_count_title_plural,
                    state.selectionCount
                ),
                message = "Selected items have not been uploaded to Telegram and will be removed from ARZHIVA.",
                confirmLabel = stringResource(Res.string.common_delete),
                destructive = true,
                onConfirm = {
                    confirmTrash = false
                    viewModel.deleteSelectedPermanently()
                },
                onDismiss = { confirmTrash = false }
            )
        }
    }

    if (confirmFreeAllSpace) {
        ConfirmDialog(
            title = stringResource(Res.string.home_free_confirm_title, Formatters.bytes(reclaimableBytes)),
            message = "Files verified in your Telegram drive will be removed from device storage only. Cloud copies remain safe.",
            confirmLabel = stringResource(Res.string.common_free_space_short),
            destructive = true,
            onConfirm = {
                confirmFreeAllSpace = false
                viewModel.freeUpBackedUpSpace()
            },
            onDismiss = { confirmFreeAllSpace = false }
        )
    }

    if (confirmDeleteLocal) {
        ConfirmDialog(
            title = stringResource(Res.string.files_delete_local_copies),
            message = stringResource(Res.string.files_only_files_verified_telegram),
            confirmLabel = stringResource(Res.string.files_delete_local),
            destructive = true,
            onConfirm = {
                confirmDeleteLocal = false
                viewModel.deleteLocalCopies()
            },
            onDismiss = { confirmDeleteLocal = false }
        )
    }

    LaunchedEffect(Unit) {
        viewModel.editRequests.collect { request ->
            onEditNote(request.fileId, request.title)
        }
    }

    val fileSharer = LocalFileSharer.current
    val shareChooserTitle = stringResource(Res.string.preview_share_chooser_title)
    LaunchedEffect(Unit) {
        viewModel.shareRequests.collect { request ->
            fileSharer.share(request.paths, request.mimeType, shareChooserTitle)
        }
    }

    val sharedUris by viewModel.sharedUris.collectAsStateWithLifecycle()
    if (sharedUris.isNotEmpty()) {
        FolderPickerHost(
            title = stringResource(Res.string.files_share_destination_title),
            confirmLabel = stringResource(Res.string.files_share_destination_confirm),
            loadChildren = viewModel::childFolders,
            createFolder = viewModel::createFolderIn,
            onConfirm = { target -> viewModel.acceptShare(sharedUris, target) },
            onDismiss = viewModel::dismissShare
        )
    }

    val folderInfoTarget by viewModel.folderInfoTarget.collectAsStateWithLifecycle()
    folderInfoTarget?.let { folder ->
        FolderInfoSheet(folder = folder, onDismiss = viewModel::dismissFolderInfo)
    }

    val infoTargetTags by viewModel.infoTargetTags.collectAsStateWithLifecycle()
    val infoTargetVersions by viewModel.infoTargetVersions.collectAsStateWithLifecycle()
    infoTarget?.let { file ->
        FileInfoSheet(
            file = file,
            onDismiss = viewModel::dismissInfo,
            tags = infoTargetTags,
            versions = infoTargetVersions,
            onDeleteVersion = viewModel::deleteVersion
        )
    }

    if (showAddCloudDialog) {
        AddSourceDialog(
            onConnectTelegram = {
                showAddCloudDialog = false
                onConnectTelegram()
            },
            onTestConnection = viewModel::testSourceConnection,
            onSave = { source, secret ->
                showAddCloudDialog = false
                viewModel.addOrUpdateSource(source, secret)
            },
            onDismiss = { showAddCloudDialog = false }
        )
    }
}

internal const val INLINE_CRUMBS = 3
internal const val ROOT_KEY = "__root__"
internal const val FAB_SCROLL_THRESHOLD = 6f
internal const val FOCUS_PAGE_LIMIT = 15
internal const val FOCUS_WINDOW = 60
internal const val FOCUS_PAGE_WAIT_MS = 5_000L
internal const val FOCUS_HIGHLIGHT_MS = 1_800L
internal const val FOCUS_TINT_ALPHA = 0.9f
internal const val FOCUS_FILL_SCALE = 0.25f
internal val FOCUS_OUTLINE_WIDTH = 3.dp
internal val FOCUS_TINT_RADIUS = 16.dp
