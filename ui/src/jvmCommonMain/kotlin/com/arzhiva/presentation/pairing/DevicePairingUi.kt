package com.arzhiva.presentation.pairing

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import com.arzhiva.presentation.designsystem.icons.ArzhivaIcons as Icons
import com.arzhiva.presentation.designsystem.icons.filled.CheckCircle
import com.arzhiva.presentation.designsystem.icons.filled.Close
import com.arzhiva.presentation.designsystem.icons.filled.ContentCopy
import com.arzhiva.presentation.designsystem.icons.filled.ContentPaste
import com.arzhiva.presentation.designsystem.icons.filled.Lock
import com.arzhiva.presentation.designsystem.icons.filled.PhotoLibrary
import com.arzhiva.presentation.designsystem.icons.filled.QrCodeScanner
import com.arzhiva.presentation.designsystem.icons.filled.Refresh
import com.arzhiva.presentation.designsystem.icons.filled.Warning
import com.arzhiva.presentation.designsystem.icons.filled.Wifi
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.arzhiva.core.pairing.DevicePairingCodec
import com.arzhiva.domain.pairing.DevicePairingImportResult
import com.arzhiva.domain.pairing.DevicePairingReceiveSession
import com.arzhiva.domain.pairing.DiscoveredPairingHost
import com.arzhiva.domain.pairing.SyncedDeviceRecord
import com.arzhiva.presentation.components.qr.QrCode
import com.arzhiva.presentation.designsystem.LocalArzhivaPalette
import com.arzhiva.presentation.designsystem.ArzhivaBadgeChip
import com.arzhiva.presentation.designsystem.ArzhivaFilterChip
import com.arzhiva.presentation.designsystem.ArzhivaGlassDialog
import com.arzhiva.presentation.designsystem.ArzhivaGlassSurface
import com.arzhiva.presentation.designsystem.ArzhivaGlassTextField
import com.arzhiva.presentation.designsystem.ArzhivaGlassVariant
import com.arzhiva.presentation.designsystem.ArzhivaInlineBanner
import com.arzhiva.presentation.designsystem.ArzhivaPrimaryButton
import com.arzhiva.presentation.designsystem.ArzhivaSecondaryButton
import com.arzhiva.presentation.designsystem.ArzhivaSpacing
import com.arzhiva.presentation.designsystem.ArzhivaTone
import com.arzhiva.presentation.permissions.AppPermission
import com.arzhiva.presentation.platform.qr.LanDiscoveryLockEffect
import com.arzhiva.presentation.platform.picker.LocalImagePicker
import com.arzhiva.presentation.platform.qr.LocalQrScanner
import com.arzhiva.presentation.platform.picker.PickResult
import com.arzhiva.presentation.platform.qr.QrScanResult
import com.arzhiva.presentation.platform.qr.decodeQrFromImagePath
import com.arzhiva.presentation.platform.system.LocalPermissionRequester
import com.arzhiva.presentation.platform.system.LocalPlatformCapabilities
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.koin.compose.viewmodel.koinViewModel

