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
    TELEGRAM(
        id = "telegram",
        displayName = "Telegram MTProto",
        isOperationalInPhase1 = true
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
    ),
    S3(
        id = "s3",
        displayName = "Amazon S3 / S3-Compatible",
        isOperationalInPhase1 = false
    ),
    WEBDAV(
        id = "webdav",
        displayName = "WebDAV",
        isOperationalInPhase1 = false
    ),
    LOCAL(
        id = "local",
        displayName = "Local Storage",
        isOperationalInPhase1 = false
    )
}
