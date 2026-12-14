package com.arzhiva.presentation.platform.system

import androidx.compose.runtime.staticCompositionLocalOf
import com.arzhiva.presentation.permissions.AppPermission

fun interface PermissionRequester {

    fun request(permissions: List<AppPermission>, onDone: () -> Unit)
}

val LocalPermissionRequester = staticCompositionLocalOf<PermissionRequester> {
    error("PermissionRequester is not provided")
}