enum class SyncDialogRole { SEND, RECEIVE }

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ShareDevicePairingDialog(
    onDismiss: () -> Unit,
    onImported: (DevicePairingImportResult) -> Unit = {},
    onOpenSignIn: (() -> Unit)? = null,
    initialRole: SyncDialogRole = SyncDialogRole.SEND,
    initialSyncCode: String? = null,
    viewModel: DevicePairingViewModel = koinViewModel()
) {
    val palette = LocalArzhivaPalette.current
    val session by viewModel.hostSession.collectAsStateWithLifecycle()
    val receiveSession by viewModel.receiveSession.collectAsStateWithLifecycle()
    val incomingImported by viewModel.incomingImported.collectAsStateWithLifecycle()
    val discovered by viewModel.discoveredHosts.collectAsStateWithLifecycle()
    val scanning by viewModel.scanning.collectAsStateWithLifecycle()
    val syncedDevices by viewModel.syncedDevices.collectAsStateWithLifecycle()
    val working by viewModel.working.collectAsStateWithLifecycle()
    val error by viewModel.error.collectAsStateWithLifecycle()
    val pushSuccess by viewModel.pushSuccess.collectAsStateWithLifecycle()
    val clipboard = LocalClipboardManager.current
    val qrScanner = LocalQrScanner.current
    val capabilities = LocalPlatformCapabilities.current
    val permissionRequester = LocalPermissionRequester.current

    var role by remember {
        mutableStateOf(
            if (!initialSyncCode.isNullOrBlank()) SyncDialogRole.RECEIVE else initialRole
        )
    }
    var userPickedRole by remember { mutableStateOf(!initialSyncCode.isNullOrBlank()) }
    var includeKey by remember { mutableStateOf(true) }
    var copiedNotice by remember { mutableStateOf<String?>(null) }
    var importedResult by remember { mutableStateOf<DevicePairingImportResult?>(null) }

    val receiveState = rememberReceivePairingState(
        viewModel = viewModel,
        initialSyncCode = initialSyncCode,
        active = role == SyncDialogRole.RECEIVE && importedResult == null,
        onImported = { result ->
            importedResult = result
            onImported(result)
        }
    )

    LanDiscoveryLockEffect(
        active = when {
            importedResult != null -> false
            role == SyncDialogRole.SEND -> session.active || scanning
            else -> receiveSession.active || (scanning && receiveState.mode == PairMode.NEARBY_WIFI)
        }
    )

    LaunchedEffect(role, includeKey, importedResult) {
        if (importedResult == null) {
            if (role == SyncDialogRole.SEND) {
                viewModel.stopReceivingSession()
                viewModel.startHosting(includeEncryptionKey = includeKey)
                if (capabilities.requiresPermissions) {
                    permissionRequester.request(listOf(AppPermission.LOCAL_NETWORK)) {
                        viewModel.scanNearby()
                    }
                } else {
                    viewModel.scanNearby()
                }
            } else {
                viewModel.stopHosting()
                viewModel.startReceivingSession()
            }
        }
    }
    LaunchedEffect(incomingImported) {
        val incoming = incomingImported
        if (incoming != null && importedResult == null) {
            importedResult = incoming
            onImported(incoming)
        }
    }
    DisposableEffect(role) {
        onDispose {
            if (role == SyncDialogRole.SEND) {
                viewModel.stopHosting()
            } else {
                viewModel.stopReceivingSession()
            }
        }
    }
    // If this device has not configured Telegram API keys yet, automatically open Scan / Receive
    // so new phones/desktops land straight on QR scanner instead of a host error.
    LaunchedEffect(role, userPickedRole, working, session.active, error) {
        if (role == SyncDialogRole.SEND &&
            !userPickedRole &&
            !working &&
            !session.active &&
            importedResult == null &&
            error?.contains("Sign in with your Telegram API keys", ignoreCase = true) == true
        ) {
            role = SyncDialogRole.RECEIVE
            viewModel.clearError()
        }
    }

    val confirmed = importedResult
    val subtitleText = when {
        confirmed != null -> "Account settings imported from ${confirmed.sourceDeviceName}."
        role == SyncDialogRole.SEND ->
            "Show this QR to your other device, or scan a waiting device's QR to send."
        !qrScanner.supportsCameraScan ->
            "Let your Phone scan this QR code, or connect over Wi-Fi / Sync Code."
        else ->
            "Scan the QR code shown on your other device, join Wi-Fi, or paste a sync code."
    }

    ArzhivaGlassDialog(
        onDismissRequest = onDismiss,
        title = "Sync Phone / Desktop",
        subtitle = subtitleText,
        maxWidth = 500.dp,
        actions = {
            if (confirmed != null) {
                if (onOpenSignIn != null && confirmed.requiresTelegramSignIn) {
                    ArzhivaSecondaryButton(
                        text = "Done",
                        onClick = onDismiss
                    )
                    Spacer(Modifier.width(10.dp))
                    ArzhivaPrimaryButton(
                        text = "Continue Sign-in",
                        onClick = {
                            onDismiss()
                            onOpenSignIn()
                        }
                    )
                } else {
                    ArzhivaPrimaryButton(
                        text = "Done",
                        onClick = onDismiss
                    )
                }
            } else if (role == SyncDialogRole.SEND) {
                ArzhivaPrimaryButton(
                    text = "Done",
                    onClick = onDismiss
                )
            } else {
                ArzhivaSecondaryButton(
                    text = "Cancel",
                    onClick = onDismiss
                )
                Spacer(Modifier.width(10.dp))
                ArzhivaPrimaryButton(
                    text = "Connect & Import",
                    enabled = receiveState.canSubmit,
                    loading = working,
                    onClick = receiveState.submit
                )
            }
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 520.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (confirmed != null) {
                ImportedPairingSummary(result = confirmed)
            } else {
                SyncedDevicesStatusCard(
                    syncedDevices = syncedDevices,
                    onForget = viewModel::forgetSyncedDevice
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ArzhivaFilterChip(
                        label = "Show QR & PIN",
                        icon = Icons.Filled.Lock,
                        selected = role == SyncDialogRole.SEND,
                        onClick = {
                            userPickedRole = true
                            viewModel.stopReceivingSession()
                            role = SyncDialogRole.SEND
                            viewModel.clearError()
                            viewModel.clearPushSuccess()
                        },
                        modifier = Modifier.weight(1f)
                    )
                    ArzhivaFilterChip(
                        label = "Scan / Receive",
                        icon = Icons.Filled.QrCodeScanner,
                        selected = role == SyncDialogRole.RECEIVE,
                        onClick = {
                            userPickedRole = true
                            viewModel.stopHosting()
                            role = SyncDialogRole.RECEIVE
                            viewModel.clearError()
                            viewModel.clearPushSuccess()
                        },
                        modifier = Modifier.weight(1f)
                    )
                }

                if (role == SyncDialogRole.SEND) {
                    SendPairingBody(
                        session = session,
                        discovered = discovered,
                        scanning = scanning,
                        working = working,
                        supportsCameraScan = qrScanner.supportsCameraScan,
                        error = error,
                        pushSuccess = pushSuccess,
                        includeKey = includeKey,
                        copiedNotice = copiedNotice,
                        onIncludeKeyChange = { includeKey = it },
                        onCopyText = { value, notice ->
                            clipboard.setText(AnnotatedString(value))
                            copiedNotice = notice
                        },
                        onRefresh = { viewModel.startHosting(includeEncryptionKey = includeKey) },
                        onRescan = viewModel::scanNearby,
                        onScanReceiverQr = {
                            viewModel.clearError()
                            viewModel.clearPushSuccess()
                            qrScanner.scan { result ->
                                when (result) {
                                    is QrScanResult.Scanned -> {
                                        val raw = result.value
                                        when {
                                            DevicePairingCodec.parsePushQrUri(raw) != null ->
                                                viewModel.pushToQrUri(raw, includeEncryptionKey = includeKey)
                                            DevicePairingCodec.looksLikePairingPayload(
                                                DevicePairingCodec.extractToken(raw)
                                            ) -> viewModel.setError(
                                                "That QR is sharing an account. Switch to Scan / Receive to import it."
                                            )
                                            else -> viewModel.setError("Scanned QR is not an ARZHIVA pairing code.")
                                        }
                                    }
                                    is QrScanResult.Error -> viewModel.setError(result.message)
                                    QrScanResult.Canceled -> Unit
                                }
                            }
                        },
                        onPushToReceiver = { host, pin ->
                            viewModel.pushToReceiver(
                                endpointInput = host.address,
                                portOverride = host.port,
                                pin = pin,
                                includeEncryptionKey = includeKey
                            )
                        },
                        onSwitchToReceive = {
                            userPickedRole = true
                            viewModel.stopHosting()
                            role = SyncDialogRole.RECEIVE
                            viewModel.clearError()
                            viewModel.clearPushSuccess()
                        }
                    )
                } else {
                    ReceivePairingBody(
                        state = receiveState,
                        receiveSession = receiveSession,
                        discovered = discovered,
                        scanning = scanning,
                        working = working,
                        error = error,
                        copiedNotice = copiedNotice,
                        onCopyText = { value, notice ->
                            clipboard.setText(AnnotatedString(value))
                            copiedNotice = notice
                        },
                        onRescan = viewModel::scanNearby,
                        onClearError = viewModel::clearError
                    )
                }
            }
        }
    }
}

