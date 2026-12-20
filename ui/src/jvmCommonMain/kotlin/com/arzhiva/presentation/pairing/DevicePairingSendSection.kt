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
import androidx.compose.ui.text.style.TextDirection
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
import com.arzhiva.resources.Res
import org.jetbrains.compose.resources.stringResource
import com.arzhiva.resources.pair_6digit_pin_caps
import com.arzhiva.resources.pair_copy_ip
import com.arzhiva.resources.pair_qr_send_cd
import com.arzhiva.resources.pair_include_enc_key
import com.arzhiva.resources.pair_include_enc_key_desc
import com.arzhiva.resources.pair_new_pin
import com.arzhiva.resources.pair_receiver_auto
import com.arzhiva.resources.pair_receiver_pin
import com.arzhiva.resources.pair_restricted_net_desc
import com.arzhiva.resources.pair_restricted_net_title
import com.arzhiva.resources.pair_scan_other_qr
import com.arzhiva.resources.pair_send_account
import com.arzhiva.resources.pair_send_straight

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SendPairingBody(
    session: com.arzhiva.domain.pairing.DevicePairingHostSession,
    discovered: List<DiscoveredPairingHost>,
    scanning: Boolean,
    working: Boolean,
    supportsCameraScan: Boolean,
    error: String?,
    pushSuccess: String?,
    includeKey: Boolean,
    copiedNotice: String?,
    onIncludeKeyChange: (Boolean) -> Unit,
    onCopyText: (String, String) -> Unit,
    onRefresh: () -> Unit,
    onRescan: () -> Unit,
    onScanReceiverQr: () -> Unit,
    onPushToReceiver: (DiscoveredPairingHost, String) -> Unit,
    onSwitchToReceive: () -> Unit
) {
    val palette = LocalArzhivaPalette.current
    val receivers = remember(discovered) { discovered.filter { it.isReceiver } }
    var receiverPin by remember { mutableStateOf("") }
    var selectedReceiver by remember { mutableStateOf<DiscoveredPairingHost?>(null) }

    LaunchedEffect(receivers) {
        if (receivers.isNotEmpty() && selectedReceiver !in receivers) {
            selectedReceiver = receivers.first()
        }
    }

    pushSuccess?.let { sent ->
        ArzhivaInlineBanner(
            title = sent,
            subtitle = stringResource(Res.string.pair_receiver_auto),
            icon = Icons.Filled.CheckCircle,
            tone = ArzhivaTone.TEAL
        )
    }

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
                    text = stringResource(Res.string.pair_6digit_pin_caps),
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.inkSecondary
                )
                Text(
                    text = session.pin.chunked(3).joinToString(" "),
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 2.sp,
                        fontFeatureSettings = "tnum",
                        textDirection = TextDirection.Ltr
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
                                onClick = { onCopyText(ep, "Copied $ep") },
                                modifier = Modifier.size(24.dp)
                            ) {
                                Icon(
                                    Icons.Filled.ContentCopy,
                                    contentDescription = stringResource(Res.string.pair_copy_ip),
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
                title = stringResource(Res.string.pair_restricted_net_title),
                subtitle = stringResource(Res.string.pair_restricted_net_desc),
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
                .clickable(role = Role.Checkbox) { onIncludeKeyChange(!includeKey) }
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Checkbox(checked = includeKey, onCheckedChange = onIncludeKeyChange)
            Spacer(Modifier.width(6.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(Res.string.pair_include_enc_key),
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.inkPrimary
                )
                Text(
                    text = stringResource(Res.string.pair_include_enc_key_desc),
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.inkSecondary
                )
            }
        }

        val qrContent = session.qrUri.ifBlank { session.offlineToken }
        if (qrContent.isNotBlank()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(18.dp))
                        .background(Color.White)
                        .border(2.dp, palette.accentPrimary.copy(alpha = 0.45f), RoundedCornerShape(18.dp))
                        .padding(10.dp)
                ) {
                    QrCode(
                        content = qrContent,
                        contentDescription = stringResource(Res.string.pair_qr_send_cd),
                        modifier = Modifier.size(216.dp)
                    )
                }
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
                    onClick = { onCopyText(session.offlineToken, "Sync code copied") }
                )
                ArzhivaSecondaryButton(
                    text = stringResource(Res.string.pair_new_pin),
                    icon = Icons.Filled.Refresh,
                    onClick = onRefresh
                )
            }
        }

        ArzhivaGlassSurface(
            variant = ArzhivaGlassVariant.ELEVATED,
            shape = RoundedCornerShape(ArzhivaSpacing.RadiusCard),
            modifier = Modifier.fillMaxWidth()
        ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(Res.string.pair_send_straight),
                            style = MaterialTheme.typography.titleSmall,
                            color = palette.inkPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(
                            onClick = onRescan,
                            enabled = !scanning && !working,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = if (scanning) "Scanning…" else "Scan Wi-Fi",
                                color = palette.accentPrimary,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }

                    if (supportsCameraScan) {
                        ArzhivaPrimaryButton(
                            text = stringResource(Res.string.pair_scan_other_qr),
                            icon = Icons.Filled.QrCodeScanner,
                            enabled = !working,
                            loading = working,
                            onClick = onScanReceiverQr,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    if (receivers.isNotEmpty()) {
                        receivers.forEach { host ->
                            val picked = selectedReceiver == host
                            ArzhivaGlassSurface(
                                variant = if (picked) ArzhivaGlassVariant.TINTED else ArzhivaGlassVariant.ELEVATED,
                                accentBorder = picked,
                                onClick = { selectedReceiver = host },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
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
                                            text = "${host.address}:${host.port} · waiting to receive",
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

                        selectedReceiver?.let { target ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                ArzhivaGlassTextField(
                                    value = receiverPin,
                                    onValueChange = { receiverPin = DevicePairingCodec.normalizePin(it).take(6) },
                                    placeholder = "123456",
                                    label = stringResource(Res.string.pair_receiver_pin),
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                                    forceLtrInput = true,
                                    modifier = Modifier.weight(1f)
                                )
                                ArzhivaPrimaryButton(
                                    text = stringResource(Res.string.pair_send_account),
                                    enabled = !working && receiverPin.length == 6,
                                    loading = working,
                                    onClick = { onPushToReceiver(target, receiverPin) }
                                )
                            }
                        }
                    }
                }
            }
        }
    error?.let { err ->
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(err, style = MaterialTheme.typography.bodySmall, color = palette.statusDanger)
            TextButton(
                onClick = onSwitchToReceive,
                contentPadding = PaddingValues(0.dp)
            ) {
                Text("Switch to Scan / Receive from another device", color = palette.accentPrimary)
            }
        }
    }
}

