package com.drdisagree.teledrive.presentation.nearby

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.drdisagree.teledrive.domain.localsend.LocalSendDestination
import com.drdisagree.teledrive.domain.localsend.LocalSendDeviceType
import com.drdisagree.teledrive.domain.localsend.LocalSendIncomingRequest
import com.drdisagree.teledrive.domain.localsend.LocalSendPeer
import com.drdisagree.teledrive.domain.localsend.LocalSendState
import com.drdisagree.teledrive.domain.localsend.LocalSendTransferItem
import com.drdisagree.teledrive.domain.localsend.LocalSendTransferStatus
import com.drdisagree.teledrive.domain.storage.StorageSource
import com.drdisagree.teledrive.presentation.common.CollectSnackbarMessages
import com.drdisagree.teledrive.presentation.common.Formatters
import com.drdisagree.teledrive.presentation.common.add
import com.drdisagree.teledrive.presentation.components.menu.BottomBarSnackbarHost
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaBadgeChip
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaGlassDialog
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaGlassIconButton
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaGlassSurface
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaGlassSwitch
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaGlassTextField
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaGlassVariant
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaPrimaryButton
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaProgressTrack
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaSecondaryButton
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaSectionHeader
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaSpacing
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaTone
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaTopBar
import com.drdisagree.teledrive.presentation.designsystem.LocalArzhivaPalette
import com.drdisagree.teledrive.presentation.designsystem.icons.ArzhivaIcons as Icons
import com.drdisagree.teledrive.presentation.designsystem.icons.filled.Add
import com.drdisagree.teledrive.presentation.designsystem.icons.filled.Check
import com.drdisagree.teledrive.presentation.designsystem.icons.filled.Close
import com.drdisagree.teledrive.presentation.designsystem.icons.filled.Devices
import com.drdisagree.teledrive.presentation.designsystem.icons.filled.Edit
import com.drdisagree.teledrive.presentation.designsystem.icons.filled.FolderOpen
import com.drdisagree.teledrive.presentation.designsystem.icons.filled.PhoneAndroid
import com.drdisagree.teledrive.presentation.designsystem.icons.filled.Refresh
import com.drdisagree.teledrive.presentation.designsystem.icons.filled.Settings
import com.drdisagree.teledrive.presentation.designsystem.icons.filled.Upload
import com.drdisagree.teledrive.presentation.designsystem.icons.filled.Wifi
import com.drdisagree.teledrive.presentation.designsystem.icons.outlined.Devices
import com.drdisagree.teledrive.presentation.designsystem.icons.outlined.Storage
import com.drdisagree.teledrive.presentation.navigation.LocalBottomBarInset
import com.drdisagree.teledrive.presentation.platform.picker.LocalMultiFilePicker
import org.koin.compose.viewmodel.koinViewModel

/**
 * Send Nearby — simple, instant Wi-Fi file sharing between phones and computers on the same Wi-Fi.
 * Technical details (IP, port, auto-accept, manual IP) stay tucked neatly inside the Options sheet
 * so everyday users immediately see two clear actions: Receive Files & Send to a Nearby Device.
 */
