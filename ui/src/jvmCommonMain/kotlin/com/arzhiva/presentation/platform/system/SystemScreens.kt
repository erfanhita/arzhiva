package com.arzhiva.presentation.platform.system

import androidx.compose.runtime.staticCompositionLocalOf

interface SystemScreens {

    fun openAppSettings()

    fun openAllFilesAccess()

    fun openBatteryOptimization()

    fun openWebDavInFileManager(endpointUrl: String): Boolean = false

    fun openSystemFilesApp(): Boolean = false

    fun openYouTubeSignIn(isPersian: Boolean = false, onFinished: (Boolean) -> Unit): Boolean = false
}

val LocalSystemScreens = staticCompositionLocalOf<SystemScreens> {
    error("SystemScreens is not provided")
}
