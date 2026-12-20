package com.arzhiva.presentation.home

import com.arzhiva.core.network.NetworkStatus
import com.arzhiva.presentation.permissions.AppPermission
import com.arzhiva.core.telegram.TelegramConnectionState
import com.arzhiva.domain.model.BackupHold
import com.arzhiva.domain.model.BackupSession
import com.arzhiva.domain.model.DriveChannel

internal data class HomeMisc(
    val syncing: Boolean,
    val session: BackupSession?,
    val connection: TelegramConnectionState,
    val network: NetworkStatus,
    val missing: List<AppPermission>,
    val activeDrive: DriveChannel?,
    val autoBackupEnabled: Boolean,
    val appLockEnabled: Boolean,
    val showArchivedSection: Boolean,
    val showHiddenSection: Boolean,
    val showRecentSection: Boolean,
    val backupHold: BackupHold?,
    val isTelegramConfigured: Boolean = false,
    val hasSupportedDevelopment: Boolean = false
)
