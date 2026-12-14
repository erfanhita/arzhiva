package com.arzhiva.desktop.ui

import androidx.compose.runtime.Composable
import com.arzhiva.presentation.platform.system.PlatformScreens

object DesktopPlatformScreens : PlatformScreens {

    @Composable
    override fun Preview(onBack: () -> Unit, onEditNote: (String, String) -> Unit) {
        DesktopPreviewScreen(onBack = onBack)
    }
}
