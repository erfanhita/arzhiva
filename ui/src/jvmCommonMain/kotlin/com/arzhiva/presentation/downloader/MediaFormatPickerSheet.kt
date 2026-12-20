package com.arzhiva.presentation.downloader

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.arzhiva.domain.downloader.ExtractedMediaInfo
import com.arzhiva.domain.downloader.MediaFormatOption
import com.arzhiva.domain.downloader.QualityPreset
import com.arzhiva.domain.downloader.QualityPresetOption
import com.arzhiva.presentation.common.Formatters
import com.arzhiva.presentation.designsystem.ArzhivaBadgeChip
import com.arzhiva.presentation.designsystem.ArzhivaGlassSurface
import com.arzhiva.presentation.designsystem.ArzhivaGlassTextField
import com.arzhiva.presentation.designsystem.ArzhivaGlassVariant
import com.arzhiva.presentation.designsystem.ArzhivaPrimaryButton
import com.arzhiva.presentation.designsystem.ArzhivaSpacing
import com.arzhiva.presentation.designsystem.ArzhivaTone
import com.arzhiva.presentation.designsystem.LocalArzhivaPalette
import com.arzhiva.presentation.designsystem.icons.ArzhivaIcons as Icons
import com.arzhiva.presentation.designsystem.icons.filled.Audiotrack
import com.arzhiva.presentation.designsystem.icons.filled.CheckCircle
import com.arzhiva.presentation.designsystem.icons.filled.CloudUpload
import com.arzhiva.presentation.designsystem.icons.filled.Download
import com.arzhiva.presentation.designsystem.icons.outlined.VideoFile
import com.arzhiva.resources.Res
import com.arzhiva.resources.dl_advanced_streams
import com.arzhiva.resources.dl_audio_mux
import com.arzhiva.resources.dl_audio_only
import com.arzhiva.resources.dl_auto_upload_cloud
import com.arzhiva.resources.dl_direct_server_download
import com.arzhiva.resources.dl_download_now
import com.arzhiva.resources.dl_extractor_direct_http
import com.arzhiva.resources.dl_no_remote_cloud_yet
import com.arzhiva.resources.dl_original_file_label
import com.arzhiva.resources.dl_playlist_notice
import com.arzhiva.resources.dl_preset_audio_only
import com.arzhiva.resources.dl_preset_audio_prefix
import com.arzhiva.resources.dl_quality_best
import com.arzhiva.resources.dl_remote_folder_path
import com.arzhiva.resources.dl_saves_locally_then_uploads
import com.arzhiva.resources.dl_simple_qualities
import com.arzhiva.resources.source_downloads
import org.jetbrains.compose.resources.stringResource

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun MediaFormatPickerSheet(
    info: ExtractedMediaInfo,
    state: DownloaderUiState,
    onDismiss: () -> Unit,
    onModeChange: (Boolean) -> Unit,
    onSelectPreset: (String) -> Unit,
    onSelectFormat: (String) -> Unit,
    onToggleAutoUpload: (Boolean) -> Unit,
    onSelectRemoteSource: (String) -> Unit,
    onRemoteFolderChanged: (String) -> Unit,
    onConfirmDownload: () -> Unit
) {
    val palette = LocalArzhivaPalette.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = palette.surfaceElevated,
        contentColor = palette.inkPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp)
                .padding(bottom = 26.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Media header card
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(width = 104.dp, height = 64.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(palette.surfaceOverlay),
                    contentAlignment = Alignment.Center
                ) {
                    if (!info.thumbnailUrl.isNullOrBlank()) {
                        AsyncImage(
                            model = info.thumbnailUrl,
                            contentDescription = info.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.matchParentSize()
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Outlined.VideoFile,
                            contentDescription = null,
                            tint = palette.accentPrimary,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = info.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.inkPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val badgeLabel = if (info.extractorName.equals("Direct HTTP", ignoreCase = true)) {
                            stringResource(Res.string.dl_extractor_direct_http)
                        } else {
                            info.extractorName
                        }
                        ArzhivaBadgeChip(text = badgeLabel, tone = ArzhivaTone.TEAL)
                        info.durationSeconds?.takeIf { it > 0 }?.let { sec ->
                            ArzhivaBadgeChip(text = formatDuration(sec), tone = ArzhivaTone.COBALT)
                        }
                    }
                    info.uploader?.takeIf { it.isNotBlank() }?.let { creator ->
                        Text(
                            text = creator,
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.inkSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            if (info.isPlaylist && info.playlistCount > 1) {
                ArzhivaBadgeChip(
                    text = stringResource(Res.string.dl_playlist_notice, info.playlistCount),
                    tone = ArzhivaTone.AMBER
                )
            }

            // Simple / Advanced mode segmented switch (Snaptube + Seal hybrid)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(palette.surfaceOverlay)
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                ModePill(
                    label = stringResource(Res.string.dl_simple_qualities),
                    selected = !state.advancedMode,
                    onClick = { onModeChange(false) },
                    modifier = Modifier.weight(1f)
                )
                ModePill(
                    label = stringResource(Res.string.dl_advanced_streams, info.formats.size),
                    selected = state.advancedMode,
                    onClick = { onModeChange(true) },
                    modifier = Modifier.weight(1f)
                )
            }

            AnimatedContent(
                targetState = state.advancedMode,
                transitionSpec = {
                    fadeIn(tween(180)) togetherWith fadeOut(tween(140))
                },
                label = "pickerModeContent"
            ) { advanced ->
                if (!advanced) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        info.presets.forEachIndexed { idx, preset ->
                            PresetOptionRow(
                                preset = preset,
                                recommended = idx == 0 && preset.preset != QualityPreset.AUDIO_ONLY,
                                selected = preset.formatId == state.selectedPresetId,
                                onClick = { onSelectPreset(preset.formatId) }
                            )
                        }
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 270.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        info.formats.forEach { format ->
                            AdvancedFormatRow(
                                format = format,
                                selected = format.formatId == state.selectedFormatId,
                                onClick = { onSelectFormat(format.formatId) }
                            )
                        }
                    }
                }
            }

            // Independent Cloud Upload Handoff option
            ArzhivaGlassSurface(
                variant = ArzhivaGlassVariant.SOLID,
                shape = RoundedCornerShape(ArzhivaSpacing.RadiusControl),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Filled.CloudUpload,
                                contentDescription = null,
                                tint = palette.accentPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                            Column {
                                Text(
                                    text = stringResource(Res.string.dl_auto_upload_cloud),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = palette.inkPrimary
                                )
                                Text(
                                    text = if (state.remoteSources.isEmpty()) {
                                        stringResource(Res.string.dl_no_remote_cloud_yet)
                                    } else {
                                        stringResource(Res.string.dl_saves_locally_then_uploads)
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.inkSecondary
                                )
                            }
                        }
                        Switch(
                            checked = state.autoUploadToCloud && state.remoteSources.isNotEmpty(),
                            enabled = state.remoteSources.isNotEmpty(),
                            onCheckedChange = onToggleAutoUpload
                        )
                    }

                    if (state.autoUploadToCloud && state.remoteSources.isNotEmpty()) {
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            state.remoteSources.forEach { source ->
                                val chosen = source.id == state.selectedRemoteSourceId
                                ArzhivaBadgeChip(
                                    text = source.displayName,
                                    tone = if (chosen) ArzhivaTone.TEAL else ArzhivaTone.NEUTRAL,
                                    modifier = Modifier.clickable { onSelectRemoteSource(source.id) }
                                )
                            }
                        }
                        ArzhivaGlassTextField(
                            value = state.remoteFolderPath,
                            onValueChange = onRemoteFolderChanged,
                            label = stringResource(Res.string.dl_remote_folder_path),
                            placeholder = stringResource(Res.string.source_downloads),
                            singleLine = true,
                            forceLtrInput = true
                        )
                    }
                }
            }

            ArzhivaPrimaryButton(
                text = stringResource(Res.string.dl_download_now),
                icon = Icons.Filled.Download,
                onClick = onConfirmDownload,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
            )
        }
    }
}

