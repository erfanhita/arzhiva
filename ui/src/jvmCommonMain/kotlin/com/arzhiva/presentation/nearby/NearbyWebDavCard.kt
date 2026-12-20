package com.arzhiva.presentation.nearby

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.arzhiva.domain.webdav.LocalWebDavState
import com.arzhiva.presentation.components.qr.QrCode
import com.arzhiva.presentation.designsystem.ArzhivaBadgeChip
import com.arzhiva.presentation.designsystem.ArzhivaGlassSurface
import com.arzhiva.presentation.designsystem.ArzhivaGlassTextField
import com.arzhiva.presentation.designsystem.ArzhivaGlassVariant
import com.arzhiva.presentation.designsystem.ArzhivaPrimaryButton
import com.arzhiva.presentation.designsystem.ArzhivaSecondaryButton
import com.arzhiva.presentation.designsystem.ArzhivaSpacing
import com.arzhiva.presentation.designsystem.ArzhivaTone
import com.arzhiva.presentation.designsystem.LocalArzhivaPalette
import com.arzhiva.presentation.designsystem.icons.ArzhivaIcons as Icons
import com.arzhiva.presentation.designsystem.icons.filled.ContentCopy
import com.arzhiva.presentation.designsystem.icons.filled.FolderOpen
import com.arzhiva.presentation.designsystem.icons.filled.QrCodeScanner
import com.arzhiva.presentation.designsystem.icons.filled.Wifi
import com.arzhiva.resources.Res
import com.arzhiva.resources.nearby_status_off
import com.arzhiva.resources.nearby_status_running
import org.jetbrains.compose.resources.stringResource
import com.arzhiva.resources.common_copy
import com.arzhiva.resources.common_new_link
import com.arzhiva.resources.common_port
import com.arzhiva.resources.common_stop
import com.arzhiva.resources.nearby_open_file_manager
import com.arzhiva.resources.nearby_port_range
import com.arzhiva.resources.nearby_qr_cd
import com.arzhiva.resources.nearby_scan_other_hint
import com.arzhiva.resources.nearby_scan_phone_hint
import com.arzhiva.resources.nearby_start_webdav
import com.arzhiva.resources.nearby_this_device_addr
import com.arzhiva.resources.nearby_webdav_desc
import com.arzhiva.resources.nearby_webdav_title

