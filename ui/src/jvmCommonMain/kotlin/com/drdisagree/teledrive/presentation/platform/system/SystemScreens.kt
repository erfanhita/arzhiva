package com.drdisagree.teledrive.presentation.platform.system

import androidx.compose.runtime.staticCompositionLocalOf

interface SystemScreens {

    fun openAppSettings()

    fun openAllFilesAccess()

    fun openBatteryOptimization()
}

val LocalSystemScreens = staticCompositionLocalOf<SystemScreens> {
    error("SystemScreens is not provided")
}
