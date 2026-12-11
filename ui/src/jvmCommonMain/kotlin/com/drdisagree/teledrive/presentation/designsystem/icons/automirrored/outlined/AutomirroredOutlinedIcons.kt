package com.drdisagree.teledrive.presentation.designsystem.icons.automirrored.outlined

import androidx.compose.ui.graphics.vector.ImageVector
import com.drdisagree.teledrive.presentation.designsystem.icons.ArzhivaIcons
import com.drdisagree.teledrive.presentation.designsystem.icons.iconPath
import com.drdisagree.teledrive.presentation.designsystem.icons.arzhivaIcon

val ArzhivaIcons.AutoMirrored.Outlined.InsertDriveFile: ImageVector
    get() {
        if (_insertDriveFile != null) return _insertDriveFile!!
        _insertDriveFile = arzhivaIcon(name = "AutoMirrored.Outlined.InsertDriveFile", autoMirror = true) {
            iconPath() {
                moveTo(14f, 2f)
                horizontalLineTo(6f)
                curveToRelative(-1.1f, 0f, -1.99f, 0.9f, -1.99f, 2f)
                lineTo(4f, 20f)
                curveToRelative(0f, 1.1f, 0.89f, 2f, 1.99f, 2f)
                horizontalLineTo(18f)
                curveToRelative(1.1f, 0f, 2f, -0.9f, 2f, -2f)
                verticalLineTo(8f)
                lineToRelative(-6f, -6f)
                close()
                moveTo(6f, 20f)
                verticalLineTo(4f)
                horizontalLineToRelative(7f)
                verticalLineToRelative(5f)
                horizontalLineToRelative(5f)
                verticalLineToRelative(11f)
                horizontalLineTo(6f)
                close()
            }
        }
        return _insertDriveFile!!
    }

private var _insertDriveFile: ImageVector? = null

