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
import com.arzhiva.domain.storage.CrossSourceTransferMode
import com.arzhiva.domain.storage.DeviceFileCategory
import com.arzhiva.domain.storage.StorageEntry
import com.arzhiva.domain.storage.StorageProviderType
import com.arzhiva.domain.storage.StorageSource
import com.arzhiva.presentation.permissions.AppPermission
import com.arzhiva.presentation.common.Formatters
import com.arzhiva.presentation.components.dialog.ConfirmDialog
import com.arzhiva.presentation.components.dialog.RenameDialog
import com.arzhiva.presentation.components.menu.ActionMenu
import com.arzhiva.presentation.components.menu.MenuAction
import com.arzhiva.presentation.designsystem.ArzhivaEmptyState
import com.arzhiva.presentation.designsystem.ArzhivaGlassDialog
import com.arzhiva.presentation.designsystem.ArzhivaGlassIconButton
import com.arzhiva.presentation.designsystem.ArzhivaGlassSurface
import com.arzhiva.presentation.designsystem.ArzhivaGlassVariant
import com.arzhiva.presentation.designsystem.ArzhivaInlineBanner
import com.arzhiva.presentation.designsystem.ArzhivaPrimaryButton
import com.arzhiva.presentation.designsystem.ArzhivaSecondaryButton
import com.arzhiva.presentation.designsystem.ArzhivaSpacing
import com.arzhiva.presentation.designsystem.ArzhivaTone
import com.arzhiva.presentation.designsystem.LocalArzhivaPalette
import com.arzhiva.presentation.designsystem.icons.ArzhivaIcons as Icons
import com.arzhiva.presentation.designsystem.icons.automirrored.filled.ArrowBack
import com.arzhiva.presentation.designsystem.icons.automirrored.filled.DriveFileMove
import com.arzhiva.presentation.designsystem.icons.automirrored.filled.KeyboardArrowRight
import com.arzhiva.presentation.designsystem.icons.filled.Add
import com.arzhiva.presentation.designsystem.icons.filled.Audiotrack
import com.arzhiva.presentation.designsystem.icons.filled.Check
import com.arzhiva.presentation.designsystem.icons.filled.CleaningServices
import com.arzhiva.presentation.designsystem.icons.filled.Close
import com.arzhiva.presentation.designsystem.icons.filled.CloudQueue
import com.arzhiva.presentation.designsystem.icons.filled.CloudUpload
import com.arzhiva.presentation.designsystem.icons.filled.ContentCopy
import com.arzhiva.presentation.designsystem.icons.filled.CreateNewFolder
import com.arzhiva.presentation.designsystem.icons.filled.DeleteOutline
import com.arzhiva.presentation.designsystem.icons.filled.Devices
import com.arzhiva.presentation.designsystem.icons.filled.DriveFileRenameOutline
import com.arzhiva.presentation.designsystem.icons.filled.DriveFolderUpload
import com.arzhiva.presentation.designsystem.icons.filled.Folder
import com.arzhiva.presentation.designsystem.icons.filled.FolderOpen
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
import com.arzhiva.presentation.designsystem.icons.outlined.Visibility
import com.arzhiva.presentation.designsystem.icons.outlined.VisibilityOff
import com.arzhiva.resources.Res
import com.arzhiva.resources.device_cat_pick_system_files
import com.arzhiva.resources.device_cat_pick_system_folder
import java.io.File
import org.jetbrains.compose.resources.stringResource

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
    val categoryGridView: Boolean = true,
    val missingCategoryPermission: AppPermission? = null,
    val openingEntryId: String? = null,
    val remotePreviewPaths: Map<String, String> = emptyMap()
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
    modifier: Modifier = Modifier
) {
    if (sources.isEmpty() && onAddCloud == null) return
    val palette = LocalArzhivaPalette.current
    LazyRow(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(sources, key = { it.id }) { source ->
            val selected = source.id == selectedSourceId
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
                        imageVector = if (source.type == StorageProviderType.LOCAL) {
                            Icons.Filled.FolderOpen
                        } else {
                            Icons.Filled.CloudQueue
                        },
                        contentDescription = null,
                        tint = if (selected) palette.accentPrimary else palette.inkSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = source.displayName,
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
                            text = "Add Cloud",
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
    onToggleCategoryGridView: () -> Unit = {},
    onPickSystemFiles: (() -> Unit)? = null,
    onPickSystemFolder: (() -> Unit)? = null,
    onSendViaLocalSend: (StorageEntry, LocalSendPeer) -> Unit,
    onSendMultipleViaLocalSend: (List<StorageEntry>, LocalSendPeer) -> Unit = { entries, peer ->
        entries.firstOrNull()?.let { onSendViaLocalSend(it, peer) }
    },
    onOpenNearby: () -> Unit,
    onAddCloud: () -> Unit = {},
    reclaimableLocalBytes: Long = 0L,
    hideFreeSpaceBanner: Boolean = false,
    onDismissFreeSpaceBanner: (() -> Unit)? = null,
    onFreeUpBackedUpSpace: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val palette = LocalArzhivaPalette.current
    val isLocalSource = browserState.activeSource?.type == StorageProviderType.LOCAL
    val destinationClouds = remember(allSources, browserState.activeSource?.id) {
        allSources.filter { it.id != browserState.activeSource?.id }
    }
    val selectedEntries = remember(browserState.entries, browserState.selectedPaths) {
        browserState.entries.filter { it.path in browserState.selectedPaths }
    }

    var showCreateFolder by remember { mutableStateOf(false) }
    var showToolbarMenu by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<StorageEntry?>(null) }
    var deleteTarget by remember { mutableStateOf<StorageEntry?>(null) }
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
            title = "New Folder",
            initialValue = "",
            confirmLabel = "Create",
            onConfirm = { name ->
                showCreateFolder = false
                onCreateFolder(name)
            },
            onDismiss = { showCreateFolder = false }
        )
    }

    renameTarget?.let { entry ->
        RenameDialog(
            title = "Rename ${entry.name}",
            initialValue = entry.name,
            confirmLabel = "Rename",
            onConfirm = { newName ->
                renameTarget = null
                onRenameEntry(entry, newName)
            },
            onDismiss = { renameTarget = null }
        )
    }

    deleteTarget?.let { entry ->
        ConfirmDialog(
            title = "Delete ${entry.name}?",
            message = "This removes \"${entry.name}\" from ${browserState.activeSource?.displayName ?: "this drive"}.",
            confirmLabel = "Delete",
            destructive = true,
            onConfirm = {
                deleteTarget = null
                onDeleteEntry(entry)
            },
            onDismiss = { deleteTarget = null }
        )
    }

    if (confirmDeleteBatch && selectedEntries.isNotEmpty()) {
        ConfirmDialog(
            title = "Delete ${selectedEntries.size} ${if (selectedEntries.size == 1) "item" else "items"}?",
            message = "Selected items will be permanently removed from ${browserState.activeSource?.displayName ?: "this drive"}.",
            confirmLabel = "Delete",
            destructive = true,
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
        Column(modifier = Modifier.fillMaxSize()) {
            val categoryMode = isLocalSource && browserState.deviceCategory != DeviceFileCategory.FOLDERS
            val isMediaCategory = isLocalSource && (
                browserState.deviceCategory == DeviceFileCategory.PHOTOS ||
                    browserState.deviceCategory == DeviceFileCategory.VIDEOS
                )

            if (isLocalSource) {
                DeviceCategoryBar(
                    selectedCategory = browserState.deviceCategory,
                    onSelectCategory = onSelectDeviceCategory
                )
                if (reclaimableLocalBytes > 0L && !hideFreeSpaceBanner && onFreeUpBackedUpSpace != null) {
                    ArzhivaInlineBanner(
                        title = "${Formatters.bytes(reclaimableLocalBytes)} already backed up in Telegram",
                        subtitle = "Free device storage without losing cloud copies.",
                        icon = Icons.Filled.CleaningServices,
                        tone = ArzhivaTone.TEAL,
                        actionLabel = "Free Space",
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
                    onRefresh = onRefresh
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
                    onPickSystemFiles = if (isLocalSource) onPickSystemFiles else null,
                    onPickSystemFolder = if (isLocalSource) onPickSystemFolder else null
                )
            }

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
                            "Loading files…",
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.inkSecondary
                        )
                    }
                }

                browserState.error != null -> {
                    ArzhivaEmptyState(
                        icon = Icons.Outlined.FolderOpen,
                        title = "Couldn't open folder",
                        description = browserState.error,
                        actionLabel = "Try Again",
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
                    } else {
                        ArzhivaEmptyState(
                            icon = Icons.Outlined.FolderOpen,
                            title = "Folder is empty",
                            description = if (browserState.showHidden) {
                                "No files or folders here yet."
                            } else {
                                "No visible files here."
                            },
                            actionLabel = "New Folder",
                            onAction = { showCreateFolder = true },
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }

                isMediaCategory && browserState.categoryGridView -> {
                    DeviceMediaCategoryGrid(
                        entries = browserState.entries,
                        selectedPaths = browserState.selectedPaths,
                        selectionMode = browserState.selectionMode,
                        isVideoCategory = browserState.deviceCategory == DeviceFileCategory.VIDEOS,
                        bottomPadding = bottomPadding,
                        onOpenEntry = onOpenFile,
                        onToggleSelect = onToggleSelect
                    )
                }

                else -> {
                    val dockClearance = if (browserState.selectionMode) 96.dp else 16.dp
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            start = 16.dp,
                            end = 16.dp,
                            top = 6.dp,
                            bottom = bottomPadding + dockClearance
                        ),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(browserState.entries, key = { it.path }) { entry ->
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
                                onSendNearby = { localSendBatchTarget = listOf(entry) },
                                onRename = { renameTarget = entry },
                                onDelete = { deleteTarget = entry }
                            )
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
    onNavigateUp: () -> Unit,
    onNavigateBreadcrumb: (Int) -> Unit,
    onToggleSelectMode: () -> Unit,
    onNewFolder: () -> Unit,
    onRefresh: () -> Unit,
    onToggleShowHidden: () -> Unit,
    onPickSystemFiles: (() -> Unit)? = null,
    onPickSystemFolder: (() -> Unit)? = null
) {
    val palette = LocalArzhivaPalette.current
    val scrollState = rememberScrollState()
    val rootName = browserState.activeSource?.displayName ?: "Files"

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
                    contentDescription = "Back",
                    onClick = onNavigateUp
                )
            }

            Row(
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(scrollState)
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

            if (browserState.entries.isNotEmpty()) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(
                            if (browserState.selectionMode) palette.accentSubtle else palette.surfaceOverlay,
                            RoundedCornerShape(10.dp)
                        )
                        .clickable(role = Role.Button, onClick = onToggleSelectMode)
                        .padding(horizontal = 10.dp, vertical = 8.dp)
                ) {
                    Text(
                        text = if (browserState.selectionMode) "Done" else "Select",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = if (browserState.selectionMode) palette.accentPrimary else palette.inkPrimary
                    )
                }
            }

            Box {
                ArzhivaGlassIconButton(
                    icon = Icons.Filled.MoreVert,
                    contentDescription = "Folder Options",
                    onClick = { onMenuExpandedChange(true) }
                )
                ActionMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { onMenuExpandedChange(false) },
                    actions = buildList {
                        add(
                            MenuAction(
                                label = "New Folder",
                                icon = Icons.Filled.CreateNewFolder,
                                onClick = onNewFolder
                            )
                        )
                        if (onPickSystemFiles != null) {
                            add(
                                MenuAction(
                                    label = stringResource(Res.string.device_cat_pick_system_files),
                                    icon = Icons.Filled.Upload,
                                    onClick = onPickSystemFiles
                                )
                            )
                        }
                        if (onPickSystemFolder != null) {
                            add(
                                MenuAction(
                                    label = stringResource(Res.string.device_cat_pick_system_folder),
                                    icon = Icons.Filled.DriveFolderUpload,
                                    onClick = onPickSystemFolder
                                )
                            )
                        }
                        add(
                            MenuAction(
                                label = if (browserState.showHidden) "Hide Hidden Files" else "Show Hidden Files",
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
                                label = "Refresh",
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
    onSendNearby: () -> Unit,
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
                val subtitleText = remember(entry.isDirectory, entry.sizeBytes, entry.parentPath, showParentFolder) {
                    if (entry.isDirectory) {
                        "Folder"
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
                        contentDescription = "Upload to Cloud",
                        onClick = onQuickUpload
                    )
                }

                Box {
                    ArzhivaGlassIconButton(
                        icon = Icons.Filled.MoreVert,
                        contentDescription = "More Actions",
                        onClick = { menuExpanded = true }
                    )
                    ActionMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false },
                        actions = buildList {
                            add(
                                MenuAction(
                                    label = if (isLocalSource) "Upload to Cloud" else "Copy to Another Cloud",
                                    icon = Icons.Filled.CloudUpload,
                                    emphasized = true,
                                    onClick = onQuickUpload
                                )
                            )
                            if (hasOtherSources && !entry.isDirectory) {
                                add(
                                    MenuAction(
                                        label = "Move to Cloud",
                                        icon = Icons.AutoMirrored.Filled.DriveFileMove,
                                        onClick = onMoveToCloud
                                    )
                                )
                            }
                            if (!entry.isDirectory) {
                                add(
                                    MenuAction(
                                        label = "Send Nearby",
                                        icon = Icons.Filled.Share,
                                        onClick = onSendNearby
                                    )
                                )
                            }
                            add(
                                MenuAction(
                                    label = "Select",
                                    icon = Icons.Filled.SelectAll,
                                    onClick = onToggleSelect
                                )
                            )
                            add(
                                MenuAction(
                                    label = "Rename",
                                    icon = Icons.Filled.DriveFileRenameOutline,
                                    onClick = onRename
                                )
                            )
                            add(
                                MenuAction(
                                    label = "Delete",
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
                contentDescription = "Selected",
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
    onUpload: () -> Unit,
    onSendNearby: () -> Unit,
    onDelete: () -> Unit
) {
    val palette = LocalArzhivaPalette.current
    ArzhivaGlassSurface(
        variant = ArzhivaGlassVariant.CHROME,
        shape = RoundedCornerShape(22.dp),
        accentBorder = true,
        shadowElevation = 18.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ArzhivaGlassIconButton(
                icon = Icons.Filled.Close,
                contentDescription = "Clear Selection",
                onClick = onClear
            )
            Text(
                text = "$count",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = palette.inkPrimary
            )
            ArzhivaGlassIconButton(
                icon = Icons.Filled.SelectAll,
                contentDescription = if (allSelected) "Deselect All" else "Select All",
                onClick = onToggleSelectAll
            )
            Spacer(Modifier.weight(1f))
            ArzhivaPrimaryButton(
                text = if (isLocalSource) "Upload" else "Copy",
                icon = Icons.Filled.CloudUpload,
                onClick = onUpload,
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp)
            )
            if (hasSelectedFiles) {
                ArzhivaGlassIconButton(
                    icon = Icons.Filled.Share,
                    contentDescription = "Send Nearby",
                    onClick = onSendNearby
                )
            }
            ArzhivaGlassIconButton(
                icon = Icons.Filled.DeleteOutline,
                contentDescription = "Delete Selected",
                onClick = onDelete
            )
        }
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
            ArzhivaSecondaryButton(text = "Cancel", onClick = onDismiss)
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
                                text = dest.displayName,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = palette.inkPrimary
                            )
                            Text(
                                text = dest.type.displayName,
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
                        text = "Connect New Cloud",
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
        title = "Send Nearby",
        subtitle = subtitle,
        onDismissRequest = onDismiss,
        actions = {
            ArzhivaSecondaryButton(text = "Cancel", onClick = onDismiss)
            Spacer(Modifier.width(8.dp))
            ArzhivaPrimaryButton(text = "Open Send Nearby", onClick = onOpenNearby)
        }
    ) {
        if (peers.isEmpty()) {
            Text(
                text = "No nearby devices found yet. Open Send Nearby to find devices on the same Wi-Fi.",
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
