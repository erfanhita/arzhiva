package com.arzhiva.presentation.home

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
import com.arzhiva.presentation.designsystem.icons.ArzhivaIcons as Icons
import com.arzhiva.presentation.designsystem.icons.automirrored.rounded.ArrowForward
import com.arzhiva.presentation.designsystem.icons.filled.Add
import com.arzhiva.presentation.designsystem.icons.filled.Cloud
import com.arzhiva.presentation.designsystem.icons.filled.CloudQueue
import com.arzhiva.presentation.designsystem.icons.filled.CloudSync
import com.arzhiva.presentation.designsystem.icons.filled.Download
import com.arzhiva.presentation.designsystem.icons.filled.FolderOpen
import com.arzhiva.presentation.designsystem.icons.filled.Lock
import com.arzhiva.presentation.designsystem.icons.filled.Storage
import com.arzhiva.presentation.designsystem.icons.outlined.CloudOff
import com.arzhiva.presentation.designsystem.icons.outlined.CloudUpload
import com.arzhiva.presentation.designsystem.icons.outlined.DeleteOutline
import com.arzhiva.presentation.designsystem.icons.outlined.DriveFolderUpload
import com.arzhiva.presentation.designsystem.icons.outlined.EditNote
import com.arzhiva.presentation.designsystem.icons.outlined.FavoriteBorder
import com.arzhiva.presentation.designsystem.icons.outlined.Folder
import com.arzhiva.presentation.designsystem.icons.outlined.Inventory2
import com.arzhiva.presentation.designsystem.icons.outlined.PhotoLibrary
import com.arzhiva.presentation.designsystem.icons.outlined.Shield
import com.arzhiva.presentation.designsystem.icons.outlined.Storage
import com.arzhiva.presentation.designsystem.icons.outlined.SwapVert
import com.arzhiva.presentation.designsystem.icons.outlined.Sync
import com.arzhiva.presentation.designsystem.icons.outlined.VerifiedUser
import com.arzhiva.presentation.designsystem.icons.rounded.Cancel
import com.arzhiva.presentation.designsystem.icons.rounded.Pause
import com.arzhiva.presentation.designsystem.icons.rounded.PlayArrow
import com.arzhiva.presentation.designsystem.icons.rounded.Settings
import com.arzhiva.presentation.designsystem.icons.rounded.Upload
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.arzhiva.domain.model.BackupSessionStatus
import com.arzhiva.domain.model.DriveFile
import com.arzhiva.domain.model.DriveFolder
import com.arzhiva.domain.model.FileCategory
import com.arzhiva.domain.model.FileSortField
import com.arzhiva.domain.model.SortDirection
import com.arzhiva.domain.model.StorageSlice
import com.arzhiva.domain.repository.StorageSourceRepository
import com.arzhiva.domain.storage.StorageProviderType
import com.arzhiva.presentation.collection.CollectionType
import com.arzhiva.presentation.common.AgeBucket
import com.arzhiva.presentation.common.Formatters
import com.arzhiva.presentation.common.add
import com.arzhiva.presentation.common.extractedAccountEmail
import com.arzhiva.presentation.common.localizedDisplayName
import com.arzhiva.presentation.common.localizedLabel
import com.arzhiva.presentation.common.localizedShortName
import com.arzhiva.presentation.components.file.BackupStateBadge
import com.arzhiva.presentation.components.file.FileThumbnail
import com.arzhiva.presentation.components.file.chartColor
import com.arzhiva.presentation.components.file.label
import com.arzhiva.presentation.designsystem.LocalArzhivaPalette
import com.arzhiva.presentation.designsystem.ArzhivaBadgeChip
import com.arzhiva.presentation.designsystem.ArzhivaEmptyState
import com.arzhiva.presentation.designsystem.ArzhivaGlassIconButton
import com.arzhiva.presentation.designsystem.ArzhivaGlassSurface
import com.arzhiva.presentation.designsystem.ArzhivaGlassVariant
import com.arzhiva.presentation.designsystem.ArzhivaIconTile
import com.arzhiva.presentation.designsystem.ArzhivaPrimaryButton
import com.arzhiva.presentation.designsystem.ArzhivaProgressTrack
import com.arzhiva.presentation.designsystem.ArzhivaSecondaryButton
import com.arzhiva.presentation.designsystem.ArzhivaSectionHeader
import com.arzhiva.presentation.designsystem.ArzhivaSkeletonBox
import com.arzhiva.presentation.designsystem.ArzhivaSpacing
import com.arzhiva.presentation.designsystem.ArzhivaTone
import com.arzhiva.presentation.designsystem.arzhivaPressScale
import com.arzhiva.presentation.designsystem.desktopHorizontalScroll
import com.arzhiva.presentation.preview.PreviewSequence
import com.arzhiva.resources.Res
import com.arzhiva.resources.common_active
import com.arzhiva.resources.common_add_cloud
import com.arzhiva.resources.common_age_days_short
import com.arzhiva.resources.common_age_hours_short
import com.arzhiva.resources.common_age_minutes_short
import com.arzhiva.resources.common_cancel
import com.arzhiva.resources.common_clouds_count_one
import com.arzhiva.resources.common_clouds_count_other
import com.arzhiva.resources.common_connect_cloud
import com.arzhiva.resources.common_files_count_one
import com.arzhiva.resources.common_files_count_other
import com.arzhiva.resources.common_manage
import com.arzhiva.resources.common_optional
import com.arzhiva.resources.common_pause
import com.arzhiva.resources.common_resume
import com.arzhiva.resources.common_sign_in_telegram
import com.arzhiva.resources.files_add_files
import com.arzhiva.resources.files_add_folder
import com.arzhiva.resources.home_active_transfers
import com.arzhiva.resources.home_add_another_cloud
import com.arzhiva.resources.home_auto_backup_connect_tg
import com.arzhiva.resources.home_auto_backup_title
import com.arzhiva.resources.home_back_up_pending
import com.arzhiva.resources.home_backing_up
import com.arzhiva.resources.home_backup_at
import com.arzhiva.resources.home_backup_auto_off
import com.arzhiva.resources.home_backup_just_now
import com.arzhiva.resources.home_backup_never
import com.arzhiva.resources.home_backup_settings_cd
import com.arzhiva.resources.home_cloud_connected_status
import com.arzhiva.resources.home_cloud_connect_prompt
import com.arzhiva.resources.home_cloud_free_remaining
import com.arzhiva.resources.home_cloud_storage
import com.arzhiva.resources.home_cloud_used_of_total
import com.arzhiva.resources.home_connect_cloud_cta
import com.arzhiva.resources.home_connect_cloud_headline
import com.arzhiva.resources.home_connect_cloud_hint
import com.arzhiva.resources.home_connect_tg_recent_desc
import com.arzhiva.resources.home_connect_tg_title
import com.arzhiva.resources.home_device_photos
import com.arzhiva.resources.home_device_storage
import com.arzhiva.resources.home_device_storage_free
import com.arzhiva.resources.home_downloads_subtitle_default
import com.arzhiva.resources.home_failed_count
import com.arzhiva.resources.home_folders_and_files
import com.arzhiva.resources.home_manual_backup
import com.arzhiva.resources.home_no_cloud_linked
import com.arzhiva.resources.home_no_files_desc
import com.arzhiva.resources.home_no_files_yet
import com.arzhiva.resources.home_not_backed_up_count
import com.arzhiva.resources.home_open_mydata_arrow
import com.arzhiva.resources.home_scan_now
import com.arzhiva.resources.home_scanning
import com.arzhiva.resources.home_section_favorites
import com.arzhiva.resources.home_section_recent
import com.arzhiva.resources.home_section_storage
import com.arzhiva.resources.home_session_progress
import com.arzhiva.resources.home_shortcuts_title
import com.arzhiva.resources.home_sign_in_arrow
import com.arzhiva.resources.home_storage_percent
import com.arzhiva.resources.home_storage_percent_min
import com.arzhiva.resources.home_transfers_active_hint
import com.arzhiva.resources.home_transfers_idle_hint
import com.arzhiva.resources.home_transfers_offline_hint
import com.arzhiva.resources.home_transfers_title
import com.arzhiva.resources.home_upload_count
import com.arzhiva.resources.home_upload_from_device
import com.arzhiva.resources.home_waiting_count
import com.arzhiva.resources.nav_archived
import com.arzhiva.resources.nav_drives_short
import com.arzhiva.resources.nav_favorites
import com.arzhiva.resources.nav_hidden
import com.arzhiva.resources.nav_my_data
import com.arzhiva.resources.nav_offline_short
import com.arzhiva.resources.nav_trash
import com.arzhiva.resources.note_new
import com.arzhiva.resources.provider_google_drive
import com.arzhiva.resources.source_downloads
import com.arzhiva.resources.source_this_device
import com.arzhiva.resources.src_gdrive_subtitle
import com.arzhiva.resources.src_s3_subtitle
import com.arzhiva.resources.src_s3_title
import com.arzhiva.resources.src_telegram_subtitle
import com.arzhiva.resources.src_telegram_title
import com.arzhiva.resources.src_webdav_subtitle
import com.arzhiva.resources.src_webdav_title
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
                .desktopHorizontalScroll(rememberScrollState()),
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
    onUploadPending: () -> Unit,
    onConnectTelegram: () -> Unit = onUploadPending,
    onOpenSource: (String) -> Unit = {},
    onOpenChannels: () -> Unit = {},
    onQuickConnectProvider: (StorageProviderType?) -> Unit = { onOpenChannels() }
) {
    val palette = LocalArzhivaPalette.current
    val deviceStorage = state.deviceStorage
    val connectedClouds = state.connectedClouds
    val nonTelegramClouds = remember(connectedClouds) {
        connectedClouds.filter { it.type != StorageProviderType.TELEGRAM }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // 1. Device Storage (always visible, decoupled from cloud login)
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
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = stringResource(Res.string.home_device_storage),
                            style = MaterialTheme.typography.labelLarge,
                            color = palette.inkSecondary
                        )
                        Text(
                            text = if (deviceStorage != null) {
                                stringResource(Res.string.home_device_storage_free, Formatters.bytes(deviceStorage.freeBytes))
                            } else {
                                stringResource(Res.string.source_this_device)
                            },
                            style = MaterialTheme.typography.titleMedium,
                            color = palette.inkPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (deviceStorage != null) {
                        ArzhivaBadgeChip(
                            text = "${Formatters.bytes(deviceStorage.usedBytes)} / ${Formatters.bytes(deviceStorage.totalBytes)}",
                            tone = if (deviceStorage.usedFraction > 0.9f) ArzhivaTone.DANGER else ArzhivaTone.TEAL,
                            forceLtrText = true
                        )
                    }
                }

                if (deviceStorage != null) {
                    ArzhivaProgressTrack(
                        progress = deviceStorage.usedFraction,
                        color = if (deviceStorage.usedFraction > 0.9f) palette.statusDanger else palette.accentPrimary
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    DeviceStorageShortcutTile(
                        title = stringResource(Res.string.source_this_device),
                        subtitle = stringResource(Res.string.home_folders_and_files),
                        icon = Icons.Filled.FolderOpen,
                        tint = palette.accentPrimary,
                        onClick = { onOpenSource(StorageSourceRepository.LOCAL_DEVICE_SOURCE_ID) },
                        modifier = Modifier.weight(1f)
                    )
                    DeviceStorageShortcutTile(
                        title = stringResource(Res.string.source_downloads),
                        subtitle = if (deviceStorage != null) {
                            val n = deviceStorage.downloadsCount
                            val countText = stringResource(
                                if (n == 1) Res.string.common_files_count_one else Res.string.common_files_count_other,
                                n
                            )
                            "$countText · \u2066${Formatters.bytes(deviceStorage.downloadsBytes)}\u2069"
                        } else {
                            stringResource(Res.string.home_downloads_subtitle_default)
                        },
                        icon = Icons.Filled.Download,
                        tint = palette.telemetryCobalt,
                        onClick = { onOpenSource(StorageSourceRepository.LOCAL_DOWNLOADS_SOURCE_ID) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // 2. Cloud Storage (true multi-cloud equality: shows every connected cloud with live quota/usage)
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
                val totalKnownUsed = state.totalKnownCloudUsedBytes
                val totalCloudCount = (if (state.isTelegramConfigured) 1 else 0) + nonTelegramClouds.size
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = stringResource(Res.string.home_cloud_storage),
                            style = MaterialTheme.typography.labelLarge,
                            color = palette.inkSecondary
                        )
                        Text(
                            text = when {
                                !state.hasConnectedCloud -> stringResource(Res.string.home_connect_cloud_headline)
                                totalKnownUsed > 0L -> Formatters.bytes(totalKnownUsed)
                                else -> stringResource(
                                    if (totalCloudCount == 1) Res.string.common_clouds_count_one else Res.string.common_clouds_count_other,
                                    totalCloudCount
                                )
                            },
                            style = if (state.hasConnectedCloud && totalKnownUsed > 0L) {
                                MaterialTheme.typography.displaySmall
                            } else {
                                MaterialTheme.typography.headlineSmall
                            },
                            color = palette.inkPrimary
                        )
                    }
                    ArzhivaBadgeChip(
                        text = when {
                            !state.hasConnectedCloud -> stringResource(Res.string.common_optional)
                            else -> stringResource(
                                if (totalCloudCount == 1) Res.string.common_clouds_count_one else Res.string.common_clouds_count_other,
                                totalCloudCount
                            )
                        },
                        tone = if (state.hasConnectedCloud) ArzhivaTone.TEAL else ArzhivaTone.NEUTRAL,
                        forceLtrText = totalCloudCount > 0
                    )
                }

                if (!state.hasConnectedCloud) {
                    Text(
                        text = stringResource(Res.string.home_connect_cloud_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.inkSecondary
                    )
                    // 2×2 Quick-Connect Provider Grid
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            QuickConnectProviderTile(
                                title = stringResource(Res.string.provider_google_drive),
                                subtitle = stringResource(Res.string.src_gdrive_subtitle),
                                icon = Icons.Filled.Cloud,
                                tint = palette.telemetryCobalt,
                                onClick = { onQuickConnectProvider(StorageProviderType.GOOGLE_DRIVE) },
                                modifier = Modifier.weight(1f)
                            )
                            QuickConnectProviderTile(
                                title = stringResource(Res.string.src_telegram_title),
                                subtitle = stringResource(Res.string.src_telegram_subtitle),
                                icon = Icons.Filled.CloudQueue,
                                tint = palette.accentPrimary,
                                onClick = { onQuickConnectProvider(StorageProviderType.TELEGRAM) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            QuickConnectProviderTile(
                                title = stringResource(Res.string.src_s3_title),
                                subtitle = stringResource(Res.string.src_s3_subtitle),
                                icon = Icons.Filled.Storage,
                                tint = palette.vaultAmber,
                                onClick = { onQuickConnectProvider(StorageProviderType.S3) },
                                modifier = Modifier.weight(1f)
                            )
                            QuickConnectProviderTile(
                                title = stringResource(Res.string.src_webdav_title),
                                subtitle = stringResource(Res.string.src_webdav_subtitle),
                                icon = Icons.Filled.CloudSync,
                                tint = palette.statusSuccess,
                                onClick = { onQuickConnectProvider(StorageProviderType.WEBDAV) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                    ArzhivaPrimaryButton(
                        text = stringResource(Res.string.home_connect_cloud_cta),
                        icon = Icons.Outlined.CloudUpload,
                        onClick = onOpenChannels,
                        modifier = Modifier.fillMaxWidth()
                    )
                } else {
                    // Equal multi-cloud cards for every non-Telegram cloud (Google Drive, S3, WebDAV, SMB, SFTP)
                    if (nonTelegramClouds.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            nonTelegramClouds.forEach { cloud ->
                                val quota = state.cloudQuotas[cloud.id]
                                val (cloudIcon, cloudTint) = when (cloud.type) {
                                    StorageProviderType.GOOGLE_DRIVE -> Icons.Filled.Cloud to palette.telemetryCobalt
                                    StorageProviderType.S3 -> Icons.Filled.Storage to palette.vaultAmber
                                    StorageProviderType.WEBDAV -> Icons.Filled.CloudSync to palette.statusSuccess
                                    StorageProviderType.SMB -> Icons.Filled.Storage to palette.vaultAmber
                                    StorageProviderType.SFTP -> Icons.Filled.Lock to palette.accentPrimary
                                    else -> Icons.Filled.CloudQueue to palette.telemetryCobalt
                                }
                                ArzhivaGlassSurface(
                                    variant = ArzhivaGlassVariant.ELEVATED,
                                    shape = RoundedCornerShape(14.dp),
                                    onClick = { onOpenSource(cloud.id) },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 11.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            ArzhivaIconTile(
                                                icon = cloudIcon,
                                                tint = cloudTint,
                                                size = 36.dp,
                                                iconSize = 18.dp,
                                                cornerRadius = 10.dp
                                            )
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = cloud.localizedShortName(),
                                                    style = MaterialTheme.typography.labelLarge,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = palette.inkPrimary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = if (quota != null && quota.hasQuota) {
                                                        stringResource(
                                                            Res.string.home_cloud_free_remaining,
                                                            Formatters.bytes(quota.freeBytes)
                                                        )
                                                    } else {
                                                        cloud.extractedAccountEmail()?.let { "\u2066$it\u2069" }
                                                            ?: cloud.type.localizedLabel()
                                                    },
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = palette.inkSecondary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            if (quota != null && quota.hasQuota) {
                                                ArzhivaBadgeChip(
                                                    text = stringResource(
                                                        Res.string.home_cloud_used_of_total,
                                                        Formatters.bytes(quota.usedBytes),
                                                        Formatters.bytes(quota.totalBytes)
                                                    ),
                                                    tone = if (quota.usedFraction > 0.9f) ArzhivaTone.DANGER else ArzhivaTone.COBALT,
                                                    forceLtrText = true
                                                )
                                            } else {
                                                ArzhivaBadgeChip(
                                                    text = stringResource(Res.string.home_cloud_connected_status),
                                                    tone = ArzhivaTone.TEAL
                                                )
                                            }
                                        }
                                        if (quota != null && quota.hasQuota) {
                                            ArzhivaProgressTrack(
                                                progress = quota.usedFraction,
                                                color = if (quota.usedFraction > 0.9f) palette.statusDanger else cloudTint
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Equal Telegram vault card inside the same multi-cloud section
                    if (state.isTelegramConfigured) {
                        val tgTargetSourceId = state.activeChannel?.let { "tg:${it.chatId}" }
                        ArzhivaGlassSurface(
                            variant = ArzhivaGlassVariant.ELEVATED,
                            shape = RoundedCornerShape(14.dp),
                            onClick = {
                                if (tgTargetSourceId != null) onOpenSource(tgTargetSourceId)
                                else onOpenChannels()
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 11.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    ArzhivaIconTile(
                                        icon = Icons.Filled.CloudQueue,
                                        tint = palette.accentPrimary,
                                        size = 36.dp,
                                        iconSize = 18.dp,
                                        cornerRadius = 10.dp
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = state.activeChannel?.displayName
                                                ?: stringResource(Res.string.src_telegram_title),
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.SemiBold,
                                            color = palette.inkPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = stringResource(
                                                if (state.totalFiles == 1) Res.string.common_files_count_one else Res.string.common_files_count_other,
                                                state.totalFiles
                                            ),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = palette.inkSecondary
                                        )
                                    }
                                    ArzhivaBadgeChip(
                                        text = Formatters.bytes(state.remoteBytes),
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

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ArzhivaSecondaryButton(
                            text = stringResource(Res.string.home_add_another_cloud),
                            icon = Icons.Filled.Add,
                            onClick = { onQuickConnectProvider(null) },
                            modifier = Modifier.weight(1f)
                        )
                        ArzhivaSecondaryButton(
                            text = stringResource(Res.string.common_manage),
                            icon = Icons.Outlined.Storage,
                            onClick = onOpenChannels
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickConnectProviderTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    tint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalArzhivaPalette.current
    ArzhivaGlassSurface(
        variant = ArzhivaGlassVariant.ELEVATED,
        shape = RoundedCornerShape(14.dp),
        onClick = onClick,
        modifier = modifier
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ArzhivaIconTile(
                icon = icon,
                tint = tint,
                size = 32.dp,
                iconSize = 17.dp,
                cornerRadius = 9.dp
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.inkPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.inkSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun DeviceStorageShortcutTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    tint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalArzhivaPalette.current
    ArzhivaGlassSurface(
        variant = ArzhivaGlassVariant.ELEVATED,
        shape = RoundedCornerShape(12.dp),
        onClick = onClick,
        modifier = modifier
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            ArzhivaIconTile(
                icon = icon,
                tint = tint,
                size = 34.dp,
                iconSize = 18.dp,
                cornerRadius = 10.dp
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.inkPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.inkSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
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
            ArzhivaIconTile(
                icon = Icons.Outlined.SwapVert,
                tint = if (isActive) palette.telemetryCobalt else palette.accentPrimary,
                size = 40.dp,
                iconSize = 20.dp,
                cornerRadius = 12.dp,
                backgroundColor = if (isActive) palette.telemetryCobaltSubtle else palette.surfaceElevated,
                borderColor = null
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = if (isActive) {
                        stringResource(Res.string.home_active_transfers, activeTransferCount)
                    } else {
                        stringResource(Res.string.home_transfers_title)
                    },
                    style = MaterialTheme.typography.titleSmall,
                    color = palette.inkPrimary
                )
                Text(
                    text = when {
                        isActive -> stringResource(Res.string.home_transfers_active_hint)
                        offlineBytes > 0 -> stringResource(Res.string.home_transfers_offline_hint, Formatters.bytes(offlineBytes))
                        else -> stringResource(Res.string.home_transfers_idle_hint)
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
                    ArzhivaIconTile(
                        icon = Icons.Outlined.VerifiedUser,
                        tint = palette.accentPrimary,
                        size = 34.dp,
                        iconSize = 18.dp,
                        cornerRadius = 10.dp
                    )
                    Column {
                        Text(
                            text = stringResource(Res.string.home_auto_backup_title),
                            style = MaterialTheme.typography.titleSmall,
                            color = palette.inkPrimary
                        )
                        val freshnessText = when {
                            !state.isTelegramConfigured -> stringResource(Res.string.home_auto_backup_connect_tg)
                            scanning -> stringResource(Res.string.home_scanning)
                            session != null -> stringResource(Res.string.home_backing_up)
                            !supportsAutoBackup -> stringResource(Res.string.home_manual_backup)
                            !state.autoBackupEnabled -> stringResource(Res.string.home_backup_auto_off)
                            state.lastBackupAt == null -> stringResource(Res.string.home_backup_never)
                            else -> when (val age = Formatters.relativeAge(state.lastBackupAt)) {
                                AgeBucket.JustNow -> stringResource(Res.string.home_backup_just_now)
                                is AgeBucket.Minutes -> stringResource(
                                    Res.string.home_backup_at,
                                    stringResource(Res.string.common_age_minutes_short, age.value)
                                )
                                is AgeBucket.Hours -> stringResource(
                                    Res.string.home_backup_at,
                                    stringResource(Res.string.common_age_hours_short, age.value)
                                )
                                is AgeBucket.Days -> stringResource(
                                    Res.string.home_backup_at,
                                    stringResource(Res.string.common_age_days_short, age.value)
                                )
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
                if (state.isTelegramConfigured) {
                    ArzhivaGlassIconButton(
                        icon = Icons.Rounded.Settings,
                        contentDescription = stringResource(Res.string.home_backup_settings_cd),
                        onClick = onConfigure
                    )
                }
            }

            if (!state.isTelegramConfigured) {
                ArzhivaSecondaryButton(
                    text = stringResource(Res.string.common_sign_in_telegram),
                    onClick = onScanNow,
                    modifier = Modifier.fillMaxWidth()
                )
            } else if (session != null) {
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
                            text = stringResource(Res.string.home_upload_count, state.localOnlyCount),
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
    isTelegramConfigured: Boolean = true,
    onOpenFile: (String, PreviewSequence) -> Unit,
    onOpenMyData: () -> Unit,
    onUploadNow: () -> Unit,
    onConnectTelegram: () -> Unit = onOpenMyData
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
                if (isTelegramConfigured) {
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
                            text = stringResource(Res.string.home_open_mydata_arrow),
                            style = MaterialTheme.typography.labelLarge,
                            color = palette.accentPrimary,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable(onClick = onOpenMyData)
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                } else {
                    Text(
                        text = stringResource(Res.string.home_sign_in_arrow),
                        style = MaterialTheme.typography.labelLarge,
                        color = palette.accentPrimary,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(onClick = onConnectTelegram)
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
        )

        if (!isTelegramConfigured) {
            ArzhivaEmptyState(
                icon = Icons.Outlined.CloudUpload,
                title = stringResource(Res.string.home_connect_tg_title),
                description = stringResource(Res.string.home_connect_tg_recent_desc),
                actionLabel = stringResource(Res.string.common_sign_in_telegram),
                onAction = onConnectTelegram
            )
        } else if (!loading && recentFiles.isEmpty()) {
            ArzhivaEmptyState(
                icon = Icons.Outlined.CloudUpload,
                title = stringResource(Res.string.home_no_files_yet),
                description = stringResource(Res.string.home_no_files_desc),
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

        ArzhivaSectionHeader(title = stringResource(Res.string.home_shortcuts_title))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            VaultShortcutTile(
                label = stringResource(Res.string.nav_favorites),
                icon = Icons.Outlined.FavoriteBorder,
                tone = ArzhivaTone.AMBER,
                onClick = { onOpenCollection(CollectionType.FAVORITES) }
            )
            VaultShortcutTile(
                label = stringResource(Res.string.nav_offline_short),
                icon = Icons.Outlined.CloudOff,
                tone = ArzhivaTone.TEAL,
                onClick = { onOpenCollection(CollectionType.AVAILABLE_OFFLINE) }
            )
            if (showArchived) {
                VaultShortcutTile(
                    label = stringResource(Res.string.nav_archived),
                    icon = Icons.Outlined.Inventory2,
                    tone = ArzhivaTone.NEUTRAL,
                    onClick = { onOpenCollection(CollectionType.ARCHIVED) }
                )
            }
            if (showHidden) {
                VaultShortcutTile(
                    label = stringResource(Res.string.nav_hidden),
                    icon = Icons.Outlined.Shield,
                    tone = ArzhivaTone.NEUTRAL,
                    onClick = { onOpenCollection(CollectionType.HIDDEN) }
                )
            }
            VaultShortcutTile(
                label = stringResource(Res.string.nav_drives_short),
                icon = Icons.Outlined.Storage,
                tone = ArzhivaTone.NEUTRAL,
                onClick = onOpenChannels
            )
            VaultShortcutTile(
                label = stringResource(Res.string.nav_trash),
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
