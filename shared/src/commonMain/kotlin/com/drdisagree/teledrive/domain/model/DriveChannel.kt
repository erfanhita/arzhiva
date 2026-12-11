package com.drdisagree.teledrive.domain.model

data class DriveChannel(
    val chatId: Long,
    val title: String,
    val fileCount: Int,
    val remoteFileCount: Int,
    val storedBytes: Long,
    val backupFolders: Set<String>,
    val pausedBackupFolders: Set<String> = emptySet(),
    val photoPath: String?,
    val isActive: Boolean,
    val isIndexed: Boolean,
    val lastOpenedAt: Long,
    val lockedFiles: Int = 0
) {

    /** The part the user chose, empty for a drive that was never named. */
    val label: String
        get() = when {
            title == DRIVE_PREFIX || title.startsWith("$DRIVE_PREFIX ") ->
                title.removePrefix(DRIVE_PREFIX).trim()

            title == LEGACY_DRIVE_PREFIX || title.startsWith("$LEGACY_DRIVE_PREFIX ") ->
                title.removePrefix(LEGACY_DRIVE_PREFIX).trim()

            else -> title.trim()
        }

    val activeBackupFolders: Set<String>
        get() = backupFolders - pausedBackupFolders

    val displayName: String
        get() = label.ifEmpty { DRIVE_PREFIX }

    companion object {
        const val DRIVE_PREFIX = "ARZHIVA"
        private const val LEGACY_DRIVE_PREFIX = "TeleDrive"
    }
}
