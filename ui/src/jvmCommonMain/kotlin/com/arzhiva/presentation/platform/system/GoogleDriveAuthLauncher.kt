package com.arzhiva.presentation.platform.system

import androidx.compose.runtime.staticCompositionLocalOf
import com.arzhiva.core.common.AppError
import com.arzhiva.core.common.AppResult
import com.arzhiva.domain.storage.GoogleDriveCredentialsConfig
import com.arzhiva.domain.storage.GoogleDriveOAuthClientConfig

data class GoogleDriveAuthRequest(
    val clientId: String,
    val clientSecret: String = "",
    val useFullDriveScope: Boolean = false,
    val rootFolderName: String = GoogleDriveCredentialsConfig.DEFAULT_ROOT_FOLDER_NAME
)

fun interface GoogleDriveAuthLauncher {
    suspend fun authorize(request: GoogleDriveAuthRequest): AppResult<GoogleDriveCredentialsConfig>
}

val LocalGoogleDriveAuthLauncher = staticCompositionLocalOf<GoogleDriveAuthLauncher> {
    GoogleDriveAuthLauncher {
        AppResult.Failure(
            AppError.UnsupportedOperation("Google Drive sign-in is not available on this platform.")
        )
    }
}

val LocalGoogleDriveOAuthClientConfig = staticCompositionLocalOf {
    GoogleDriveOAuthClientConfig()
}
