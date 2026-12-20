package com.arzhiva.presentation.home

import com.arzhiva.presentation.common.CloudStorageUsage
import com.arzhiva.presentation.permissions.AppPermission
import com.arzhiva.core.telegram.TelegramConnectionState
import com.arzhiva.domain.model.BackupHold
import com.arzhiva.domain.model.BackupSession
import com.arzhiva.domain.model.DriveChannel
import com.arzhiva.domain.model.DriveFile
import com.arzhiva.domain.model.DriveFolder
import com.arzhiva.domain.model.StorageSlice
import com.arzhiva.domain.storage.StorageProviderType
import com.arzhiva.domain.storage.StorageSource

data class DeviceStorageInfo(
    val freeBytes: Long = 0L,
    val totalBytes: Long = 0L,
    val downloadsCount: Int = 0,
    val downloadsBytes: Long = 0L
) {
    val usedBytes: Long
        get() = (totalBytes - freeBytes).coerceAtLeast(0L)

    val usedFraction: Float
        get() = if (totalBytes > 0L) (usedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f) else 0f
}

data class HomeUiState(
    val loading: Boolean = true,
    val connection: TelegramConnectionState = TelegramConnectionState.CONNECTING,
    val offline: Boolean = false,
    val totalFiles: Int = 0,
    val remoteBytes: Long = 0,
    val backedUpCount: Int = 0,
    val pendingCount: Int = 0,
    val localOnlyCount: Int = 0,
    val failedCount: Int = 0,
    val recentFiles: List<DriveFile> = emptyList(),
    val favoriteFolders: List<DriveFolder> = emptyList(),
    val activeBackup: BackupSession? = null,
    val missingPermissions: List<AppPermission> = emptyList(),
    val backupFoldersSelected: Boolean = true,
    val showArchivedSection: Boolean = false,
    val showHiddenSection: Boolean = false,
    val showRecentSection: Boolean = true,
    val rebuilding: Boolean = false,
    val appLockEnabled: Boolean = false,
    val activeTransferCount: Int = 0,
    val offlineBytes: Long = 0,
    val backupHold: BackupHold? = null,
    val activeChannel: DriveChannel? = null,
    val storage: List<StorageSlice> = emptyList(),
    val autoBackupEnabled: Boolean = false,
    val lastBackupAt: Long? = null,
    val sources: List<StorageSource> = emptyList(),
    val deviceStorage: DeviceStorageInfo? = null,
    val isTelegramConfigured: Boolean = false,
    val hasSupportedDevelopment: Boolean = false,
    val cloudQuotas: Map<String, CloudStorageUsage> = emptyMap()
) {
    val connectedClouds: List<StorageSource>
        get() = sources.filter { source ->
            source.type != StorageProviderType.LOCAL &&
                (source.type != StorageProviderType.TELEGRAM || isTelegramConfigured)
        }

    val hasConnectedCloud: Boolean
        get() = connectedClouds.isNotEmpty() || isTelegramConfigured

    val totalKnownCloudUsedBytes: Long
        get() = (if (isTelegramConfigured) remoteBytes else 0L) +
            cloudQuotas.values.sumOf { it.usedBytes }
}