@Composable
fun NearbyScreen(
    onBack: (() -> Unit)? = null,
    viewModel: NearbyViewModel = koinViewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val sources by viewModel.sources.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val multiPicker = LocalMultiFilePicker.current

    var showOptions by remember { mutableStateOf(false) }
    var showManualConnect by remember { mutableStateOf(false) }
    var showDestinationPicker by remember { mutableStateOf(false) }
    var showAliasDialog by remember { mutableStateOf(false) }

    CollectSnackbarMessages(viewModel.messages, snackbarHostState)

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

    val sendFilesToPeer: (LocalSendPeer) -> Unit = { peer ->
        viewModel.selectPeer(peer)
        multiPicker.pick { paths ->
            if (paths.isNotEmpty()) {
                viewModel.sendLocalFiles(peer, paths)
            }
        }
    }

    Scaffold(
        containerColor = Color.Transparent,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { BottomBarSnackbarHost(snackbarHostState) },
        topBar = {
            ArzhivaTopBar(
                title = "Send Nearby",
                subtitle = if (state.receivingEnabled) "Ready · Same Wi-Fi" else "Same Wi-Fi",
                onBack = onBack,
                actions = {
                    ArzhivaGlassIconButton(
                        icon = Icons.Filled.Refresh,
                        contentDescription = "Scan for devices",
                        onClick = viewModel::scanPeers,
                        tone = ArzhivaTone.TEAL
                    )
                    ArzhivaGlassIconButton(
                        icon = Icons.Filled.Settings,
                        contentDescription = "Options",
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
                if (state.incomingRequests.isNotEmpty()) {
                    items(state.incomingRequests, key = { "req-${it.sessionId}" }) { request ->
                        IncomingRequestCard(
                            request = request,
                            onAccept = { viewModel.respondToIncoming(request.sessionId, accept = true) },
                            onDecline = { viewModel.respondToIncoming(request.sessionId, accept = false) }
                        )
                    }
                }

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
                                        onCancel = viewModel::cancelTransfer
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
                                    onScan = viewModel::scanPeers,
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
                    item(key = "peers-card") {
                        SendToDevicesCard(
                            peers = state.peers,
                            scanning = state.scanning,
                            vpnBlockingLan = state.vpnBlockingLan,
                            onSendFiles = sendFilesToPeer,
                            onScan = viewModel::scanPeers,
                            onManualConnect = { showManualConnect = true }
                        )
                    }
                    if (state.transfers.isNotEmpty()) {
                        item(key = "transfers-card") {
                            TransfersCard(
                                transfers = state.transfers,
                                onCancel = viewModel::cancelTransfer
                            )
                        }
                    }
                }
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

            if (state.vpnActive) {
                ArzhivaBadgeChip(
                    text = if (state.vpnBlockingLan) {
                        "VPN blocking local Wi-Fi · Allow LAN in VPN"
                    } else {
                        "VPN active · Direct Wi-Fi bypass on"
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
                title = "Send to Device",
                trailing = {
                    ArzhivaBadgeChip(
                        text = if (scanning) "Searching…" else "${peers.size} nearby",
                        tone = if (peers.isNotEmpty()) ArzhivaTone.TEAL else ArzhivaTone.NEUTRAL
                    )
                }
            )

            if (vpnBlockingLan) {
                ArzhivaBadgeChip(
                    text = "VPN blocks local Wi-Fi — enable Allow LAN in your VPN app",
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
                        text = if (scanning) "Looking for devices…" else "No devices found yet",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.inkPrimary,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = "Open ARZHIVA on another phone or computer on the same Wi-Fi.",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.inkSecondary,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(4.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        ArzhivaPrimaryButton(
                            text = "Scan Again",
                            icon = Icons.Filled.Refresh,
                            onClick = onScan
                        )
                        ArzhivaSecondaryButton(
                            text = "Enter IP",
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
                                    text = "Send Files",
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
private fun IncomingRequestCard(
    request: LocalSendIncomingRequest,
    onAccept: () -> Unit,
    onDecline: () -> Unit
) {
    val palette = LocalArzhivaPalette.current
    ArzhivaGlassSurface(
        variant = ArzhivaGlassVariant.CHROME,
        shape = RoundedCornerShape(ArzhivaSpacing.RadiusCard),
        accentBorder = true,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "${request.sender.alias} wants to send files",
                style = MaterialTheme.typography.titleMedium,
                color = palette.inkPrimary,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = "${request.files.size} ${if (request.files.size == 1) "file" else "files"} · ${Formatters.bytes(request.totalBytes)}",
                style = MaterialTheme.typography.bodyMedium,
                color = palette.inkSecondary
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ArzhivaSecondaryButton(
                    text = "Decline",
                    icon = Icons.Filled.Close,
                    onClick = onDecline,
                    modifier = Modifier.weight(1f)
                )
                ArzhivaPrimaryButton(
                    text = "Accept",
                    icon = Icons.Filled.Check,
                    onClick = onAccept,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun TransfersCard(
    transfers: List<LocalSendTransferItem>,
    onCancel: (String) -> Unit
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
            ArzhivaSectionHeader(title = "Recent Transfers")
            transfers.take(8).forEach { item ->
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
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
                                text = "${if (item.isIncoming) "From" else "To"} ${item.peerAlias}",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.inkSecondary
                            )
                        }
                        if (item.status == LocalSendTransferStatus.TRANSFERRING) {
                            ArzhivaSecondaryButton(
                                text = "Cancel",
                                onClick = { onCancel(item.sessionId) }
                            )
                        } else {
                            ArzhivaBadgeChip(
                                text = if (item.status == LocalSendTransferStatus.COMPLETED) {
                                    "Done · ${Formatters.bytes(item.totalBytes)}"
                                } else {
                                    item.status.name.lowercase().replace('_', ' ')
                                },
                                tone = if (item.status == LocalSendTransferStatus.COMPLETED) {
                                    ArzhivaTone.SUCCESS
                                } else {
                                    ArzhivaTone.NEUTRAL
                                }
                            )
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
        title = "Send Nearby Options",
        onDismissRequest = onDismiss,
        actions = {
            ArzhivaSecondaryButton(text = "Done", onClick = onDismiss)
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
                        text = "Auto-Accept Files",
                        style = MaterialTheme.typography.titleSmall,
                        color = palette.inkPrimary
                    )
                    Text(
                        text = "Save incoming files without asking",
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
                text = "Device Name: ${state.deviceAlias}",
                icon = Icons.Filled.Edit,
                onClick = onEditAlias,
                modifier = Modifier.fillMaxWidth()
            )
            ArzhivaSecondaryButton(
                text = "Save Folder: $destLabel",
                icon = Icons.Filled.FolderOpen,
                onClick = onPickDestination,
                modifier = Modifier.fillMaxWidth()
            )
            ArzhivaSecondaryButton(
                text = "Connect by IP Address",
                icon = Icons.Filled.Add,
                onClick = onManualConnect,
                modifier = Modifier.fillMaxWidth()
            )

            if (state.localAddresses.isNotEmpty()) {
                HorizontalDivider(color = palette.borderHairline)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "This device IP",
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
        title = "Connect by IP Address",
        onDismissRequest = onDismiss,
        actions = {
            ArzhivaSecondaryButton(text = "Cancel", onClick = onDismiss)
            Spacer(Modifier.width(8.dp))
            ArzhivaPrimaryButton(
                text = "Connect",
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
                label = "IP Address",
                forceLtrInput = true
            )
            ArzhivaGlassTextField(
                value = port,
                onValueChange = { port = it },
                placeholder = "53317",
                label = "Port",
                forceLtrInput = true
            )
        }
    }
}

@Composable
private fun DestinationPickerDialog(
    sources: List<StorageSource>,
    current: LocalSendDestination,
    onSelect: (LocalSendDestination) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalArzhivaPalette.current
    ArzhivaGlassDialog(
        title = "Save Received Files To",
        onDismissRequest = onDismiss,
        actions = {
            ArzhivaSecondaryButton(text = "Close", onClick = onDismiss)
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
                            "This device",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.inkSecondary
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
        title = "Device Name",
        onDismissRequest = onDismiss,
        actions = {
            ArzhivaSecondaryButton(text = "Cancel", onClick = onDismiss)
            Spacer(Modifier.width(8.dp))
            ArzhivaPrimaryButton(
                text = "Save",
                enabled = alias.isNotBlank(),
                onClick = { onSave(alias) }
            )
        }
    ) {
        ArzhivaGlassTextField(
            value = alias,
            onValueChange = { alias = it },
            placeholder = "ARZHIVA",
            label = "Name shown to nearby devices"
        )
    }
}
