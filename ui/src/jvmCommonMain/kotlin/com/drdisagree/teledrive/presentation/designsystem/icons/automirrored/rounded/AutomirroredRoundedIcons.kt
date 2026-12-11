package com.drdisagree.teledrive.presentation.designsystem.icons.automirrored.rounded

import androidx.compose.ui.graphics.vector.ImageVector
import com.drdisagree.teledrive.presentation.designsystem.icons.ArzhivaIcons
import com.drdisagree.teledrive.presentation.designsystem.icons.iconPath
import com.drdisagree.teledrive.presentation.designsystem.icons.arzhivaIcon

val ArzhivaIcons.AutoMirrored.Rounded.ArrowBack: ImageVector
    get() {
        if (_arrowBack != null) return _arrowBack!!
        _arrowBack = arzhivaIcon(name = "AutoMirrored.Rounded.ArrowBack", autoMirror = true) {
            iconPath() {
                moveTo(19f, 11f)
                horizontalLineTo(7.83f)
                lineToRelative(4.88f, -4.88f)
                curveToRelative(0.39f, -0.39f, 0.39f, -1.03f, 0f, -1.42f)
                curveToRelative(-0.39f, -0.39f, -1.02f, -0.39f, -1.41f, 0f)
                lineToRelative(-6.59f, 6.59f)
                curveToRelative(-0.39f, 0.39f, -0.39f, 1.02f, 0f, 1.41f)
                lineToRelative(6.59f, 6.59f)
                curveToRelative(0.39f, 0.39f, 1.02f, 0.39f, 1.41f, 0f)
                curveToRelative(0.39f, -0.39f, 0.39f, -1.02f, 0f, -1.41f)
                lineTo(7.83f, 13f)
                horizontalLineTo(19f)
                curveToRelative(0.55f, 0f, 1f, -0.45f, 1f, -1f)
                reflectiveCurveToRelative(-0.45f, -1f, -1f, -1f)
                close()
            }
        }
        return _arrowBack!!
    }

private var _arrowBack: ImageVector? = null

val ArzhivaIcons.AutoMirrored.Rounded.ArrowForward: ImageVector
    get() {
        if (_arrowForward != null) return _arrowForward!!
        _arrowForward = arzhivaIcon(name = "AutoMirrored.Rounded.ArrowForward", autoMirror = true) {
            iconPath() {
                moveTo(5f, 13f)
                horizontalLineToRelative(11.17f)
                lineToRelative(-4.88f, 4.88f)
                curveToRelative(-0.39f, 0.39f, -0.39f, 1.03f, 0f, 1.42f)
                curveToRelative(0.39f, 0.39f, 1.02f, 0.39f, 1.41f, 0f)
                lineToRelative(6.59f, -6.59f)
                curveToRelative(0.39f, -0.39f, 0.39f, -1.02f, 0f, -1.41f)
                lineToRelative(-6.58f, -6.6f)
                curveToRelative(-0.39f, -0.39f, -1.02f, -0.39f, -1.41f, 0f)
                curveToRelative(-0.39f, 0.39f, -0.39f, 1.02f, 0f, 1.41f)
                lineTo(16.17f, 11f)
                horizontalLineTo(5f)
                curveToRelative(-0.55f, 0f, -1f, 0.45f, -1f, 1f)
                reflectiveCurveToRelative(0.45f, 1f, 1f, 1f)
                close()
            }
        }
        return _arrowForward!!
    }

private var _arrowForward: ImageVector? = null

