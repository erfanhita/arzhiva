package com.drdisagree.teledrive.presentation.designsystem

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

@Composable
fun ArzhivaGlassIconButton(
    icon: ImageVector,
    contentDescription: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    tone: ArzhivaTone = ArzhivaTone.NEUTRAL
) {
    val palette = LocalArzhivaPalette.current
    val interactionSource = remember { MutableInteractionSource() }
    val (bg, fg, border) = if (tone == ArzhivaTone.NEUTRAL) {
        Triple(palette.glassFillTop, palette.inkPrimary, palette.glassSpecularRim)
    } else {
        tone.colors()
    }
    Box(
        modifier = modifier
            .size(42.dp)
            .arzhivaPressScale(interactionSource, enabled = enabled)
            .clip(CircleShape)
            .background(if (enabled) bg else bg.copy(alpha = 0.45f))
            .border(1.dp, border, CircleShape)
            .clickable(
                enabled = enabled,
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (enabled) fg else fg.copy(alpha = 0.4f),
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
fun ArzhivaPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    loading: Boolean = false,
    contentPadding: PaddingValues = PaddingValues(horizontal = 18.dp, vertical = 12.dp)
) {
    val palette = LocalArzhivaPalette.current
    val interactionSource = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(ArzhivaSpacing.RadiusControl)
    val canClick = enabled && !loading
    val brush = Brush.verticalGradient(
        if (canClick) {
            listOf(palette.accentPrimary, palette.accentPressed)
        } else {
            listOf(palette.surfaceElevated, palette.surfaceElevated)
        }
    )

    Row(
        modifier = modifier
            .heightIn(min = ArzhivaSpacing.TouchMin)
            .arzhivaPressScale(interactionSource, enabled = canClick)
            .clip(shape)
            .background(brush)
            .border(
                width = 1.dp,
                color = if (canClick) Color.White.copy(alpha = 0.25f) else palette.borderHairline,
                shape = shape
            )
            .clickable(
                enabled = canClick,
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = onClick
            )
            .padding(contentPadding),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        if (loading) {
            CircularProgressIndicator(
                modifier = Modifier.size(16.dp),
                strokeWidth = 2.dp,
                color = palette.onAccentPrimary
            )
            Spacer(Modifier.width(8.dp))
        } else if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (canClick) palette.onAccentPrimary else palette.inkTertiary,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(8.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            color = if (canClick) palette.onAccentPrimary else palette.inkTertiary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun ArzhivaSecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    tone: ArzhivaTone = ArzhivaTone.NEUTRAL
) {
    val palette = LocalArzhivaPalette.current
    val interactionSource = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(ArzhivaSpacing.RadiusControl)
    val (bg, fg, border) = if (tone == ArzhivaTone.NEUTRAL) {
        Triple(palette.glassFillTop, palette.inkPrimary, palette.borderStrong)
    } else {
        tone.colors()
    }

    Row(
        modifier = modifier
            .heightIn(min = ArzhivaSpacing.TouchMin)
            .arzhivaPressScale(interactionSource, enabled = enabled)
            .clip(shape)
            .background(if (enabled) bg else bg.copy(alpha = 0.5f))
            .border(1.dp, border, shape)
            .clickable(
                enabled = enabled,
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = onClick
            )
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (enabled) fg else palette.inkTertiary,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(8.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            color = if (enabled) fg else palette.inkTertiary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