@Composable
private fun SyncedDevicesStatusCard(
    syncedDevices: List<SyncedDeviceRecord>,
    onForget: (String) -> Unit
) {
    val palette = LocalArzhivaPalette.current
    if (syncedDevices.isEmpty()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(ArzhivaSpacing.RadiusControl))
                .background(palette.surfaceElevated)
                .border(1.dp, palette.borderHairline, RoundedCornerShape(ArzhivaSpacing.RadiusControl))
                .padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.Wifi,
                contentDescription = null,
                tint = palette.inkTertiary,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = "Not synced with another device yet",
                style = MaterialTheme.typography.bodySmall,
                color = palette.inkSecondary
            )
        }
        return
    }

    val headline = if (syncedDevices.size == 1) {
        "Synced with ${syncedDevices.first().deviceName}"
    } else {
        "Synced with ${syncedDevices.size} devices"
    }

    ArzhivaGlassSurface(
        variant = ArzhivaGlassVariant.TINTED,
        shape = RoundedCornerShape(ArzhivaSpacing.RadiusCard),
        accentBorder = true,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.CheckCircle,
                    contentDescription = null,
                    tint = palette.accentPrimary,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = headline,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.inkPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                ArzhivaBadgeChip(text = "Synced", tone = ArzhivaTone.TEAL)
            }
            syncedDevices.forEach { device ->
                val directionLabel = when (device.direction.uppercase()) {
                    "SENT" -> "Sent"
                    "RECEIVED" -> "Received"
                    else -> "Paired"
                }
                val meta = buildString {
                    append(directionLabel)
                    append(" · ")
                    append(formatRelativeSyncTime(device.syncedAtEpochMs))
                    if (device.encryptionKeySynced) {
                        append(" · Vault key synced")
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(palette.surfaceElevated.copy(alpha = 0.7f))
                        .padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = device.deviceName,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            color = palette.inkPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = meta,
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.inkSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(
                        onClick = { onForget(device.deviceName) },
                        modifier = Modifier.size(28.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Remove synced device",
                            tint = palette.inkTertiary,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
            }
        }
    }
}

private fun formatRelativeSyncTime(epochMs: Long): String {
    if (epochMs <= 0L) return "Recently"
    val diffSec = ((System.currentTimeMillis() - epochMs) / 1000L).coerceAtLeast(0L)
    return when {
        diffSec < 60L -> "Just now"
        diffSec < 3_600L -> "${diffSec / 60L}m ago"
        diffSec < 86_400L -> "${diffSec / 3_600L}h ago"
        else -> "${diffSec / 86_400L}d ago"
    }
}

@Composable
private fun ImportedPairingSummary(result: DevicePairingImportResult) {
    val palette = LocalArzhivaPalette.current
    ArzhivaGlassSurface(
        variant = ArzhivaGlassVariant.TINTED,
        shape = RoundedCornerShape(ArzhivaSpacing.RadiusCard),
        accentBorder = true,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    Icons.Filled.CheckCircle,
                    contentDescription = null,
                    tint = palette.accentPrimary,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = "Synced with ${result.sourceDeviceName}",
                    style = MaterialTheme.typography.titleSmall,
                    color = palette.inkPrimary
                )
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ArzhivaBadgeChip(text = "API Keys Saved", tone = ArzhivaTone.TEAL)
                if (result.importedEncryptionKey) {
                    ArzhivaBadgeChip(text = "Encryption Key Imported", tone = ArzhivaTone.TEAL)
                }
                if (result.syncedVaultChatId != null) {
                    ArzhivaBadgeChip(text = "Vault Synced", tone = ArzhivaTone.AMBER)
                }
            }
            Text(
                text = "Your settings and vault encryption key are now synced on this device. Finish Telegram login whenever you're ready to browse Telegram storage.",
                style = MaterialTheme.typography.bodySmall,
                color = palette.inkSecondary
            )
        }
    }
}


