package com.arzhiva.presentation.components.dialog

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.arzhiva.domain.model.FileCategory
import com.arzhiva.domain.storage.UploadPreflightSummary
import com.arzhiva.presentation.common.Formatters
import com.arzhiva.presentation.designsystem.ArzhivaBadgeChip
import com.arzhiva.presentation.designsystem.ArzhivaGlassDialog
import com.arzhiva.presentation.designsystem.ArzhivaGlassSurface
import com.arzhiva.presentation.designsystem.ArzhivaGlassVariant
import com.arzhiva.presentation.designsystem.ArzhivaPrimaryButton
import com.arzhiva.presentation.designsystem.ArzhivaSecondaryButton
import com.arzhiva.presentation.designsystem.ArzhivaTone
import com.arzhiva.presentation.designsystem.LocalArzhivaPalette
import com.arzhiva.presentation.designsystem.icons.ArzhivaIcons as Icons
import com.arzhiva.presentation.designsystem.icons.filled.CloudUpload
import com.arzhiva.presentation.designsystem.icons.filled.Folder
import com.arzhiva.presentation.designsystem.icons.outlined.Description
import java.text.NumberFormat
import java.util.Locale
import com.arzhiva.resources.Res
import org.jetbrains.compose.resources.stringResource
import com.arzhiva.resources.common_cancel
import com.arzhiva.resources.common_change
import com.arzhiva.resources.common_start_upload
import com.arzhiva.resources.dlg_checking_files
import com.arzhiva.resources.dlg_large_upload
import com.arzhiva.resources.dlg_move_free_desc
import com.arzhiva.resources.dlg_move_free_title
import com.arzhiva.resources.dlg_no_uploadable_files
import com.arzhiva.resources.dlg_upload_keep_desc
import com.arzhiva.resources.dlg_upload_keep_title
import com.arzhiva.resources.dlg_upload_to_dest

data class UploadReviewUiState(
    val destinationName: String,
    val actionLabel: String = "Start Upload",
    val scanning: Boolean = true,
    val scannedFiles: Int = 0,
    val scannedBytes: Long = 0L,
    val summary: UploadPreflightSummary? = null,
    val canChangeDestination: Boolean = false,
    val allowDeleteAfterUpload: Boolean = true,
    val deleteAfterUpload: Boolean = false
)

