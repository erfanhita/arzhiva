package com.drdisagree.teledrive.presentation.pairing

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
import com.drdisagree.teledrive.presentation.designsystem.icons.ArzhivaIcons as Icons
import com.drdisagree.teledrive.presentation.designsystem.icons.filled.CheckCircle
import com.drdisagree.teledrive.presentation.designsystem.icons.filled.ContentCopy
import com.drdisagree.teledrive.presentation.designsystem.icons.filled.ContentPaste
import com.drdisagree.teledrive.presentation.designsystem.icons.filled.Lock
import com.drdisagree.teledrive.presentation.designsystem.icons.filled.PhotoLibrary
import com.drdisagree.teledrive.presentation.designsystem.icons.filled.QrCodeScanner
import com.drdisagree.teledrive.presentation.designsystem.icons.filled.Refresh
import com.drdisagree.teledrive.presentation.designsystem.icons.filled.Warning
import com.drdisagree.teledrive.presentation.designsystem.icons.filled.Wifi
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
import com.drdisagree.teledrive.core.pairing.DevicePairingCodec
import com.drdisagree.teledrive.domain.pairing.DevicePairingImportResult
import com.drdisagree.teledrive.domain.pairing.DiscoveredPairingHost
import com.drdisagree.teledrive.presentation.components.qr.QrCode
import com.drdisagree.teledrive.presentation.designsystem.LocalArzhivaPalette
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaBadgeChip
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaFilterChip
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaGlassDialog
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaGlassSurface
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaGlassTextField
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaGlassVariant
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaInlineBanner
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaPrimaryButton
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaSecondaryButton
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaSpacing
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaTone
import com.drdisagree.teledrive.presentation.platform.qr.LanDiscoveryLockEffect
import com.drdisagree.teledrive.presentation.platform.picker.LocalImagePicker
import com.drdisagree.teledrive.presentation.platform.qr.LocalQrScanner
import com.drdisagree.teledrive.presentation.platform.picker.PickResult
import com.drdisagree.teledrive.presentation.platform.qr.QrScanResult
import com.drdisagree.teledrive.presentation.platform.qr.decodeQrFromImagePath
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.koin.compose.viewmodel.koinViewModel

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ShareDevicePairingDialog(
    onDismiss: () -> Unit,
    viewModel: DevicePairingViewModel = koinViewModel()
) {
    val palette = LocalArzhivaPalette.current
    val session by viewModel.hostSession.collectAsStateWithLifecycle()
    val working by viewModel.working.collectAsStateWithLifecycle()
    val error by viewModel.error.collectAsStateWithLifecycle()
    val clipboard = LocalClipboardManager.current
    var includeKey by remember { mutableStateOf(true) }
    var copiedNotice by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(includeKey) {
        viewModel.startHosting(includeEncryptionKey = includeKey)
    }
    DisposableEffect(Unit) {
        onDispose { viewModel.stopHosting() }
    }

    ArzhivaGlassDialog(
        onDismissRequest = onDismiss,
        title = "Sync Phone / Desktop",
        subtitle = "Transfer Telegram API credentials, Vault ID & optional encryption key securely.",
        maxWidth = 500.dp,
        actions = {
            ArzhivaPrimaryButton(
                text = "Done",
                onClick = onDismiss
            )
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 520.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (working && !session.active) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CircularProgressIndicator(
                        color = palette.accentPrimary,
                        strokeWidth = 2.5.dp,
                        modifier = Modifier.size(20.dp)
                    )
                    Text("Preparing encrypted sync session…", color = palette.inkSecondary)
                }
            } else if (session.active) {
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
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "6-DIGIT PAIRING PIN",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.inkSecondary
                        )
                        Text(
                            text = session.pin.chunked(3).joinToString(" "),
                            style = MaterialTheme.typography.headlineMedium.copy(
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 2.sp,
                                fontFeatureSettings = "tnum"
                            ),
                            color = palette.accentPrimary
                        )
                        if (session.endpoints.isNotEmpty()) {
                            session.endpoints.forEach { ep ->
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
                                        onClick = {
                                            clipboard.setText(AnnotatedString(ep))
                                            copiedNotice = "Copied $ep"
                                        },
                                        modifier = Modifier.size(24.dp)
                                    ) {
                                        Icon(
                                            Icons.Filled.ContentCopy,
                                            contentDescription = "Copy IP",
                                            tint = palette.accentPrimary,
                                            modifier = Modifier.size(13.dp)
                                        )
                                    }
                                }
                            }
                        }
                        if (session.pairedCount > 0) {
                            ArzhivaBadgeChip(
                                text = "Paired with ${session.lastPairedDevice ?: "device"}",
                                tone = ArzhivaTone.TEAL
                            )
                        }
                    }
                }

                if (session.vpnDetected) {
                    ArzhivaInlineBanner(
                        title = "VPN detected",
                        subtitle = "Direct Wi-Fi pairing may be blocked by VPN/firewall. Scanning the QR code below always works offline.",
                        icon = Icons.Filled.Warning,
                        tone = ArzhivaTone.AMBER
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(ArzhivaSpacing.RadiusControl))
                        .background(palette.surfaceElevated)
                        .border(1.dp, palette.borderHairline, RoundedCornerShape(ArzhivaSpacing.RadiusControl))
                        .clickable(role = Role.Checkbox) { includeKey = !includeKey }
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(checked = includeKey, onCheckedChange = { includeKey = it })
                    Spacer(Modifier.width(6.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Include vault encryption key",
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.inkPrimary
                        )
                        Text(
                            text = "Protected by the 6-digit PIN so encrypted files unlock automatically.",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.inkSecondary
                        )
                    }
                }

                val qrContent = session.qrUri.ifBlank { session.offlineToken }
                if (qrContent.isNotBlank()) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterHorizontally)
                            .clip(RoundedCornerShape(18.dp))
                            .background(Color.White)
                            .border(2.dp, palette.accentPrimary.copy(alpha = 0.45f), RoundedCornerShape(18.dp))
                            .padding(10.dp)
                    ) {
                        QrCode(
                            content = qrContent,
                            contentDescription = "Encrypted Arzhiva pairing QR code",
                            modifier = Modifier.size(216.dp)
                        )
                    }
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ArzhivaSecondaryButton(
                            text = copiedNotice ?: "Copy Sync Code",
                            icon = Icons.Filled.ContentCopy,
                            tone = ArzhivaTone.TEAL,
                            onClick = {
                                clipboard.setText(AnnotatedString(session.offlineToken))
                                copiedNotice = "Sync code copied"
                            }
                        )
                        ArzhivaSecondaryButton(
                            text = "New PIN",
                            icon = Icons.Filled.Refresh,
                            onClick = { viewModel.startHosting(includeEncryptionKey = includeKey) }
                        )
                    }
                }
            }

            error?.let { err ->
                Text(err, style = MaterialTheme.typography.bodySmall, color = palette.statusDanger)
            }
        }
    }
}

