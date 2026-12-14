package com.drdisagree.teledrive.presentation.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import com.drdisagree.teledrive.presentation.designsystem.icons.ArzhivaIcons as Icons
import com.drdisagree.teledrive.presentation.designsystem.icons.filled.Add
import com.drdisagree.teledrive.presentation.designsystem.icons.filled.CleaningServices
import com.drdisagree.teledrive.presentation.designsystem.icons.filled.CloudQueue
import com.drdisagree.teledrive.presentation.designsystem.icons.filled.FolderOpen
import com.drdisagree.teledrive.presentation.designsystem.icons.outlined.Devices
import com.drdisagree.teledrive.presentation.designsystem.icons.outlined.Lock
import com.drdisagree.teledrive.presentation.designsystem.icons.outlined.Search
import com.drdisagree.teledrive.presentation.designsystem.icons.outlined.Storage
import com.drdisagree.teledrive.presentation.designsystem.icons.outlined.Sync
import com.drdisagree.teledrive.presentation.designsystem.icons.rounded.Schedule
import com.drdisagree.teledrive.presentation.designsystem.icons.rounded.Settings
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.drdisagree.teledrive.core.telegram.ConnectionHealth
import com.drdisagree.teledrive.core.telegram.TelegramConnectionState
import com.drdisagree.teledrive.domain.model.BackupHold
import com.drdisagree.teledrive.domain.model.FileCategory
import com.drdisagree.teledrive.domain.storage.StorageProviderType
import com.drdisagree.teledrive.domain.storage.StorageSource
import com.drdisagree.teledrive.presentation.channels.AddSourceDialog
import com.drdisagree.teledrive.presentation.collection.CollectionType
import com.drdisagree.teledrive.presentation.common.CollectSnackbarMessages
import com.drdisagree.teledrive.presentation.common.Formatters
import com.drdisagree.teledrive.presentation.common.add
import com.drdisagree.teledrive.presentation.common.resolve
import com.drdisagree.teledrive.presentation.components.dialog.BlockingProgressDialog
import com.drdisagree.teledrive.presentation.components.menu.BottomBarSnackbarHost
import com.drdisagree.teledrive.presentation.components.dialog.ConfirmDialog
import com.drdisagree.teledrive.presentation.components.dialog.UploadReviewDialog
import com.drdisagree.teledrive.presentation.components.status.ConnectionIndicator
import com.drdisagree.teledrive.presentation.components.status.LocalConnectionHealth
import com.drdisagree.teledrive.presentation.components.menu.DriveAvatarSwitcher
import com.drdisagree.teledrive.presentation.components.status.PermissionWarningCard
import com.drdisagree.teledrive.presentation.components.dialog.RenameDialog
import com.drdisagree.teledrive.presentation.designsystem.LocalArzhivaPalette
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaBadgeChip
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaBrandMark
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaGlassIconButton
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaGlassSurface
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaGlassVariant
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaInlineBanner
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaPrimaryButton
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaSectionHeader
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaSecondaryButton
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaSpacing
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaTone
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaTopBar
import com.drdisagree.teledrive.presentation.designsystem.arzhivaPressScale
import com.drdisagree.teledrive.domain.storage.DeviceFileCategory
import com.drdisagree.teledrive.presentation.files.MyDataFilter
import com.drdisagree.teledrive.presentation.navigation.LocalBottomBarInset
import com.drdisagree.teledrive.presentation.platform.picker.FileDropArea
import com.drdisagree.teledrive.presentation.platform.system.LocalDeleteConsentLauncher
import com.drdisagree.teledrive.presentation.platform.system.LocalPermissionRequester
import com.drdisagree.teledrive.presentation.platform.system.LocalPlatformCapabilities
import com.drdisagree.teledrive.presentation.preview.PreviewSequence
import com.drdisagree.teledrive.resources.Res
import com.drdisagree.teledrive.resources.app_name
import com.drdisagree.teledrive.resources.common_create
import com.drdisagree.teledrive.resources.files_new_folder
import com.drdisagree.teledrive.resources.home_backup_paused
import com.drdisagree.teledrive.resources.home_backup_waiting_charger
import com.drdisagree.teledrive.resources.home_backup_waiting_wifi
import com.drdisagree.teledrive.resources.home_cancel_backup_action
import com.drdisagree.teledrive.resources.home_cancel_backup_title
import com.drdisagree.teledrive.resources.home_lock_app
import com.drdisagree.teledrive.resources.home_open_drives
import com.drdisagree.teledrive.resources.home_queued_uploads_discarded_files
import com.drdisagree.teledrive.resources.home_saving_changes
import com.drdisagree.teledrive.resources.home_saving_changes_left
import com.drdisagree.teledrive.resources.home_saving_folder_changes
import com.drdisagree.teledrive.resources.home_status_connected
import com.drdisagree.teledrive.resources.home_status_connecting
import com.drdisagree.teledrive.resources.home_status_offline
import com.drdisagree.teledrive.resources.home_status_syncing
import com.drdisagree.teledrive.resources.home_status_unreachable
import com.drdisagree.teledrive.resources.home_sync_now
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

