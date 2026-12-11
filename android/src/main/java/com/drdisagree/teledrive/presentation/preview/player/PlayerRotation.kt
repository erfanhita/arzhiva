package com.drdisagree.teledrive.presentation.preview.player

import android.content.pm.ActivityInfo
import androidx.compose.foundation.layout.size
import com.drdisagree.teledrive.presentation.designsystem.icons.ArzhivaIcons as Icons
import com.drdisagree.teledrive.presentation.designsystem.icons.filled.ScreenLockLandscape
import com.drdisagree.teledrive.presentation.designsystem.icons.filled.ScreenLockPortrait
import com.drdisagree.teledrive.presentation.designsystem.icons.filled.ScreenRotation
import androidx.compose.ui.graphics.vector.ImageVector

internal enum class PlayerRotation(
    val icon: ImageVector,
    val description: String,
    val orientation: Int
) {
    AUTO(
        Icons.Filled.ScreenRotation,
        "Rotation: follow device",
        ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
    ),
    LANDSCAPE(
        Icons.Filled.ScreenLockLandscape,
        "Rotation: locked landscape",
        ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
    ),
    PORTRAIT(
        Icons.Filled.ScreenLockPortrait,
        "Rotation: locked portrait",
        ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
    );

    fun next(): PlayerRotation = entries[(ordinal + 1) % entries.size]

    companion object {
        fun of(orientation: Int?): PlayerRotation =
            entries.firstOrNull { it.orientation == orientation } ?: AUTO
    }
}
