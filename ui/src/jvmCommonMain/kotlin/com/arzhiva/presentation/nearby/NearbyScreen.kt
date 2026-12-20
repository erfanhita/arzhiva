package com.arzhiva.presentation.nearby

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import java.io.File
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import com.arzhiva.core.media.LocalEntryThumbnailModel
import com.arzhiva.domain.localsend.LocalSendDestination
import com.arzhiva.domain.localsend.LocalSendDeviceType
import com.arzhiva.domain.localsend.LocalSendPeer
import com.arzhiva.domain.localsend.LocalSendState
import com.arzhiva.domain.localsend.LocalSendTransferItem
import com.arzhiva.domain.localsend.LocalSendTransferStatus
import com.arzhiva.domain.storage.DeviceFileCategory
import com.arzhiva.domain.storage.StorageEntry
import com.arzhiva.domain.storage.StorageProviderType
import com.arzhiva.domain.storage.StorageSource
import com.arzhiva.presentation.common.CollectSnackbarMessages
import com.arzhiva.presentation.common.Formatters
import com.arzhiva.presentation.common.add
import com.arzhiva.presentation.components.menu.BottomBarSnackbarHost
import com.arzhiva.presentation.components.status.RefreshableContent
import com.arzhiva.presentation.designsystem.ArzhivaBadgeChip
import com.arzhiva.presentation.designsystem.ArzhivaEmptyState
import com.arzhiva.presentation.designsystem.ArzhivaGlassDialog
import com.arzhiva.presentation.designsystem.ArzhivaGlassIconButton
import com.arzhiva.presentation.designsystem.ArzhivaGlassSurface
import com.arzhiva.presentation.designsystem.ArzhivaGlassSwitch
import com.arzhiva.presentation.designsystem.ArzhivaGlassTextField
import com.arzhiva.presentation.designsystem.ArzhivaGlassVariant
import com.arzhiva.presentation.designsystem.ArzhivaPrimaryButton
import com.arzhiva.presentation.designsystem.ArzhivaProgressTrack
import com.arzhiva.presentation.designsystem.ArzhivaSecondaryButton
import com.arzhiva.presentation.designsystem.ArzhivaSectionHeader
import com.arzhiva.presentation.designsystem.ArzhivaSpacing
import com.arzhiva.presentation.designsystem.ArzhivaTone
import com.arzhiva.presentation.designsystem.ArzhivaTopBar
import com.arzhiva.presentation.designsystem.LocalArzhivaPalette
import com.arzhiva.presentation.designsystem.icons.ArzhivaIcons as Icons
import com.arzhiva.presentation.designsystem.icons.automirrored.filled.ArrowBack
import com.arzhiva.presentation.designsystem.icons.automirrored.filled.KeyboardArrowRight
import com.arzhiva.presentation.designsystem.icons.filled.Add
import com.arzhiva.presentation.designsystem.icons.filled.Check
import com.arzhiva.presentation.designsystem.icons.filled.Close
import com.arzhiva.presentation.designsystem.icons.filled.Devices
import com.arzhiva.presentation.designsystem.icons.filled.Edit
import com.arzhiva.presentation.designsystem.icons.filled.FolderOpen
import com.arzhiva.presentation.designsystem.icons.filled.Movie
import com.arzhiva.presentation.designsystem.icons.filled.PhoneAndroid
import com.arzhiva.presentation.designsystem.icons.filled.PictureAsPdf
import com.arzhiva.presentation.designsystem.icons.filled.Refresh
import com.arzhiva.presentation.designsystem.icons.filled.Settings
import com.arzhiva.presentation.designsystem.icons.filled.Upload
import com.arzhiva.presentation.designsystem.icons.filled.Wifi
import com.arzhiva.presentation.designsystem.icons.outlined.Archive
import com.arzhiva.presentation.designsystem.icons.outlined.AudioFile
import com.arzhiva.presentation.designsystem.icons.outlined.Description
import com.arzhiva.presentation.designsystem.icons.outlined.Devices
import com.arzhiva.presentation.designsystem.icons.outlined.Folder
import com.arzhiva.presentation.designsystem.icons.outlined.Image
import com.arzhiva.presentation.designsystem.icons.outlined.Storage
import com.arzhiva.presentation.files.deviceCategoryIcon
import com.arzhiva.presentation.files.deviceCategoryLabelRes
import com.arzhiva.presentation.navigation.LocalBottomBarInset
import com.arzhiva.presentation.permissions.AppPermission
import com.arzhiva.presentation.platform.picker.LocalMultiFilePicker
import com.arzhiva.presentation.platform.system.LocalPermissionRequester
import com.arzhiva.presentation.platform.system.LocalPlatformCapabilities
import com.arzhiva.presentation.platform.system.LocalSystemScreens
import com.arzhiva.presentation.common.UiText
import com.arzhiva.presentation.pairing.ShareDevicePairingDialog
import com.arzhiva.resources.nearby_sync_devices_cta
import com.arzhiva.resources.nearby_looking_devices
import com.arzhiva.resources.nearby_no_devices_yet
import com.arzhiva.resources.nearby_subtitle_ready
import com.arzhiva.resources.nearby_subtitle_wifi
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import com.arzhiva.resources.Res
import com.arzhiva.resources.common_allow_storage_access
import com.arzhiva.resources.common_back
import com.arzhiva.resources.common_browse_folders
import com.arzhiva.resources.common_cancel
import com.arzhiva.resources.common_close
import com.arzhiva.resources.common_connect
import com.arzhiva.resources.common_connect_by_ip
import com.arzhiva.resources.common_done
import com.arzhiva.resources.common_enter_ip
import com.arzhiva.resources.common_filter_files_hint
import com.arzhiva.resources.common_ip_address
import com.arzhiva.resources.common_no_files_here
import com.arzhiva.resources.common_open
import com.arzhiva.resources.common_options
import com.arzhiva.resources.common_port
import com.arzhiva.resources.common_received_files
import com.arzhiva.resources.common_refresh_files
import com.arzhiva.resources.common_save
import com.arzhiva.resources.common_scan_again
import com.arzhiva.resources.common_send_files
import com.arzhiva.resources.common_system_picker
import com.arzhiva.resources.common_tap_to_open_file
import com.arzhiva.resources.nav_send_nearby
import com.arzhiva.resources.nearby_auto_accept
import com.arzhiva.resources.nearby_auto_accept_desc
import com.arzhiva.resources.nearby_desktop_download_desc
import com.arzhiva.resources.nearby_desktop_download_title
import com.arzhiva.resources.nearby_desktop_open_site
import com.arzhiva.resources.nearby_device_name_field
import com.arzhiva.resources.nearby_device_name_label
import com.arzhiva.resources.nearby_device_name_title
import com.arzhiva.resources.nearby_incoming_save_to
import com.arzhiva.resources.nearby_lan_blocked
import com.arzhiva.resources.nearby_open_other_hint
import com.arzhiva.resources.nearby_options_title
import com.arzhiva.resources.nearby_recent_transfers
import com.arzhiva.resources.nearby_save_folder_label
import com.arzhiva.resources.nearby_save_received_to
import com.arzhiva.resources.nearby_saved_in
import com.arzhiva.resources.nearby_scan_cd
import com.arzhiva.resources.nearby_send_to_device
import com.arzhiva.resources.nearby_send_to_peer
import com.arzhiva.resources.nearby_this_device_ip
import com.arzhiva.resources.nearby_this_device_wifi

