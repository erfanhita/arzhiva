package com.drdisagree.teledrive.presentation.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import com.drdisagree.teledrive.presentation.designsystem.icons.ArzhivaIcons as Icons
import com.drdisagree.teledrive.presentation.designsystem.icons.automirrored.rounded.ArrowForward
import com.drdisagree.teledrive.presentation.designsystem.icons.outlined.CloudOff
import com.drdisagree.teledrive.presentation.designsystem.icons.outlined.CloudUpload
import com.drdisagree.teledrive.presentation.designsystem.icons.outlined.DeleteOutline
import com.drdisagree.teledrive.presentation.designsystem.icons.outlined.DriveFolderUpload
import com.drdisagree.teledrive.presentation.designsystem.icons.outlined.EditNote
import com.drdisagree.teledrive.presentation.designsystem.icons.outlined.FavoriteBorder
import com.drdisagree.teledrive.presentation.designsystem.icons.outlined.Folder
import com.drdisagree.teledrive.presentation.designsystem.icons.outlined.Inventory2
import com.drdisagree.teledrive.presentation.designsystem.icons.outlined.PhotoLibrary
import com.drdisagree.teledrive.presentation.designsystem.icons.outlined.Shield
import com.drdisagree.teledrive.presentation.designsystem.icons.outlined.Storage
import com.drdisagree.teledrive.presentation.designsystem.icons.outlined.SwapVert
import com.drdisagree.teledrive.presentation.designsystem.icons.outlined.Sync
import com.drdisagree.teledrive.presentation.designsystem.icons.outlined.VerifiedUser
import com.drdisagree.teledrive.presentation.designsystem.icons.rounded.Cancel
import com.drdisagree.teledrive.presentation.designsystem.icons.rounded.Pause
import com.drdisagree.teledrive.presentation.designsystem.icons.rounded.PlayArrow
import com.drdisagree.teledrive.presentation.designsystem.icons.rounded.Settings
import com.drdisagree.teledrive.presentation.designsystem.icons.rounded.Upload
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.drdisagree.teledrive.domain.model.BackupSessionStatus
import com.drdisagree.teledrive.domain.model.DriveFile
import com.drdisagree.teledrive.domain.model.DriveFolder
import com.drdisagree.teledrive.domain.model.FileCategory
import com.drdisagree.teledrive.domain.model.FileSortField
import com.drdisagree.teledrive.domain.model.SortDirection
import com.drdisagree.teledrive.domain.model.StorageSlice
import com.drdisagree.teledrive.presentation.collection.CollectionType
import com.drdisagree.teledrive.presentation.common.AgeBucket
import com.drdisagree.teledrive.presentation.common.Formatters
import com.drdisagree.teledrive.presentation.common.add
import com.drdisagree.teledrive.presentation.components.file.BackupStateBadge
import com.drdisagree.teledrive.presentation.components.file.FileThumbnail
import com.drdisagree.teledrive.presentation.components.file.chartColor
import com.drdisagree.teledrive.presentation.components.file.label
import com.drdisagree.teledrive.presentation.designsystem.LocalArzhivaPalette
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaBadgeChip
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaEmptyState
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaGlassIconButton
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaGlassSurface
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaGlassVariant
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaPrimaryButton
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaProgressTrack
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaSecondaryButton
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaSectionHeader
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaSkeletonBox
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaSpacing
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaTone
import com.drdisagree.teledrive.presentation.designsystem.arzhivaPressScale
import com.drdisagree.teledrive.presentation.preview.PreviewSequence
import com.drdisagree.teledrive.resources.Res
import com.drdisagree.teledrive.resources.common_cancel
import com.drdisagree.teledrive.resources.common_pause
import com.drdisagree.teledrive.resources.common_resume
import com.drdisagree.teledrive.resources.files_add_files
import com.drdisagree.teledrive.resources.files_add_folder
import com.drdisagree.teledrive.resources.home_active_transfers
import com.drdisagree.teledrive.resources.home_back_up_pending
import com.drdisagree.teledrive.resources.home_backing_up
import com.drdisagree.teledrive.resources.home_backup_at
import com.drdisagree.teledrive.resources.home_backup_auto_off
import com.drdisagree.teledrive.resources.home_backup_just_now
import com.drdisagree.teledrive.resources.home_backup_never
import com.drdisagree.teledrive.resources.home_device_photos
import com.drdisagree.teledrive.resources.home_failed_count
import com.drdisagree.teledrive.resources.home_not_backed_up_count
import com.drdisagree.teledrive.resources.home_scan_now
import com.drdisagree.teledrive.resources.home_scanning
import com.drdisagree.teledrive.resources.home_section_favorites
import com.drdisagree.teledrive.resources.home_upload_from_device
import com.drdisagree.teledrive.resources.home_section_recent
import com.drdisagree.teledrive.resources.home_section_storage
import com.drdisagree.teledrive.resources.home_session_progress
import com.drdisagree.teledrive.resources.home_storage_percent
import com.drdisagree.teledrive.resources.home_storage_percent_min
import com.drdisagree.teledrive.resources.home_waiting_count
import com.drdisagree.teledrive.resources.nav_my_data
import com.drdisagree.teledrive.resources.note_new
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun CommandActionBar(
    isWide: Boolean,
    onUploadFiles: () -> Unit,
    onUploadFolder: () -> Unit,
    onNewNote: () -> Unit,
    onOpenMyData: () -> Unit
) {
    if (isWide) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ArzhivaPrimaryButton(
                text = stringResource(Res.string.home_upload_from_device),
                icon = Icons.Rounded.Upload,
                onClick = onUploadFiles
            )
            ArzhivaSecondaryButton(
                text = stringResource(Res.string.home_device_photos),
                icon = Icons.Outlined.PhotoLibrary,
                onClick = onUploadFolder
            )
            ArzhivaSecondaryButton(
                text = stringResource(Res.string.note_new),
                icon = Icons.Outlined.EditNote,
                onClick = onNewNote
            )
            ArzhivaSecondaryButton(
                text = stringResource(Res.string.nav_my_data),
                icon = Icons.Outlined.Folder,
                onClick = onOpenMyData,
                tone = ArzhivaTone.TEAL
            )
        }
    } else {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ArzhivaPrimaryButton(
                    text = stringResource(Res.string.home_upload_from_device),
                    icon = Icons.Rounded.Upload,
                    onClick = onUploadFiles,
                    modifier = Modifier.weight(1f)
                )
                ArzhivaSecondaryButton(
                    text = stringResource(Res.string.home_device_photos),
                    icon = Icons.Outlined.PhotoLibrary,
                    onClick = onUploadFolder,
                    modifier = Modifier.weight(1f)
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ArzhivaSecondaryButton(
                    text = stringResource(Res.string.note_new),
                    icon = Icons.Outlined.EditNote,
                    onClick = onNewNote,
                    modifier = Modifier.weight(1f)
                )
                ArzhivaSecondaryButton(
                    text = stringResource(Res.string.nav_my_data),
                    icon = Icons.Outlined.Folder,
                    onClick = onOpenMyData,
                    tone = ArzhivaTone.TEAL,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun StorageAndHealthPanel(
    state: HomeUiState,
    onSelectCategory: (FileCategory) -> Unit,
    onUploadPending: () -> Unit
) {
    val palette = LocalArzhivaPalette.current
    ArzhivaGlassSurface(
        variant = ArzhivaGlassVariant.FROSTED,
        shape = RoundedCornerShape(ArzhivaSpacing.RadiusSheet),
        shadowElevation = 10.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = stringResource(Res.string.home_section_storage),
                        style = MaterialTheme.typography.labelLarge,
                        color = palette.inkSecondary
                    )
                    Text(
                        text = Formatters.bytes(state.remoteBytes),
                        style = MaterialTheme.typography.displaySmall,
                        color = palette.inkPrimary
                    )
                }
                ArzhivaBadgeChip(
                    text = "${state.totalFiles} ${if (state.totalFiles == 1) "file" else "files"}",
                    tone = ArzhivaTone.TEAL,
                    forceLtrText = true
                )
            }

            if (state.loading) {
                ArzhivaSkeletonBox(modifier = Modifier.fillMaxWidth().height(8.dp), cornerRadius = 4.dp)
            } else if (state.storage.isNotEmpty() && state.remoteBytes > 0) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(CircleShape)
                        .background(palette.surfaceOverlay),
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    val total = state.storage.sumOf { it.totalBytes }.coerceAtLeast(1L)
                    state.storage.filter { it.totalBytes > 0 }.forEach { slice ->
                        val frac = (slice.totalBytes.toFloat() / total.toFloat()).coerceAtLeast(0.03f)
                        Box(
                            modifier = Modifier
                                .weight(frac)
                                .fillMaxHeight()
                                .background(slice.category.chartColor())
                        )
                    }
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val totalBytes = state.storage.sumOf { it.totalBytes }.coerceAtLeast(1L)
                    state.storage.filter { it.totalBytes > 0 }.forEach { slice ->
                        val pct = ((slice.totalBytes * 100f) / totalBytes).toInt()
                        val pctLabel = if (pct < 1) {
                            stringResource(Res.string.home_storage_percent_min)
                        } else {
                            stringResource(Res.string.home_storage_percent, pct)
                        }
                        CategorySliceChip(
                            slice = slice,
                            percentLabel = pctLabel,
                            color = slice.category.chartColor(),
                            onClick = { onSelectCategory(slice.category) }
                        )
                    }
                }
            }

            if (state.localOnlyCount > 0 || state.failedCount > 0 || state.pendingCount > 0) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(ArzhivaSpacing.RadiusControl))
                        .background(palette.surfaceElevated)
                        .border(1.dp, palette.borderHairline, RoundedCornerShape(ArzhivaSpacing.RadiusControl))
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.CloudUpload,
                        contentDescription = null,
                        tint = if (state.failedCount > 0) palette.statusDanger else palette.vaultAmber,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = buildList {
                            if (state.pendingCount > 0) add(stringResource(Res.string.home_waiting_count, state.pendingCount))
                            if (state.localOnlyCount > 0) add(stringResource(Res.string.home_not_backed_up_count, state.localOnlyCount))
                            if (state.failedCount > 0) add(stringResource(Res.string.home_failed_count, state.failedCount))
                        }.joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.inkPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    if (state.localOnlyCount > 0) {
                        ArzhivaBadgeChip(
                            text = pluralStringResource(
                                Res.plurals.home_back_up_pending,
                                state.localOnlyCount,
                                state.localOnlyCount
                            ),
                            tone = ArzhivaTone.TEAL,
                            modifier = Modifier.clickable(onClick = onUploadPending)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CategorySliceChip(
    slice: StorageSlice,
    percentLabel: String,
    color: Color,
    onClick: () -> Unit
) {
    val palette = LocalArzhivaPalette.current
    val interaction = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(10.dp)

    Row(
        modifier = Modifier
            .arzhivaPressScale(interaction)
            .clip(shape)
            .background(palette.surfaceElevated)
            .border(1.dp, palette.borderHairline, shape)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(
            text = slice.category.label(),
            style = MaterialTheme.typography.labelMedium,
            color = palette.inkPrimary
        )
        Text(
            text = "${Formatters.bytes(slice.totalBytes)} · $percentLabel",
            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
            color = palette.inkSecondary
        )
    }
}

@Composable
internal fun TransferPulseCard(
    activeTransferCount: Int,
    offlineBytes: Long,
    onOpenTransfers: () -> Unit
) {
    val palette = LocalArzhivaPalette.current
    val isActive = activeTransferCount > 0

    ArzhivaGlassSurface(
        variant = if (isActive) ArzhivaGlassVariant.TINTED else ArzhivaGlassVariant.SOLID,
        shape = RoundedCornerShape(ArzhivaSpacing.RadiusCard),
        onClick = onOpenTransfers,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (isActive) palette.telemetryCobaltSubtle else palette.surfaceElevated),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.SwapVert,
                    contentDescription = null,
                    tint = if (isActive) palette.telemetryCobalt else palette.accentPrimary,
                    modifier = Modifier.size(20.dp)
                )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = if (isActive) {
                        stringResource(Res.string.home_active_transfers, activeTransferCount)
                    } else {
                        "Transfers"
                    },
                    style = MaterialTheme.typography.titleSmall,
                    color = palette.inkPrimary
                )
                Text(
                    text = when {
                        isActive -> "Tap to view active progress"
                        offlineBytes > 0 -> "${Formatters.bytes(offlineBytes)} saved offline · View history"
                        else -> "View uploads & downloads"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.inkSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                contentDescription = null,
                tint = palette.inkSecondary,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
internal fun BackupTelemetryCard(
    state: HomeUiState,
    scanning: Boolean,
    supportsAutoBackup: Boolean,
    onScanNow: () -> Unit,
    onConfigure: () -> Unit,
    onPause: (String) -> Unit,
    onResume: (String) -> Unit,
    onCancel: (String) -> Unit,
    onBackUpPending: () -> Unit
) {
    val palette = LocalArzhivaPalette.current
    val session = state.activeBackup

    ArzhivaGlassSurface(
        variant = ArzhivaGlassVariant.SOLID,
        shape = RoundedCornerShape(ArzhivaSpacing.RadiusCard),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(palette.accentSubtle),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.VerifiedUser,
                            contentDescription = null,
                            tint = palette.accentPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "Auto Backup",
                            style = MaterialTheme.typography.titleSmall,
                            color = palette.inkPrimary
                        )
                        val freshnessText = when {
                            scanning -> stringResource(Res.string.home_scanning)
                            session != null -> stringResource(Res.string.home_backing_up)
                            !supportsAutoBackup -> "Manual backup"
                            !state.autoBackupEnabled -> stringResource(Res.string.home_backup_auto_off)
                            state.lastBackupAt == null -> stringResource(Res.string.home_backup_never)
                            else -> when (val age = Formatters.relativeAge(state.lastBackupAt)) {
                                AgeBucket.JustNow -> stringResource(Res.string.home_backup_just_now)
                                is AgeBucket.Minutes -> stringResource(Res.string.home_backup_at, "${age.value}m ago")
                                is AgeBucket.Hours -> stringResource(Res.string.home_backup_at, "${age.value}h ago")
                                is AgeBucket.Days -> stringResource(Res.string.home_backup_at, "${age.value}d ago")
                                is AgeBucket.Longer -> stringResource(Res.string.home_backup_at, Formatters.date(age.epochMillis))
                            }
                        }
                        Text(
                            text = freshnessText,
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.inkSecondary
                        )
                    }
                }
                ArzhivaGlassIconButton(
                    icon = Icons.Rounded.Settings,
                    contentDescription = "Backup Settings",
                    onClick = onConfigure
                )
            }

            if (session != null) {
                val isPaused = session.status == BackupSessionStatus.PAUSED
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    ArzhivaProgressTrack(
                        progress = session.progress,
                        color = if (isPaused) palette.vaultAmber else palette.accentPrimary
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(
                                Res.string.home_session_progress,
                                session.completedFiles,
                                session.totalFiles
                            ),
                            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                            color = palette.inkSecondary
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ArzhivaGlassIconButton(
                                icon = if (isPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                                contentDescription = stringResource(
                                    if (isPaused) Res.string.common_resume else Res.string.common_pause
                                ),
                                onClick = {
                                    if (isPaused) onResume(session.id) else onPause(session.id)
                                },
                                tone = ArzhivaTone.TEAL
                            )
                            ArzhivaGlassIconButton(
                                icon = Icons.Rounded.Cancel,
                                contentDescription = stringResource(Res.string.common_cancel),
                                onClick = { onCancel(session.id) },
                                tone = ArzhivaTone.DANGER
                            )
                        }
                    }
                }
            } else if (state.autoBackupEnabled || state.localOnlyCount > 0) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ArzhivaSecondaryButton(
                        text = stringResource(Res.string.home_scan_now),
                        icon = Icons.Outlined.Sync,
                        onClick = onScanNow,
                        enabled = !scanning,
                        modifier = Modifier.weight(1f)
                    )
                    if (state.localOnlyCount > 0) {
                        ArzhivaPrimaryButton(
                            text = "Upload (${state.localOnlyCount})",
                            onClick = onBackUpPending,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun RecentFilesPanel(
    recentFiles: List<DriveFile>,
    loading: Boolean,
    onOpenFile: (String, PreviewSequence) -> Unit,
    onOpenMyData: () -> Unit,
    onUploadNow: () -> Unit
) {
    val palette = LocalArzhivaPalette.current
    val previewSequence = remember {
        PreviewSequence(
            folderId = null,
            filterByFolder = false,
            categories = emptyList(),
            sortField = FileSortField.DATE_ADDED,
            sortDirection = SortDirection.DESCENDING
        )
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        ArzhivaSectionHeader(
            title = stringResource(Res.string.home_section_recent),
            trailing = {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(Res.string.files_add_files),
                        style = MaterialTheme.typography.labelLarge,
                        color = palette.vaultAmber,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(onClick = onUploadNow)
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                    Text(
                        text = "Open MyData →",
                        style = MaterialTheme.typography.labelLarge,
                        color = palette.accentPrimary,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(onClick = onOpenMyData)
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
        )

        if (!loading && recentFiles.isEmpty()) {
            ArzhivaEmptyState(
                icon = Icons.Outlined.CloudUpload,
                title = "No files yet",
                description = "Upload files or folders to access them across your phone and desktop.",
                actionLabel = stringResource(Res.string.files_add_files),
                onAction = onUploadNow
            )
        } else {
            ArzhivaGlassSurface(
                variant = ArzhivaGlassVariant.SOLID,
                shape = RoundedCornerShape(ArzhivaSpacing.RadiusCard),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(8.dp)) {
                    recentFiles.take(6).forEach { file ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onOpenFile(file.id, previewSequence) }
                                .padding(horizontal = 8.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            FileThumbnail(
                                file = file,
                                contentDescription = null,
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .border(1.dp, palette.borderHairline, RoundedCornerShape(10.dp))
                            )
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = file.name,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = palette.inkPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${Formatters.bytes(file.sizeBytes)} · ${Formatters.date(file.modifiedAt)}",
                                    style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                                    color = palette.inkSecondary,
                                    maxLines = 1
                                )
                            }
                            BackupStateBadge(file = file)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun VaultCollectionsPanel(
    favoriteFolders: List<DriveFolder>,
    showArchived: Boolean,
    showHidden: Boolean,
    onOpenFolder: (String) -> Unit,
    onOpenCollection: (CollectionType) -> Unit,
    onOpenChannels: () -> Unit,
    onOpenTrash: () -> Unit
) {
    val palette = LocalArzhivaPalette.current
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (favoriteFolders.isNotEmpty()) {
            ArzhivaSectionHeader(title = stringResource(Res.string.home_section_favorites))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(favoriteFolders, key = { it.id }) { folder ->
                    ArzhivaGlassSurface(
                        variant = ArzhivaGlassVariant.ELEVATED,
                        shape = RoundedCornerShape(12.dp),
                        onClick = { onOpenFolder(folder.id) }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Folder,
                                contentDescription = null,
                                tint = palette.accentPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = folder.name,
                                style = MaterialTheme.typography.labelLarge,
                                color = palette.inkPrimary,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }

        ArzhivaSectionHeader(title = "Shortcuts")
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            VaultShortcutTile(
                label = "Favorites",
                icon = Icons.Outlined.FavoriteBorder,
                tone = ArzhivaTone.AMBER,
                onClick = { onOpenCollection(CollectionType.FAVORITES) }
            )
            VaultShortcutTile(
                label = "Offline",
                icon = Icons.Outlined.CloudOff,
                tone = ArzhivaTone.TEAL,
                onClick = { onOpenCollection(CollectionType.AVAILABLE_OFFLINE) }
            )
            if (showArchived) {
                VaultShortcutTile(
                    label = "Archived",
                    icon = Icons.Outlined.Inventory2,
                    tone = ArzhivaTone.NEUTRAL,
                    onClick = { onOpenCollection(CollectionType.ARCHIVED) }
                )
            }
            if (showHidden) {
                VaultShortcutTile(
                    label = "Hidden",
                    icon = Icons.Outlined.Shield,
                    tone = ArzhivaTone.NEUTRAL,
                    onClick = { onOpenCollection(CollectionType.HIDDEN) }
                )
            }
            VaultShortcutTile(
                label = "Drives",
                icon = Icons.Outlined.Storage,
                tone = ArzhivaTone.NEUTRAL,
                onClick = onOpenChannels
            )
            VaultShortcutTile(
                label = "Trash",
                icon = Icons.Outlined.DeleteOutline,
                tone = ArzhivaTone.DANGER,
                onClick = onOpenTrash
            )
        }
    }
}

@Composable
private fun VaultShortcutTile(
    label: String,
    icon: ImageVector,
    tone: ArzhivaTone,
    onClick: () -> Unit
) {
    val palette = LocalArzhivaPalette.current
    ArzhivaGlassSurface(
        variant = ArzhivaGlassVariant.ELEVATED,
        shape = RoundedCornerShape(14.dp),
        onClick = onClick
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = when (tone) {
                    ArzhivaTone.TEAL -> palette.accentPrimary
                    ArzhivaTone.COBALT -> palette.telemetryCobalt
                    ArzhivaTone.AMBER -> palette.vaultAmber
                    ArzhivaTone.DANGER -> palette.statusDanger
                    ArzhivaTone.SUCCESS -> palette.statusSuccess
                    ArzhivaTone.NEUTRAL -> palette.inkSecondary
                },
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = palette.inkPrimary
            )
        }
    }
}
