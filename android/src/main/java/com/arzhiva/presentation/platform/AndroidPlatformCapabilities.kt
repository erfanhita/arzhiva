package com.arzhiva.presentation.platform

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import com.arzhiva.BuildConfig
import com.arzhiva.presentation.platform.system.PlatformCapabilities

class AndroidPlatformCapabilities(context: Context) : PlatformCapabilities {

    override val supportsAutoBackup: Boolean = true

    override val supportsBackupConditions: Boolean = true

    override val supportsStartWithComputer: Boolean = false

    override val requiresPermissions: Boolean = true

    override val supportsAppLock: Boolean = true

    override val supportsScreenCaptureBlocking: Boolean = true

    override val supportsDynamicColor: Boolean =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

    override val usesPointerSelection: Boolean = false

    override val usesRemoteControl: Boolean =
        context.packageManager.hasSystemFeature(PackageManager.FEATURE_LEANBACK)

    override val supportsPullToRefresh: Boolean = !usesRemoteControl

    override val isIranStoreBuild: Boolean = BuildConfig.IS_IRAN_STORE

    override val storeChannel: String = BuildConfig.STORE_CHANNEL
}
