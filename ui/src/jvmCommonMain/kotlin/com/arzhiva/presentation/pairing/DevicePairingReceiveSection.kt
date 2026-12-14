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

internal enum class PairMode { SCAN_QR, NEARBY_WIFI, SYNC_CODE }

internal class ReceivePairingFormState(
    initialMode: PairMode,
    initialToken: String,
    val supportsCameraScan: Boolean,
    private val viewModel: DevicePairingViewModel,
    private val onImported: (DevicePairingImportResult) -> Unit,
    val launchCameraScan: () -> Unit,
    val launchImageQrPick: () -> Unit,
    val pasteSyncCode: () -> Unit
) {
    var mode by mutableStateOf(initialMode)
    var selectedHost by mutableStateOf<DiscoveredPairingHost?>(null)
    var manualHostPort by mutableStateOf("")
    var syncToken by mutableStateOf(initialToken)
    var pin by mutableStateOf("")

    val tokenReady: Boolean
        get() = DevicePairingCodec.looksLikePairingPayload(syncToken)

    val useTokenImport: Boolean
        get() = mode == PairMode.SCAN_QR || mode == PairMode.SYNC_CODE

    fun canSubmitNow(working: Boolean): Boolean =
        !working && pin.length == 6 && (
            (useTokenImport && tokenReady) ||
                (mode == PairMode.NEARBY_WIFI && (selectedHost != null || manualHostPort.isNotBlank()))
            )

    var canSubmit: Boolean = false
        internal set

    val submit: () -> Unit = {
        if (useTokenImport) {
            viewModel.importToken(syncToken, pin, onImported)
        } else {
            val host = selectedHost
            if (host != null) {
                viewModel.connectLan(host.address, host.port, pin, onImported)
            } else {
                viewModel.connectLan(manualHostPort, null, pin, onImported)
            }
        }
    }

    fun handleScannedValue(raw: String) {
        if (DevicePairingCodec.parsePushQrUri(raw) != null) {
            viewModel.setError(
                "That QR is waiting to receive an account. Open 'Show QR & PIN' on your signed-in device and tap 'Scan Other Device QR'."
            )
            return
        }
        val token = DevicePairingCodec.extractToken(raw)
        if (DevicePairingCodec.looksLikePairingPayload(token)) {
            syncToken = token
            viewModel.clearError()
            if (pin.length == 6) {
                viewModel.importToken(token, pin, onImported)
            }
        } else {
            viewModel.setError("Scanned QR is not a ARZHIVA sync code.")
        }
    }
}

@Composable
internal fun rememberReceivePairingState(
    viewModel: DevicePairingViewModel,
    initialSyncCode: String?,
    active: Boolean,
    onImported: (DevicePairingImportResult) -> Unit
): ReceivePairingFormState {
    val qrScanner = LocalQrScanner.current
    val imagePicker = LocalImagePicker.current
    val clipboard = LocalClipboardManager.current
    val capabilities = LocalPlatformCapabilities.current
    val permissionRequester = LocalPermissionRequester.current
    val scope = rememberCoroutineScope()
    val working by viewModel.working.collectAsStateWithLifecycle()
    val discovered by viewModel.discoveredHosts.collectAsStateWithLifecycle()

    val initialToken = remember(initialSyncCode) {
        initialSyncCode?.let(DevicePairingCodec::extractToken).orEmpty()
    }
    val initialMode = remember(initialToken, qrScanner.supportsCameraScan) {
        when {
            initialToken.isNotBlank() -> PairMode.SCAN_QR
            qrScanner.supportsCameraScan -> PairMode.SCAN_QR
            else -> PairMode.NEARBY_WIFI
        }
    }

    lateinit var stateRef: ReceivePairingFormState
    val formState = remember(viewModel) {
        ReceivePairingFormState(
            initialMode = initialMode,
            initialToken = initialToken,
            supportsCameraScan = qrScanner.supportsCameraScan,
            viewModel = viewModel,
            onImported = onImported,
            launchCameraScan = {
                viewModel.clearError()
                qrScanner.scan { result ->
                    when (result) {
                        is QrScanResult.Scanned -> stateRef.handleScannedValue(result.value)
                        is QrScanResult.Error -> viewModel.setError(result.message)
                        QrScanResult.Canceled -> Unit
                    }
                }
            },
            launchImageQrPick = {
                viewModel.clearError()
                imagePicker.pick { result ->
                    if (result is PickResult.Picked) {
                        scope.launch {
                            val decoded = withContext(Dispatchers.IO) {
                                decodeQrFromImagePath(result.path)
                            }
                            if (!decoded.isNullOrBlank()) {
                                stateRef.handleScannedValue(decoded)
                            } else {
                                viewModel.setError("Could not find a QR code inside that image.")
                            }
                        }
                    }
                }
            },
            pasteSyncCode = {
                clipboard.getText()?.text?.let {
                    stateRef.syncToken = DevicePairingCodec.extractToken(it)
                }
            }
        )
    }
    stateRef = formState
    formState.canSubmit = formState.canSubmitNow(working)

    LaunchedEffect(initialToken) {
        if (initialToken.isNotBlank()) {
            formState.syncToken = initialToken
            formState.mode = PairMode.SCAN_QR
        }
    }
    LaunchedEffect(active, formState.mode) {
        if (active && formState.mode == PairMode.NEARBY_WIFI) {
            if (capabilities.requiresPermissions) {
                permissionRequester.request(listOf(AppPermission.LOCAL_NETWORK)) {
                    viewModel.scanNearby()
                }
            } else {
                viewModel.scanNearby()
            }
        } else if (active) {
            viewModel.scanNearby()
        }
    }
    LaunchedEffect(discovered) {
        val senders = discovered.filter { !it.isReceiver }
        if (formState.selectedHost == null && senders.isNotEmpty()) {
            formState.selectedHost = senders.first()
        }
    }
    return formState
}

