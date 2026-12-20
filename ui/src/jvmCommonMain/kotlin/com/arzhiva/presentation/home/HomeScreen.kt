package com.arzhiva.presentation.home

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
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import com.arzhiva.presentation.designsystem.icons.ArzhivaIcons as Icons
import com.arzhiva.presentation.designsystem.icons.filled.Add
import com.arzhiva.presentation.designsystem.icons.filled.CleaningServices
import com.arzhiva.presentation.designsystem.icons.filled.CloudQueue
import com.arzhiva.presentation.designsystem.icons.filled.Download
import com.arzhiva.presentation.designsystem.icons.filled.Favorite
import com.arzhiva.presentation.designsystem.icons.filled.FolderOpen
import com.arzhiva.presentation.designsystem.icons.filled.Star
import com.arzhiva.presentation.designsystem.icons.outlined.Devices
import com.arzhiva.presentation.designsystem.icons.outlined.Lock
import com.arzhiva.presentation.designsystem.icons.outlined.Search
import com.arzhiva.presentation.designsystem.icons.outlined.Storage
import com.arzhiva.presentation.designsystem.icons.outlined.Sync
import com.arzhiva.presentation.designsystem.icons.rounded.Schedule
import com.arzhiva.presentation.designsystem.icons.rounded.Settings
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
import com.arzhiva.core.telegram.ConnectionHealth
import com.arzhiva.core.telegram.TelegramConnectionState
import com.arzhiva.domain.model.BackupHold
import com.arzhiva.domain.model.FileCategory
import com.arzhiva.domain.repository.StorageSourceRepository
import com.arzhiva.domain.storage.StorageProviderType
import com.arzhiva.domain.storage.StorageSource
import com.arzhiva.presentation.channels.AddSourceDialog
import com.arzhiva.presentation.collection.CollectionType
import com.arzhiva.presentation.common.CollectSnackbarMessages
import com.arzhiva.presentation.common.Formatters
import com.arzhiva.presentation.common.add
import com.arzhiva.presentation.common.localizedDisplayName
import com.arzhiva.presentation.common.localizedLabel
import com.arzhiva.presentation.common.resolve
import com.arzhiva.presentation.components.dialog.BlockingProgressDialog
import com.arzhiva.presentation.components.menu.BottomBarSnackbarHost
import com.arzhiva.presentation.components.dialog.ConfirmDialog
import com.arzhiva.presentation.components.dialog.UploadReviewDialog
import com.arzhiva.presentation.components.status.ConnectionIndicator
import com.arzhiva.presentation.components.status.LocalConnectionHealth
import com.arzhiva.presentation.components.menu.DriveAvatarSwitcher
import com.arzhiva.presentation.components.status.PermissionWarningCard
import com.arzhiva.presentation.components.dialog.RenameDialog
import com.arzhiva.presentation.designsystem.LocalArzhivaPalette
import com.arzhiva.presentation.designsystem.ArzhivaBadgeChip
import com.arzhiva.presentation.designsystem.ArzhivaBrandMark
import com.arzhiva.presentation.designsystem.ArzhivaGlassIconButton
import com.arzhiva.presentation.designsystem.ArzhivaGlassSurface
import com.arzhiva.presentation.designsystem.ArzhivaGlassVariant
import com.arzhiva.presentation.designsystem.ArzhivaIconTile
import com.arzhiva.presentation.designsystem.desktopHorizontalLazyWheel
import com.arzhiva.presentation.designsystem.ArzhivaInlineBanner
import com.arzhiva.presentation.designsystem.ArzhivaPrimaryButton
import com.arzhiva.presentation.designsystem.ArzhivaSectionHeader
import com.arzhiva.presentation.designsystem.ArzhivaSecondaryButton
import com.arzhiva.presentation.designsystem.ArzhivaSpacing
import com.arzhiva.presentation.designsystem.ArzhivaTone
import com.arzhiva.presentation.designsystem.ArzhivaTopBar
import com.arzhiva.presentation.designsystem.arzhivaPressScale
import com.arzhiva.domain.storage.DeviceFileCategory
import com.arzhiva.presentation.files.MyDataFilter
import com.arzhiva.presentation.navigation.LocalBottomBarInset
import com.arzhiva.presentation.platform.picker.FileDropArea
import com.arzhiva.presentation.platform.system.LocalDeleteConsentLauncher
import com.arzhiva.presentation.platform.system.LocalPermissionRequester
import com.arzhiva.presentation.platform.system.LocalPlatformCapabilities
import com.arzhiva.presentation.platform.system.LocalStoreSupportActions
import com.arzhiva.presentation.support.SupportArzhivaDialog
import com.arzhiva.presentation.preview.PreviewSequence
import com.arzhiva.resources.Res
import com.arzhiva.resources.app_name
import com.arzhiva.resources.common_add_cloud
import com.arzhiva.resources.common_cancel_cleanup
import com.arzhiva.resources.common_create
import com.arzhiva.resources.common_files_count_one
import com.arzhiva.resources.common_files_count_other
import com.arzhiva.resources.common_free_space_short
import com.arzhiva.resources.common_manage
import com.arzhiva.resources.files_new_folder
import com.arzhiva.resources.home_add_cloud_subtitle
import com.arzhiva.resources.home_backup_paused
import com.arzhiva.resources.home_backup_waiting_charger
import com.arzhiva.resources.home_backup_waiting_wifi
import com.arzhiva.resources.home_cancel_backup_action
import com.arzhiva.resources.home_cancel_backup_title
import com.arzhiva.resources.home_clouds_cd
import com.arzhiva.resources.home_free_confirm_title
import com.arzhiva.resources.home_free_ready_subtitle
import com.arzhiva.resources.home_free_ready_title
import com.arzhiva.resources.home_lock_app
import com.arzhiva.resources.home_my_clouds_title
import com.arzhiva.resources.home_open_drives
import com.arzhiva.resources.home_queued_uploads_discarded_files
import com.arzhiva.resources.home_same_wifi
import com.arzhiva.resources.home_saving_changes
import com.arzhiva.resources.home_saving_changes_left
import com.arzhiva.resources.home_saving_folder_changes
import com.arzhiva.resources.home_search_files_clouds
import com.arzhiva.resources.home_status_connected
import com.arzhiva.resources.home_status_connecting
import com.arzhiva.resources.home_status_offline
import com.arzhiva.resources.home_status_syncing
import com.arzhiva.resources.home_status_unreachable
import com.arzhiva.resources.home_subtitle_device_cloud_one
import com.arzhiva.resources.home_subtitle_device_cloud_other
import com.arzhiva.resources.home_subtitle_local_one
import com.arzhiva.resources.home_subtitle_local_other
import com.arzhiva.resources.home_subtitle_ready
import com.arzhiva.resources.home_subtitle_syncing_drive
import com.arzhiva.resources.home_support_cd
import com.arzhiva.resources.home_supporter_pill
import com.arzhiva.resources.home_sync_now
import com.arzhiva.resources.nav_send_nearby
import com.arzhiva.resources.nav_settings
import com.arzhiva.resources.nav_sync_phone_pc
import com.arzhiva.resources.source_this_device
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
    onOpenDownloader: () -> Unit = {},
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
    var addCloudInitialType by remember { mutableStateOf<StorageProviderType?>(null) }
    var showSupportDialog by remember { mutableStateOf(false) }
    var confirmCancelBackup by remember { mutableStateOf<String?>(null) }
    var confirmFreeSpace by remember { mutableStateOf(false) }
    val storeSupportActions = LocalStoreSupportActions.current
    val isPersian = LocalLayoutDirection.current == LayoutDirection.Rtl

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
            title = stringResource(Res.string.home_free_confirm_title, Formatters.bytes(reclaimableBytes)),
            message = stringResource(Res.string.home_free_ready_subtitle),
            confirmLabel = stringResource(Res.string.common_free_space_short),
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
            cancelLabel = stringResource(Res.string.common_cancel_cleanup),
            onCancel = viewModel::cancelActiveImportAndCleanup
        )
    }

    if (state.isTelegramConfigured && lockedFiles > 0) {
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
            initialType = addCloudInitialType,
            onConnectTelegram = {
                showAddCloud = false
                addCloudInitialType = null
                onConnectTelegram()
            },
            onTestConnection = viewModel::testSourceConnection,
            onSave = { source, secret ->
                showAddCloud = false
                addCloudInitialType = null
                viewModel.addOrUpdateSource(source, secret)
                viewModel.refreshCloudQuotas()
            },
            onDismiss = {
                showAddCloud = false
                addCloudInitialType = null
            }
        )
    }

    if (showSupportDialog) {
        SupportArzhivaDialog(
            storeSupportActions = storeSupportActions,
            isPersian = isPersian,
            hasSupported = state.hasSupportedDevelopment,
            onSupporterUnlocked = viewModel::markSupportedDevelopment,
            onDismiss = { showSupportDialog = false }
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
            val cloudCount = state.connectedClouds.size
            if (cloudCount > 0) {
                stringResource(
                    if (cloudCount == 1) Res.string.home_subtitle_device_cloud_one
                    else Res.string.home_subtitle_device_cloud_other,
                    cloudCount
                )
            } else {
                val localCount = state.sources.size.coerceAtLeast(1)
                stringResource(
                    if (localCount == 1) Res.string.home_subtitle_local_one
                    else Res.string.home_subtitle_local_other,
                    localCount
                )
            }
        }
        status != null -> stringResource(status.labelRes)
        state.rebuilding -> stringResource(Res.string.home_subtitle_syncing_drive)
        state.totalFiles == 0 -> stringResource(Res.string.home_subtitle_ready)
        else -> stringResource(
            if (state.totalFiles == 1) Res.string.common_files_count_one
            else Res.string.common_files_count_other,
            state.totalFiles
        )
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
                    if (state.hasSupportedDevelopment) {
                        val badgeInteraction = remember { MutableInteractionSource() }
                        val supporterPillLabel = stringResource(Res.string.home_supporter_pill)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            modifier = Modifier
                                .heightIn(min = 36.dp)
                                .arzhivaPressScale(badgeInteraction)
                                .clip(CircleShape)
                                .background(palette.vaultAmber.copy(alpha = 0.16f))
                                .border(1.dp, palette.vaultAmber.copy(alpha = 0.6f), CircleShape)
                                .clickable(
                                    interactionSource = badgeInteraction,
                                    indication = null,
                                    role = Role.Button,
                                    onClick = { showSupportDialog = true }
                                )
                                .padding(horizontal = 11.dp, vertical = 6.dp)
                                .semantics { this.contentDescription = supporterPillLabel }
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Star,
                                contentDescription = null,
                                tint = palette.vaultAmber,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = supporterPillLabel,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = palette.inkPrimary,
                                maxLines = 1
                            )
                        }
                    } else {
                        ArzhivaGlassIconButton(
                            icon = Icons.Filled.Favorite,
                            contentDescription = stringResource(Res.string.home_support_cd),
                            tone = ArzhivaTone.AMBER,
                            onClick = { showSupportDialog = true }
                        )
                    }
                    ArzhivaGlassIconButton(
                        icon = Icons.Filled.CloudQueue,
                        contentDescription = stringResource(Res.string.home_clouds_cd),
                        tone = ArzhivaTone.COBALT,
                        onClick = onOpenChannels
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
            onDropped = { refs ->
                when {
                    state.isTelegramConfigured -> viewModel.requestUploadReview(refs)
                    else -> onOpenChannels()
                }
            },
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
                    if (state.isTelegramConfigured && state.autoBackupEnabled && state.missingPermissions.isNotEmpty()) {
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

                    if (state.isTelegramConfigured && state.autoBackupEnabled) {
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
                                    actionLabel = stringResource(Res.string.nav_settings),
                                    onAction = onOpenBackupSettings
                                )
                            }
                        }
                    }

                    if (state.isTelegramConfigured && pendingSync.visible) {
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
                                onAction = {
                                    if (!state.isTelegramConfigured) onConnectTelegram()
                                    else viewModel.syncNow()
                                }
                            )
                        }
                    }

                    item(key = "quick-actions") {
                        CommandActionBar(
                            isWide = isWide,
                            onUploadFiles = onOpenMyDeviceFiles,
                            onUploadFolder = onOpenMyDevicePhotos,
                            onNewNote = {
                                if (!state.isTelegramConfigured) onConnectTelegram()
                                else onNewNote()
                            },
                            onOpenMyData = onOpenMyData
                        )
                    }

                    if (state.isTelegramConfigured && reclaimableBytes > 0L) {
                        item(key = "free-device-space") {
                            ArzhivaInlineBanner(
                                title = stringResource(Res.string.home_free_ready_title, Formatters.bytes(reclaimableBytes)),
                                subtitle = stringResource(Res.string.home_free_ready_subtitle),
                                icon = Icons.Filled.CleaningServices,
                                tone = ArzhivaTone.TEAL,
                                actionLabel = stringResource(Res.string.common_free_space_short),
                                onAction = { confirmFreeSpace = true }
                            )
                        }
                    }

                    item(key = "sources-hub") {
                        HomeSourcesHubCard(
                            sources = state.sources,
                            isTelegramConfigured = state.isTelegramConfigured,
                            onConnectTelegram = onConnectTelegram,
                            onOpenSource = { sourceId ->
                                val src = state.sources.firstOrNull { it.id == sourceId }
                                if (!state.isTelegramConfigured &&
                                    (src?.type == StorageProviderType.TELEGRAM || sourceId.startsWith("telegram"))
                                ) {
                                    onConnectTelegram()
                                } else {
                                    onOpenSource(sourceId)
                                }
                            },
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
                                            if (!state.isTelegramConfigured) onConnectTelegram()
                                            else onOpenFilterInMyData(filterForCategory(category))
                                        },
                                        onUploadPending = {
                                            if (!state.isTelegramConfigured) onConnectTelegram()
                                            else viewModel.backUpPending()
                                        },
                                        onConnectTelegram = onConnectTelegram,
                                        onOpenSource = onOpenSource,
                                        onOpenChannels = onOpenChannels,
                                        onQuickConnectProvider = { type ->
                                            if (type == StorageProviderType.TELEGRAM) onConnectTelegram()
                                            else {
                                                addCloudInitialType = type
                                                showAddCloud = true
                                            }
                                        }
                                    )
                                    if (state.showRecentSection && state.isTelegramConfigured) {
                                        RecentFilesPanel(
                                            recentFiles = state.recentFiles,
                                            loading = state.loading,
                                            isTelegramConfigured = state.isTelegramConfigured,
                                            onOpenFile = onOpenFile,
                                            onOpenMyData = onOpenMyData,
                                            onUploadNow = onOpenMyDeviceFiles,
                                            onConnectTelegram = onConnectTelegram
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
                                    if (state.isTelegramConfigured) {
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
                        }
                    } else {
                        item(key = "storage-health") {
                            StorageAndHealthPanel(
                                state = state,
                                onSelectCategory = { category ->
                                    if (!state.isTelegramConfigured) onConnectTelegram()
                                    else onOpenFilterInMyData(filterForCategory(category))
                                },
                                onUploadPending = {
                                    if (!state.isTelegramConfigured) onConnectTelegram()
                                    else viewModel.backUpPending()
                                },
                                onConnectTelegram = onConnectTelegram,
                                onOpenSource = onOpenSource,
                                onOpenChannels = onOpenChannels,
                                onQuickConnectProvider = { type ->
                                    if (type == StorageProviderType.TELEGRAM) onConnectTelegram()
                                    else {
                                        addCloudInitialType = type
                                        showAddCloud = true
                                    }
                                }
                            )
                        }
                        if (state.showRecentSection && state.isTelegramConfigured) {
                            item(key = "recent-files") {
                                RecentFilesPanel(
                                    recentFiles = state.recentFiles,
                                    loading = state.loading,
                                    isTelegramConfigured = state.isTelegramConfigured,
                                    onOpenFile = onOpenFile,
                                    onOpenMyData = onOpenMyData,
                                    onUploadNow = onOpenMyDeviceFiles,
                                    onConnectTelegram = onConnectTelegram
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
                        if (state.isTelegramConfigured) {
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
    isTelegramConfigured: Boolean,
    onConnectTelegram: () -> Unit,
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
                title = stringResource(Res.string.home_my_clouds_title),
                trailing = {
                    ArzhivaSecondaryButton(
                        text = stringResource(Res.string.common_manage),
                        icon = Icons.Outlined.Storage,
                        onClick = onOpenSourcesManager
                    )
                }
            )
            val sourcesRowState = rememberLazyListState()
            val fallbackDeviceName = stringResource(Res.string.source_this_device)
            LazyRow(
                state = sourcesRowState,
                modifier = Modifier.desktopHorizontalLazyWheel(sourcesRowState),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                val effectiveSources = sources.ifEmpty {
                    listOf(
                        StorageSource(
                            id = "local:device",
                            type = StorageProviderType.LOCAL,
                            displayName = fallbackDeviceName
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
                            val isDownloads = source.id == StorageSourceRepository.LOCAL_DOWNLOADS_SOURCE_ID
                            ArzhivaIconTile(
                                icon = when {
                                    isDownloads -> Icons.Filled.Download
                                    source.type == StorageProviderType.LOCAL -> Icons.Filled.FolderOpen
                                    else -> Icons.Filled.CloudQueue
                                },
                                tint = palette.accentPrimary,
                                size = 36.dp,
                                iconSize = 18.dp,
                                cornerRadius = 10.dp,
                                borderColor = null
                            )
                            Column {
                                Text(
                                    text = source.localizedDisplayName(),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = palette.inkPrimary
                                )
                                Text(
                                    text = source.type.localizedLabel(),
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
                            ArzhivaIconTile(
                                icon = Icons.Filled.Add,
                                tint = palette.accentPrimary,
                                size = 36.dp,
                                iconSize = 18.dp,
                                cornerRadius = 10.dp,
                                borderColor = null
                            )
                            Column {
                                Text(
                                    text = stringResource(Res.string.common_add_cloud),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = palette.accentPrimary
                                )
                                Text(
                                    text = stringResource(Res.string.home_add_cloud_subtitle),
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
                            ArzhivaIconTile(
                                icon = Icons.Outlined.Devices,
                                tint = palette.telemetryCobalt,
                                size = 36.dp,
                                iconSize = 18.dp,
                                cornerRadius = 10.dp,
                                borderColor = null
                            )
                            Column {
                                Text(
                                    text = stringResource(Res.string.nav_send_nearby),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = palette.inkPrimary
                                )
                                Text(
                                    text = stringResource(Res.string.home_same_wifi),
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