/**
 * Send Nearby — simple, instant Wi-Fi file sharing between phones and computers on the same Wi-Fi.
 * Technical details (IP, port, auto-accept, manual IP) stay tucked neatly inside the Options sheet
 * so everyday users immediately see two clear actions: Receive Files & Send to a Nearby Device.
 */
@Composable
fun NearbyScreen(
    onBack: (() -> Unit)? = null,
    onOpenLocalFile: ((String) -> Unit)? = null,
    viewModel: NearbyViewModel = koinViewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val webDav by viewModel.webDavState.collectAsStateWithLifecycle()
    val sources by viewModel.sources.collectAsStateWithLifecycle()
    val pickerState by viewModel.pickerState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val multiPicker = LocalMultiFilePicker.current
    val capabilities = LocalPlatformCapabilities.current
    val permissionRequester = LocalPermissionRequester.current
    val systemScreens = LocalSystemScreens.current

    var showOptions by remember { mutableStateOf(false) }
    var showManualConnect by remember { mutableStateOf(false) }
    var showDestinationPicker by remember { mutableStateOf(false) }
    var showAliasDialog by remember { mutableStateOf(false) }
    var showPairDialog by remember { mutableStateOf(false) }
    var batchFilesToOpen by remember { mutableStateOf<List<String>?>(null) }

    val triggerScanWithPermission: () -> Unit = {
        if (capabilities.requiresPermissions) {
            permissionRequester.request(listOf(AppPermission.LOCAL_NETWORK)) {
                viewModel.ensureDiscoveryActive()
                viewModel.scanPeers()
            }
        } else {
            viewModel.scanPeers()
        }
    }

    CollectSnackbarMessages(viewModel.messages, snackbarHostState)

    LaunchedEffect(Unit) {
        if (capabilities.requiresPermissions) {
            permissionRequester.request(listOf(AppPermission.LOCAL_NETWORK)) {
                viewModel.ensureDiscoveryActive()
                viewModel.scanPeers()
            }
        } else {
            viewModel.ensureDiscoveryActive()
        }
        while (true) {
            delay(if (state.peers.isEmpty()) 12_000L else 25_000L)
            viewModel.scanPeers()
        }
    }

    if (showPairDialog) {
        ShareDevicePairingDialog(onDismiss = { showPairDialog = false })
    }

    if (showOptions) {
        NearbyOptionsDialog(
            state = state,
            onToggleQuickSave = viewModel::setQuickSave,
            onEditAlias = {
                showOptions = false
                showAliasDialog = true
            },
            onPickDestination = {
                showOptions = false
                showDestinationPicker = true
            },
            onManualConnect = {
                showOptions = false
                showManualConnect = true
            },
            onDismiss = { showOptions = false }
        )
    }

    if (showManualConnect) {
        ManualPeerDialog(
            onConnect = { ip, port ->
                showManualConnect = false
                viewModel.connectManualPeer(ip, port)
            },
            onDismiss = { showManualConnect = false }
        )
    }

    if (showDestinationPicker) {
        DestinationPickerDialog(
            sources = sources,
            current = state.destination,
            resolvedLocalPath = state.resolvedDestinationPath,
            onSelect = { dest ->
                showDestinationPicker = false
                viewModel.setDestination(dest)
            },
            onDismiss = { showDestinationPicker = false }
        )
    }

    if (showAliasDialog) {
        AliasEditDialog(
            initialAlias = state.deviceAlias,
            onSave = { alias ->
                showAliasDialog = false
                viewModel.setDeviceAlias(alias)
            },
            onDismiss = { showAliasDialog = false }
        )
    }

    pickerState?.let { activePicker ->
        ArzhivaInAppSendPickerDialog(
            pickerState = activePicker,
            sources = sources,
            onSelectSource = viewModel::selectPickerSource,
            onSelectCategory = viewModel::selectPickerCategory,
            onOpenFolder = viewModel::openPickerFolder,
            onNavigateUp = viewModel::navigatePickerUp,
            onQueryChange = viewModel::updatePickerQuery,
            onToggleEntry = viewModel::togglePickerEntry,
            onRefresh = viewModel::refreshPicker,
            onGrantPermission = {
                if (capabilities.requiresPermissions) {
                    permissionRequester.request(
                        listOf(
                            AppPermission.ALL_FILES,
                            AppPermission.MEDIA_IMAGES,
                            AppPermission.MEDIA_VIDEO,
                            AppPermission.MEDIA_AUDIO
                        )
                    ) {
                        viewModel.refreshPicker()
                    }
                } else {
                    viewModel.refreshPicker()
                }
            },
            onUseSystemPicker = {
                val targetPeer = activePicker.targetPeer
                viewModel.closeFilePicker()
                multiPicker.pick { paths ->
                    if (paths.isNotEmpty()) {
                        viewModel.sendLocalFiles(targetPeer, paths)
                    }
                }
            },
            onConfirmSend = viewModel::sendSelectedPickerEntries,
            onDismiss = viewModel::closeFilePicker
        )
    }

    batchFilesToOpen?.let { paths ->
        ReceivedFilesPickerDialog(
            paths = paths,
            onOpenFile = { path ->
                batchFilesToOpen = null
                onOpenLocalFile?.invoke(path)
            },
            onDismiss = { batchFilesToOpen = null }
        )
    }

    val uiScope = rememberCoroutineScope()
    val openReceivedTransfer: (LocalSendTransferItem) -> Unit = { item ->
        val existing = item.savedPaths.filter { File(it).isFile }
        when {
            existing.size == 1 -> onOpenLocalFile?.invoke(existing.first())
            existing.size > 1 -> batchFilesToOpen = existing
            else -> uiScope.launch {
                snackbarHostState.showSnackbar("File was deleted or moved")
            }
        }
    }

    val sendFilesToPeer: (LocalSendPeer) -> Unit = { peer ->
        viewModel.openFilePicker(peer)
    }

    Scaffold(
        containerColor = Color.Transparent,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { BottomBarSnackbarHost(snackbarHostState) },
        topBar = {
            ArzhivaTopBar(
                title = stringResource(Res.string.nav_send_nearby),
                subtitle = stringResource(
                    if (state.receivingEnabled) Res.string.nearby_subtitle_ready
                    else Res.string.nearby_subtitle_wifi
                ),
                onBack = onBack,
                actions = {
                    ArzhivaGlassIconButton(
                        icon = Icons.Filled.Refresh,
                        contentDescription = stringResource(Res.string.nearby_scan_cd),
                        onClick = triggerScanWithPermission,
                        tone = ArzhivaTone.TEAL
                    )
                    ArzhivaGlassIconButton(
                        icon = Icons.Filled.Settings,
                        contentDescription = stringResource(Res.string.common_options),
                        onClick = { showOptions = true }
                    )
                }
            )
        }
    ) { innerPadding ->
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
                if (isWide) {
                    item(key = "wide-grid") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                ReceiveCard(
                                    state = state,
                                    onToggleReceiving = viewModel::toggleReceiving,
                                    onEditAlias = { showAliasDialog = true },
                                    onPickDestination = { showDestinationPicker = true }
                                )
                                if (state.transfers.isNotEmpty()) {
                                    TransfersCard(
                                        transfers = state.transfers,
                                        onCancel = viewModel::cancelTransfer,
                                        onOpenReceived = if (onOpenLocalFile != null) openReceivedTransfer else null
                                    )
                                }
                            }
                            Column(
                                modifier = Modifier.weight(1.25f),
                                verticalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                SendToDevicesCard(
                                    peers = state.peers,
                                    scanning = state.scanning,
                                    vpnBlockingLan = state.vpnBlockingLan,
                                    onSendFiles = sendFilesToPeer,
                                    onScan = triggerScanWithPermission,
                                    onManualConnect = { showManualConnect = true }
                                )
                            }
                        }
                    }
                } else {
                    item(key = "receive-card") {
                        ReceiveCard(
                            state = state,
                            onToggleReceiving = viewModel::toggleReceiving,
                            onEditAlias = { showAliasDialog = true },
                            onPickDestination = { showDestinationPicker = true }
                        )
                    }
                    if (state.transfers.isNotEmpty()) {
                        item(key = "transfers-card") {
                            TransfersCard(
                                transfers = state.transfers,
                                onCancel = viewModel::cancelTransfer,
                                onOpenReceived = if (onOpenLocalFile != null) openReceivedTransfer else null
                            )
                        }
                    }
                    item(key = "peers-card") {
                        SendToDevicesCard(
                            peers = state.peers,
                            scanning = state.scanning,
                            vpnBlockingLan = state.vpnBlockingLan,
                            onSendFiles = sendFilesToPeer,
                            onScan = triggerScanWithPermission,
                            onManualConnect = { showManualConnect = true }
                        )
                    }
                }

                if (webDav.supported) {
                    item(key = "nearby-webdav") {
                        NearbyWebDavCard(
                            state = webDav,
                            isWide = isWide,
                            isDesktop = !capabilities.requiresPermissions,
                            onStart = viewModel::startWebDav,
                            onStop = viewModel::stopWebDav,
                            onRegenerateToken = viewModel::regenerateWebDavToken,
                            onOpenInFileManager = { endpointUrl ->
                                if (!systemScreens.openWebDavInFileManager(endpointUrl)) {
                                    viewModel.notify(
                                        UiText.Plain("Address copied. Paste it in your File Manager or web browser.")
                                    )
                                }
                            },
                            onCopied = {
                                viewModel.notify(UiText.Plain("Address copied to clipboard"))
                            }
                        )
                    }
                }

                item(key = "nearby-desktop-website") {
                    DesktopAppWebsiteCard(
                        onOpenSyncDevices = { showPairDialog = true }
                    )
                }
            }
        }
    }
}

