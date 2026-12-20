package com.arzhiva.presentation.files

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.arzhiva.core.files.MimeTypes
import com.arzhiva.core.media.LocalEntryThumbnailModel
import com.arzhiva.domain.localsend.LocalSendPeer
import com.arzhiva.domain.repository.StorageSourceRepository
import com.arzhiva.domain.storage.CrossSourceTransferMode
import com.arzhiva.domain.model.FileSortField
import com.arzhiva.domain.model.SortDirection
import com.arzhiva.domain.storage.DeviceFileCategory
import com.arzhiva.domain.storage.StorageEntry
import com.arzhiva.domain.storage.StorageProviderType
import com.arzhiva.domain.storage.StorageSource
import com.arzhiva.presentation.permissions.AppPermission
import com.arzhiva.presentation.common.Formatters
import com.arzhiva.presentation.components.dialog.ConfirmDialog
import com.arzhiva.presentation.components.dialog.RenameDialog
import com.arzhiva.presentation.components.menu.SortMenu
import com.arzhiva.presentation.components.menu.ActionMenu
import com.arzhiva.presentation.components.menu.MenuAction
import com.arzhiva.presentation.designsystem.ArzhivaActionDivider
import com.arzhiva.presentation.designsystem.ArzhivaActionPill
import com.arzhiva.presentation.designsystem.ArzhivaActionSegment
import com.arzhiva.presentation.designsystem.ArzhivaEmptyState
import com.arzhiva.presentation.designsystem.ArzhivaFilterChip
import com.arzhiva.presentation.designsystem.ArzhivaGlassDialog
import com.arzhiva.presentation.designsystem.ArzhivaGlassIconButton
import com.arzhiva.presentation.designsystem.ArzhivaGlassSurface
import com.arzhiva.presentation.designsystem.ArzhivaGlassVariant
import com.arzhiva.presentation.designsystem.ArzhivaIconTile
import com.arzhiva.presentation.designsystem.ArzhivaInlineBanner
import com.arzhiva.presentation.designsystem.ArzhivaPrimaryButton
import com.arzhiva.presentation.designsystem.ArzhivaSecondaryButton
import com.arzhiva.presentation.designsystem.ArzhivaSpacing
import com.arzhiva.presentation.designsystem.ArzhivaTone
import com.arzhiva.presentation.designsystem.LocalArzhivaPalette
import com.arzhiva.presentation.designsystem.desktopHorizontalLazyWheel
import com.arzhiva.presentation.designsystem.desktopHorizontalScroll
import com.arzhiva.presentation.designsystem.icons.ArzhivaIcons as Icons
import com.arzhiva.presentation.designsystem.icons.automirrored.filled.ArrowBack
import com.arzhiva.presentation.designsystem.icons.automirrored.filled.DriveFileMove
import com.arzhiva.presentation.designsystem.icons.automirrored.filled.KeyboardArrowRight
import com.arzhiva.presentation.designsystem.icons.automirrored.filled.Sort
import com.arzhiva.presentation.designsystem.icons.automirrored.filled.ViewList
import com.arzhiva.presentation.designsystem.icons.filled.Add
import com.arzhiva.presentation.designsystem.icons.filled.Archive
import com.arzhiva.presentation.designsystem.icons.filled.Audiotrack
import com.arzhiva.presentation.designsystem.icons.filled.Check
import com.arzhiva.presentation.designsystem.icons.filled.CleaningServices
import com.arzhiva.presentation.designsystem.icons.filled.Close
import com.arzhiva.presentation.designsystem.icons.filled.CloudQueue
import com.arzhiva.presentation.designsystem.icons.filled.CloudUpload
import com.arzhiva.presentation.designsystem.icons.filled.ContentCopy
import com.arzhiva.presentation.designsystem.icons.filled.ContentPaste
import com.arzhiva.presentation.designsystem.icons.filled.CreateNewFolder
import com.arzhiva.presentation.designsystem.icons.filled.DeleteOutline
import com.arzhiva.presentation.designsystem.icons.filled.Devices
import com.arzhiva.presentation.designsystem.icons.filled.Download
import com.arzhiva.presentation.designsystem.icons.filled.DriveFileRenameOutline
import com.arzhiva.presentation.designsystem.icons.filled.DriveFolderUpload
import com.arzhiva.presentation.designsystem.icons.filled.Folder
import com.arzhiva.presentation.designsystem.icons.filled.FolderOpen
import com.arzhiva.presentation.designsystem.icons.filled.GridView
import com.arzhiva.presentation.designsystem.icons.filled.Image
import com.arzhiva.presentation.designsystem.icons.filled.MoreVert
import com.arzhiva.presentation.designsystem.icons.filled.Movie
import com.arzhiva.presentation.designsystem.icons.filled.PictureAsPdf
import com.arzhiva.presentation.designsystem.icons.filled.PlayArrow
import com.arzhiva.presentation.designsystem.icons.filled.Refresh
import com.arzhiva.presentation.designsystem.icons.filled.SelectAll
import com.arzhiva.presentation.designsystem.icons.filled.Share
import com.arzhiva.presentation.designsystem.icons.filled.Upload
import com.arzhiva.presentation.designsystem.icons.outlined.Description
import com.arzhiva.presentation.designsystem.icons.outlined.FolderOpen
import com.arzhiva.presentation.designsystem.icons.outlined.Info
import com.arzhiva.presentation.designsystem.icons.outlined.Visibility
import com.arzhiva.presentation.designsystem.icons.outlined.VisibilityOff
import com.arzhiva.resources.Res
import com.arzhiva.resources.device_cat_pick_system_files
import com.arzhiva.resources.device_cat_pick_system_folder
import com.arzhiva.resources.common_folder
import com.arzhiva.resources.files_copy_to_cloud_action
import com.arzhiva.resources.files_delete_batch_msg
import com.arzhiva.resources.files_delete_batch_title
import com.arzhiva.resources.files_delete_entry_title
import com.arzhiva.resources.files_delete_local_entry_msg
import com.arzhiva.resources.files_delete_remote_entry_msg
import com.arzhiva.resources.files_done_selecting_btn
import com.arzhiva.resources.files_empty_no_files_desc
import com.arzhiva.resources.files_empty_no_visible_desc
import com.arzhiva.resources.files_gdrive_scope_tip
import com.arzhiva.resources.files_hide_hidden
import com.arzhiva.resources.files_loading
import com.arzhiva.resources.files_move_to_trash_btn
import com.arzhiva.resources.files_move_trash_batch_msg
import com.arzhiva.resources.files_move_trash_batch_title
import com.arzhiva.resources.files_move_trash_entry_msg
import com.arzhiva.resources.files_move_trash_entry_title
import com.arzhiva.resources.files_select_btn
import com.arzhiva.resources.files_show_hidden
import com.arzhiva.resources.files_upload_files_btn
import com.arzhiva.resources.files_upload_folder_btn
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import org.jetbrains.compose.resources.stringResource
import com.arzhiva.presentation.common.localizedDisplayName
import com.arzhiva.presentation.common.localizedLabel
import com.arzhiva.presentation.common.localizedShortName
import com.arzhiva.resources.cloud_filter_all
import com.arzhiva.resources.cloud_filter_empty_desc
import com.arzhiva.resources.cloud_filter_empty_title
import com.arzhiva.resources.cloud_filter_show_all
import com.arzhiva.resources.device_cat_archives
import com.arzhiva.resources.device_cat_audio
import com.arzhiva.resources.device_cat_documents
import com.arzhiva.resources.device_cat_folders
import com.arzhiva.resources.device_cat_pdfs
import com.arzhiva.resources.device_cat_photos
import com.arzhiva.resources.device_cat_videos
import com.arzhiva.resources.files_entry_file_label
import com.arzhiva.resources.files_entry_type_label
import com.arzhiva.resources.files_gdrive_full_mode_badge
import com.arzhiva.resources.files_gdrive_scope_tip_short
import com.arzhiva.resources.files_grid_view
import com.arzhiva.resources.files_list_view
import com.arzhiva.resources.files_storage_free_short
import com.arzhiva.resources.files_storage_used_of_total
import com.arzhiva.resources.common_add_cloud
import com.arzhiva.resources.common_back
import com.arzhiva.resources.common_cancel
import com.arzhiva.resources.common_clear_clipboard
import com.arzhiva.resources.common_clear_selection
import com.arzhiva.resources.common_close
import com.arzhiva.resources.common_compress_to_zip
import com.arzhiva.resources.common_compress_zip
import com.arzhiva.resources.common_connect_telegram
import com.arzhiva.resources.common_copy
import com.arzhiva.resources.common_copy_selected
import com.arzhiva.resources.common_create
import com.arzhiva.resources.common_cut
import com.arzhiva.resources.common_cut_move_selected
import com.arzhiva.resources.common_cut_selected
import com.arzhiva.resources.common_delete
import com.arzhiva.resources.common_delete_selected
import com.arzhiva.resources.common_device_trash
import com.arzhiva.resources.common_extract_here
import com.arzhiva.resources.common_folder_options
import com.arzhiva.resources.common_free_space_short
import com.arzhiva.resources.common_more_actions
import com.arzhiva.resources.common_move_to_cloud
import com.arzhiva.resources.common_new_folder_title
import com.arzhiva.resources.common_paste_here
import com.arzhiva.resources.common_properties
import com.arzhiva.resources.common_refresh
import com.arzhiva.resources.common_rename
import com.arzhiva.resources.common_rename_title
import com.arzhiva.resources.common_select
import com.arzhiva.resources.common_selected
import com.arzhiva.resources.common_send_nearby_lan
import com.arzhiva.resources.common_share_open_with
import com.arzhiva.resources.common_sort_files
import com.arzhiva.resources.common_sort_largest
import com.arzhiva.resources.common_sort_name_az
import com.arzhiva.resources.common_sort_name_za
import com.arzhiva.resources.common_sort_newest
import com.arzhiva.resources.common_sort_oldest
import com.arzhiva.resources.common_sort_smallest
import com.arzhiva.resources.common_sort_type
import com.arzhiva.resources.common_try_again
import com.arzhiva.resources.common_upload_to_cloud
import com.arzhiva.resources.files_connect_new_cloud
import com.arzhiva.resources.files_couldnt_open_folder
import com.arzhiva.resources.files_folder_is_empty
import com.arzhiva.resources.files_free_device_subtitle
import com.arzhiva.resources.files_no_downloads_desc
import com.arzhiva.resources.files_no_downloads_title
import com.arzhiva.resources.files_no_nearby_yet
import com.arzhiva.resources.files_open_send_nearby
import com.arzhiva.resources.nav_send_nearby