/**
 * Pre-upload confirmation modal showing total byte size, file/folder counts, category mix,
 * sample item names, and an explicit keep-vs-free-space choice before starting any direct upload.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun UploadReviewDialog(
    state: UploadReviewUiState,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    onChangeDestination: (() -> Unit)? = null,
    onDeleteAfterUploadChange: ((Boolean) -> Unit)? = null
) {
    val palette = LocalArzhivaPalette.current
    val summary = state.summary
    val effectiveActionLabel = when {
        state.deleteAfterUpload && state.allowDeleteAfterUpload -> "Move & Free Space"
        state.actionLabel == "Start Upload" -> stringResource(Res.string.common_start_upload)
        else -> state.actionLabel
    }

    ArzhivaGlassDialog(
        onDismissRequest = onDismiss,
        title = if (state.deleteAfterUpload || state.actionLabel.contains("Move", ignoreCase = true)) {
            "Confirm Move"
        } else {
            "Confirm Upload"
        },
        subtitle = stringResource(Res.string.dlg_upload_to_dest, state.destinationName),
        maxWidth = 480.dp,
        actions = {
            if (state.canChangeDestination && onChangeDestination != null) {
                ArzhivaSecondaryButton(
                    text = stringResource(Res.string.common_change),
                    onClick = onChangeDestination
                )
                Spacer(Modifier.weight(1f))
            }
            ArzhivaSecondaryButton(
                text = stringResource(Res.string.common_cancel),
                onClick = onDismiss
            )
            Spacer(Modifier.width(8.dp))
            ArzhivaPrimaryButton(
                text = effectiveActionLabel,
                icon = Icons.Filled.CloudUpload,
                enabled = !state.scanning && summary != null && summary.totalFiles > 0,
                onClick = onConfirm
            )
        }
    ) {
        if (state.scanning || summary == null) {
            ArzhivaGlassSurface(
                variant = ArzhivaGlassVariant.ELEVATED,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    CircularProgressIndicator(
                        color = palette.accentPrimary,
                        strokeWidth = 2.5.dp,
                        modifier = Modifier.size(26.dp)
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = stringResource(Res.string.dlg_checking_files),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.inkPrimary
                        )
                        if (state.scannedFiles > 0) {
                            Text(
                                text = "${formatCount(state.scannedFiles)} files · ${Formatters.bytes(state.scannedBytes)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.inkSecondary
                            )
                        }
                    }
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 380.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Hero size & count summary card
                ArzhivaGlassSurface(
                    variant = if (summary.isLargeBatch) ArzhivaGlassVariant.TINTED else ArzhivaGlassVariant.ELEVATED,
                    shape = RoundedCornerShape(16.dp),
                    accentBorder = summary.isLargeBatch,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Top
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = if (summary.totalBytes > 0L) {
                                        Formatters.bytes(summary.totalBytes)
                                    } else {
                                        "0 B"
                                    },
                                    style = MaterialTheme.typography.headlineSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = palette.inkPrimary
                                )
                                val filesText = buildString {
                                    append(formatCount(summary.totalFiles))
                                    if (summary.truncated) append("+")
                                    append(if (summary.totalFiles == 1) " file" else " files")
                                    if (summary.totalFolders > 0) {
                                        append(" · ")
                                        append(formatCount(summary.totalFolders))
                                        append(if (summary.totalFolders == 1) " folder" else " folders")
                                    }
                                }
                                Text(
                                    text = filesText,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = palette.inkSecondary
                                )
                            }
                            if (summary.isLargeBatch) {
                                ArzhivaBadgeChip(
                                    text = stringResource(Res.string.dlg_large_upload),
                                    tone = ArzhivaTone.AMBER
                                )
                            }
                        }

                        if (summary.categoryCounts.isNotEmpty()) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                summary.categoryCounts.entries
                                    .sortedByDescending { it.value }
                                    .forEach { (category, count) ->
                                        ArzhivaBadgeChip(
                                            text = "${categoryLabel(category)} · ${formatCount(count)}",
                                            tone = categoryTone(category)
                                        )
                                    }
                            }
                        }
                    }
                }

                if (state.allowDeleteAfterUpload && onDeleteAfterUploadChange != null && summary.totalFiles > 0) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        UploadModeChoiceRow(
                            title = stringResource(Res.string.dlg_upload_keep_title),
                            subtitle = stringResource(Res.string.dlg_upload_keep_desc),
                            selected = !state.deleteAfterUpload,
                            onClick = { onDeleteAfterUploadChange(false) }
                        )
                        UploadModeChoiceRow(
                            title = stringResource(Res.string.dlg_move_free_title),
                            subtitle = stringResource(Res.string.dlg_move_free_desc),
                            selected = state.deleteAfterUpload,
                            highlightAmber = true,
                            onClick = { onDeleteAfterUploadChange(true) }
                        )
                    }
                }

                // Sample preview of items inside so accidental selections are spotted immediately
                if (summary.sampleNames.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        summary.sampleNames.forEach { sample ->
                            val isDir = sample.endsWith("/")
                            val cleanName = sample.removeSuffix("/")
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(palette.surfaceOverlay.copy(alpha = 0.7f))
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(26.dp)
                                        .clip(RoundedCornerShape(7.dp))
                                        .background(
                                            if (isDir) palette.vaultAmberSubtle else palette.accentSubtle
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = if (isDir) Icons.Filled.Folder else Icons.Outlined.Description,
                                        contentDescription = null,
                                        tint = if (isDir) palette.vaultAmber else palette.accentPrimary,
                                        modifier = Modifier.size(15.dp)
                                    )
                                }
                                Text(
                                    text = cleanName,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = palette.inkPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                        val remaining = (summary.totalFiles - summary.sampleNames.count { !it.endsWith("/") })
                            .coerceAtLeast(0)
                        if (remaining > 0 && summary.totalFiles > summary.sampleNames.size) {
                            Text(
                                text = "+ ${formatCount(remaining)}${if (summary.truncated) "+" else ""} more files",
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.inkSecondary,
                                modifier = Modifier.padding(horizontal = 4.dp)
                            )
                        }
                    }
                } else if (summary.totalFiles == 0) {
                    Text(
                        text = stringResource(Res.string.dlg_no_uploadable_files),
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.inkSecondary
                    )
                }
            }
        }
    }
}

private fun formatCount(value: Int): String = NumberFormat.getIntegerInstance(Locale.US).format(value)

@Composable
private fun UploadModeChoiceRow(
    title: String,
    subtitle: String,
    selected: Boolean,
    highlightAmber: Boolean = false,
    onClick: () -> Unit
) {
    val palette = LocalArzhivaPalette.current
    val accent = if (highlightAmber) palette.vaultAmber else palette.accentPrimary
    ArzhivaGlassSurface(
        variant = if (selected) ArzhivaGlassVariant.TINTED else ArzhivaGlassVariant.ELEVATED,
        shape = RoundedCornerShape(14.dp),
        accentBorder = selected,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            RadioButton(
                selected = selected,
                onClick = null,
                colors = RadioButtonDefaults.colors(
                    selectedColor = accent,
                    unselectedColor = palette.inkSecondary
                )
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.inkPrimary
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.inkSecondary
                )
            }
        }
    }
}

private fun categoryLabel(category: FileCategory): String = when (category) {
    FileCategory.IMAGE -> "Photos"
    FileCategory.VIDEO -> "Videos"
    FileCategory.AUDIO -> "Audio"
    FileCategory.DOCUMENT -> "Docs"
    FileCategory.ARCHIVE -> "Archives"
    FileCategory.OTHER -> "Other"
}

private fun categoryTone(category: FileCategory): ArzhivaTone = when (category) {
    FileCategory.IMAGE -> ArzhivaTone.TEAL
    FileCategory.VIDEO -> ArzhivaTone.COBALT
    FileCategory.AUDIO -> ArzhivaTone.SUCCESS
    FileCategory.DOCUMENT -> ArzhivaTone.AMBER
    FileCategory.ARCHIVE -> ArzhivaTone.NEUTRAL
    FileCategory.OTHER -> ArzhivaTone.NEUTRAL
}
