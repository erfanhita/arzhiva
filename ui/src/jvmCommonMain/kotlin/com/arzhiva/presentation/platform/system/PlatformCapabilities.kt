package com.arzhiva.presentation.platform.system

import androidx.compose.runtime.staticCompositionLocalOf

interface PlatformCapabilities {

    val supportsAutoBackup: Boolean

    val supportsBackupConditions: Boolean

    val supportsStartWithComputer: Boolean

    val requiresPermissions: Boolean

    val supportsPullToRefresh: Boolean

    val supportsAppLock: Boolean

    val supportsScreenCaptureBlocking: Boolean

    val supportsDynamicColor: Boolean

    val usesPointerSelection: Boolean

    val usesRemoteControl: Boolean

    val isIranStoreBuild: Boolean
        get() = false

    val storeChannel: String
        get() = "direct"
}

val LocalPlatformCapabilities = staticCompositionLocalOf<PlatformCapabilities> {
    error("PlatformCapabilities is not provided")
}