enum class LocalClipboardMode {
    COPY,
    MOVE
}

data class LocalClipboardState(
    val mode: LocalClipboardMode,
    val sourceId: String,
    val entries: List<StorageEntry>
)

data class MultiSourceBrowserState(
    val activeSource: StorageSource? = null,
    val currentPath: String = "",
    val currentLabel: String = "",
    val pathHistory: List<Pair<String, String>> = emptyList(),
    val entries: List<StorageEntry> = emptyList(),
    val selectedPaths: Set<String> = emptySet(),
    val showHidden: Boolean = false,
    val loading: Boolean = false,
    val error: String? = null,
    val deviceCategory: DeviceFileCategory = DeviceFileCategory.FOLDERS,
    val cloudCategory: DeviceFileCategory? = null,
    val categoryGridView: Boolean = true,
    val missingCategoryPermission: AppPermission? = null,
    val openingEntryId: String? = null,
    val remotePreviewPaths: Map<String, String> = emptyMap(),
    val sortField: FileSortField = FileSortField.NAME,
    val sortDirection: SortDirection = SortDirection.ASCENDING,
    val clipboard: LocalClipboardState? = null,
    val storageFreeBytes: Long? = null,
    val storageTotalBytes: Long? = null,
    val supportsDeviceTrash: Boolean = false
) {
    val selectionMode: Boolean get() = selectedPaths.isNotEmpty()
    val selectionCount: Int get() = selectedPaths.size
}

