package com.drdisagree.teledrive.presentation.preview.player

import androidx.compose.foundation.layout.size
import com.drdisagree.teledrive.presentation.designsystem.icons.ArzhivaIcons as Icons
import com.drdisagree.teledrive.presentation.designsystem.icons.filled.FitScreen
import com.drdisagree.teledrive.presentation.designsystem.icons.filled.Fullscreen
import com.drdisagree.teledrive.presentation.designsystem.icons.filled.ZoomOutMap
import androidx.compose.ui.graphics.vector.ImageVector

enum class PlayerResizeMode(val icon: ImageVector, val description: String) {
    FIT(Icons.Filled.FitScreen, "Scaling: fit"),
    ZOOM(Icons.Filled.ZoomOutMap, "Scaling: crop to fill"),
    FILL(Icons.Filled.Fullscreen, "Scaling: stretch");

    fun next(): PlayerResizeMode = entries[(ordinal + 1) % entries.size]
}
