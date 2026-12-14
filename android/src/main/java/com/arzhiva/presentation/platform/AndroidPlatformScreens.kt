package com.arzhiva.presentation.platform

import androidx.compose.runtime.Composable
import com.arzhiva.presentation.preview.PreviewScreen
import com.arzhiva.presentation.platform.system.PlatformScreens

object AndroidPlatformScreens : PlatformScreens {

    @Composable
    override fun Preview(onBack: () -> Unit, onEditNote: (String, String) -> Unit) {
        PreviewScreen(onBack = onBack, onEditNote = onEditNote)
    }
}