@Composable
fun SourceSwitcherStrip(
    sources: List<StorageSource>,
    selectedSourceId: String?,
    onSelectSource: (StorageSource) -> Unit,
    onAddCloud: (() -> Unit)? = null,
    isTelegramConfigured: Boolean = true,
    modifier: Modifier = Modifier
) {
    if (sources.isEmpty() && onAddCloud == null) return
    val orderedSources = remember(sources, isTelegramConfigured) {
        val visible = if (isTelegramConfigured) {
            sources
        } else {
            val nonTelegram = sources.filterNot {
                it.type == StorageProviderType.TELEGRAM || it.id.startsWith("telegram")
            }
            val firstTelegram = sources.firstOrNull {
                it.type == StorageProviderType.TELEGRAM || it.id.startsWith("telegram")
            }
            if (firstTelegram != null) nonTelegram + firstTelegram else nonTelegram
        }
        visible.sortedWith(
            compareBy<StorageSource> {
                when (it.id) {
                    StorageSourceRepository.LOCAL_DEVICE_SOURCE_ID -> 0
                    StorageSourceRepository.LOCAL_DOWNLOADS_SOURCE_ID -> 1
                    else -> 2
                }
            }
        )
    }
    val palette = LocalArzhivaPalette.current
    val switcherState = rememberLazyListState()
    LazyRow(
        state = switcherState,
        modifier = modifier
            .fillMaxWidth()
            .desktopHorizontalLazyWheel(switcherState),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(orderedSources, key = { it.id }) { source ->
            val isTelegram = source.type == StorageProviderType.TELEGRAM || source.id.startsWith("telegram")
            val isNeedsConnect = !isTelegramConfigured && isTelegram
            val selected = !isNeedsConnect && source.id == selectedSourceId
            val isDownloads = source.id == StorageSourceRepository.LOCAL_DOWNLOADS_SOURCE_ID
            val label = if (isNeedsConnect) stringResource(Res.string.common_connect_telegram) else source.localizedShortName()
            ArzhivaGlassSurface(
                variant = if (selected) ArzhivaGlassVariant.CHROME else ArzhivaGlassVariant.ELEVATED,
                shape = RoundedCornerShape(14.dp),
                accentBorder = selected,
                onClick = { onSelectSource(source) }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = when {
                            isDownloads -> Icons.Filled.Download
                            source.type == StorageProviderType.LOCAL -> Icons.Filled.FolderOpen
                            else -> Icons.Filled.CloudQueue
                        },
                        contentDescription = null,
                        tint = if (selected) palette.accentPrimary else palette.inkSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                        ),
                        color = if (selected) palette.inkPrimary else palette.inkSecondary,
                        maxLines = 1
                    )
                }
            }
        }
        if (onAddCloud != null) {
            item(key = "__add_cloud__") {
                ArzhivaGlassSurface(
                    variant = ArzhivaGlassVariant.TINTED,
                    shape = RoundedCornerShape(14.dp),
                    onClick = onAddCloud
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Add,
                            contentDescription = null,
                            tint = palette.accentPrimary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = stringResource(Res.string.common_add_cloud),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.accentPrimary,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun MultiSourceFilesBrowser(
    browserState: MultiSourceBrowserState,
    allSources: List<StorageSource>,
    nearbyPeers: List<LocalSendPeer>,
    bottomPadding: Dp,
    onNavigatePath: (path: String, label: String?) -> Unit,
    onNavigateUp: () -> Unit,
    onNavigateBreadcrumb: (Int) -> Unit = { if (it <= 0) onNavigatePath("", null) else onNavigateUp() },
    onRefresh: () -> Unit,
    onOpenFile: (StorageEntry) -> Unit,
    onRequestThumbnail: (StorageEntry) -> Unit = {},
    onCreateFolder: (String) -> Unit,
    onRenameEntry: (StorageEntry, String) -> Unit,
    onDeleteEntry: (StorageEntry) -> Unit,
    onTransferEntry: (StorageEntry, StorageSource, CrossSourceTransferMode) -> Unit,
    onUploadEntries: (List<StorageEntry>, StorageSource, CrossSourceTransferMode) -> Unit = { entries, dest, mode ->
        entries.forEach { onTransferEntry(it, dest, mode) }
    },
    onRequestUploadReview: ((List<StorageEntry>, StorageSource, CrossSourceTransferMode, Boolean) -> Unit)? = null,
    onToggleSelect: (StorageEntry) -> Unit = {},
    onToggleSelectAll: () -> Unit = {},
    onClearSelection: () -> Unit = {},
    onDeleteSelected: () -> Unit = {},
    onToggleShowHidden: () -> Unit = {},
    onSelectDeviceCategory: (DeviceFileCategory) -> Unit = {},
    onSelectCloudCategory: (DeviceFileCategory?) -> Unit = {},
    onToggleCategoryGridView: () -> Unit = {},
    onPickSystemFiles: (() -> Unit)? = null,
    onPickSystemFolder: (() -> Unit)? = null,
    onSendViaLocalSend: (StorageEntry, LocalSendPeer) -> Unit,
    onSendMultipleViaLocalSend: (List<StorageEntry>, LocalSendPeer) -> Unit = { entries, peer ->
        entries.firstOrNull()?.let { onSendViaLocalSend(it, peer) }
    },
    onOpenNearby: () -> Unit,
    onAddCloud: () -> Unit = {},
    onOpenDeviceTrash: (() -> Unit)? = null,
    reclaimableLocalBytes: Long = 0L,
    hideFreeSpaceBanner: Boolean = false,
    onDismissFreeSpaceBanner: (() -> Unit)? = null,
    onFreeUpBackedUpSpace: (() -> Unit)? = null,
    onChangeSort: (FileSortField, SortDirection) -> Unit = { _, _ -> },
    onCopyEntries: (List<StorageEntry>) -> Unit = {},
    onCutEntries: (List<StorageEntry>) -> Unit = {},
    onPasteClipboard: () -> Unit = {},
    onClearClipboard: () -> Unit = {},
    onShareEntries: (List<StorageEntry>) -> Unit = {},
    onCompressEntries: (List<StorageEntry>) -> Unit = {},
    onExtractZipEntry: (StorageEntry) -> Unit = {},
    onComputeEntrySha256: (suspend (StorageEntry) -> String?)? = null,
    downloadsHubContent: (@Composable () -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val palette = LocalArzhivaPalette.current
    val isLocalSource = browserState.activeSource?.type == StorageProviderType.LOCAL
    val isDownloadsDrive = browserState.activeSource?.id == StorageSourceRepository.LOCAL_DOWNLOADS_SOURCE_ID
    val destinationClouds = remember(allSources, browserState.activeSource?.id) {
        allSources.filter { it.id != browserState.activeSource?.id }
    }
    val selectedEntries = remember(browserState.entries, browserState.selectedPaths) {
        browserState.entries.filter { it.path in browserState.selectedPaths }
    }

    var showCreateFolder by remember { mutableStateOf(false) }
    var showToolbarMenu by remember { mutableStateOf(false) }
    val isGoogleDrive = browserState.activeSource?.type == StorageProviderType.GOOGLE_DRIVE
    val isDriveWideCategory = isGoogleDrive &&
        browserState.cloudCategory != null &&
        browserState.cloudCategory != DeviceFileCategory.FOLDERS
    var localCloudFilter by remember(browserState.activeSource?.id) { mutableStateOf(CloudFilterCategory.ALL) }
    val cloudFilter = if (isGoogleDrive) {
        CloudFilterCategory.fromDeviceCategory(browserState.cloudCategory)
    } else {
        localCloudFilter
    }
    var cloudMediaGrid by remember(browserState.activeSource?.id) { mutableStateOf(true) }
    var hideGDriveScopeTip by remember(browserState.activeSource?.id) { mutableStateOf(false) }
    val cloudCategoryCounts = remember(browserState.entries, isLocalSource, isGoogleDrive, isDriveWideCategory, cloudFilter) {
        when {
            isLocalSource -> emptyMap()
            isDriveWideCategory -> mapOf(cloudFilter to browserState.entries.size)
            else -> CloudFilterCategory.entries.associateWith { cat ->
                browserState.entries.count { cat.matches(it) }
            }
        }
    }
    val displayedEntries = remember(browserState.entries, cloudFilter, isLocalSource, isDriveWideCategory) {
        if (isLocalSource || cloudFilter == CloudFilterCategory.ALL || isDriveWideCategory) browserState.entries
        else browserState.entries.filter { cloudFilter.matches(it) }
    }
    val isCloudMediaGrid = !isLocalSource &&
        cloudMediaGrid &&
        (cloudFilter == CloudFilterCategory.PHOTOS || cloudFilter == CloudFilterCategory.VIDEOS)
    var showSortMenu by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<StorageEntry?>(null) }
    var deleteTarget by remember { mutableStateOf<StorageEntry?>(null) }
    var infoTarget by remember { mutableStateOf<StorageEntry?>(null) }
    var confirmDeleteBatch by remember { mutableStateOf(false) }
    var uploadBatchRequest by remember { mutableStateOf<Pair<List<StorageEntry>, CrossSourceTransferMode>?>(null) }
    var localSendBatchTarget by remember { mutableStateOf<List<StorageEntry>?>(null) }

    fun triggerUpload(entries: List<StorageEntry>, mode: CrossSourceTransferMode = CrossSourceTransferMode.COPY) {
        if (entries.isEmpty()) return
        when {
            destinationClouds.isEmpty() -> onAddCloud()
            destinationClouds.size == 1 && onRequestUploadReview != null -> {
                onRequestUploadReview(entries, destinationClouds.first(), mode, false)
            }
            else -> uploadBatchRequest = entries to mode
        }
    }

    if (showCreateFolder) {
        RenameDialog(
            title = stringResource(Res.string.common_new_folder_title),
            initialValue = "",
            confirmLabel = stringResource(Res.string.common_create),
            onConfirm = { name ->
                showCreateFolder = false
                onCreateFolder(name)
            },
            onDismiss = { showCreateFolder = false }
        )
    }

    renameTarget?.let { entry ->
        RenameDialog(
            title = stringResource(Res.string.common_rename_title, entry.name),
            initialValue = entry.name,
            confirmLabel = stringResource(Res.string.common_rename),
            onConfirm = { newName ->
                renameTarget = null
                onRenameEntry(entry, newName)
            },
            onDismiss = { renameTarget = null }
        )
    }

    infoTarget?.let { entry ->
        LocalEntryInfoDialog(
            entry = entry,
            onComputeSha256 = onComputeEntrySha256,
            onDismiss = { infoTarget = null }
        )
    }

    deleteTarget?.let { entry ->
        val supportsTrashHere = isLocalSource &&
            browserState.supportsDeviceTrash &&
            !entry.isDirectory &&
            (MimeTypes.isImage(entry.mimeType, entry.name) ||
                MimeTypes.isVideo(entry.mimeType, entry.name) ||
                MimeTypes.isAudio(entry.mimeType, entry.name))
        val activeSourceLabel = browserState.activeSource?.localizedDisplayName() ?: ""
        ConfirmDialog(
            title = if (supportsTrashHere) {
                stringResource(Res.string.files_move_trash_entry_title, entry.name)
            } else {
                stringResource(Res.string.files_delete_entry_title, entry.name)
            },
            message = when {
                supportsTrashHere ->
                    stringResource(Res.string.files_move_trash_entry_msg, entry.name)
                isLocalSource ->
                    stringResource(Res.string.files_delete_local_entry_msg, entry.name, activeSourceLabel)
                else ->
                    stringResource(Res.string.files_delete_remote_entry_msg, entry.name, activeSourceLabel)
            },
            confirmLabel = if (supportsTrashHere) {
                stringResource(Res.string.files_move_to_trash_btn)
            } else {
                stringResource(Res.string.common_delete)
            },
            destructive = !supportsTrashHere,
            onConfirm = {
                deleteTarget = null
                onDeleteEntry(entry)
            },
            onDismiss = { deleteTarget = null }
        )
    }

    if (confirmDeleteBatch && selectedEntries.isNotEmpty()) {
        val anyMediaTrash = isLocalSource && browserState.supportsDeviceTrash && selectedEntries.any {
            !it.isDirectory && (MimeTypes.isImage(it.mimeType, it.name) ||
                MimeTypes.isVideo(it.mimeType, it.name) ||
                MimeTypes.isAudio(it.mimeType, it.name))
        }
        val activeSourceLabel = browserState.activeSource?.localizedDisplayName() ?: ""
        ConfirmDialog(
            title = if (anyMediaTrash) {
                stringResource(Res.string.files_move_trash_batch_title, selectedEntries.size)
            } else {
                stringResource(Res.string.files_delete_batch_title, selectedEntries.size)
            },
            message = if (anyMediaTrash) {
                stringResource(Res.string.files_move_trash_batch_msg)
            } else {
                stringResource(Res.string.files_delete_batch_msg, activeSourceLabel)
            },
            confirmLabel = if (anyMediaTrash) {
                stringResource(Res.string.files_move_to_trash_btn)
            } else {
                stringResource(Res.string.common_delete)
            },
            destructive = !anyMediaTrash,
            onConfirm = {
                confirmDeleteBatch = false
                onDeleteSelected()
            },
            onDismiss = { confirmDeleteBatch = false }
        )
    }

    uploadBatchRequest?.let { (entries, mode) ->
        UploadDestinationDialog(
            entries = entries,
            mode = mode,
            isLocalOrigin = isLocalSource,
            sources = destinationClouds,
            onSelectDestination = { dest ->
                uploadBatchRequest = null
                if (onRequestUploadReview != null) {
                    onRequestUploadReview(entries, dest, mode, destinationClouds.size > 1)
                } else {
                    onUploadEntries(entries, dest, mode)
                }
            },
            onAddCloud = {
                uploadBatchRequest = null
                onAddCloud()
            },
            onDismiss = { uploadBatchRequest = null }
        )
    }

    localSendBatchTarget?.let { entries ->
        LocalSendPeerPickerDialog(
            entries = entries,
            peers = nearbyPeers,
            onSelectPeer = { peer ->
                localSendBatchTarget = null
                onSendMultipleViaLocalSend(entries, peer)
            },
            onOpenNearby = {
                localSendBatchTarget = null
                onOpenNearby()
            },
            onDismiss = { localSendBatchTarget = null }
        )
    }

    Box(modifier = modifier.fillMaxSize()) {
        val categoryMode = isLocalSource && browserState.deviceCategory != DeviceFileCategory.FOLDERS
        val isMediaCategory = isLocalSource && (
            browserState.deviceCategory == DeviceFileCategory.PHOTOS ||
                browserState.deviceCategory == DeviceFileCategory.VIDEOS
            )
        val isGridContentMode = (isMediaCategory && browserState.categoryGridView) || isCloudMediaGrid
        val unifiedDownloadsScroll = isDownloadsDrive && !isGridContentMode

        val renderTopChrome: @Composable () -> Unit = {
            Column(modifier = Modifier.fillMaxWidth()) {
                if (isDownloadsDrive) {
                    downloadsHubContent?.invoke()
                }

                if (isLocalSource) {
                    DeviceCategoryBar(
                        selectedCategory = browserState.deviceCategory,
                        onSelectCategory = onSelectDeviceCategory,
                        firstCategoryLabel = if (isDownloadsDrive) stringResource(Res.string.cloud_filter_all) else null
                    )
                    if (!isDownloadsDrive && reclaimableLocalBytes > 0L && !hideFreeSpaceBanner && onFreeUpBackedUpSpace != null) {
                        ArzhivaInlineBanner(
                            title = "${Formatters.bytes(reclaimableLocalBytes)} already backed up in Telegram",
                            subtitle = stringResource(Res.string.files_free_device_subtitle),
                            icon = Icons.Filled.CleaningServices,
                            tone = ArzhivaTone.TEAL,
                            actionLabel = stringResource(Res.string.common_free_space_short),
                            onAction = onFreeUpBackedUpSpace,
                            onDismiss = onDismissFreeSpaceBanner,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                        )
                    }
                }

                if (categoryMode) {
                    DeviceCategoryHeaderBar(
                        category = browserState.deviceCategory,
                        itemCount = browserState.entries.size,
                        gridView = browserState.categoryGridView,
                        showViewToggle = isMediaCategory,
                        onToggleGridView = onToggleCategoryGridView,
                        onSelectAll = {
                            if (browserState.selectionMode) {
                                onClearSelection()
                            } else {
                                onToggleSelectAll()
                            }
                        },
                        onRefresh = onRefresh,
                        onOpenDeviceTrash = if (isLocalSource && browserState.supportsDeviceTrash) onOpenDeviceTrash else null,
                        sortAction = {
                            SourceSortButton(
                                sortField = browserState.sortField,
                                sortDirection = browserState.sortDirection,
                                expanded = showSortMenu,
                                onExpandedChange = { showSortMenu = it },
                                onChangeSort = onChangeSort,
                                asSegment = true
                            )
                        }
                    )
                    DeviceCategoryPermissionBanner(
                        category = browserState.deviceCategory,
                        missingPermission = browserState.missingCategoryPermission,
                        onPermissionGrantedOrReturned = onRefresh
                    )
                } else {
                    // Clean Breadcrumb & Action Bar (replaces awkward "Up" button)
                    SourceBreadcrumbBar(
                        browserState = browserState,
                        menuExpanded = showToolbarMenu,
                        onMenuExpandedChange = { showToolbarMenu = it },
                        sortMenuExpanded = showSortMenu,
                        onSortMenuExpandedChange = { showSortMenu = it },
                        onChangeSort = onChangeSort,
                        onNavigateUp = onNavigateUp,
                        onNavigateBreadcrumb = onNavigateBreadcrumb,
                        onToggleSelectMode = {
                            if (browserState.selectionMode) {
                                onClearSelection()
                            } else {
                                onToggleSelectAll()
                            }
                        },
                        onNewFolder = { showCreateFolder = true },
                        onRefresh = onRefresh,
                        onToggleShowHidden = onToggleShowHidden,
                        onPickSystemFiles = onPickSystemFiles,
                        onPickSystemFolder = onPickSystemFolder,
                        onOpenDeviceTrash = if (isLocalSource && browserState.supportsDeviceTrash) onOpenDeviceTrash else null
                    )
                    if (isDownloadsDrive && browserState.missingCategoryPermission != null) {
                        DeviceCategoryPermissionBanner(
                            category = DeviceFileCategory.FOLDERS,
                            missingPermission = browserState.missingCategoryPermission,
                            onPermissionGrantedOrReturned = onRefresh
                        )
                    }
                }

                if (browserState.activeSource?.type == StorageProviderType.GOOGLE_DRIVE &&
                    !browserState.activeSource.rootPath.isNullOrBlank() &&
                    !hideGDriveScopeTip
                ) {
                    ArzhivaInlineBanner(
                        title = stringResource(Res.string.files_gdrive_scope_tip_short),
                        icon = Icons.Outlined.Info,
                        tone = ArzhivaTone.COBALT,
                        onDismiss = { hideGDriveScopeTip = true },
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                    )
                }

                if (!isLocalSource && (browserState.entries.isNotEmpty() || isGoogleDrive)) {
                    CloudFileFilterBar(
                        selected = cloudFilter,
                        counts = cloudCategoryCounts,
                        showGridToggle = cloudFilter == CloudFilterCategory.PHOTOS || cloudFilter == CloudFilterCategory.VIDEOS,
                        gridView = cloudMediaGrid,
                        onToggleGridView = { cloudMediaGrid = !cloudMediaGrid },
                        onSelect = { next ->
                            if (isGoogleDrive) {
                                onSelectCloudCategory(next.toDeviceCategory())
                            } else {
                                localCloudFilter = next
                            }
                        }
                    )
                }

                if (isLocalSource) {
                    val free = browserState.storageFreeBytes
                    val total = browserState.storageTotalBytes
                    if (free != null && total != null && total > 0L) {
                        LocalStorageCapacityStrip(
                            freeBytes = free,
                            totalBytes = total
                        )
                    }
                    browserState.clipboard?.let { clip ->
                        val canPasteHere = browserState.deviceCategory == DeviceFileCategory.FOLDERS &&
                            (browserState.currentPath.isNotBlank() || isDownloadsDrive)
                        LocalClipboardBanner(
                            clipboard = clip,
                            canPasteHere = canPasteHere,
                            onPaste = onPasteClipboard,
                            onCancel = onClearClipboard
                        )
                    }
                }
            }
        }

        val entryRowContent: @Composable (StorageEntry) -> Unit = { entry ->
            val isSelected = entry.path in browserState.selectedPaths
            MultiSourceEntryRow(
                entry = entry,
                cachedPreviewPath = browserState.remotePreviewPaths[entry.entryId],
                isOpening = browserState.openingEntryId == entry.entryId,
                isLocalSource = isLocalSource,
                isSelected = isSelected,
                selectionMode = browserState.selectionMode,
                hasOtherSources = destinationClouds.isNotEmpty(),
                showParentFolder = categoryMode,
                onRequestThumbnail = { onRequestThumbnail(entry) },
                onClick = {
                    if (browserState.selectionMode) {
                        onToggleSelect(entry)
                    } else if (entry.isDirectory) {
                        onNavigatePath(entry.path, entry.name)
                    } else {
                        onOpenFile(entry)
                    }
                },
                onLongClick = { onToggleSelect(entry) },
                onToggleSelect = { onToggleSelect(entry) },
                onQuickUpload = { triggerUpload(listOf(entry), CrossSourceTransferMode.COPY) },
                onMoveToCloud = { triggerUpload(listOf(entry), CrossSourceTransferMode.MOVE) },
                onCopyLocal = if (isLocalSource) { { onCopyEntries(listOf(entry)) } } else null,
                onCutLocal = if (isLocalSource) { { onCutEntries(listOf(entry)) } } else null,
                onShareExternal = if (isLocalSource && !entry.isDirectory && !entry.localPath.isNullOrBlank()) {
                    { onShareEntries(listOf(entry)) }
                } else null,
                onCompressZip = if (isLocalSource && !entry.name.endsWith(".zip", ignoreCase = true)) {
                    { onCompressEntries(listOf(entry)) }
                } else null,
                onExtractZip = if (isLocalSource && !entry.isDirectory && entry.name.endsWith(".zip", ignoreCase = true)) {
                    { onExtractZipEntry(entry) }
                } else null,
                onSendNearby = { localSendBatchTarget = listOf(entry) },
                onShowInfo = { infoTarget = entry },
                onRename = { renameTarget = entry },
                onDelete = { deleteTarget = entry }
            )
        }

        if (unifiedDownloadsScroll) {
            val dockClearance = if (browserState.selectionMode) 96.dp else 16.dp
            val listState = rememberLazyListState()
            LaunchedEffect(browserState.sortField, browserState.sortDirection, browserState.currentPath, cloudFilter) {
                listState.scrollToItem(0)
            }
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = bottomPadding + dockClearance),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item(key = "__downloads_top_chrome__") {
                    renderTopChrome()
                }
                when {
                    browserState.loading -> item(key = "__downloads_loading__") {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 48.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            CircularProgressIndicator(color = palette.accentPrimary)
                            Spacer(Modifier.height(10.dp))
                            Text(
                                stringResource(Res.string.files_loading),
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.inkSecondary
                            )
                        }
                    }
                    browserState.error != null -> item(key = "__downloads_error__") {
                        ArzhivaEmptyState(
                            icon = Icons.Outlined.FolderOpen,
                            title = stringResource(Res.string.files_couldnt_open_folder),
                            description = browserState.error,
                            actionLabel = stringResource(Res.string.common_try_again),
                            onAction = onRefresh,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 28.dp)
                        )
                    }
                    browserState.entries.isEmpty() -> item(key = "__downloads_empty__") {
                        if (categoryMode) {
                            DeviceCategoryEmptyState(
                                category = browserState.deviceCategory,
                                onRefresh = onRefresh,
                                onSwitchToFolders = { onSelectDeviceCategory(DeviceFileCategory.FOLDERS) }
                            )
                        } else {
                            ArzhivaEmptyState(
                                icon = Icons.Filled.Download,
                                title = stringResource(Res.string.files_no_downloads_title),
                                description = stringResource(Res.string.files_no_downloads_desc),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 28.dp)
                            )
                        }
                    }
                    else -> itemsIndexed(
                        items = displayedEntries,
                        key = { index, entry ->
                            val base = entry.remoteObjectId?.takeIf { it.isNotBlank() } ?: entry.entryId
                            "$base::$index"
                        }
                    ) { _, entry ->
                        Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                            entryRowContent(entry)
                        }
                    }
                }
            }
        } else Column(modifier = Modifier.fillMaxSize()) {
            renderTopChrome()

            when {
                browserState.loading -> {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        CircularProgressIndicator(color = palette.accentPrimary)
                        Spacer(Modifier.height(10.dp))
                        Text(
                            stringResource(Res.string.files_loading),
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.inkSecondary
                        )
                    }
                }

                browserState.error != null -> {
                    ArzhivaEmptyState(
                        icon = Icons.Outlined.FolderOpen,
                        title = stringResource(Res.string.files_couldnt_open_folder),
                        description = browserState.error,
                        actionLabel = stringResource(Res.string.common_try_again),
                        onAction = onRefresh,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                browserState.entries.isEmpty() -> {
                    if (categoryMode) {
                        DeviceCategoryEmptyState(
                            category = browserState.deviceCategory,
                            onRefresh = onRefresh,
                            onSwitchToFolders = { onSelectDeviceCategory(DeviceFileCategory.FOLDERS) }
                        )
                    } else if (isDriveWideCategory) {
                        ArzhivaEmptyState(
                            icon = Icons.Outlined.FolderOpen,
                            title = stringResource(Res.string.cloud_filter_empty_title),
                            description = stringResource(Res.string.cloud_filter_empty_desc),
                            actionLabel = stringResource(Res.string.cloud_filter_show_all),
                            onAction = { onSelectCloudCategory(null) },
                            modifier = Modifier.fillMaxSize()
                        )
                    } else if (isDownloadsDrive) {
                        ArzhivaEmptyState(
                            icon = Icons.Filled.Download,
                            title = stringResource(Res.string.files_no_downloads_title),
                            description = stringResource(Res.string.files_no_downloads_desc),
                            modifier = Modifier.fillMaxSize()
                        )
                    } else if (!isLocalSource && onPickSystemFiles != null) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            ArzhivaEmptyState(
                                icon = Icons.Filled.CloudUpload,
                                title = stringResource(Res.string.files_folder_is_empty),
                                description = if (browserState.showHidden) {
                                    stringResource(Res.string.files_empty_no_files_desc)
                                } else {
                                    stringResource(Res.string.files_empty_no_visible_desc)
                                }
                            )
                            Spacer(Modifier.height(14.dp))
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                ArzhivaPrimaryButton(
                                    text = stringResource(Res.string.files_upload_files_btn),
                                    icon = Icons.Filled.Upload,
                                    onClick = onPickSystemFiles
                                )
                                ArzhivaSecondaryButton(
                                    text = stringResource(Res.string.common_new_folder_title),
                                    icon = Icons.Filled.CreateNewFolder,
                                    onClick = { showCreateFolder = true }
                                )
                            }
                        }
                    } else {
                        ArzhivaEmptyState(
                            icon = Icons.Outlined.FolderOpen,
                            title = stringResource(Res.string.files_folder_is_empty),
                            description = if (browserState.showHidden) {
                                stringResource(Res.string.files_empty_no_files_desc)
                            } else {
                                stringResource(Res.string.files_empty_no_visible_desc)
                            },
                            actionLabel = stringResource(Res.string.common_new_folder_title),
                            onAction = { showCreateFolder = true },
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }

                displayedEntries.isEmpty() && !isLocalSource && browserState.entries.isNotEmpty() -> {
                    ArzhivaEmptyState(
                        icon = Icons.Outlined.FolderOpen,
                        title = stringResource(Res.string.cloud_filter_empty_title),
                        description = stringResource(Res.string.cloud_filter_empty_desc),
                        actionLabel = stringResource(Res.string.cloud_filter_show_all),
                        onAction = {
                            if (isGoogleDrive) onSelectCloudCategory(null)
                            else localCloudFilter = CloudFilterCategory.ALL
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                }

                isGridContentMode -> {
                    DeviceMediaCategoryGrid(
                        entries = displayedEntries,
                        selectedPaths = browserState.selectedPaths,
                        selectionMode = browserState.selectionMode,
                        isVideoCategory = browserState.deviceCategory == DeviceFileCategory.VIDEOS ||
                            cloudFilter == CloudFilterCategory.VIDEOS,
                        bottomPadding = bottomPadding,
                        onOpenEntry = onOpenFile,
                        onToggleSelect = onToggleSelect,
                        sortKey = browserState.sortField to browserState.sortDirection,
                        remotePreviewPaths = browserState.remotePreviewPaths,
                        onRequestThumbnail = onRequestThumbnail
                    )
                }

                else -> {
                    val dockClearance = if (browserState.selectionMode) 96.dp else 16.dp
                    val listState = rememberLazyListState()
                    LaunchedEffect(browserState.sortField, browserState.sortDirection, browserState.currentPath, cloudFilter) {
                        listState.scrollToItem(0)
                    }
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            start = 16.dp,
                            end = 16.dp,
                            top = 6.dp,
                            bottom = bottomPadding + dockClearance
                        ),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        itemsIndexed(
                            items = displayedEntries,
                            key = { index, entry ->
                                val base = entry.remoteObjectId?.takeIf { it.isNotBlank() } ?: entry.entryId
                                "$base::$index"
                            }
                        ) { _, entry ->
                            entryRowContent(entry)
                        }
                    }
                }
            }
        }

        // Thumb-Zone Floating Batch Action Dock when files/folders are selected
        AnimatedVisibility(
            visible = browserState.selectionMode,
            enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
            exit = slideOutVertically(targetOffsetY = { it }) + fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(start = 16.dp, end = 16.dp, bottom = bottomPadding + 12.dp)
        ) {
            SelectionActionDock(
                count = browserState.selectionCount,
                allSelected = browserState.entries.isNotEmpty() &&
                    browserState.selectionCount >= browserState.entries.size,
                isLocalSource = isLocalSource,
                hasSelectedFiles = selectedEntries.any { !it.isDirectory },
                onClear = onClearSelection,
                onToggleSelectAll = onToggleSelectAll,
                onCopyLocal = { onCopyEntries(selectedEntries) },
                onCutLocal = { onCutEntries(selectedEntries) },
                onCompressZip = { onCompressEntries(selectedEntries) },
                onUpload = { triggerUpload(selectedEntries, CrossSourceTransferMode.COPY) },
                onSendNearby = { localSendBatchTarget = selectedEntries },
                onDelete = { confirmDeleteBatch = true }
            )
        }
    }
}