private enum class PairMode { SCAN_QR, NEARBY_WIFI, SYNC_CODE }

@Composable
fun ReceiveDevicePairingDialog(
    onImported: (DevicePairingImportResult) -> Unit,
    onDismiss: () -> Unit,
    initialSyncCode: String? = null,
    viewModel: DevicePairingViewModel = koinViewModel()
) {
    val palette = LocalArzhivaPalette.current
    val qrScanner = LocalQrScanner.current
    val imagePicker = LocalImagePicker.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()

    val discovered by viewModel.discoveredHosts.collectAsStateWithLifecycle()
    val scanning by viewModel.scanning.collectAsStateWithLifecycle()
    val working by viewModel.working.collectAsStateWithLifecycle()
    val error by viewModel.error.collectAsStateWithLifecycle()

    val initialToken = remember(initialSyncCode) {
        initialSyncCode?.let(DevicePairingCodec::extractToken).orEmpty()
    }
    var mode by remember {
        mutableStateOf(
            when {
                initialToken.isNotBlank() -> PairMode.SCAN_QR
                qrScanner.supportsCameraScan -> PairMode.SCAN_QR
                else -> PairMode.NEARBY_WIFI
            }
        )
    }
    var selectedHost by remember { mutableStateOf<DiscoveredPairingHost?>(null) }
    var manualHostPort by remember { mutableStateOf("") }
    var syncToken by remember(initialToken) { mutableStateOf(initialToken) }
    var pin by remember { mutableStateOf("") }

    LanDiscoveryLockEffect(active = scanning && mode == PairMode.NEARBY_WIFI)

    LaunchedEffect(Unit) {
        viewModel.scanNearby()
    }
    LaunchedEffect(discovered) {
        if (selectedHost == null && discovered.isNotEmpty()) {
            selectedHost = discovered.first()
        }
    }

    val handleScannedValue: (String) -> Unit = { raw ->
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

    val launchCameraScan: () -> Unit = {
        viewModel.clearError()
        qrScanner.scan { result ->
            when (result) {
                is QrScanResult.Scanned -> handleScannedValue(result.value)
                is QrScanResult.Error -> viewModel.setError(result.message)
                QrScanResult.Canceled -> Unit
            }
        }
    }

    val launchImageQrPick: () -> Unit = {
        viewModel.clearError()
        imagePicker.pick { result ->
            if (result is PickResult.Picked) {
                scope.launch {
                    val decoded = withContext(Dispatchers.IO) {
                        decodeQrFromImagePath(result.path)
                    }
                    if (!decoded.isNullOrBlank()) {
                        handleScannedValue(decoded)
                    } else {
                        viewModel.setError("Could not find a QR code inside that image.")
                    }
                }
            }
        }
    }

    val tokenReady = DevicePairingCodec.looksLikePairingPayload(syncToken)
    val useTokenImport = mode == PairMode.SCAN_QR || mode == PairMode.SYNC_CODE
    val canSubmit = !working && pin.length == 6 && (
        (useTokenImport && DevicePairingCodec.looksLikePairingPayload(syncToken)) ||
            (mode == PairMode.NEARBY_WIFI && (selectedHost != null || manualHostPort.isNotBlank()))
        )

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
                enabled = canSubmit,
                loading = working,
                onClick = {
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
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                ArzhivaFilterChip(
                    label = "Scan QR",
                    icon = Icons.Filled.QrCodeScanner,
                    selected = mode == PairMode.SCAN_QR,
                    onClick = {
                        mode = PairMode.SCAN_QR
                        viewModel.clearError()
                    },
                    modifier = Modifier.weight(1f)
                )
                ArzhivaFilterChip(
                    label = "Wi-Fi",
                    icon = Icons.Filled.Wifi,
                    selected = mode == PairMode.NEARBY_WIFI,
                    onClick = {
                        mode = PairMode.NEARBY_WIFI
                        viewModel.clearError()
                    },
                    modifier = Modifier.weight(1f)
                )
                ArzhivaFilterChip(
                    label = "Code",
                    icon = Icons.Filled.Lock,
                    selected = mode == PairMode.SYNC_CODE,
                    onClick = {
                        mode = PairMode.SYNC_CODE
                        viewModel.clearError()
                    },
                    modifier = Modifier.weight(1f)
                )
            }

            when (mode) {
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
                                if (qrScanner.supportsCameraScan) {
                                    ArzhivaSecondaryButton(
                                        text = if (tokenReady) "Rescan" else "Scan QR",
                                        icon = Icons.Filled.QrCodeScanner,
                                        enabled = !working,
                                        tone = ArzhivaTone.TEAL,
                                        onClick = launchCameraScan,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                ArzhivaSecondaryButton(
                                    text = "QR Image",
                                    icon = Icons.Filled.PhotoLibrary,
                                    enabled = !working,
                                    onClick = launchImageQrPick,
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
                        TextButton(onClick = viewModel::scanNearby, enabled = !scanning && !working) {
                            Text("Rescan", color = palette.accentPrimary)
                        }
                    }

                    if (discovered.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            discovered.forEach { host ->
                                val picked = selectedHost == host
                                ArzhivaGlassSurface(
                                    variant = if (picked) ArzhivaGlassVariant.TINTED else ArzhivaGlassVariant.ELEVATED,
                                    accentBorder = picked,
                                    onClick = { selectedHost = host },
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
                            text = "No device answered on Wi-Fi (a VPN or firewall may block local traffic). Enter IP:Port below or switch to 'Scan QR'.",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.inkTertiary
                        )
                        ArzhivaGlassTextField(
                            value = manualHostPort,
                            onValueChange = { manualHostPort = it },
                            placeholder = "192.168.100.15:45822",
                            label = "IP:Port",
                            forceLtrInput = true
                        )
                    }
                }

                PairMode.SYNC_CODE -> {
                    ArzhivaGlassTextField(
                        value = syncToken,
                        onValueChange = { syncToken = it },
                        placeholder = "ARZ1:...",
                        label = "Sync Code",
                        singleLine = false,
                        maxLines = 3,
                        forceLtrInput = true,
                        trailing = {
                            IconButton(
                                onClick = {
                                    clipboard.getText()?.text?.let {
                                        syncToken = DevicePairingCodec.extractToken(it)
                                    }
                                },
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
                value = pin,
                onValueChange = { input -> pin = input.filter(Char::isDigit).take(6) },
                placeholder = "123456",
                label = "6-digit Pairing PIN",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                forceLtrInput = true
            )

            error?.let { err ->
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(err, style = MaterialTheme.typography.bodySmall, color = palette.statusDanger)
                    if (mode == PairMode.NEARBY_WIFI) {
                        TextButton(
                            onClick = {
                                mode = PairMode.SCAN_QR
                                viewModel.clearError()
                            },
                            contentPadding = PaddingValues(0.dp)
                        ) {
                            Text("Switch to Scan QR (recommended with VPN)", color = palette.accentPrimary)
                        }
                    }
                }
            }
        }
    }
}