@Composable
internal fun ReceivePairingBody(
    state: ReceivePairingFormState,
    receiveSession: DevicePairingReceiveSession,
    discovered: List<DiscoveredPairingHost>,
    scanning: Boolean,
    working: Boolean,
    error: String?,
    copiedNotice: String?,
    onCopyText: (String, String) -> Unit,
    onRescan: () -> Unit,
    onClearError: () -> Unit
) {
    val palette = LocalArzhivaPalette.current
    val tokenReady = state.tokenReady
    val senders = remember(discovered) { discovered.filter { !it.isReceiver } }

    if (receiveSession.active && !tokenReady && (!state.supportsCameraScan || state.mode == PairMode.NEARBY_WIFI)) {
        ArzhivaGlassSurface(
            variant = ArzhivaGlassVariant.TINTED,
            shape = RoundedCornerShape(ArzhivaSpacing.RadiusCard),
            accentBorder = true,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "LET YOUR OTHER DEVICE SCAN THIS QR",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.inkSecondary
                )
                Text(
                    text = receiveSession.pin.chunked(3).joinToString(" "),
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 2.sp,
                        fontFeatureSettings = "tnum"
                    ),
                    color = palette.accentPrimary
                )
                if (receiveSession.qrUri.isNotBlank()) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(18.dp))
                            .background(Color.White)
                            .border(2.dp, palette.accentPrimary.copy(alpha = 0.45f), RoundedCornerShape(18.dp))
                            .padding(10.dp)
                    ) {
                        QrCode(
                            content = receiveSession.qrUri,
                            contentDescription = "Arzhiva receive pairing QR code",
                            modifier = Modifier.size(204.dp)
                        )
                    }
                }
                receiveSession.endpoints.forEach { ep ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "Wi-Fi · $ep",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFeatureSettings = "tnum"
                            ),
                            color = palette.inkSecondary
                        )
                        IconButton(
                            onClick = { onCopyText(ep, "Copied $ep") },
                            modifier = Modifier.size(24.dp)
                        ) {
                            Icon(
                                Icons.Filled.ContentCopy,
                                contentDescription = "Copy Receiver IP",
                                tint = palette.accentPrimary,
                                modifier = Modifier.size(13.dp)
                            )
                        }
                    }
                }
                if (copiedNotice != null) {
                    Text(
                        text = copiedNotice,
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.accentPrimary
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CircularProgressIndicator(
                        color = palette.accentPrimary,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "Waiting for your other device to connect…",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.inkSecondary
                    )
                }
            }
        }
    }

    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        ArzhivaFilterChip(
            label = "Scan QR",
            icon = Icons.Filled.QrCodeScanner,
            selected = state.mode == PairMode.SCAN_QR,
            onClick = {
                state.mode = PairMode.SCAN_QR
                onClearError()
            },
            modifier = Modifier.weight(1f)
        )
        ArzhivaFilterChip(
            label = "Wi-Fi",
            icon = Icons.Filled.Wifi,
            selected = state.mode == PairMode.NEARBY_WIFI,
            onClick = {
                state.mode = PairMode.NEARBY_WIFI
                onClearError()
            },
            modifier = Modifier.weight(1f)
        )
        ArzhivaFilterChip(
            label = "Code",
            icon = Icons.Filled.Lock,
            selected = state.mode == PairMode.SYNC_CODE,
            onClick = {
                state.mode = PairMode.SYNC_CODE
                onClearError()
            },
            modifier = Modifier.weight(1f)
        )
    }

    when (state.mode) {
        PairMode.SCAN_QR -> {
            ArzhivaGlassSurface(
                variant = if (tokenReady) ArzhivaGlassVariant.TINTED else ArzhivaGlassVariant.ELEVATED,
                shape = RoundedCornerShape(ArzhivaSpacing.RadiusCard),
                accentBorder = tokenReady,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = if (tokenReady) {
                            "QR code captured! Enter the 6-digit PIN from your other device and tap Connect."
                        } else {
                            "Point your camera at the QR code inside 'Sync Phone / PC' on your other device. Works offline even with VPN active."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (tokenReady) palette.accentPrimary else palette.inkSecondary
                    )
                    if (tokenReady) {
                        ArzhivaBadgeChip(text = "Encrypted QR Ready", tone = ArzhivaTone.TEAL)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (state.supportsCameraScan) {
                            ArzhivaSecondaryButton(
                                text = if (tokenReady) "Rescan" else "Scan QR",
                                icon = Icons.Filled.QrCodeScanner,
                                enabled = !working,
                                tone = ArzhivaTone.TEAL,
                                onClick = state.launchCameraScan,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        ArzhivaSecondaryButton(
                            text = "QR Image",
                            icon = Icons.Filled.PhotoLibrary,
                            enabled = !working,
                            onClick = state.launchImageQrPick,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        PairMode.NEARBY_WIFI -> {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (scanning) "Searching local Wi-Fi…" else "Nearby ARZHIVA devices",
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.inkSecondary
                )
                TextButton(onClick = onRescan, enabled = !scanning && !working) {
                    Text("Rescan", color = palette.accentPrimary)
                }
            }

            if (senders.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    senders.forEach { host ->
                        val picked = state.selectedHost == host
                        ArzhivaGlassSurface(
                            variant = if (picked) ArzhivaGlassVariant.TINTED else ArzhivaGlassVariant.ELEVATED,
                            accentBorder = picked,
                            onClick = { state.selectedHost = host },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = host.deviceName,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = palette.inkPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${host.address}:${host.port}",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFeatureSettings = "tnum"
                                        ),
                                        color = palette.inkSecondary
                                    )
                                }
                                if (picked) {
                                    Icon(
                                        Icons.Filled.CheckCircle,
                                        contentDescription = null,
                                        tint = palette.accentPrimary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            } else if (!scanning) {
                Text(
                    text = "No device answered on Wi-Fi yet (VPN/firewall or hotspot isolation may block auto-discovery). Enter the Wi-Fi IP:Port shown on the other device below or switch to 'Scan QR'.",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.inkTertiary
                )
                ArzhivaGlassTextField(
                    value = state.manualHostPort,
                    onValueChange = { state.manualHostPort = it },
                    placeholder = "192.168.100.15:45822",
                    label = "IP:Port",
                    forceLtrInput = true
                )
            }
        }

        PairMode.SYNC_CODE -> {
            ArzhivaGlassTextField(
                value = state.syncToken,
                onValueChange = { state.syncToken = it },
                placeholder = "ARZ1:...",
                label = "Sync Code",
                singleLine = false,
                maxLines = 3,
                forceLtrInput = true,
                trailing = {
                    IconButton(
                        onClick = state.pasteSyncCode,
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            Icons.Filled.ContentPaste,
                            contentDescription = "Paste",
                            tint = palette.accentPrimary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            )
        }
    }

    ArzhivaGlassTextField(
        value = state.pin,
        onValueChange = { input -> state.pin = input.filter(Char::isDigit).take(6) },
        placeholder = "123456",
        label = "6-digit Pairing PIN",
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
        forceLtrInput = true
    )

    error?.let { err ->
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(err, style = MaterialTheme.typography.bodySmall, color = palette.statusDanger)
            if (state.mode == PairMode.NEARBY_WIFI) {
                TextButton(
                    onClick = {
                        state.mode = PairMode.SCAN_QR
                        onClearError()
                    },
                    contentPadding = PaddingValues(0.dp)
                ) {
                    Text("Switch to Scan QR (recommended with VPN)", color = palette.accentPrimary)
                }
            }
        }
    }
}

