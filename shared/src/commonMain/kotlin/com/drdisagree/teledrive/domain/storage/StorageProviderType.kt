package com.drdisagree.teledrive.domain.storage

/**
 * Supported storage backends. Phase 1 ships [TELEGRAM] operational; the remaining providers share
 * the same [StorageProvider] contract so future backends plug in without domain rewrites.
 */
enum class StorageProviderType(
    val id: String,
    val displayName: String,
    val isOperationalInPhase1: Boolean
) {
    LOCAL(
        id = "local",
        displayName = "Local Storage",
        isOperationalInPhase1 = false
    ),
    TELEGRAM(
        id = "telegram",
        displayName = "Telegram MTProto",
        isOperationalInPhase1 = true
    ),
    S3(
        id = "s3",
        displayName = "S3 / Compatible Cloud",
        isOperationalInPhase1 = false
    ),
    WEBDAV(
        id = "webdav",
        displayName = "WebDAV",
        isOperationalInPhase1 = false
    ),
    SMB(
        id = "smb",
        displayName = "SMB / Network Share",
        isOperationalInPhase1 = false
    ),
    SFTP(
        id = "sftp",
        displayName = "SFTP / SSH",
        isOperationalInPhase1 = false
    ),
    GOOGLE_DRIVE(
        id = "google_drive",
        displayName = "Google Drive",
        isOperationalInPhase1 = false
    ),
    ONEDRIVE(
        id = "onedrive",
        displayName = "Microsoft OneDrive",
        isOperationalInPhase1 = false
    ),
    DROPBOX(
        id = "dropbox",
        displayName = "Dropbox",
        isOperationalInPhase1 = false
    );

    companion object {
        fun fromIdOrName(raw: String?): StorageProviderType? =
            entries.firstOrNull {
                it.name.equals(raw, ignoreCase = true) || it.id.equals(raw, ignoreCase = true)
            }
    }
}
