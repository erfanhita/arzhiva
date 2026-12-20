package com.arzhiva.domain.storage

import kotlinx.serialization.Serializable

@Serializable
data class S3CredentialsConfig(
    val endpointUrl: String,
    val region: String = "us-east-1",
    val bucket: String,
    val accessKey: String,
    val secretKey: String,
    val pathStyle: Boolean = true,
    val basePrefix: String = ""
)

@Serializable
data class WebDavCredentialsConfig(
    val baseUrl: String,
    val username: String = "",
    val password: String = "",
    val rootPath: String = ""
)

@Serializable
data class SmbCredentialsConfig(
    val host: String,
    val port: Int = 445,
    val shareName: String,
    val domain: String = "",
    val username: String = "",
    val password: String = "",
    val rootPath: String = ""
)

@Serializable
data class SftpCredentialsConfig(
    val host: String,
    val port: Int = 22,
    val username: String,
    val password: String = "",
    val privateKeyPem: String = "",
    val rootPath: String = "/"
)

@Serializable
data class GoogleDriveCredentialsConfig(
    val clientId: String,
    val clientSecret: String = "",
    val accessToken: String = "",
    val refreshToken: String = "",
    val expiresAtEpochSec: Long = 0L,
    val scope: String = DRIVE_FILE_SCOPE,
    val accountEmail: String = "",
    val rootFolderId: String = "",
    val rootFolderName: String = DEFAULT_ROOT_FOLDER_NAME,
    val useFullDriveScope: Boolean = false
) {
    companion object {
        const val DRIVE_FILE_SCOPE = "https://www.googleapis.com/auth/drive.file"
        const val DRIVE_APPDATA_SCOPE = "https://www.googleapis.com/auth/drive.appdata"
        const val FULL_DRIVE_SCOPE = "https://www.googleapis.com/auth/drive"
        const val DEFAULT_ROOT_FOLDER_NAME = "ARZHIVA"
    }
}

/**
 * Default OAuth 2.0 client configuration injected by each platform shell (Android BuildConfig /
 * Desktop `.env`). Blank values mean the user must supply a Custom Client ID (BYOK) in the wizard.
 */
data class GoogleDriveOAuthClientConfig(
    val clientId: String = "",
    val clientSecret: String = ""
) {
    val isConfigured: Boolean get() = clientId.isNotBlank()
}
