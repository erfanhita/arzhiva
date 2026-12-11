package com.drdisagree.teledrive.presentation.channels

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import com.drdisagree.teledrive.presentation.designsystem.icons.ArzhivaIcons as Icons
import com.drdisagree.teledrive.presentation.designsystem.icons.filled.Check
import com.drdisagree.teledrive.presentation.designsystem.icons.filled.Delete
import com.drdisagree.teledrive.presentation.designsystem.icons.filled.Image
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.drdisagree.teledrive.core.media.ChannelPhotoPreparer
import com.drdisagree.teledrive.presentation.components.pointer.FocusRingHost
import com.drdisagree.teledrive.presentation.designsystem.LocalArzhivaPalette
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaGlassDialog
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaPrimaryButton
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaSecondaryButton
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaTone
import com.drdisagree.teledrive.resources.Res
import com.drdisagree.teledrive.resources.channels_change_picture
import com.drdisagree.teledrive.resources.channels_choose_from_device
import com.drdisagree.teledrive.resources.channels_remove_picture
import com.drdisagree.teledrive.resources.common_cancel
import com.drdisagree.teledrive.resources.common_save
import org.jetbrains.compose.resources.stringResource

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun DrivePictureDialog(
    hasPicture: Boolean,
    onPreset: (pixels: IntArray, size: Int) -> Unit,
    onChooseImage: () -> Unit,
    onRemove: () -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalArzhivaPalette.current
    var iconIndex by remember { mutableIntStateOf(0) }
    var colorIndex by remember { mutableIntStateOf(0) }
    val icon = DrivePicturePresets.icons[iconIndex]
    val color = DrivePicturePresets.colors[colorIndex]
    val painter = rememberVectorPainter(icon)

    ArzhivaGlassDialog(
        onDismissRequest = onDismiss,
        title = stringResource(Res.string.channels_change_picture),
        actions = {
            ArzhivaSecondaryButton(
                text = stringResource(Res.string.common_cancel),
                onClick = onDismiss
            )
            Spacer(Modifier.width(10.dp))
            ArzhivaPrimaryButton(
                text = stringResource(Res.string.common_save),
                onClick = {
                    val size = ChannelPhotoPreparer.SIZE
                    onPreset(DrivePictureRenderer.render(painter, color, size), size)
                }
            )
        }
    ) {
        FocusRingHost {
            Column(
                verticalArrangement = Arrangement.spacedBy(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(PREVIEW_SIZE.dp)
                        .clip(CircleShape)
                        .background(color)
                        .border(2.dp, palette.glassSpecularRim, CircleShape)
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size((PREVIEW_SIZE / 2).dp)
                    )
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    DrivePicturePresets.icons.forEachIndexed { index, option ->
                        val selected = index == iconIndex
                        val tileShape = RoundedCornerShape(12.dp)
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(tileShape)
                                .background(if (selected) palette.accentSubtle else palette.surfaceElevated)
                                .border(
                                    width = 1.dp,
                                    color = if (selected) palette.accentPrimary else palette.borderHairline,
                                    shape = tileShape
                                )
                                .clickable(role = Role.RadioButton) { iconIndex = index },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = option,
                                contentDescription = null,
                                tint = if (selected) palette.accentPrimary else palette.inkSecondary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    DrivePicturePresets.colors.forEachIndexed { index, option ->
                        val selected = index == colorIndex
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(SWATCH_SIZE.dp)
                                .clip(CircleShape)
                                .background(option)
                                .border(
                                    width = if (selected) 2.5.dp else 1.dp,
                                    color = if (selected) palette.inkPrimary else palette.borderHairline,
                                    shape = CircleShape
                                )
                                .selectable(
                                    selected = selected,
                                    role = Role.RadioButton,
                                    onClick = { colorIndex = index }
                                )
                        ) {
                            if (selected) {
                                Icon(
                                    Icons.Filled.Check,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size((SWATCH_SIZE / 2).dp)
                                )
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ArzhivaSecondaryButton(
                        text = stringResource(Res.string.channels_choose_from_device),
                        icon = Icons.Filled.Image,
                        modifier = Modifier.weight(1f),
                        onClick = onChooseImage
                    )
                    if (hasPicture) {
                        ArzhivaSecondaryButton(
                            text = stringResource(Res.string.channels_remove_picture),
                            icon = Icons.Filled.Delete,
                            tone = ArzhivaTone.DANGER,
                            onClick = onRemove
                        )
                    }
                }
            }
        }
    }
}

private const val PREVIEW_SIZE = 76
private const val SWATCH_SIZE = 36
