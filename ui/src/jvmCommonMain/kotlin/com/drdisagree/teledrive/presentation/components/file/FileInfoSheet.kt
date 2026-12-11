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
import com.drdisagree.teledrive.presentation.common.Formatters
import com.drdisagree.teledrive.presentation.designsystem.LocalArzhivaPalette
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaBadgeChip
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaGlassSheetSurface
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaGlassSurface
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaGlassVariant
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
    onDismiss: () -> Unit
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