@Composable
fun ReceiveDevicePairingDialog(
    onImported: (DevicePairingImportResult) -> Unit,
    onDismiss: () -> Unit,
    initialSyncCode: String? = null,
    viewModel: DevicePairingViewModel = koinViewModel()
) {
    val receiveSession by viewModel.receiveSession.collectAsStateWithLifecycle()
    val incomingImported by viewModel.incomingImported.collectAsStateWithLifecycle()
    val discovered by viewModel.discoveredHosts.collectAsStateWithLifecycle()
    val scanning by viewModel.scanning.collectAsStateWithLifecycle()
    val syncedDevices by viewModel.syncedDevices.collectAsStateWithLifecycle()
    val working by viewModel.working.collectAsStateWithLifecycle()
    val error by viewModel.error.collectAsStateWithLifecycle()
    val clipboard = LocalClipboardManager.current
    var copiedNotice by remember { mutableStateOf<String?>(null) }
    var handledIncoming by remember { mutableStateOf<DevicePairingImportResult?>(null) }

    val state = rememberReceivePairingState(
        viewModel = viewModel,
        initialSyncCode = initialSyncCode,
        active = true,
        onImported = onImported
    )

    LaunchedEffect(Unit) {
        viewModel.startReceivingSession()
    }
    LaunchedEffect(incomingImported) {
        val incoming = incomingImported
        if (incoming != null && incoming != handledIncoming) {
            handledIncoming = incoming
            onImported(incoming)
        }
    }
    DisposableEffect(Unit) {
        onDispose {
            viewModel.stopReceivingSession()
        }
    }

    LanDiscoveryLockEffect(active = receiveSession.active || (scanning && state.mode == PairMode.NEARBY_WIFI))

    ArzhivaGlassDialog(
        onDismissRequest = onDismiss,
        title = "Sync from Another Device",
        subtitle = "Scan QR, join nearby Wi-Fi, or paste an ARZ1 pairing token.",
        maxWidth = 500.dp,
        actions = {
            ArzhivaSecondaryButton(
                text = "Cancel",
                onClick = onDismiss
            )
            Spacer(Modifier.width(10.dp))
            ArzhivaPrimaryButton(
                text = "Connect & Import",
                enabled = state.canSubmit,
                loading = working,
                onClick = state.submit
            )
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 500.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            ReceivePairingBody(
                state = state,
                receiveSession = receiveSession,
                discovered = discovered,
                scanning = scanning,
                working = working,
                error = error,
                copiedNotice = copiedNotice,
                onCopyText = { value, notice ->
                    clipboard.setText(AnnotatedString(value))
                    copiedNotice = notice
                },
                onRescan = viewModel::scanNearby,
                onClearError = viewModel::clearError
            )
        }
    }
}