@Composable
private fun ModePill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalArzhivaPalette.current
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) palette.accentSubtle else palette.surfaceOverlay)
            .border(
                width = 1.dp,
                color = if (selected) palette.accentPrimary else palette.borderHairline,
                shape = RoundedCornerShape(10.dp)
            )
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp, horizontal = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) palette.accentPrimary else palette.inkSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

private val PickerEaseOut = CubicBezierEasing(0.23f, 1f, 0.32f, 1f)

@Composable
private fun PresetOptionRow(
    preset: QualityPresetOption,
    recommended: Boolean = false,
    selected: Boolean,
    onClick: () -> Unit
) {
    val palette = LocalArzhivaPalette.current
    val shape = RoundedCornerShape(14.dp)
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.98f else 1f,
        animationSpec = tween(durationMillis = 120, easing = PickerEaseOut),
        label = "presetRowScale"
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(shape)
            .background(if (selected) palette.accentSubtle else palette.surfaceOverlay)
            .border(
                width = if (selected) 1.5.dp else 1.dp,
                color = if (selected) palette.accentPrimary else palette.borderHairline,
                shape = shape
            )
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = 14.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = if (preset.preset == QualityPreset.AUDIO_ONLY) Icons.Filled.Audiotrack else Icons.Outlined.VideoFile,
            contentDescription = null,
            tint = if (selected) palette.accentPrimary else palette.inkSecondary,
            modifier = Modifier.size(20.dp)
        )
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                val rawTitle = preset.title ?: preset.preset.label
                val displayTitle = when {
                    preset.preset == QualityPreset.AUDIO_ONLY ->
                        stringResource(Res.string.dl_preset_audio_only, preset.outputExt.uppercase())
                    rawTitle.startsWith("Original File (") && rawTitle.endsWith(")") -> {
                        val ext = rawTitle.removePrefix("Original File (").removeSuffix(")")
                        stringResource(Res.string.dl_original_file_label, ext)
                    }
                    else -> rawTitle
                }
                Text(
                    text = displayTitle,
                    style = MaterialTheme.typography.titleSmall,
                    color = palette.inkPrimary
                )
                if (recommended) {
                    ArzhivaBadgeChip(text = stringResource(Res.string.dl_quality_best), tone = ArzhivaTone.COBALT)
                }
            }
            val displaySubtitle = when {
                preset.subtitle == "Direct Server Download" ->
                    stringResource(Res.string.dl_direct_server_download)
                preset.subtitle.startsWith("Audio · ") ->
                    stringResource(Res.string.dl_preset_audio_prefix) + preset.subtitle.removePrefix("Audio · ")
                else -> preset.subtitle
            }
            Text(
                text = buildString {
                    append(displaySubtitle)
                    preset.estimatedSizeBytes?.takeIf { it > 0L }?.let { bytes ->
                        append(" · ~")
                        append(Formatters.bytes(bytes))
                    }
                },
                style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                color = palette.inkSecondary
            )
        }
        ArzhivaBadgeChip(
            text = preset.outputExt.uppercase(),
            tone = if (selected) ArzhivaTone.TEAL else ArzhivaTone.NEUTRAL
        )
        if (selected) {
            Icon(
                imageVector = Icons.Filled.CheckCircle,
                contentDescription = null,
                tint = palette.accentPrimary,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun AdvancedFormatRow(
    format: MediaFormatOption,
    selected: Boolean,
    onClick: () -> Unit
) {
    val palette = LocalArzhivaPalette.current
    val shape = RoundedCornerShape(10.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(if (selected) palette.accentSubtle else palette.surfaceOverlay)
            .border(
                width = if (selected) 1.5.dp else 1.dp,
                color = if (selected) palette.accentPrimary else palette.borderHairline,
                shape = shape
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = format.resolutionLabel,
                    style = MaterialTheme.typography.titleSmall,
                    color = palette.inkPrimary
                )
                format.fps?.takeIf { it > 0 }?.let {
                    Text(
                        text = "${it}fps",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.inkSecondary
                    )
                }
                ArzhivaBadgeChip(
                    text = format.ext.uppercase(),
                    tone = ArzhivaTone.TEAL
                )
                if (format.isMuxRequired) {
                    ArzhivaBadgeChip(text = stringResource(Res.string.dl_audio_mux), tone = ArzhivaTone.COBALT)
                } else if (!format.hasVideo && format.hasAudio) {
                    ArzhivaBadgeChip(text = stringResource(Res.string.dl_audio_only), tone = ArzhivaTone.AMBER)
                }
            }
            val meta = buildList {
                format.vcodec?.let { add(it.substringBefore('.')) }
                format.acodec?.let { add(it.substringBefore('.')) }
                format.fileSizeBytes?.takeIf { it > 0L }?.let { add(Formatters.bytes(it)) }
            }.joinToString(" · ")
            if (meta.isNotBlank()) {
                Text(
                    text = meta,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.inkSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (selected) {
            Spacer(Modifier.width(4.dp))
            Icon(
                imageVector = Icons.Filled.CheckCircle,
                contentDescription = null,
                tint = palette.accentPrimary,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

private fun formatDuration(totalSeconds: Long): String {
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val seconds = totalSeconds % 60
    return if (hours > 0) {
        String.format(java.util.Locale.ROOT, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(java.util.Locale.ROOT, "%d:%02d", minutes, seconds)
    }
}
