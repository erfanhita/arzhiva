package com.drdisagree.teledrive.presentation.designsystem

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

enum class ArzhivaTone {
    TEAL,
    AMBER,
    COBALT,
    SUCCESS,
    DANGER,
    NEUTRAL
}

@Composable
fun ArzhivaTone.colors(): Triple<Color, Color, Color> {
    val palette = LocalArzhivaPalette.current
    return when (this) {
        ArzhivaTone.TEAL -> Triple(
            palette.accentSubtle,
            palette.accentPrimary,
            palette.accentPrimary.copy(alpha = 0.40f)
        )
        ArzhivaTone.AMBER -> Triple(
            palette.vaultAmberSubtle,
            palette.vaultAmber,
            palette.vaultAmber.copy(alpha = 0.40f)
        )
        ArzhivaTone.COBALT -> Triple(
            palette.telemetryCobaltSubtle,
            palette.telemetryCobalt,
            palette.telemetryCobalt.copy(alpha = 0.40f)
        )
        ArzhivaTone.SUCCESS -> Triple(
            palette.statusSuccessSubtle,
            palette.statusSuccess,
            palette.statusSuccess.copy(alpha = 0.40f)
        )
        ArzhivaTone.DANGER -> Triple(
            palette.statusDangerSubtle,
            palette.statusDanger,
            palette.statusDanger.copy(alpha = 0.45f)
        )
        ArzhivaTone.NEUTRAL -> Triple(
            palette.surfaceElevated,
            palette.inkSecondary,
            palette.borderHairline
        )
    }
}

@Composable
fun ArzhivaBadgeChip(
    text: String,
    tone: ArzhivaTone = ArzhivaTone.NEUTRAL,
    icon: ImageVector? = null,
    forceLtrText: Boolean = false,
    modifier: Modifier = Modifier
) {
    val (bg, fg, borderColor) = tone.colors()
    val shape = RoundedCornerShape(8.dp)

    Row(
        modifier = modifier
            .clip(shape)
            .background(bg)
            .border(1.dp, borderColor, shape)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = fg,
                modifier = Modifier.size(13.dp)
            )
        }
        val labelContent: @Composable () -> Unit = {
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = if (forceLtrText) FontFamily.Monospace else FontFamily.Default,
                    fontWeight = FontWeight.SemiBold,
                    fontFeatureSettings = "tnum"
                ),
                color = fg,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (forceLtrText) {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                labelContent()
            }
        } else {
            labelContent()
        }
    }
}

@Composable
fun ArzhivaStatusPill(
    text: String,
    dotColor: Color,
    containerColor: Color = dotColor.copy(alpha = 0.14f),
    textColor: Color = dotColor,
    modifier: Modifier = Modifier
) {
    val shape = CircleShape
    Row(
        modifier = modifier
            .clip(shape)
            .background(containerColor)
            .border(1.dp, dotColor.copy(alpha = 0.34f), shape)
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(dotColor)
        )
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
            color = textColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun ArzhivaStatTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    tone: ArzhivaTone = ArzhivaTone.NEUTRAL,
    subtitle: String? = null,
    caption: String? = null,
    forceLtrValue: Boolean = true,
    onClick: (() -> Unit)? = null
) {
    val palette = LocalArzhivaPalette.current
    val (_, accentFg, _) = tone.colors()
    val valueColor = if (tone == ArzhivaTone.NEUTRAL) palette.inkPrimary else accentFg
    val displaySub = subtitle ?: caption

    ArzhivaGlassSurface(
        modifier = modifier,
        variant = ArzhivaGlassVariant.ELEVATED,
        shape = RoundedCornerShape(ArzhivaSpacing.RadiusCard),
        onClick = onClick
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = palette.inkSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            val valBlock: @Composable () -> Unit = {
                Text(
                    text = value,
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontWeight = FontWeight.Bold,
                        fontFeatureSettings = "tnum"
                    ),
                    color = valueColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (forceLtrValue) {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    valBlock()
                }
            } else {
                valBlock()
            }
            if (!displaySub.isNullOrBlank()) {
                Text(
                    text = displaySub,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.inkTertiary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun ArzhivaFilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    count: Int? = null
) {
    val palette = LocalArzhivaPalette.current
    val interactionSource = remember { MutableInteractionSource() }
    val shape = CircleShape
    val bg by animateColorAsState(
        targetValue = if (selected) palette.accentSubtle else palette.glassFillTop,
        animationSpec = ArzhivaMotion.microTween(),
        label = "chipBg"
    )
    val borderColor by animateColorAsState(
        targetValue = if (selected) palette.accentPrimary.copy(alpha = 0.7f) else palette.borderHairline,
        animationSpec = ArzhivaMotion.microTween(),
        label = "chipBorder"
    )
    val fg = if (selected) palette.accentPrimary else palette.inkSecondary

    Row(
        modifier = modifier
            .heightIn(min = 38.dp)
            .arzhivaPressScale(interactionSource)
            .clip(shape)
            .background(bg)
            .border(1.dp, borderColor, shape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Tab,
                onClick = onClick
            )
            .padding(horizontal = 13.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = fg,
                modifier = Modifier.size(16.dp)
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) palette.inkPrimary else fg,
            maxLines = 1
        )
        if (count != null && count > 0) {
            Text(
                text = count.toString(),
                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                color = fg
            )
        }
    }
}
