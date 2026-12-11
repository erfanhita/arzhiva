package com.drdisagree.teledrive.presentation.channels

import com.drdisagree.teledrive.presentation.designsystem.icons.ArzhivaIcons as Icons
import com.drdisagree.teledrive.presentation.designsystem.icons.filled.Archive
import com.drdisagree.teledrive.presentation.designsystem.icons.filled.Cloud
import com.drdisagree.teledrive.presentation.designsystem.icons.filled.Description
import com.drdisagree.teledrive.presentation.designsystem.icons.filled.Favorite
import com.drdisagree.teledrive.presentation.designsystem.icons.filled.Folder
import com.drdisagree.teledrive.presentation.designsystem.icons.filled.Lock
import com.drdisagree.teledrive.presentation.designsystem.icons.filled.Movie
import com.drdisagree.teledrive.presentation.designsystem.icons.filled.MusicNote
import com.drdisagree.teledrive.presentation.designsystem.icons.filled.Photo
import com.drdisagree.teledrive.presentation.designsystem.icons.filled.School
import com.drdisagree.teledrive.presentation.designsystem.icons.filled.Star
import com.drdisagree.teledrive.presentation.designsystem.icons.filled.Work
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector

internal object DrivePicturePresets {

    val icons: List<ImageVector> = listOf(
        Icons.Filled.Folder,
        Icons.Filled.Photo,
        Icons.Filled.Movie,
        Icons.Filled.MusicNote,
        Icons.Filled.Description,
        Icons.Filled.Archive,
        Icons.Filled.Work,
        Icons.Filled.School,
        Icons.Filled.Favorite,
        Icons.Filled.Star,
        Icons.Filled.Cloud,
        Icons.Filled.Lock
    )

    val colors: List<Color> = listOf(
        Color(0xFF1E88E5),
        Color(0xFF8E24AA),
        Color(0xFFD81B60),
        Color(0xFFE53935),
        Color(0xFFEF6C00),
        Color(0xFF43A047),
        Color(0xFF00897B),
        Color(0xFF546E7A)
    )
}