@OptIn(ExperimentalLayoutApi::class)
@Suppress("DEPRECATION")
@Composable
internal fun NearbyWebDavCard(
    state: LocalWebDavState,
    isWide: Boolean,
    isDesktop: Boolean,
    onStart: (Int) -> Unit,
    onStop: () -> Unit,
    onRegenerateToken: () -> Unit,
    onOpenInFileManager: (String) -> Unit,
    onCopied: () -> Unit
) {
    val palette = LocalArzhivaPalette.current
    val clipboard = LocalClipboardManager.current
    var portInput by remember(state.port) { mutableStateOf(state.port.toString()) }

    ArzhivaGlassSurface(
        variant = if (state.running) ArzhivaGlassVariant.TINTED else ArzhivaGlassVariant.FROSTED,
        shape = RoundedCornerShape(ArzhivaSpacing.RadiusCard),
        accentBorder = state.running,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(
                            if (state.running) palette.accentSubtle else palette.surfaceElevated
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Wifi,
                        contentDescription = null,
                        tint = if (state.running) palette.accentPrimary else palette.inkSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = stringResource(Res.string.nearby_webdav_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.inkPrimary
                    )
                    Text(
                        text = stringResource(Res.string.nearby_webdav_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.inkSecondary
                    )
                }
                ArzhivaBadgeChip(
                    text = stringResource(
                        if (state.running) Res.string.nearby_status_running
                        else Res.string.nearby_status_off
                    ),
                    tone = if (state.running) ArzhivaTone.TEAL else ArzhivaTone.NEUTRAL
                )
            }

            if (isWide) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ArzhivaGlassTextField(
                        value = portInput,
                        onValueChange = { if (it.length <= 5 && it.all(Char::isDigit)) portInput = it },
                        placeholder = LocalWebDavState.DEFAULT_PORT.toString(),
                        label = stringResource(Res.string.common_port),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        forceLtrInput = true,
                        modifier = Modifier.width(132.dp)
                    )
                    if (state.running) {
                        ArzhivaSecondaryButton(
                            text = stringResource(Res.string.common_stop),
                            tone = ArzhivaTone.DANGER,
                            onClick = onStop
                        )
                        ArzhivaSecondaryButton(
                            text = stringResource(Res.string.common_new_link),
                            onClick = onRegenerateToken
                        )
                    } else {
                        ArzhivaPrimaryButton(
                            text = stringResource(Res.string.nearby_start_webdav),
                            onClick = { onStart(portInput.toIntOrNull() ?: LocalWebDavState.DEFAULT_PORT) }
                        )
                    }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    ArzhivaGlassTextField(
                        value = portInput,
                        onValueChange = { if (it.length <= 5 && it.all(Char::isDigit)) portInput = it },
                        placeholder = LocalWebDavState.DEFAULT_PORT.toString(),
                        label = stringResource(Res.string.nearby_port_range),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        forceLtrInput = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (state.running) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            ArzhivaSecondaryButton(
                                text = stringResource(Res.string.common_stop),
                                tone = ArzhivaTone.DANGER,
                                onClick = onStop,
                                modifier = Modifier.weight(1f)
                            )
                            ArzhivaSecondaryButton(
                                text = stringResource(Res.string.common_new_link),
                                onClick = onRegenerateToken,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    } else {
                        ArzhivaPrimaryButton(
                            text = stringResource(Res.string.nearby_start_webdav),
                            onClick = { onStart(portInput.toIntOrNull() ?: LocalWebDavState.DEFAULT_PORT) },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            if (state.running && state.lanUrls.isNotEmpty()) {
                val primaryLanUrl = state.lanUrls.first()
                ArzhivaGlassSurface(
                    variant = ArzhivaGlassVariant.ELEVATED,
                    shape = RoundedCornerShape(ArzhivaSpacing.RadiusControl),
                    accentBorder = true,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (isWide) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(Color.White)
                                    .padding(8.dp)
                            ) {
                                QrCode(
                                    content = primaryLanUrl,
                                    contentDescription = stringResource(Res.string.nearby_qr_cd),
                                    modifier = Modifier.size(136.dp)
                                )
                            }
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        Icons.Filled.QrCodeScanner,
                                        contentDescription = null,
                                        tint = palette.accentPrimary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = stringResource(Res.string.nearby_scan_phone_hint),
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = palette.inkPrimary
                                    )
                                }
                                state.lanUrls.forEach { lanUrl ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            text = lanUrl,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = palette.accentPrimary,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        ArzhivaSecondaryButton(
                                            text = stringResource(Res.string.common_copy),
                                            icon = Icons.Filled.ContentCopy,
                                            onClick = {
                                                clipboard.setText(AnnotatedString(lanUrl))
                                                onCopied()
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    } else {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    Icons.Filled.QrCodeScanner,
                                    contentDescription = null,
                                    tint = palette.accentPrimary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = stringResource(Res.string.nearby_scan_other_hint),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = palette.inkPrimary
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(Color.White)
                                    .padding(8.dp)
                            ) {
                                QrCode(
                                    content = primaryLanUrl,
                                    contentDescription = stringResource(Res.string.nearby_qr_cd),
                                    modifier = Modifier.size(152.dp)
                                )
                            }
                            state.lanUrls.forEach { lanUrl ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = lanUrl,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.accentPrimary,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    ArzhivaSecondaryButton(
                                        text = stringResource(Res.string.common_copy),
                                        icon = Icons.Filled.ContentCopy,
                                        onClick = {
                                            clipboard.setText(AnnotatedString(lanUrl))
                                            onCopied()
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (state.running) {
                state.endpointUrl?.let { url ->
                    ArzhivaGlassSurface(
                        variant = ArzhivaGlassVariant.ELEVATED,
                        shape = RoundedCornerShape(ArzhivaSpacing.RadiusControl),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = stringResource(Res.string.nearby_this_device_addr),
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.inkTertiary
                            )
                            Text(
                                text = url,
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.accentPrimary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (isDesktop) {
                                    ArzhivaSecondaryButton(
                                        text = stringResource(Res.string.nearby_open_file_manager),
                                        icon = Icons.Filled.FolderOpen,
                                        tone = ArzhivaTone.TEAL,
                                        onClick = {
                                            clipboard.setText(AnnotatedString(url))
                                            onOpenInFileManager(url)
                                        }
                                    )
                                }
                                ArzhivaSecondaryButton(
                                    text = stringResource(Res.string.common_copy),
                                    icon = Icons.Filled.ContentCopy,
                                    onClick = {
                                        clipboard.setText(AnnotatedString(url))
                                        onCopied()
                                    }
                                )
                            }
                        }
                    }
                }
            }

            state.lastError?.let { err ->
                Text(
                    text = err,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.statusDanger
                )
            }
        }
    }
}