@Composable
private fun DesktopAppWebsiteCard(
    onOpenSyncDevices: () -> Unit
) {
    val palette = LocalArzhivaPalette.current
    val uriHandler = LocalUriHandler.current
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val siteUrl = if (isRtl) {
        "https://erfanhita.com/fa/projects/arzhiva/"
    } else {
        "https://erfanhita.com/projects/arzhiva/"
    }
    ArzhivaGlassSurface(
        variant = ArzhivaGlassVariant.ELEVATED,
        shape = RoundedCornerShape(ArzhivaSpacing.RadiusCard),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(palette.telemetryCobaltSubtle),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Devices,
                        contentDescription = null,
                        tint = palette.telemetryCobalt,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = stringResource(Res.string.nearby_desktop_download_title),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.inkPrimary
                    )
                    Text(
                        text = stringResource(Res.string.nearby_desktop_download_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.inkSecondary
                    )
                }
            }
            Text(
                text = "\u2066erfanhita.com\u2069",
                style = MaterialTheme.typography.labelMedium,
                color = palette.inkTertiary
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ArzhivaSecondaryButton(
                    text = stringResource(Res.string.nearby_sync_devices_cta),
                    icon = Icons.Filled.Devices,
                    onClick = onOpenSyncDevices,
                    modifier = Modifier.weight(1f)
                )
                ArzhivaPrimaryButton(
                    text = stringResource(Res.string.nearby_desktop_open_site),
                    onClick = { runCatching { uriHandler.openUri(siteUrl) } },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun ReceiveCard(
    state: LocalSendState,
    onToggleReceiving: (Boolean) -> Unit,
    onEditAlias: () -> Unit,
    onPickDestination: () -> Unit
) {
    val palette = LocalArzhivaPalette.current
    val destLabel = when (val dest = state.destination) {
        is LocalSendDestination.LocalFolder -> dest.label.ifBlank { "Downloads" }
        is LocalSendDestination.StorageSourceTarget -> dest.label
    }
    ArzhivaGlassSurface(
        variant = if (state.receivingEnabled) ArzhivaGlassVariant.CHROME else ArzhivaGlassVariant.FROSTED,
        shape = RoundedCornerShape(ArzhivaSpacing.RadiusCard),
        accentBorder = state.receivingEnabled,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(50.dp)
                        .clip(CircleShape)
                        .background(
                            if (state.receivingEnabled) palette.statusSuccessSubtle else palette.surfaceOverlay
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Wifi,
                        contentDescription = null,
                        tint = if (state.receivingEnabled) palette.statusSuccess else palette.inkSecondary,
                        modifier = Modifier.size(24.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = if (state.receivingEnabled) "Ready to Receive" else "Receiving Off",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.inkPrimary
                    )
                    Text(
                        text = if (state.receivingEnabled) {
                            "Other devices see \"${state.deviceAlias}\""
                        } else {
                            "Turn on to receive files"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.inkSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                ArzhivaGlassSwitch(
                    checked = state.receivingEnabled,
                    onCheckedChange = onToggleReceiving
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                QuickMetaPill(
                    icon = Icons.Filled.Edit,
                    label = state.deviceAlias,
                    onClick = onEditAlias,
                    modifier = Modifier.weight(1f)
                )
                QuickMetaPill(
                    icon = Icons.Filled.FolderOpen,
                    label = destLabel,
                    onClick = onPickDestination,
                    modifier = Modifier.weight(1f)
                )
            }

            val exactDest = state.resolvedDestinationPath.ifBlank { destLabel }
            ArzhivaGlassSurface(
                variant = ArzhivaGlassVariant.ELEVATED,
                shape = RoundedCornerShape(12.dp),
                onClick = onPickDestination,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.FolderOpen,
                        contentDescription = null,
                        tint = palette.accentPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = stringResource(Res.string.nearby_incoming_save_to),
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.inkSecondary
                        )
                        Text(
                            text = exactDest,
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.inkPrimary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            if (state.localAddresses.isNotEmpty()) {
                val primaryIp = state.localAddresses.first()
                Text(
                    text = stringResource(Res.string.nearby_this_device_wifi, primaryIp, state.port),
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = palette.inkSecondary
                )
            }

            if (state.vpnActive) {
                ArzhivaBadgeChip(
                    text = if (state.vpnBlockingLan) {
                        "Local Wi-Fi blocked · Allow LAN in network settings"
                    } else {
                        "Direct Wi-Fi mode active"
                    },
                    tone = if (state.vpnBlockingLan) ArzhivaTone.AMBER else ArzhivaTone.TEAL
                )
            }
        }
    }
}

@Composable
private fun QuickMetaPill(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalArzhivaPalette.current
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(palette.surfaceOverlay, RoundedCornerShape(12.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = palette.accentPrimary,
            modifier = Modifier.size(16.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Medium,
            color = palette.inkPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun SendToDevicesCard(
    peers: List<LocalSendPeer>,
    scanning: Boolean,
    vpnBlockingLan: Boolean,
    onSendFiles: (LocalSendPeer) -> Unit,
    onScan: () -> Unit,
    onManualConnect: () -> Unit
) {
    val palette = LocalArzhivaPalette.current
    ArzhivaGlassSurface(
        variant = ArzhivaGlassVariant.FROSTED,
        shape = RoundedCornerShape(ArzhivaSpacing.RadiusCard),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            ArzhivaSectionHeader(
                title = stringResource(Res.string.nearby_send_to_device),
                trailing = {
                    ArzhivaBadgeChip(
                        text = if (scanning) "Searching…" else "${peers.size} nearby",
                        tone = if (peers.isNotEmpty()) ArzhivaTone.TEAL else ArzhivaTone.NEUTRAL
                    )
                }
            )

            if (vpnBlockingLan) {
                ArzhivaBadgeChip(
                    text = stringResource(Res.string.nearby_lan_blocked),
                    tone = ArzhivaTone.AMBER
                )
            }

            if (peers.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 20.dp, horizontal = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .clip(CircleShape)
                            .background(palette.accentSubtle),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Devices,
                            contentDescription = null,
                            tint = palette.accentPrimary,
                            modifier = Modifier.size(30.dp)
                        )
                    }
                    Text(
                        text = stringResource(
                            if (scanning) Res.string.nearby_looking_devices
                            else Res.string.nearby_no_devices_yet
                        ),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.inkPrimary,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = stringResource(Res.string.nearby_open_other_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.inkSecondary,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(4.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        ArzhivaPrimaryButton(
                            text = stringResource(Res.string.common_scan_again),
                            icon = Icons.Filled.Refresh,
                            onClick = onScan
                        )
                        ArzhivaSecondaryButton(
                            text = stringResource(Res.string.common_enter_ip),
                            icon = Icons.Filled.Add,
                            onClick = onManualConnect
                        )
                    }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    peers.forEach { peer ->
                        val isPhone = peer.deviceType == LocalSendDeviceType.MOBILE
                        ArzhivaGlassSurface(
                            variant = ArzhivaGlassVariant.ELEVATED,
                            shape = RoundedCornerShape(16.dp),
                            onClick = { onSendFiles(peer) },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(46.dp)
                                        .clip(RoundedCornerShape(13.dp))
                                        .background(palette.accentSubtle),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = if (isPhone) Icons.Filled.PhoneAndroid else Icons.Filled.Devices,
                                        contentDescription = null,
                                        tint = palette.accentPrimary,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = peer.alias,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = palette.inkPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = when (peer.deviceType) {
                                            LocalSendDeviceType.MOBILE -> "Phone"
                                            LocalSendDeviceType.DESKTOP -> "Computer"
                                            else -> "Device"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.inkSecondary
                                    )
                                }
                                ArzhivaPrimaryButton(
                                    text = stringResource(Res.string.common_send_files),
                                    icon = Icons.Filled.Upload,
                                    onClick = { onSendFiles(peer) },
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TransfersCard(
    transfers: List<LocalSendTransferItem>,
    onCancel: (String) -> Unit,
    onOpenReceived: ((LocalSendTransferItem) -> Unit)? = null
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
            ArzhivaSectionHeader(title = stringResource(Res.string.nearby_recent_transfers))
            transfers.take(8).forEach { item ->
                val canOpen = item.isIncoming &&
                    item.status == LocalSendTransferStatus.COMPLETED &&
                    item.savedPaths.isNotEmpty() &&
                    onOpenReceived != null
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .then(
                            if (canOpen) {
                                Modifier.clickable(role = Role.Button) { onOpenReceived(item) }
                            } else {
                                Modifier
                            }
                        )
                        .padding(vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.fileNames.firstOrNull() ?: "Files",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Medium,
                                color = palette.inkPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = buildString {
                                    append(if (item.isIncoming) "From" else "To")
                                    append(' ')
                                    append(item.peerAlias)
                                    if (item.fileNames.size > 1) {
                                        append(" · ${item.fileNames.size} files")
                                    }
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.inkSecondary
                            )
                            item.destinationLabel?.takeIf { it.isNotBlank() && item.isIncoming }?.let { savedWhere ->
                                Text(
                                    text = stringResource(Res.string.nearby_saved_in, savedWhere),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.inkSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            item.errorMessage?.takeIf { it.isNotBlank() }?.let { errMsg ->
                                Text(
                                    text = errMsg,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.statusDanger,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        if (item.status == LocalSendTransferStatus.TRANSFERRING) {
                            ArzhivaSecondaryButton(
                                text = stringResource(Res.string.common_cancel),
                                onClick = { onCancel(item.sessionId) }
                            )
                        } else {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (canOpen) {
                                    ArzhivaBadgeChip(
                                        text = stringResource(Res.string.common_open),
                                        tone = ArzhivaTone.TEAL
                                    )
                                }
                                val badgeText = when (item.status) {
                                    LocalSendTransferStatus.COMPLETED -> "Done · ${Formatters.bytes(item.totalBytes)}"
                                    LocalSendTransferStatus.AWAITING_APPROVAL -> "Waiting"
                                    LocalSendTransferStatus.FAILED -> "Failed"
                                    LocalSendTransferStatus.DECLINED -> "Declined"
                                    else -> item.status.name.lowercase().replace('_', ' ')
                                }
                                val badgeTone = when (item.status) {
                                    LocalSendTransferStatus.COMPLETED -> ArzhivaTone.SUCCESS
                                    LocalSendTransferStatus.AWAITING_APPROVAL -> ArzhivaTone.AMBER
                                    LocalSendTransferStatus.FAILED -> ArzhivaTone.DANGER
                                    else -> ArzhivaTone.NEUTRAL
                                }
                                ArzhivaBadgeChip(
                                    text = badgeText,
                                    tone = badgeTone
                                )
                            }
                        }
                    }
                    if (item.status == LocalSendTransferStatus.TRANSFERRING && item.totalBytes > 0) {
                        val fraction = (item.transferredBytes.toFloat() / item.totalBytes.toFloat()).coerceIn(0f, 1f)
                        ArzhivaProgressTrack(progress = fraction)
                    }
                }
            }
        }
    }
}

@Composable
private fun NearbyOptionsDialog(
    state: LocalSendState,
    onToggleQuickSave: (Boolean) -> Unit,
    onEditAlias: () -> Unit,
    onPickDestination: () -> Unit,
    onManualConnect: () -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalArzhivaPalette.current
    val destLabel = when (val dest = state.destination) {
        is LocalSendDestination.LocalFolder -> dest.label.ifBlank { "Downloads" }
        is LocalSendDestination.StorageSourceTarget -> dest.label
    }
    ArzhivaGlassDialog(
        title = stringResource(Res.string.nearby_options_title),
        onDismissRequest = onDismiss,
        actions = {
            ArzhivaSecondaryButton(text = stringResource(Res.string.common_done), onClick = onDismiss)
        }
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(Res.string.nearby_auto_accept),
                        style = MaterialTheme.typography.titleSmall,
                        color = palette.inkPrimary
                    )
                    Text(
                        text = stringResource(Res.string.nearby_auto_accept_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.inkSecondary
                    )
                }
                ArzhivaGlassSwitch(
                    checked = state.quickSave,
                    onCheckedChange = onToggleQuickSave
                )
            }

            HorizontalDivider(color = palette.borderHairline)

            ArzhivaSecondaryButton(
                text = stringResource(Res.string.nearby_device_name_label, state.deviceAlias),
                icon = Icons.Filled.Edit,
                onClick = onEditAlias,
                modifier = Modifier.fillMaxWidth()
            )
            ArzhivaSecondaryButton(
                text = stringResource(Res.string.nearby_save_folder_label, state.resolvedDestinationPath.ifBlank { destLabel }),
                icon = Icons.Filled.FolderOpen,
                onClick = onPickDestination,
                modifier = Modifier.fillMaxWidth()
            )
            ArzhivaSecondaryButton(
                text = stringResource(Res.string.common_connect_by_ip),
                icon = Icons.Filled.Add,
                onClick = onManualConnect,
                modifier = Modifier.fillMaxWidth()
            )

            val exactDest = state.resolvedDestinationPath.ifBlank { destLabel }
            ArzhivaGlassSurface(
                variant = ArzhivaGlassVariant.ELEVATED,
                shape = RoundedCornerShape(12.dp),
                onClick = onPickDestination,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.FolderOpen,
                        contentDescription = null,
                        tint = palette.accentPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = stringResource(Res.string.nearby_incoming_save_to),
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.inkSecondary
                        )
                        Text(
                            text = exactDest,
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.inkPrimary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            if (state.localAddresses.isNotEmpty()) {
                HorizontalDivider(color = palette.borderHairline)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(Res.string.nearby_this_device_ip),
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.inkSecondary
                    )
                    ArzhivaBadgeChip(
                        text = "${state.localAddresses.first()}:${state.port}",
                        tone = ArzhivaTone.NEUTRAL,
                        forceLtrText = true
                    )
                }
            }
        }
    }
}

@Composable
private fun ManualPeerDialog(
    onConnect: (ip: String, port: String) -> Unit,
    onDismiss: () -> Unit
) {
    var ip by remember { mutableStateOf("") }
    var port by remember { mutableStateOf("53317") }
    ArzhivaGlassDialog(
        title = stringResource(Res.string.common_connect_by_ip),
        onDismissRequest = onDismiss,
        actions = {
            ArzhivaSecondaryButton(text = stringResource(Res.string.common_cancel), onClick = onDismiss)
            Spacer(Modifier.width(8.dp))
            ArzhivaPrimaryButton(
                text = stringResource(Res.string.common_connect),
                enabled = ip.isNotBlank(),
                onClick = { onConnect(ip, port) }
            )
        }
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            ArzhivaGlassTextField(
                value = ip,
                onValueChange = { ip = it },
                placeholder = "192.168.1.42",
                label = stringResource(Res.string.common_ip_address),
                forceLtrInput = true
            )
            ArzhivaGlassTextField(
                value = port,
                onValueChange = { port = it },
                placeholder = "53317",
                label = stringResource(Res.string.common_port),
                forceLtrInput = true
            )
        }
    }
}

@Composable
private fun DestinationPickerDialog(
    sources: List<StorageSource>,
    current: LocalSendDestination,
    resolvedLocalPath: String,
    onSelect: (LocalSendDestination) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalArzhivaPalette.current
    ArzhivaGlassDialog(
        title = stringResource(Res.string.nearby_save_received_to),
        onDismissRequest = onDismiss,
        actions = {
            ArzhivaSecondaryButton(text = stringResource(Res.string.common_close), onClick = onDismiss)
        }
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            ArzhivaGlassSurface(
                variant = ArzhivaGlassVariant.ELEVATED,
                shape = RoundedCornerShape(14.dp),
                accentBorder = current is LocalSendDestination.LocalFolder,
                onClick = { onSelect(LocalSendDestination.LocalFolder("", "Downloads")) },
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(Icons.Filled.FolderOpen, contentDescription = null, tint = palette.accentPrimary)
                    Column {
                        Text(
                            "Downloads",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.inkPrimary
                        )
                        Text(
                            resolvedLocalPath.ifBlank { "This device" },
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.inkSecondary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
            sources.forEach { source ->
                val selected = current is LocalSendDestination.StorageSourceTarget && current.sourceId == source.id
                ArzhivaGlassSurface(
                    variant = ArzhivaGlassVariant.ELEVATED,
                    shape = RoundedCornerShape(14.dp),
                    accentBorder = selected,
                    onClick = {
                        onSelect(
                            LocalSendDestination.StorageSourceTarget(
                                sourceId = source.id,
                                parentPath = "",
                                label = source.displayName
                            )
                        )
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(Icons.Outlined.Storage, contentDescription = null, tint = palette.accentPrimary)
                        Column {
                            Text(
                                source.displayName,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = palette.inkPrimary
                            )
                            Text(
                                source.type.displayName,
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.inkSecondary
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AliasEditDialog(
    initialAlias: String,
    onSave: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var alias by remember { mutableStateOf(initialAlias) }
    ArzhivaGlassDialog(
        title = stringResource(Res.string.nearby_device_name_title),
        onDismissRequest = onDismiss,
        actions = {
            ArzhivaSecondaryButton(text = stringResource(Res.string.common_cancel), onClick = onDismiss)
            Spacer(Modifier.width(8.dp))
            ArzhivaPrimaryButton(
                text = stringResource(Res.string.common_save),
                enabled = alias.isNotBlank(),
                onClick = { onSave(alias) }
            )
        }
    ) {
        ArzhivaGlassTextField(
            value = alias,
            onValueChange = { alias = it },
            placeholder = "ARZHIVA",
            label = stringResource(Res.string.nearby_device_name_field)
        )
    }
}

@Composable
private fun ArzhivaInAppSendPickerDialog(
    pickerState: NearbyPickerState,
    sources: List<StorageSource>,
    onSelectSource: (String) -> Unit,
    onSelectCategory: (DeviceFileCategory) -> Unit,
    onOpenFolder: (StorageEntry) -> Unit,
    onNavigateUp: () -> Unit,
    onQueryChange: (String) -> Unit,
    onToggleEntry: (StorageEntry) -> Unit,
    onRefresh: () -> Unit,
    onGrantPermission: () -> Unit,
    onUseSystemPicker: () -> Unit,
    onConfirmSend: () -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalArzhivaPalette.current
    val activeSource = sources.firstOrNull { it.id == pickerState.selectedSourceId }
    val isLocalSource = activeSource?.type == StorageProviderType.LOCAL ||
        pickerState.selectedSourceId == "local:device"
    val filteredEntries = remember(pickerState.entries, pickerState.searchQuery) {
        val q = pickerState.searchQuery.trim()
        if (q.isEmpty()) {
            pickerState.entries
        } else {
            pickerState.entries.filter { it.name.contains(q, ignoreCase = true) }
        }
    }

    ArzhivaGlassDialog(
        title = stringResource(Res.string.nearby_send_to_peer, pickerState.targetPeer.alias),
        subtitle = if (pickerState.selectedCount > 0) {
            "${pickerState.selectedCount} selected · ${Formatters.bytes(pickerState.selectedTotalBytes)}"
        } else {
            "Choose files from your device or connected drives"
        },
        maxWidth = 640.dp,
        onDismissRequest = onDismiss,
        actions = {
            ArzhivaSecondaryButton(
                text = stringResource(Res.string.common_system_picker),
                onClick = onUseSystemPicker
            )
            Spacer(Modifier.width(8.dp))
            ArzhivaPrimaryButton(
                text = if (pickerState.selectedCount > 0) {
                    "Send (${pickerState.selectedCount})"
                } else {
                    "Send"
                },
                icon = Icons.Filled.Upload,
                enabled = pickerState.selectedCount > 0,
                onClick = onConfirmSend
            )
        }
    ) {
        if (sources.isNotEmpty()) {
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(sources, key = { it.id }) { source ->
                        val selected = source.id == pickerState.selectedSourceId
                        val bg = if (selected) palette.accentPrimary.copy(alpha = 0.2f) else palette.surfaceOverlay
                        val border = if (selected) palette.accentPrimary else palette.borderHairline
                        Row(
                            modifier = Modifier
                                .height(36.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(bg)
                                .border(1.dp, border, RoundedCornerShape(10.dp))
                                .clickable { onSelectSource(source.id) }
                                .padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = if (source.type == StorageProviderType.LOCAL) {
                                    Icons.Filled.PhoneAndroid
                                } else {
                                    Icons.Outlined.Storage
                                },
                                contentDescription = null,
                                tint = if (selected) palette.accentPrimary else palette.inkSecondary,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = source.displayName,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                color = if (selected) palette.inkPrimary else palette.inkSecondary,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            if (isLocalSource) {
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(DeviceFileCategory.entries, key = { it.name }) { category ->
                        val selected = category == pickerState.category
                        val bg = if (selected) palette.accentPrimary.copy(alpha = 0.18f) else palette.surfaceOverlay
                        val border = if (selected) palette.accentPrimary else palette.borderHairline
                        Row(
                            modifier = Modifier
                                .height(34.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(bg)
                                .border(1.dp, border, RoundedCornerShape(10.dp))
                                .clickable { onSelectCategory(category) }
                                .padding(horizontal = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = deviceCategoryIcon(category),
                                contentDescription = null,
                                tint = if (selected) palette.accentPrimary else palette.inkSecondary,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = stringResource(deviceCategoryLabelRes(category)),
                                style = MaterialTheme.typography.labelMedium,
                                color = if (selected) palette.inkPrimary else palette.inkSecondary,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            if (pickerState.currentPath.isNotEmpty() || pickerState.pathStack.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    IconButton(
                        onClick = onNavigateUp,
                        modifier = Modifier.size(34.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(Res.string.common_back),
                            tint = palette.inkPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Text(
                        text = pickerState.currentPath.ifBlank { "/" },
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.inkSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ArzhivaGlassTextField(
                    value = pickerState.searchQuery,
                    onValueChange = onQueryChange,
                    placeholder = stringResource(Res.string.common_filter_files_hint),
                    label = null,
                    modifier = Modifier.weight(1f)
                )
                ArzhivaGlassIconButton(
                    icon = Icons.Filled.Refresh,
                    contentDescription = stringResource(Res.string.common_refresh_files),
                    tone = ArzhivaTone.TEAL,
                    onClick = { if (!pickerState.loading) onRefresh() }
                )
            }

            RefreshableContent(
                isRefreshing = pickerState.loading && filteredEntries.isNotEmpty(),
                onRefresh = onRefresh,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .heightIn(min = 96.dp, max = 300.dp)
            ) {
                when {
                    pickerState.loading && filteredEntries.isEmpty() -> {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(160.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(color = palette.accentPrimary)
                        }
                    }

                    pickerState.error != null -> {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = pickerState.error,
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.inkSecondary,
                                textAlign = TextAlign.Center
                            )
                            ArzhivaPrimaryButton(
                                text = stringResource(Res.string.common_allow_storage_access),
                                onClick = onGrantPermission
                            )
                        }
                    }

                    filteredEntries.isEmpty() -> {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 24.dp, horizontal = 12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ArzhivaEmptyState(
                                icon = Icons.Outlined.Folder,
                                title = stringResource(Res.string.common_no_files_here),
                                description = if (isLocalSource && pickerState.category != DeviceFileCategory.FOLDERS) {
                                    "Try another category or switch to Folders."
                                } else {
                                    "Try another folder, drive, or System Picker."
                                }
                            )
                            if (isLocalSource && pickerState.category != DeviceFileCategory.FOLDERS) {
                                ArzhivaSecondaryButton(
                                    text = stringResource(Res.string.common_browse_folders),
                                    onClick = { onSelectCategory(DeviceFileCategory.FOLDERS) }
                                )
                            }
                        }
                    }

                    else -> {
                        LazyColumn(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            items(
                                items = filteredEntries,
                                key = { "${it.sourceId}:${it.entryId}:${it.path}" }
                            ) { entry ->
                                val isSelected = pickerState.selectedEntries.containsKey(pickerState.entryKey(entry))
                                InAppPickerRow(
                                    entry = entry,
                                    selected = isSelected,
                                    onClick = {
                                        if (entry.isDirectory) {
                                            onOpenFolder(entry)
                                        } else {
                                            onToggleEntry(entry)
                                        }
                                    }
                                )
                            }
                        }
                    }
                }
            }
    }
}

@Composable
private fun InAppPickerRow(
    entry: StorageEntry,
    selected: Boolean,
    onClick: () -> Unit
) {
    val palette = LocalArzhivaPalette.current
    val bgColor = if (selected) palette.accentSubtle else palette.surfaceElevated.copy(alpha = 0.65f)
    val borderColor = if (selected) palette.accentPrimary else palette.borderHairline
    val mime = entry.mimeType.lowercase()
    val localThumbPath = entry.localPath?.takeIf { it.isNotBlank() }
    val showThumb = !entry.isDirectory && localThumbPath != null &&
        (mime.startsWith("image/") || mime.startsWith("video/"))

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(bgColor)
            .border(1.dp, borderColor, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(palette.surfaceOverlay),
            contentAlignment = Alignment.Center
        ) {
            if (showThumb) {
                var thumbFailed by remember(localThumbPath) { mutableStateOf(false) }
                if (!thumbFailed) {
                    AsyncImage(
                        model = LocalEntryThumbnailModel(
                            path = localThumbPath,
                            name = entry.name,
                            mimeType = entry.mimeType,
                            modifiedAt = entry.modifiedAt
                        ),
                        contentDescription = entry.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                        onError = { thumbFailed = true }
                    )
                } else {
                    Icon(
                        imageVector = pickerEntryIcon(entry),
                        contentDescription = null,
                        tint = palette.accentPrimary,
                        modifier = Modifier.size(22.dp)
                    )
                }
            } else {
                Icon(
                    imageVector = pickerEntryIcon(entry),
                    contentDescription = null,
                    tint = if (entry.isDirectory) palette.vaultAmber else palette.accentPrimary,
                    modifier = Modifier.size(22.dp)
                )
            }
        }

        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = entry.name,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                color = palette.inkPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = if (entry.isDirectory) {
                    "Folder"
                } else {
                    Formatters.bytes(entry.sizeBytes)
                },
                style = MaterialTheme.typography.labelSmall,
                color = palette.inkSecondary
            )
        }

        if (entry.isDirectory) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = palette.inkSecondary,
                modifier = Modifier.size(20.dp)
            )
        } else {
            Box(
                modifier = Modifier
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(if (selected) palette.accentPrimary else Color.Transparent)
                    .border(
                        width = 1.5.dp,
                        color = if (selected) palette.accentPrimary else palette.inkSecondary.copy(alpha = 0.5f),
                        shape = CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (selected) {
                    Icon(
                        imageVector = Icons.Filled.Check,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(15.dp)
                    )
                }
            }
        }
    }
}

private fun pickerEntryIcon(entry: StorageEntry) = when {
    entry.isDirectory -> Icons.Outlined.Folder
    entry.mimeType.startsWith("image/") -> Icons.Outlined.Image
    entry.mimeType.startsWith("video/") -> Icons.Filled.Movie
    entry.mimeType.equals("application/pdf", ignoreCase = true) -> Icons.Filled.PictureAsPdf
    entry.mimeType.startsWith("audio/") -> Icons.Outlined.AudioFile
    entry.mimeType.contains("zip") || entry.mimeType.contains("archive") || entry.mimeType.contains("rar") ->
        Icons.Outlined.Archive
    else -> Icons.Outlined.Description
}

@Composable
private fun ReceivedFilesPickerDialog(
    paths: List<String>,
    onOpenFile: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalArzhivaPalette.current
    ArzhivaGlassDialog(
        title = stringResource(Res.string.common_received_files),
        subtitle = stringResource(Res.string.common_tap_to_open_file),
        onDismissRequest = onDismiss,
        actions = {
            ArzhivaSecondaryButton(text = stringResource(Res.string.common_close), onClick = onDismiss)
        }
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 320.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(paths, key = { it }) { path ->
                val name = remember(path) { File(path).name.ifBlank { path } }
                ArzhivaGlassSurface(
                    variant = ArzhivaGlassVariant.ELEVATED,
                    shape = RoundedCornerShape(12.dp),
                    onClick = { onOpenFile(path) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Description,
                            contentDescription = null,
                            tint = palette.accentPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = name,
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.inkPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = null,
                            tint = palette.inkSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}