/**
 * ARZHIVA Command Center ("Home"):
 * Dedicated executive overview for Vault Storage Health, Active Backups, Transfer Pulse,
 * Quick Actions, Pinned Folders, Collections Shortcuts, and Recent File Activity.
 * (Strictly separated from `MyData` file manager workspace.)
 */
@Composable
fun HomeScreen(
    onOpenFile: (String, PreviewSequence) -> Unit,
    onOpenFolder: (String) -> Unit,
    onOpenMyData: () -> Unit,
    onOpenTransfers: () -> Unit,
    onOpenChannels: () -> Unit,
    onOpenBackupSettings: () -> Unit,
    onOpenSecuritySettings: () -> Unit,
    onOpenSearch: () -> Unit = {},
    onNewNote: () -> Unit = {},
    onOpenPairDevices: () -> Unit = {},
    onOpenFilterInMyData: (MyDataFilter) -> Unit = { onOpenMyData() },
    onOpenGallery: () -> Unit = {},
    onOpenCollection: (CollectionType) -> Unit = {},
    onOpenTrash: () -> Unit = {},
    onOpenSource: (String) -> Unit = {},
    onOpenDeviceCategory: (DeviceFileCategory) -> Unit = { onOpenSource("local:device") },
    onOpenNearby: () -> Unit = {},
    onConnectTelegram: () -> Unit = {},
    viewModel: HomeViewModel = koinViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val storageInsights by viewModel.storageInsights.collectAsStateWithLifecycle()
    val scanning by viewModel.scanning.collectAsStateWithLifecycle()
    val pendingSync by viewModel.pendingSync.collectAsStateWithLifecycle()
    val driveCount by viewModel.driveCount.collectAsStateWithLifecycle()
    val lockedFiles by viewModel.lockedFilesPrompt.collectAsStateWithLifecycle()
    val reclaimableBytes by viewModel.reclaimableBytes.collectAsStateWithLifecycle()

    var showCreateFolder by remember { mutableStateOf(false) }
    var showAddCloud by remember { mutableStateOf(false) }
    var confirmCancelBackup by remember { mutableStateOf<String?>(null) }
    var confirmFreeSpace by remember { mutableStateOf(false) }

    val lifecycleOwner = LocalLifecycleOwner.current
    val permissionRequester = LocalPermissionRequester.current
    val deleteConsentLauncher = LocalDeleteConsentLauncher.current
    val capabilities = LocalPlatformCapabilities.current
    val palette = LocalArzhivaPalette.current

    LaunchedEffect(Unit) {
        viewModel.deleteConsentRequests.collect { request ->
            deleteConsentLauncher.launch(request) { granted ->
                if (granted) viewModel.freeUpBackedUpSpace()
            }
        }
    }

    val openMyDeviceForUpload: (DeviceFileCategory) -> Unit = { category ->
        onOpenDeviceCategory(category)
    }
    val onOpenMyDeviceFiles: () -> Unit = {
        openMyDeviceForUpload(DeviceFileCategory.FOLDERS)
    }
    val onOpenMyDevicePhotos: () -> Unit = {
        openMyDeviceForUpload(DeviceFileCategory.PHOTOS)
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

    if (confirmFreeSpace) {
        ConfirmDialog(
            title = "Free ${Formatters.bytes(reclaimableBytes)} on this device?",
            message = "Files verified in your Telegram drive will be removed from device storage only. Cloud copies remain safe.",
            confirmLabel = "Free Space",
            destructive = true,
            onConfirm = {
                confirmFreeSpace = false
                viewModel.freeUpBackedUpSpace()
            },
            onDismiss = { confirmFreeSpace = false }
        )
    }

    val working by viewModel.working.collectAsStateWithLifecycle()
    working?.let {
        BlockingProgressDialog(
            message = it.resolve(),
            cancelLabel = "Cancel & Clean Up",
            onCancel = viewModel::cancelActiveImportAndCleanup
        )
    }

    if (lockedFiles > 0) {
        EncryptedFilesDialog(
            count = lockedFiles,
            onOpenSettings = {
                viewModel.dismissLockedFilesPrompt()
                onOpenSecuritySettings()
            },
            onDismiss = viewModel::dismissLockedFilesPrompt
        )
    }

    confirmCancelBackup?.let { sessionId ->
        ConfirmDialog(
            title = stringResource(Res.string.home_cancel_backup_title),
            message = stringResource(Res.string.home_queued_uploads_discarded_files),
            confirmLabel = stringResource(Res.string.home_cancel_backup_action),
            destructive = true,
            onConfirm = {
                confirmCancelBackup = null
                viewModel.cancelBackup(sessionId)
            },
            onDismiss = { confirmCancelBackup = null }
        )
    }

    if (showAddCloud) {
        AddSourceDialog(
            onConnectTelegram = {
                showAddCloud = false
                onConnectTelegram()
            },
            onTestConnection = viewModel::testSourceConnection,
            onSave = { source, secret ->
                showAddCloud = false
                viewModel.addOrUpdateSource(source, secret)
            },
            onDismiss = { showAddCloud = false }
        )
    }

    if (showCreateFolder) {
        RenameDialog(
            title = stringResource(Res.string.files_new_folder),
            initialValue = "",
            confirmLabel = stringResource(Res.string.common_create),
            onConfirm = { folderName ->
                showCreateFolder = false
                viewModel.createFolder(folderName, onCreated = onOpenFolder)
            },
            onDismiss = { showCreateFolder = false }
        )
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) viewModel.refreshPermissions()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val snackbarHostState = remember { SnackbarHostState() }
    val connectionHealth = LocalConnectionHealth.current
    val status = if (state.isTelegramConfigured) {
        rememberConnectionStatus(
            offline = state.offline,
            connection = state.connection,
            known = !state.loading,
            unreachable = connectionHealth == ConnectionHealth.UNREACHABLE,
            claimFirstConnect = viewModel::claimFirstConnect
        )
    } else null
    CollectSnackbarMessages(viewModel.messages, snackbarHostState)

    val subtitle = when {
        !state.isTelegramConfigured -> {
            val count = state.sources.size.coerceAtLeast(1)
            "Local Workspace · $count ${if (count == 1) "source" else "sources"}"
        }
        status != null -> stringResource(status.labelRes)
        state.rebuilding -> "Syncing your drive…"
        state.totalFiles == 0 -> "Ready"
        else -> "${state.totalFiles} ${if (state.totalFiles == 1) "file" else "files"}"
    }

    Scaffold(
        containerColor = Color.Transparent,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { BottomBarSnackbarHost(snackbarHostState) },
        topBar = {
            ArzhivaTopBar(
                title = state.activeChannel?.displayName ?: stringResource(Res.string.app_name),
                subtitle = subtitle,
                leading = {
                    val channel = state.activeChannel
                    val openCloudsLabel = stringResource(Res.string.home_open_drives)
                    if (channel != null) {
                        DriveAvatarSwitcher(
                            channel = channel,
                            canCycle = driveCount > 1,
                            onCycle = viewModel::cycleDrive,
                            onClick = onOpenChannels,
                            size = 42.dp,
                            contentDescription = openCloudsLabel
                        )
                    } else {
                        val brandInteraction = remember { MutableInteractionSource() }
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(42.dp)
                                .arzhivaPressScale(brandInteraction)
                                .clip(CircleShape)
                                .background(palette.glassFillTop)
                                .border(1.dp, palette.glassSpecularRim, CircleShape)
                                .clickable(
                                    interactionSource = brandInteraction,
                                    indication = null,
                                    role = Role.Button,
                                    onClick = onOpenChannels
                                )
                                .semantics { this.contentDescription = openCloudsLabel }
                        ) {
                            ArzhivaBrandMark(size = 34.dp)
                        }
                    }
                },
                actions = {
                    ArzhivaGlassIconButton(
                        icon = Icons.Outlined.Search,
                        contentDescription = "Search vault",
                        onClick = onOpenSearch
                    )
                    ArzhivaGlassIconButton(
                        icon = Icons.Outlined.Devices,
                        contentDescription = "Sync Phone / PC",
                        onClick = onOpenPairDevices
                    )
                    if (state.appLockEnabled) {
                        ArzhivaGlassIconButton(
                            icon = Icons.Outlined.Lock,
                            contentDescription = stringResource(Res.string.home_lock_app),
                            onClick = viewModel::lockNow,
                            tone = ArzhivaTone.TEAL
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        FileDropArea(
            onDropped = viewModel::requestUploadReview,
            modifier = Modifier.fillMaxSize()
        ) {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val isWide = maxWidth >= 880.dp
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = innerPadding.add(
                        horizontal = if (isWide) 24.dp else 16.dp,
                        top = 16.dp,
                        bottom = 24.dp + LocalBottomBarInset.current
                    ),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    if (state.missingPermissions.isNotEmpty()) {
                        item(key = "permissions") {
                            PermissionWarningCard(
                                missing = state.missingPermissions,
                                onGrant = {
                                    permissionRequester.request(state.missingPermissions) {
                                        viewModel.refreshPermissions()
                                    }
                                }
                            )
                        }
                    }

                    state.backupHold?.let { hold ->
                        item(key = "backup-hold") {
                            ArzhivaInlineBanner(
                                title = stringResource(Res.string.home_backup_paused),
                                subtitle = stringResource(
                                    when (hold) {
                                        BackupHold.WIFI -> Res.string.home_backup_waiting_wifi
                                        BackupHold.CHARGER -> Res.string.home_backup_waiting_charger
                                    }
                                ),
                                icon = Icons.Rounded.Schedule,
                                tone = ArzhivaTone.AMBER,
                                actionLabel = "Settings",
                                onAction = onOpenBackupSettings
                            )
                        }
                    }

                    if (pendingSync.visible) {
                        item(key = "pending-sync") {
                            val titleText = if (pendingSync.files > 0) {
                                pluralStringResource(
                                    Res.plurals.home_saving_changes_left,
                                    pendingSync.files,
                                    pendingSync.files
                                )
                            } else {
                                stringResource(Res.string.home_saving_changes)
                            }
                            ArzhivaInlineBanner(
                                title = titleText,
                                subtitle = if (pendingSync.folders && pendingSync.files == 0) {
                                    stringResource(Res.string.home_saving_folder_changes)
                                } else null,
                                icon = Icons.Outlined.Sync,
                                tone = ArzhivaTone.COBALT,
                                actionLabel = stringResource(Res.string.home_sync_now),
                                onAction = viewModel::syncNow
                            )
                        }
                    }

                    item(key = "quick-actions") {
                        CommandActionBar(
                            isWide = isWide,
                            onUploadFiles = onOpenMyDeviceFiles,
                            onUploadFolder = onOpenMyDevicePhotos,
                            onNewNote = onNewNote,
                            onOpenMyData = onOpenMyData
                        )
                    }

                    if (reclaimableBytes > 0L) {
                        item(key = "free-device-space") {
                            ArzhivaInlineBanner(
                                title = "${Formatters.bytes(reclaimableBytes)} ready to free from device",
                                subtitle = "Already backed up & verified in cloud — remove local copies safely.",
                                icon = Icons.Filled.CleaningServices,
                                tone = ArzhivaTone.TEAL,
                                actionLabel = "Free Space",
                                onAction = { confirmFreeSpace = true }
                            )
                        }
                    }

                    item(key = "sources-hub") {
                        HomeSourcesHubCard(
                            sources = state.sources,
                            onOpenSource = onOpenSource,
                            onAddCloud = { showAddCloud = true },
                            onOpenSourcesManager = onOpenChannels,
                            onOpenNearby = onOpenNearby
                        )
                    }

                    if (isWide) {
                        item(key = "wide-command-deck") {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(16.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                Column(
                                    modifier = Modifier.weight(1.25f),
                                    verticalArrangement = Arrangement.spacedBy(16.dp)
                                ) {
                                    StorageAndHealthPanel(
                                        state = state,
                                        onSelectCategory = { category ->
                                            onOpenFilterInMyData(filterForCategory(category))
                                        },
                                        onUploadPending = viewModel::backUpPending
                                    )
                                    if (state.showRecentSection) {
                                        RecentFilesPanel(
                                            recentFiles = state.recentFiles,
                                            loading = state.loading,
                                            onOpenFile = onOpenFile,
                                            onOpenMyData = onOpenMyData,
                                            onUploadNow = onOpenMyDeviceFiles
                                        )
                                    }
                                }

                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(16.dp)
                                ) {
                                    TransferPulseCard(
                                        activeTransferCount = state.activeTransferCount,
                                        offlineBytes = state.offlineBytes,
                                        onOpenTransfers = onOpenTransfers
                                    )
                                    BackupTelemetryCard(
                                        state = state,
                                        scanning = scanning,
                                        supportsAutoBackup = capabilities.supportsAutoBackup,
                                        onScanNow = viewModel::scanNow,
                                        onConfigure = onOpenBackupSettings,
                                        onPause = viewModel::pauseBackup,
                                        onResume = viewModel::resumeBackup,
                                        onCancel = { confirmCancelBackup = it },
                                        onBackUpPending = viewModel::backUpPending
                                    )
                                    VaultCollectionsPanel(
                                        favoriteFolders = state.favoriteFolders,
                                        showArchived = state.showArchivedSection,
                                        showHidden = state.showHiddenSection,
                                        onOpenFolder = onOpenFolder,
                                        onOpenCollection = onOpenCollection,
                                        onOpenChannels = onOpenChannels,
                                        onOpenTrash = onOpenTrash
                                    )
                                }
                            }
                        }
                    } else {
                        item(key = "storage-health") {
                            StorageAndHealthPanel(
                                state = state,
                                onSelectCategory = { category ->
                                    onOpenFilterInMyData(filterForCategory(category))
                                },
                                onUploadPending = viewModel::backUpPending
                            )
                        }
                        if (state.showRecentSection) {
                            item(key = "recent-files") {
                                RecentFilesPanel(
                                    recentFiles = state.recentFiles,
                                    loading = state.loading,
                                    onOpenFile = onOpenFile,
                                    onOpenMyData = onOpenMyData,
                                    onUploadNow = onOpenMyDeviceFiles
                                )
                            }
                        }
                        item(key = "transfer-pulse") {
                            TransferPulseCard(
                                activeTransferCount = state.activeTransferCount,
                                offlineBytes = state.offlineBytes,
                                onOpenTransfers = onOpenTransfers
                            )
                        }
                        item(key = "backup-status") {
                            BackupTelemetryCard(
                                state = state,
                                scanning = scanning,
                                supportsAutoBackup = capabilities.supportsAutoBackup,
                                onScanNow = viewModel::scanNow,
                                onConfigure = onOpenBackupSettings,
                                onPause = viewModel::pauseBackup,
                                onResume = viewModel::resumeBackup,
                                onCancel = { confirmCancelBackup = it },
                                onBackUpPending = viewModel::backUpPending
                            )
                        }
                        item(key = "collections-nav") {
                            VaultCollectionsPanel(
                                favoriteFolders = state.favoriteFolders,
                                showArchived = state.showArchivedSection,
                                showHidden = state.showHiddenSection,
                                onOpenFolder = onOpenFolder,
                                onOpenCollection = onOpenCollection,
                                onOpenChannels = onOpenChannels,
                                onOpenTrash = onOpenTrash
                            )
                        }
                    }
                }
            }
        }
    }
}

internal fun filterForCategory(category: FileCategory): MyDataFilter = when (category) {
    FileCategory.IMAGE -> MyDataFilter.PHOTOS
    FileCategory.VIDEO -> MyDataFilter.VIDEOS
    FileCategory.DOCUMENT -> MyDataFilter.DOCUMENTS
    FileCategory.AUDIO -> MyDataFilter.AUDIO
    FileCategory.ARCHIVE -> MyDataFilter.ARCHIVES
    FileCategory.OTHER -> MyDataFilter.ALL
}

/** Only shown when connectivity needs attention; a recovery shows briefly, then the indicator hides. */
@Composable
internal fun rememberConnectionStatus(
    offline: Boolean,
    connection: TelegramConnectionState,
    known: Boolean,
    unreachable: Boolean = false,
    claimFirstConnect: () -> Boolean
): ConnectionStatus? {
    val problem = when {
        !known -> null
        offline -> ConnectionStatus(ConnectionIndicator.OFFLINE, Res.string.home_status_offline)
        connection == TelegramConnectionState.READY -> null
        connection == TelegramConnectionState.UPDATING -> ConnectionStatus(
            ConnectionIndicator.WORKING,
            Res.string.home_status_syncing
        )
        unreachable -> ConnectionStatus(ConnectionIndicator.OFFLINE, Res.string.home_status_unreachable)
        else -> ConnectionStatus(ConnectionIndicator.WORKING, Res.string.home_status_connecting)
    }
    var shown by remember { mutableStateOf<ConnectionStatus?>(null) }
    var showRecovered by remember { mutableStateOf(false) }

    LaunchedEffect(problem, known) {
        if (problem != null) {
            showRecovered = false
            shown = problem
        } else if (shown != null || (known && claimFirstConnect())) {
            shown = null
            showRecovered = true
            delay(RECOVERED_VISIBLE_MS.milliseconds)
            showRecovered = false
        }
    }

    return shown ?: if (showRecovered) {
        ConnectionStatus(ConnectionIndicator.CONNECTED, Res.string.home_status_connected)
    } else {
        null
    }
}

private const val RECOVERED_VISIBLE_MS = 2_000L

@Composable
private fun HomeSourcesHubCard(
    sources: List<StorageSource>,
    onOpenSource: (String) -> Unit,
    onAddCloud: () -> Unit,
    onOpenSourcesManager: () -> Unit,
    onOpenNearby: () -> Unit
) {
    val palette = LocalArzhivaPalette.current
    ArzhivaGlassSurface(
        variant = ArzhivaGlassVariant.FROSTED,
        shape = RoundedCornerShape(ArzhivaSpacing.RadiusCard),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            ArzhivaSectionHeader(
                title = "My Clouds & Drives",
                trailing = {
                    ArzhivaSecondaryButton(
                        text = "Manage",
                        icon = Icons.Outlined.Storage,
                        onClick = onOpenSourcesManager
                    )
                }
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                val effectiveSources = sources.ifEmpty {
                    listOf(
                        StorageSource(
                            id = "local:device",
                            type = StorageProviderType.LOCAL,
                            displayName = "This Device"
                        )
                    )
                }
                items(effectiveSources, key = { it.id }) { source ->
                    ArzhivaGlassSurface(
                        variant = ArzhivaGlassVariant.ELEVATED,
                        shape = RoundedCornerShape(14.dp),
                        onClick = { onOpenSource(source.id) }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(palette.accentSubtle),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (source.type == StorageProviderType.LOCAL) {
                                        Icons.Filled.FolderOpen
                                    } else {
                                        Icons.Filled.CloudQueue
                                    },
                                    contentDescription = null,
                                    tint = palette.accentPrimary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Column {
                                Text(
                                    text = source.displayName,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = palette.inkPrimary
                                )
                                Text(
                                    text = source.type.displayName,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.inkSecondary
                                )
                            }
                        }
                    }
                }
                item(key = "__home_add_cloud__") {
                    ArzhivaGlassSurface(
                        variant = ArzhivaGlassVariant.TINTED,
                        shape = RoundedCornerShape(14.dp),
                        onClick = onAddCloud
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(palette.accentPrimary.copy(alpha = 0.18f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Add,
                                    contentDescription = null,
                                    tint = palette.accentPrimary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Column {
                                Text(
                                    text = "Add Cloud",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = palette.accentPrimary
                                )
                                Text(
                                    text = "Telegram, S3, NAS",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.inkSecondary
                                )
                            }
                        }
                    }
                }
                item(key = "__home_send_nearby__") {
                    ArzhivaGlassSurface(
                        variant = ArzhivaGlassVariant.ELEVATED,
                        shape = RoundedCornerShape(14.dp),
                        onClick = onOpenNearby
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(palette.telemetryCobaltSubtle),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Devices,
                                    contentDescription = null,
                                    tint = palette.telemetryCobalt,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Column {
                                Text(
                                    text = "Send Nearby",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = palette.inkPrimary
                                )
                                Text(
                                    text = "Same Wi-Fi",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.inkSecondary
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
