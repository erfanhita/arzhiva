package com.drdisagree.teledrive.presentation.components.file

import com.drdisagree.teledrive.presentation.designsystem.icons.ArzhivaIcons as Icons
import com.drdisagree.teledrive.presentation.designsystem.icons.automirrored.outlined.InsertDriveFile
import com.drdisagree.teledrive.presentation.designsystem.icons.outlined.Archive
import com.drdisagree.teledrive.presentation.designsystem.icons.outlined.AudioFile
import com.drdisagree.teledrive.presentation.designsystem.icons.outlined.Description
import com.drdisagree.teledrive.presentation.designsystem.icons.outlined.Image
import com.drdisagree.teledrive.presentation.designsystem.icons.outlined.VideoFile
import androidx.compose.ui.graphics.vector.ImageVector
import com.drdisagree.teledrive.domain.model.FileCategory

fun iconFor(category: FileCategory): ImageVector = when (category) {
    FileCategory.IMAGE -> Icons.Outlined.Image
    FileCategory.VIDEO -> Icons.Outlined.VideoFile
    FileCategory.AUDIO -> Icons.Outlined.AudioFile
    FileCategory.DOCUMENT -> Icons.Outlined.Description
    FileCategory.ARCHIVE -> Icons.Outlined.Archive
    FileCategory.OTHER -> Icons.AutoMirrored.Outlined.InsertDriveFile
}
