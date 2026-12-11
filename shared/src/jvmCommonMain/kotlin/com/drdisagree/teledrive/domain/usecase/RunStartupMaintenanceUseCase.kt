package com.drdisagree.teledrive.domain.usecase

import com.drdisagree.teledrive.core.publish.PublishScheduler
import com.drdisagree.teledrive.core.transfer.MaintenanceScheduler
import com.drdisagree.teledrive.domain.repository.DriveMaintenance
import com.drdisagree.teledrive.domain.repository.FileRepository
import com.drdisagree.teledrive.domain.repository.SettingsRepository
import com.drdisagree.teledrive.domain.repository.TransferRepository
import com.drdisagree.teledrive.domain.repository.TrashRepository
import kotlinx.coroutines.flow.first

/**
 * Runs the startup recovery and maintenance sequence shared by Android and Desktop entry points.
 */
class RunStartupMaintenanceUseCase(
    private val transferRepository: TransferRepository,
    private val fileRepository: FileRepository,
    private val driveMaintenance: DriveMaintenance,
    private val publishScheduler: PublishScheduler,
    private val trashRepository: TrashRepository,
    private val settingsRepository: SettingsRepository,
    private val maintenanceScheduler: MaintenanceScheduler
) {
    suspend operator fun invoke(repairLegacyOwnership: Boolean = true) {
        runCatching { transferRepository.recoverOrphanedTransfers() }
        runCatching { fileRepository.sweepImportOrphans() }
        if (repairLegacyOwnership) {
            runCatching { driveMaintenance.repairOwnershipOnce() }
        }
        runCatching { driveMaintenance.refileStrayFiles() }
        publishScheduler.kick()
        runCatching { trashRepository.repairTrashTree() }
        val prefs = settingsRepository.preferences.first()
        maintenanceScheduler.scheduleAll(
            backupEnabled = prefs.autoBackupEnabled && prefs.backupIntervalHours > 0,
            backupIntervalHours = prefs.backupIntervalHours,
            wifiOnly = prefs.backupWifiOnly,
            chargingOnly = prefs.backupChargingOnly,
            instantBackup = prefs.instantBackupEnabled,
            updateChecks = prefs.updateCheckEnabled
        )
    }
}
