package com.drdisagree.teledrive.presentation.components.file

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.drdisagree.teledrive.core.transfer.FileParts
import com.drdisagree.teledrive.domain.model.BackupState
import com.drdisagree.teledrive.domain.model.DriveFile
import com.drdisagree.teledrive.domain.storage.FileTag
import com.drdisagree.teledrive.domain.storage.FileVersion
import com.drdisagree.teledrive.presentation.common.Formatters
import com.drdisagree.teledrive.presentation.designsystem.LocalArzhivaPalette
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaBadgeChip
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaGlassSheetSurface
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaGlassSurface
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaGlassVariant
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaSecondaryButton
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaSpacing
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaTone
import com.drdisagree.teledrive.resources.Res
import com.drdisagree.teledrive.resources.info_added
import com.drdisagree.teledrive.resources.info_backup
import com.drdisagree.teledrive.resources.info_backup_done
import com.drdisagree.teledrive.resources.info_backup_failed
import com.drdisagree.teledrive.resources.info_backup_none
import com.drdisagree.teledrive.resources.info_backup_queued
import com.drdisagree.teledrive.resources.info_backup_uploading
import com.drdisagree.teledrive.resources.info_created
import com.drdisagree.teledrive.resources.info_duration
import com.drdisagree.teledrive.resources.info_encrypted
import com.drdisagree.teledrive.resources.info_extension
import com.drdisagree.teledrive.resources.info_local_copy
import com.drdisagree.teledrive.resources.info_modified
import com.drdisagree.teledrive.resources.info_no
import com.drdisagree.teledrive.resources.info_path
import com.drdisagree.teledrive.resources.info_resolution
import com.drdisagree.teledrive.resources.info_sha256
import com.drdisagree.teledrive.resources.info_size
import com.drdisagree.teledrive.resources.info_type
import com.drdisagree.teledrive.resources.info_yes
import java.util.Locale
import org.jetbrains.compose.resources.stringResource

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun FileInfoSheet(
    file: DriveFile,
    onDismiss: () -> Unit,
    tags: List<FileTag> = emptyList(),
    versions: List<FileVersion> = emptyList(),
    onDeleteVersion: ((String) -> Unit)? = null
) {
    val palette = LocalArzhivaPalette.current
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = Color.Transparent,
        dragHandle = null
    ) {
        ArzhivaGlassSheetSurface {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = file.name,
                    style = MaterialTheme.typography.titleLarge,
                    color = palette.inkPrimary
                )

                val partCount = if (file.partCount > 1) {
                    file.partCount
                } else if (file.sizeBytes > FileParts.PART_SIZE) {
                    FileParts.countFor(file.sizeBytes)
                } else {
                    1
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ArzhivaBadgeChip(
                        text = Formatters.bytes(file.sizeBytes),
                        tone = ArzhivaTone.TEAL,
                        forceLtrText = true
                    )
                    if (file.isEncrypted) {
                        ArzhivaBadgeChip(
                            text = "AES-256-GCM",
                            tone = ArzhivaTone.AMBER,
                            forceLtrText = true
                        )
                    }
                    if (partCount > 1) {
                        ArzhivaBadgeChip(
                            text = "$partCount × 512 MiB",
                            tone = ArzhivaTone.COBALT,
                            forceLtrText = true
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
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FileDetailRow(stringResource(Res.string.info_size), Formatters.bytes(file.sizeBytes))
                        FileDetailRow(stringResource(Res.string.info_type), file.mimeType)
                        file.extension.takeIf { it.isNotEmpty() }?.let {
                            FileDetailRow(stringResource(Res.string.info_extension), it.uppercase(Locale.ROOT))
                        }
                        if (file.width != null && file.height != null) {
                            FileDetailRow(
                                stringResource(Res.string.info_resolution),
                                "${file.width} × ${file.height}"
                            )
                        }
                        file.durationMs?.let {
                            FileDetailRow(stringResource(Res.string.info_duration), Formatters.duration(it))
                        }
                        file.cameraModel?.takeIf { it.isNotBlank() }?.let { camera ->
                            FileDetailRow("Camera", camera)
                        }
                        if (file.latitude != null && file.longitude != null) {
                            FileDetailRow(
                                "Location",
                                String.format(Locale.US, "%.5f, %.5f", file.latitude, file.longitude),
                                monospace = true
                            )
                        }
                        FileDetailRow(
                            stringResource(Res.string.info_backup),
                            when (file.backupState) {
                                BackupState.BACKED_UP -> stringResource(Res.string.info_backup_done)
                                BackupState.UPLOADING -> stringResource(Res.string.info_backup_uploading)
                                BackupState.QUEUED -> stringResource(Res.string.info_backup_queued)
                                BackupState.FAILED -> stringResource(Res.string.info_backup_failed)
                                BackupState.NONE -> stringResource(Res.string.info_backup_none)
                            }
                        )
                        FileDetailRow(
                            stringResource(Res.string.info_local_copy),
                            stringResource(if (file.hasLocalCopy) Res.string.info_yes else Res.string.info_no)
                        )
                        FileDetailRow(
                            stringResource(Res.string.info_encrypted),
                            stringResource(if (file.isEncrypted) Res.string.info_yes else Res.string.info_no)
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
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FileDetailRow(stringResource(Res.string.info_created), Formatters.dateTime(file.createdAt))
                        FileDetailRow(stringResource(Res.string.info_modified), Formatters.dateTime(file.modifiedAt))
                        FileDetailRow(stringResource(Res.string.info_added), Formatters.dateTime(file.addedAt))
                        file.localPath?.let {
                            FileDetailRow(stringResource(Res.string.info_path), it, monospace = true)
                        }
                        file.contentHash?.let {
                            FileDetailRow(stringResource(Res.string.info_sha256), it, monospace = true)
                        }
                    }
                }

                if (tags.isNotEmpty()) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        tags.forEach { tag ->
                            ArzhivaBadgeChip(
                                text = "#${tag.name}",
                                tone = ArzhivaTone.COBALT
                            )
                        }
                    }
                }

                if (versions.isNotEmpty()) {
                    ArzhivaGlassSurface(
                        variant = ArzhivaGlassVariant.ELEVATED,
                        shape = RoundedCornerShape(ArzhivaSpacing.RadiusCard),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Version History (${versions.size})",
                                style = MaterialTheme.typography.titleSmall,
                                color = palette.inkPrimary
                            )
                            versions.take(10).forEach { version ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "v${version.versionNumber} · ${version.retentionTag} · ${Formatters.bytes(version.sizeBytes)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = palette.inkPrimary
                                        )
                                        Text(
                                            text = Formatters.dateTime(version.createdAt) +
                                                (version.sha256?.take(12)?.let { " · $it..." } ?: ""),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = palette.inkSecondary
                                        )
                                    }
                                    onDeleteVersion?.let { del ->
                                        ArzhivaSecondaryButton(
                                            text = "Remove",
                                            tone = ArzhivaTone.DANGER,
                                            onClick = { del(version.versionId) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FileDetailRow(label: String, value: String, monospace: Boolean = false) {
    val palette = LocalArzhivaPalette.current
    Row(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = palette.inkSecondary,
            modifier = Modifier
                .padding(end = 12.dp)
                .weight(0.36f)
        )
        Text(
            text = value,
            style = if (monospace) {
                MaterialTheme.typography.bodySmall.copy(
                    fontFamily = FontFamily.Monospace,
                    fontFeatureSettings = "tnum"
                )
            } else {
                MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum")
            },
            color = palette.inkPrimary,
            modifier = Modifier.weight(0.64f)
        )
    }
}