@Composable
private fun SourceBreadcrumbBar(
    browserState: MultiSourceBrowserState,
    menuExpanded: Boolean,
    onMenuExpandedChange: (Boolean) -> Unit,
    sortMenuExpanded: Boolean,
    onSortMenuExpandedChange: (Boolean) -> Unit,
    onChangeSort: (FileSortField, SortDirection) -> Unit,
    onNavigateUp: () -> Unit,
    onNavigateBreadcrumb: (Int) -> Unit,
    onToggleSelectMode: () -> Unit,
    onNewFolder: () -> Unit,
    onRefresh: () -> Unit,
    onToggleShowHidden: () -> Unit,
    onPickSystemFiles: (() -> Unit)? = null,
    onPickSystemFolder: (() -> Unit)? = null,
    onOpenDeviceTrash: (() -> Unit)? = null
) {
    val palette = LocalArzhivaPalette.current
    val scrollState = rememberScrollState()
    val rootName = browserState.activeSource?.localizedShortName() ?: stringResource(Res.string.common_folder)

    val crumbs: List<Pair<String, String>> = remember(
        browserState.pathHistory,
        browserState.currentPath,
        browserState.currentLabel,
        rootName
    ) {
        if (browserState.currentPath.isBlank()) {
            listOf("" to rootName)
        } else {
            val base = browserState.pathHistory.ifEmpty { listOf("" to rootName) }
            val currentName = browserState.currentLabel.ifBlank {
                browserState.currentPath.trimEnd('/', '\\')
                    .substringAfterLast('/')
                    .substringAfterLast('\\')
                    .ifBlank { rootName }
            }
            base + (browserState.currentPath to currentName)
        }
    }

    LaunchedEffect(crumbs.size) {
        scrollState.animateScrollTo(scrollState.maxValue)
    }

    ArzhivaGlassSurface(
        variant = ArzhivaGlassVariant.ELEVATED,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (browserState.currentPath.isNotBlank()) {
                ArzhivaGlassIconButton(
                    icon = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(Res.string.common_back),
                    onClick = onNavigateUp
                )
            }

            Row(
                modifier = Modifier
                    .weight(1f)
                    .desktopHorizontalScroll(scrollState)
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                crumbs.forEachIndexed { index, (_, label) ->
                    val isCurrent = index == crumbs.lastIndex
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(
                                if (isCurrent) palette.accentSubtle else Color.Transparent,
                                RoundedCornerShape(10.dp)
                            )
                            .clickable(enabled = !isCurrent, role = Role.Button) {
                                onNavigateBreadcrumb(index)
                            }
                            .padding(horizontal = 10.dp, vertical = 7.dp)
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Medium,
                            color = if (isCurrent) palette.accentPrimary else palette.inkSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (!isCurrent) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = null,
                            tint = palette.inkTertiary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            ArzhivaActionPill {
                if (browserState.activeSource?.type != StorageProviderType.LOCAL && onPickSystemFiles != null) {
                    ArzhivaActionSegment(
                        icon = Icons.Filled.Upload,
                        contentDescription = stringResource(Res.string.files_upload_files_btn),
                        onClick = onPickSystemFiles
                    )
                    ArzhivaActionDivider()
                }
                if (browserState.entries.isNotEmpty()) {
                    ArzhivaActionSegment(
                        icon = if (browserState.selectionMode) Icons.Filled.Check else Icons.Filled.SelectAll,
                        contentDescription = if (browserState.selectionMode) {
                            stringResource(Res.string.files_done_selecting_btn)
                        } else {
                            stringResource(Res.string.files_select_btn)
                        },
                        active = browserState.selectionMode,
                        onClick = onToggleSelectMode
                    )
                    ArzhivaActionDivider()
                }
                SourceSortButton(
                    sortField = browserState.sortField,
                    sortDirection = browserState.sortDirection,
                    expanded = sortMenuExpanded,
                    onExpandedChange = onSortMenuExpandedChange,
                    onChangeSort = onChangeSort,
                    asSegment = true
                )
                ArzhivaActionDivider()
                Box {
                    ArzhivaActionSegment(
                        icon = Icons.Filled.MoreVert,
                        contentDescription = stringResource(Res.string.common_folder_options),
                        onClick = { onMenuExpandedChange(true) }
                    )
                    ActionMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { onMenuExpandedChange(false) },
                        actions = buildList {
                            add(
                                MenuAction(
                                    label = stringResource(Res.string.common_new_folder_title),
                                    icon = Icons.Filled.CreateNewFolder,
                                    onClick = onNewFolder
                                )
                            )
                            if (onPickSystemFiles != null) {
                                add(
                                    MenuAction(
                                        label = if (browserState.activeSource?.type == StorageProviderType.LOCAL) {
                                            stringResource(Res.string.device_cat_pick_system_files)
                                        } else {
                                            stringResource(Res.string.files_upload_files_btn)
                                        },
                                        icon = Icons.Filled.Upload,
                                        onClick = onPickSystemFiles
                                    )
                                )
                            }
                            if (onPickSystemFolder != null) {
                                add(
                                    MenuAction(
                                        label = if (browserState.activeSource?.type == StorageProviderType.LOCAL) {
                                            stringResource(Res.string.device_cat_pick_system_folder)
                                        } else {
                                            stringResource(Res.string.files_upload_folder_btn)
                                        },
                                        icon = Icons.Filled.DriveFolderUpload,
                                        onClick = onPickSystemFolder
                                    )
                                )
                            }
                            if (onOpenDeviceTrash != null) {
                                add(
                                    MenuAction(
                                        label = stringResource(Res.string.common_device_trash),
                                        icon = Icons.Filled.DeleteOutline,
                                        onClick = onOpenDeviceTrash
                                    )
                                )
                            }
                            add(
                                MenuAction(
                                    label = if (browserState.showHidden) {
                                        stringResource(Res.string.files_hide_hidden)
                                    } else {
                                        stringResource(Res.string.files_show_hidden)
                                    },
                                    icon = if (browserState.showHidden) {
                                        Icons.Outlined.VisibilityOff
                                    } else {
                                        Icons.Outlined.Visibility
                                    },
                                    onClick = onToggleShowHidden
                                )
                            )
                            add(
                                MenuAction(
                                    label = stringResource(Res.string.common_refresh),
                                    icon = Icons.Filled.Refresh,
                                    onClick = onRefresh
                                )
                            )
                        }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MultiSourceEntryRow(
    entry: StorageEntry,
    cachedPreviewPath: String? = null,
    isOpening: Boolean = false,
    isLocalSource: Boolean,
    isSelected: Boolean,
    selectionMode: Boolean,
    hasOtherSources: Boolean,
    showParentFolder: Boolean = false,
    onRequestThumbnail: () -> Unit = {},
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onToggleSelect: () -> Unit,
    onQuickUpload: () -> Unit,
    onMoveToCloud: () -> Unit,
    onCopyLocal: (() -> Unit)? = null,
    onCutLocal: (() -> Unit)? = null,
    onShareExternal: (() -> Unit)? = null,
    onCompressZip: (() -> Unit)? = null,
    onExtractZip: (() -> Unit)? = null,
    onSendNearby: () -> Unit,
    onShowInfo: () -> Unit = {},
    onRename: () -> Unit,
    onDelete: () -> Unit
) {
    val palette = LocalArzhivaPalette.current
    var menuExpanded by remember { mutableStateOf(false) }

    val (entryIcon, badgeTint, badgeBg) = remember(entry.isDirectory, entry.mimeType, entry.name, palette) {
        entryVisuals(entry, palette)
    }

    ArzhivaGlassSurface(
        variant = if (isSelected) ArzhivaGlassVariant.TINTED else ArzhivaGlassVariant.ELEVATED,
        shape = RoundedCornerShape(16.dp),
        accentBorder = isSelected,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 66.dp)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (selectionMode) {
                SelectionCircle(
                    selected = isSelected,
                    onClick = onToggleSelect
                )
            }

            val localPath = entry.localPath?.takeIf(String::isNotBlank)
                ?: cachedPreviewPath?.takeIf(String::isNotBlank)
            val supportsThumb = !entry.isDirectory &&
                MimeTypes.supportsInlineThumbnail(entry.mimeType, entry.name)
            val canThumb = localPath != null && supportsThumb
            var thumbFailed by remember(entry.path, entry.modifiedAt, localPath) { mutableStateOf(false) }

            LaunchedEffect(entry.entryId, localPath, supportsThumb) {
                if (localPath == null && supportsThumb) {
                    onRequestThumbnail()
                }
            }

            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(badgeBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = entryIcon,
                    contentDescription = null,
                    tint = badgeTint,
                    modifier = Modifier.size(22.dp)
                )
                if (canThumb && !thumbFailed) {
                    AsyncImage(
                        model = LocalEntryThumbnailModel(
                            path = localPath,
                            name = entry.name,
                            mimeType = entry.mimeType,
                            modifiedAt = entry.modifiedAt
                        ),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                        onError = { thumbFailed = true }
                    )
                    if (MimeTypes.isVideo(entry.mimeType, entry.name)) {
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.55f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.PlayArrow,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }
                if (isOpening) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.52f)),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(
                            color = palette.accentPrimary,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = entry.name,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Medium,
                    color = palette.inkPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val folderWord = stringResource(Res.string.common_folder)
                val subtitleText = remember(entry.isDirectory, entry.sizeBytes, entry.parentPath, showParentFolder, folderWord) {
                    if (entry.isDirectory) {
                        folderWord
                    } else {
                        val sizeText = Formatters.bytes(entry.sizeBytes)
                        val folderName = if (showParentFolder) {
                            File(entry.parentPath).name.takeIf { it.isNotBlank() }
                        } else {
                            null
                        }
                        if (folderName != null) "$folderName · $sizeText" else sizeText
                    }
                }
                Text(
                    text = subtitleText,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.inkSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (!selectionMode) {
                if (isLocalSource) {
                    ArzhivaGlassIconButton(
                        icon = Icons.Filled.CloudUpload,
                        contentDescription = stringResource(Res.string.common_upload_to_cloud),
                        onClick = onQuickUpload
                    )
                }

                Box {
                    ArzhivaGlassIconButton(
                        icon = Icons.Filled.MoreVert,
                        contentDescription = stringResource(Res.string.common_more_actions),
                        onClick = { menuExpanded = true }
                    )
                    ActionMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false },
                        actions = buildList {
                            add(
                                MenuAction(
                                    label = stringResource(Res.string.files_copy_to_cloud_action),
                                    icon = Icons.Filled.CloudUpload,
                                    emphasized = true,
                                    onClick = onQuickUpload
                                )
                            )
                            if (hasOtherSources && !entry.isDirectory) {
                                add(
                                    MenuAction(
                                        label = stringResource(Res.string.common_move_to_cloud),
                                        icon = Icons.AutoMirrored.Filled.DriveFileMove,
                                        onClick = onMoveToCloud
                                    )
                                )
                            }
                            if (onCopyLocal != null) {
                                add(
                                    MenuAction(
                                        label = stringResource(Res.string.common_copy),
                                        icon = Icons.Filled.ContentCopy,
                                        onClick = onCopyLocal
                                    )
                                )
                            }
                            if (onCutLocal != null) {
                                add(
                                    MenuAction(
                                        label = stringResource(Res.string.common_cut),
                                        icon = Icons.AutoMirrored.Filled.DriveFileMove,
                                        onClick = onCutLocal
                                    )
                                )
                            }
                            if (onShareExternal != null) {
                                add(
                                    MenuAction(
                                        label = stringResource(Res.string.common_share_open_with),
                                        icon = Icons.Filled.Share,
                                        onClick = onShareExternal
                                    )
                                )
                            }
                            if (onExtractZip != null) {
                                add(
                                    MenuAction(
                                        label = stringResource(Res.string.common_extract_here),
                                        icon = Icons.Outlined.FolderOpen,
                                        onClick = onExtractZip
                                    )
                                )
                            }
                            if (onCompressZip != null) {
                                add(
                                    MenuAction(
                                        label = stringResource(Res.string.common_compress_zip),
                                        icon = Icons.Filled.Archive,
                                        onClick = onCompressZip
                                    )
                                )
                            }
                            if (!entry.isDirectory) {
                                add(
                                    MenuAction(
                                        label = stringResource(Res.string.common_send_nearby_lan),
                                        icon = Icons.Filled.Share,
                                        onClick = onSendNearby
                                    )
                                )
                            }
                            add(
                                MenuAction(
                                    label = stringResource(Res.string.common_select),
                                    icon = Icons.Filled.SelectAll,
                                    onClick = onToggleSelect
                                )
                            )
                            add(
                                MenuAction(
                                    label = stringResource(Res.string.common_properties),
                                    icon = Icons.Outlined.Info,
                                    onClick = onShowInfo
                                )
                            )
                            add(
                                MenuAction(
                                    label = stringResource(Res.string.common_rename),
                                    icon = Icons.Filled.DriveFileRenameOutline,
                                    onClick = onRename
                                )
                            )
                            add(
                                MenuAction(
                                    label = stringResource(Res.string.common_delete),
                                    icon = Icons.Filled.DeleteOutline,
                                    destructive = true,
                                    onClick = onDelete
                                )
                            )
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun SelectionCircle(
    selected: Boolean,
    onClick: () -> Unit
) {
    val palette = LocalArzhivaPalette.current
    Box(
        modifier = Modifier
            .size(26.dp)
            .clip(CircleShape)
            .background(if (selected) palette.accentPrimary else Color.Transparent, CircleShape)
            .border(
                width = if (selected) 0.dp else 1.8.dp,
                color = if (selected) palette.accentPrimary else palette.borderStrong,
                shape = CircleShape
            )
            .clickable(role = Role.Checkbox, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        if (selected) {
            Icon(
                imageVector = Icons.Filled.Check,
                contentDescription = stringResource(Res.string.common_selected),
                tint = palette.onAccentPrimary,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

@Composable
private fun SelectionActionDock(
    count: Int,
    allSelected: Boolean,
    isLocalSource: Boolean,
    hasSelectedFiles: Boolean,
    onClear: () -> Unit,
    onToggleSelectAll: () -> Unit,
    onCopyLocal: () -> Unit,
    onCutLocal: () -> Unit,
    onCompressZip: () -> Unit,
    onUpload: () -> Unit,
    onSendNearby: () -> Unit,
    onDelete: () -> Unit
) {
    val palette = LocalArzhivaPalette.current
    var showOverflow by remember { mutableStateOf(false) }

    ArzhivaGlassSurface(
        variant = ArzhivaGlassVariant.CHROME,
        shape = RoundedCornerShape(18.dp),
        accentBorder = true,
        shadowElevation = 18.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp)
        ) {
            val isWide = maxWidth >= 500.dp
            val hasOverflow = !isWide && (isLocalSource || hasSelectedFiles)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ArzhivaActionPill(height = 36.dp) {
                    ArzhivaActionSegment(
                        icon = Icons.Filled.Close,
                        contentDescription = stringResource(Res.string.common_clear_selection),
                        size = 36.dp,
                        onClick = onClear
                    )
                    Text(
                        text = "$count",
                        style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                        fontWeight = FontWeight.Bold,
                        color = palette.accentPrimary,
                        modifier = Modifier.padding(end = 10.dp)
                    )
                }

                Spacer(Modifier.weight(1f))

                ArzhivaActionPill(height = 36.dp) {
                    ArzhivaActionSegment(
                        icon = Icons.Filled.SelectAll,
                        contentDescription = if (allSelected) "Deselect All" else "Select All",
                        active = allSelected,
                        size = 34.dp,
                        onClick = onToggleSelectAll
                    )
                    if (isWide) {
                        if (isLocalSource) {
                            ArzhivaActionDivider()
                            ArzhivaActionSegment(
                                icon = Icons.Filled.ContentCopy,
                                contentDescription = stringResource(Res.string.common_copy_selected),
                                size = 34.dp,
                                onClick = onCopyLocal
                            )
                            ArzhivaActionDivider()
                            ArzhivaActionSegment(
                                icon = Icons.AutoMirrored.Filled.DriveFileMove,
                                contentDescription = stringResource(Res.string.common_cut_selected),
                                size = 34.dp,
                                onClick = onCutLocal
                            )
                            ArzhivaActionDivider()
                            ArzhivaActionSegment(
                                icon = Icons.Filled.Archive,
                                contentDescription = stringResource(Res.string.common_compress_to_zip),
                                size = 34.dp,
                                onClick = onCompressZip
                            )
                        }
                        if (hasSelectedFiles) {
                            ArzhivaActionDivider()
                            ArzhivaActionSegment(
                                icon = Icons.Filled.Share,
                                contentDescription = stringResource(Res.string.nav_send_nearby),
                                size = 34.dp,
                                onClick = onSendNearby
                            )
                        }
                    } else if (isLocalSource) {
                        ArzhivaActionDivider()
                        ArzhivaActionSegment(
                            icon = Icons.AutoMirrored.Filled.DriveFileMove,
                            contentDescription = stringResource(Res.string.common_cut_move_selected),
                            size = 34.dp,
                            onClick = onCutLocal
                        )
                    }
                    ArzhivaActionDivider()
                    ArzhivaActionSegment(
                        icon = Icons.Filled.DeleteOutline,
                        contentDescription = stringResource(Res.string.common_delete_selected),
                        tone = ArzhivaTone.DANGER,
                        size = 34.dp,
                        onClick = onDelete
                    )
                    if (hasOverflow) {
                        ArzhivaActionDivider()
                        Box {
                            ArzhivaActionSegment(
                                icon = Icons.Filled.MoreVert,
                                contentDescription = stringResource(Res.string.common_more_actions),
                                size = 34.dp,
                                onClick = { showOverflow = true }
                            )
                            ActionMenu(
                                expanded = showOverflow,
                                onDismissRequest = { showOverflow = false },
                                actions = buildList {
                                    if (isLocalSource) {
                                        add(
                                            MenuAction(
                                                label = stringResource(Res.string.common_copy),
                                                icon = Icons.Filled.ContentCopy,
                                                onClick = onCopyLocal
                                            )
                                        )
                                        add(
                                            MenuAction(
                                                label = stringResource(Res.string.common_compress_to_zip),
                                                icon = Icons.Filled.Archive,
                                                onClick = onCompressZip
                                            )
                                        )
                                    }
                                    if (hasSelectedFiles) {
                                        add(
                                            MenuAction(
                                                label = stringResource(Res.string.nav_send_nearby),
                                                icon = Icons.Filled.Share,
                                                onClick = onSendNearby
                                            )
                                        )
                                    }
                                }
                            )
                        }
                    }
                }

                ArzhivaPrimaryButton(
                    text = if (isLocalSource) "Upload" else "Copy",
                    icon = Icons.Filled.CloudUpload,
                    onClick = onUpload,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier.heightIn(min = 36.dp)
                )
            }
        }
    }
}

@Composable
private fun SourceSortButton(
    sortField: FileSortField,
    sortDirection: SortDirection,
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    onChangeSort: (FileSortField, SortDirection) -> Unit,
    asSegment: Boolean = false
) {
    Box {
        if (asSegment) {
            ArzhivaActionSegment(
                icon = Icons.AutoMirrored.Filled.Sort,
                contentDescription = stringResource(Res.string.common_sort_files),
                onClick = { onExpandedChange(true) }
            )
        } else {
            ArzhivaGlassIconButton(
                icon = Icons.AutoMirrored.Filled.Sort,
                contentDescription = stringResource(Res.string.common_sort_files),
                onClick = { onExpandedChange(true) }
            )
        }
        ActionMenu(
            expanded = expanded,
            onDismissRequest = { onExpandedChange(false) },
            actions = listOf(
                MenuAction(
                    label = stringResource(Res.string.common_sort_name_az),
                    icon = Icons.AutoMirrored.Filled.Sort,
                    emphasized = sortField == FileSortField.NAME && sortDirection == SortDirection.ASCENDING,
                    onClick = { onChangeSort(FileSortField.NAME, SortDirection.ASCENDING) }
                ),
                MenuAction(
                    label = stringResource(Res.string.common_sort_name_za),
                    icon = Icons.AutoMirrored.Filled.Sort,
                    emphasized = sortField == FileSortField.NAME && sortDirection == SortDirection.DESCENDING,
                    onClick = { onChangeSort(FileSortField.NAME, SortDirection.DESCENDING) }
                ),
                MenuAction(
                    label = stringResource(Res.string.common_sort_newest),
                    icon = Icons.AutoMirrored.Filled.Sort,
                    emphasized = sortField == FileSortField.DATE_MODIFIED && sortDirection == SortDirection.DESCENDING,
                    onClick = { onChangeSort(FileSortField.DATE_MODIFIED, SortDirection.DESCENDING) }
                ),
                MenuAction(
                    label = stringResource(Res.string.common_sort_oldest),
                    icon = Icons.AutoMirrored.Filled.Sort,
                    emphasized = sortField == FileSortField.DATE_MODIFIED && sortDirection == SortDirection.ASCENDING,
                    onClick = { onChangeSort(FileSortField.DATE_MODIFIED, SortDirection.ASCENDING) }
                ),
                MenuAction(
                    label = stringResource(Res.string.common_sort_largest),
                    icon = Icons.AutoMirrored.Filled.Sort,
                    emphasized = sortField == FileSortField.SIZE && sortDirection == SortDirection.DESCENDING,
                    onClick = { onChangeSort(FileSortField.SIZE, SortDirection.DESCENDING) }
                ),
                MenuAction(
                    label = stringResource(Res.string.common_sort_smallest),
                    icon = Icons.AutoMirrored.Filled.Sort,
                    emphasized = sortField == FileSortField.SIZE && sortDirection == SortDirection.ASCENDING,
                    onClick = { onChangeSort(FileSortField.SIZE, SortDirection.ASCENDING) }
                ),
                MenuAction(
                    label = stringResource(Res.string.common_sort_type),
                    icon = Icons.AutoMirrored.Filled.Sort,
                    emphasized = sortField == FileSortField.TYPE,
                    onClick = { onChangeSort(FileSortField.TYPE, SortDirection.ASCENDING) }
                )
            )
        )
    }
}

@Composable
private fun LocalStorageCapacityStrip(
    freeBytes: Long,
    totalBytes: Long
) {
    val palette = LocalArzhivaPalette.current
    val usedBytes = (totalBytes - freeBytes).coerceAtLeast(0L)
    val usedFraction = (usedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(Res.string.files_storage_free_short, Formatters.bytes(freeBytes)),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = palette.inkSecondary
            )
            Text(
                text = stringResource(
                    Res.string.files_storage_used_of_total,
                    Formatters.bytes(usedBytes),
                    Formatters.bytes(totalBytes)
                ),
                style = MaterialTheme.typography.labelSmall,
                color = palette.inkTertiary
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(4.dp)
                .clip(CircleShape)
                .background(palette.surfaceOverlay)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(usedFraction)
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(
                        if (usedFraction > 0.9f) palette.statusDanger else palette.accentPrimary
                    )
            )
        }
    }
}

@Composable
private fun LocalClipboardBanner(
    clipboard: LocalClipboardState,
    canPasteHere: Boolean,
    onPaste: () -> Unit,
    onCancel: () -> Unit
) {
    val palette = LocalArzhivaPalette.current
    val actionWord = if (clipboard.mode == LocalClipboardMode.MOVE) "Ready to move" else "Copied"
    val previewNames = remember(clipboard.entries) {
        val first = clipboard.entries.firstOrNull()?.name.orEmpty()
        if (clipboard.entries.size <= 1) first else "$first + ${clipboard.entries.size - 1} more"
    }
    ArzhivaGlassSurface(
        variant = ArzhivaGlassVariant.TINTED,
        shape = RoundedCornerShape(14.dp),
        accentBorder = true,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            ArzhivaIconTile(
                icon = if (clipboard.mode == LocalClipboardMode.MOVE) {
                    Icons.AutoMirrored.Filled.DriveFileMove
                } else {
                    Icons.Filled.ContentPaste
                },
                tint = palette.accentPrimary,
                size = 36.dp,
                iconSize = 18.dp,
                cornerRadius = 10.dp
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "$actionWord ${clipboard.entries.size} item(s)",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.inkPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (canPasteHere) previewNames else "Open a destination folder to paste",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.inkSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            ArzhivaPrimaryButton(
                text = stringResource(Res.string.common_paste_here),
                icon = Icons.Filled.ContentPaste,
                enabled = canPasteHere,
                onClick = onPaste,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
            )
            ArzhivaGlassIconButton(
                icon = Icons.Filled.Close,
                contentDescription = stringResource(Res.string.common_clear_clipboard),
                onClick = onCancel
            )
        }
    }
}

@Composable
private fun LocalEntryInfoDialog(
    entry: StorageEntry,
    onComputeSha256: (suspend (StorageEntry) -> String?)?,
    onDismiss: () -> Unit
) {
    val palette = LocalArzhivaPalette.current
    var sha256 by remember(entry.entryId) { mutableStateOf(entry.contentHashSha256) }
    var hashing by remember(entry.entryId) { mutableStateOf(false) }

    LaunchedEffect(entry.entryId, onComputeSha256) {
        if (!entry.isDirectory && sha256.isNullOrBlank() && onComputeSha256 != null) {
            hashing = true
            sha256 = onComputeSha256(entry)
            hashing = false
        }
    }

    val modifiedFormatted = remember(entry.modifiedAt) {
        if (entry.modifiedAt > 0L) {
            SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date(entry.modifiedAt))
        } else {
            "—"
        }
    }

    ArzhivaGlassDialog(
        onDismissRequest = onDismiss,
        title = stringResource(Res.string.common_properties),
        subtitle = entry.name,
        actions = {
            ArzhivaPrimaryButton(text = stringResource(Res.string.common_close), onClick = onDismiss)
        }
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            EntryPropertyRow(
                stringResource(Res.string.files_entry_type_label),
                if (entry.isDirectory) stringResource(Res.string.common_folder)
                else entry.mimeType.ifBlank { stringResource(Res.string.files_entry_file_label) }
            )
            if (!entry.isDirectory) {
                EntryPropertyRow("Size", Formatters.bytes(entry.sizeBytes))
            }
            EntryPropertyRow("Modified", modifiedFormatted)
            EntryPropertyRow("Location", entry.parentPath.ifBlank { entry.path })
            if (!entry.isDirectory) {
                EntryPropertyRow(
                    "SHA-256",
                    when {
                        hashing -> "Calculating..."
                        !sha256.isNullOrBlank() -> sha256!!
                        else -> "Unavailable"
                    }
                )
            }
        }
    }
}

@Composable
private fun EntryPropertyRow(label: String, value: String) {
    val palette = LocalArzhivaPalette.current
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = palette.inkTertiary
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            color = palette.inkPrimary
        )
    }
}

@Composable
private fun UploadDestinationDialog(
    entries: List<StorageEntry>,
    mode: CrossSourceTransferMode,
    isLocalOrigin: Boolean,
    sources: List<StorageSource>,
    onSelectDestination: (StorageSource) -> Unit,
    onAddCloud: () -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalArzhivaPalette.current
    val itemLabel = if (entries.size == 1) {
        entries.first().name
    } else {
        "${entries.size} selected items"
    }
    val title = when {
        mode == CrossSourceTransferMode.MOVE -> "Move to Cloud"
        isLocalOrigin -> "Upload to Cloud"
        else -> "Copy to Cloud"
    }

    ArzhivaGlassDialog(
        title = title,
        subtitle = itemLabel,
        onDismissRequest = onDismiss,
        actions = {
            ArzhivaSecondaryButton(text = stringResource(Res.string.common_cancel), onClick = onDismiss)
        }
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            sources.forEach { dest ->
                ArzhivaGlassSurface(
                    variant = ArzhivaGlassVariant.ELEVATED,
                    shape = RoundedCornerShape(14.dp),
                    onClick = { onSelectDestination(dest) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(11.dp))
                                .background(palette.accentSubtle),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (dest.type == StorageProviderType.LOCAL) {
                                    Icons.Filled.FolderOpen
                                } else {
                                    Icons.Filled.CloudQueue
                                },
                                contentDescription = null,
                                tint = palette.accentPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = dest.localizedDisplayName(),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = palette.inkPrimary
                            )
                            Text(
                                text = dest.type.localizedLabel(),
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.inkSecondary
                            )
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = null,
                            tint = palette.inkTertiary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            ArzhivaGlassSurface(
                variant = ArzhivaGlassVariant.TINTED,
                shape = RoundedCornerShape(14.dp),
                onClick = onAddCloud,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(11.dp))
                            .background(palette.accentPrimary.copy(alpha = 0.18f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Add,
                            contentDescription = null,
                            tint = palette.accentPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Text(
                        text = stringResource(Res.string.files_connect_new_cloud),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.accentPrimary
                    )
                }
            }
        }
    }
}

@Composable
private fun LocalSendPeerPickerDialog(
    entries: List<StorageEntry>,
    peers: List<LocalSendPeer>,
    onSelectPeer: (LocalSendPeer) -> Unit,
    onOpenNearby: () -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalArzhivaPalette.current
    val subtitle = if (entries.size == 1) entries.first().name else "${entries.size} files"
    ArzhivaGlassDialog(
        title = stringResource(Res.string.nav_send_nearby),
        subtitle = subtitle,
        onDismissRequest = onDismiss,
        actions = {
            ArzhivaSecondaryButton(text = stringResource(Res.string.common_cancel), onClick = onDismiss)
            Spacer(Modifier.width(8.dp))
            ArzhivaPrimaryButton(text = stringResource(Res.string.files_open_send_nearby), onClick = onOpenNearby)
        }
    ) {
        if (peers.isEmpty()) {
            Text(
                text = stringResource(Res.string.files_no_nearby_yet),
                style = MaterialTheme.typography.bodyMedium,
                color = palette.inkSecondary
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                peers.forEach { peer ->
                    ArzhivaGlassSurface(
                        variant = ArzhivaGlassVariant.ELEVATED,
                        shape = RoundedCornerShape(14.dp),
                        onClick = { onSelectPeer(peer) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(palette.accentSubtle),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Devices,
                                    contentDescription = null,
                                    tint = palette.accentPrimary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Text(
                                text = peer.alias,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = palette.inkPrimary,
                                modifier = Modifier.weight(1f)
                            )
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                contentDescription = null,
                                tint = palette.inkTertiary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun entryVisuals(
    entry: StorageEntry,
    palette: com.arzhiva.presentation.designsystem.ArzhivaPalette
): Triple<ImageVector, Color, Color> {
    if (entry.isDirectory) {
        return Triple(Icons.Filled.Folder, palette.vaultAmber, palette.vaultAmberSubtle)
    }
    val mime = entry.mimeType.lowercase()
    val ext = entry.name.substringAfterLast('.', "").lowercase()
    return when {
        mime.startsWith("image/") || ext in setOf("cr2", "cr3", "nef", "arw", "dng", "raf", "orf", "rw2", "heic", "webp", "jpg", "jpeg", "png") ->
            Triple(Icons.Filled.Image, palette.accentPrimary, palette.accentSubtle)
        mime.startsWith("video/") || ext in setOf("mp4", "mkv", "mov", "webm", "avi") ->
            Triple(Icons.Filled.Movie, palette.telemetryCobalt, palette.telemetryCobaltSubtle)
        mime.startsWith("audio/") || ext in setOf("mp3", "flac", "wav", "ogg", "m4a") ->
            Triple(Icons.Filled.Audiotrack, palette.statusSuccess, palette.statusSuccessSubtle)
        mime == "application/pdf" || ext == "pdf" ->
            Triple(Icons.Filled.PictureAsPdf, palette.statusDanger, palette.statusDangerSubtle)
        else ->
            Triple(Icons.Outlined.Description, palette.inkSecondary, palette.surfaceOverlay)
    }
}

private enum class CloudFilterCategory {
    ALL,
    FOLDERS,
    PHOTOS,
    VIDEOS,
    AUDIO,
    PDFS,
    DOCUMENTS,
    ARCHIVES;

    fun matches(entry: StorageEntry): Boolean = when (this) {
        ALL -> true
        FOLDERS -> entry.isDirectory
        PHOTOS -> !entry.isDirectory && MimeTypes.isImage(entry.mimeType, entry.name)
        VIDEOS -> !entry.isDirectory && MimeTypes.isVideo(entry.mimeType, entry.name)
        AUDIO -> !entry.isDirectory && MimeTypes.isAudio(entry.mimeType, entry.name)
        PDFS -> !entry.isDirectory && MimeTypes.isPdf(entry.mimeType, entry.name)
        DOCUMENTS -> !entry.isDirectory && (
            MimeTypes.isRichDocument(entry.mimeType, entry.name) ||
                MimeTypes.isSpreadsheet(entry.mimeType, entry.name) ||
                MimeTypes.isText(entry.mimeType, entry.name)
            )
        ARCHIVES -> !entry.isDirectory && MimeTypes.isArchive(entry.mimeType, entry.name)
    }

    @Composable
    fun label(): String = stringResource(
        when (this) {
            ALL -> Res.string.cloud_filter_all
            FOLDERS -> Res.string.device_cat_folders
            PHOTOS -> Res.string.device_cat_photos
            VIDEOS -> Res.string.device_cat_videos
            AUDIO -> Res.string.device_cat_audio
            PDFS -> Res.string.device_cat_pdfs
            DOCUMENTS -> Res.string.device_cat_documents
            ARCHIVES -> Res.string.device_cat_archives
        }
    )

    fun icon(): ImageVector? = when (this) {
        ALL -> null
        FOLDERS -> Icons.Filled.Folder
        PHOTOS -> Icons.Filled.Image
        VIDEOS -> Icons.Filled.Movie
        AUDIO -> Icons.Filled.Audiotrack
        PDFS -> Icons.Filled.PictureAsPdf
        DOCUMENTS -> Icons.Outlined.Description
        ARCHIVES -> Icons.Filled.Archive
    }

    fun toDeviceCategory(): DeviceFileCategory? = when (this) {
        ALL -> null
        FOLDERS -> DeviceFileCategory.FOLDERS
        PHOTOS -> DeviceFileCategory.PHOTOS
        VIDEOS -> DeviceFileCategory.VIDEOS
        AUDIO -> DeviceFileCategory.AUDIO
        PDFS -> DeviceFileCategory.PDFS
        DOCUMENTS -> DeviceFileCategory.DOCUMENTS
        ARCHIVES -> DeviceFileCategory.ARCHIVES
    }

    companion object {
        fun fromDeviceCategory(category: DeviceFileCategory?): CloudFilterCategory = when (category) {
            null -> ALL
            DeviceFileCategory.FOLDERS -> FOLDERS
            DeviceFileCategory.PHOTOS -> PHOTOS
            DeviceFileCategory.VIDEOS -> VIDEOS
            DeviceFileCategory.AUDIO -> AUDIO
            DeviceFileCategory.PDFS -> PDFS
            DeviceFileCategory.DOCUMENTS -> DOCUMENTS
            DeviceFileCategory.ARCHIVES -> ARCHIVES
        }
    }
}

@Composable
private fun CloudFileFilterBar(
    selected: CloudFilterCategory,
    counts: Map<CloudFilterCategory, Int>,
    showGridToggle: Boolean,
    gridView: Boolean,
    onToggleGridView: () -> Unit,
    onSelect: (CloudFilterCategory) -> Unit
) {
    val palette = LocalArzhivaPalette.current
    val rowState = rememberLazyListState()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        LazyRow(
            state = rowState,
            modifier = Modifier
                .weight(1f)
                .desktopHorizontalLazyWheel(rowState),
            contentPadding = PaddingValues(start = 16.dp, end = if (showGridToggle) 8.dp else 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(CloudFilterCategory.entries, key = { it.name }) { category ->
                val count = counts[category] ?: 0
                val accent = if (category == CloudFilterCategory.ALL || category == CloudFilterCategory.FOLDERS) {
                    palette.vaultAmber
                } else {
                    palette.accentPrimary
                }
                CategoryFilterPill(
                    label = category.label(),
                    icon = category.icon() ?: Icons.Outlined.FolderOpen,
                    selected = category == selected,
                    accent = accent,
                    count = if (count > 0) count else null,
                    onClick = { onSelect(category) }
                )
            }
        }
        if (showGridToggle) {
            ArzhivaGlassIconButton(
                icon = if (gridView) Icons.AutoMirrored.Filled.ViewList else Icons.Filled.GridView,
                contentDescription = stringResource(
                    if (gridView) Res.string.files_list_view else Res.string.files_grid_view
                ),
                onClick = onToggleGridView,
                modifier = Modifier.padding(end = 16.dp)
            )
        }
    }
}
