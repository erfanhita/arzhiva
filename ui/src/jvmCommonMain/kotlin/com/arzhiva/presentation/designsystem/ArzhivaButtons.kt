package com.arzhiva.presentation.designsystem

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Adds desktop mouse-wheel horizontal scrolling to a [Row] using [ScrollState], translating
 * vertical wheel movement into horizontal scroll while preserving touch/trackpad gestures.
 */
fun Modifier.desktopHorizontalScroll(state: ScrollState): Modifier = composed {
    val scope = rememberCoroutineScope()
    this
        .horizontalScroll(state)
        .pointerInput(state) {
            awaitPointerEventScope {
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    if (event.type == PointerEventType.Scroll) {
                        val delta = event.changes.firstOrNull()?.scrollDelta ?: Offset.Zero
                        val shift = if (kotlin.math.abs(delta.x) > kotlin.math.abs(delta.y)) delta.x else delta.y
                        if (shift != 0f) {
                            val px = shift * 56f
                            if ((px > 0f && state.canScrollForward) || (px < 0f && state.canScrollBackward)) {
                                scope.launch { state.scrollBy(px) }
                                event.changes.forEach { it.consume() }
                            }
                        }
                    }
                }
            }
        }
}

/**
 * Adds desktop mouse-wheel horizontal scrolling to a horizontal [LazyRow] using [LazyListState].
 */
fun Modifier.desktopHorizontalLazyWheel(state: LazyListState): Modifier = composed {
    val scope = rememberCoroutineScope()
    this.pointerInput(state) {
        awaitPointerEventScope {
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                if (event.type == PointerEventType.Scroll) {
                    val delta = event.changes.firstOrNull()?.scrollDelta ?: Offset.Zero
                    val shift = if (kotlin.math.abs(delta.x) > kotlin.math.abs(delta.y)) delta.x else delta.y
                    if (shift != 0f) {
                        val px = shift * 64f
                        if ((px > 0f && state.canScrollForward) || (px < 0f && state.canScrollBackward)) {
                            scope.launch { state.scrollBy(px) }
                            event.changes.forEach { it.consume() }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ArzhivaGlassIconButton(
    icon: ImageVector,
    contentDescription: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    tone: ArzhivaTone = ArzhivaTone.NEUTRAL,
    tooltip: String? = contentDescription
) {
    val palette = LocalArzhivaPalette.current
    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()
    var showTooltip by remember { mutableStateOf(false) }

    LaunchedEffect(hovered, enabled, tooltip) {
        if (hovered && !tooltip.isNullOrBlank()) {
            delay(260L)
            showTooltip = true
        } else {
            showTooltip = false
        }
    }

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
                onClick = {
                    showTooltip = false
                    onClick()
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (enabled) fg else fg.copy(alpha = 0.4f),
            modifier = Modifier.size(20.dp)
        )
        if (showTooltip && !tooltip.isNullOrBlank()) {
            Popup(
                alignment = Alignment.TopCenter,
                offset = IntOffset(0, -44)
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(palette.surfaceElevated.copy(alpha = 0.96f))
                        .border(1.dp, palette.borderStrong, RoundedCornerShape(8.dp))
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                ) {
                    Text(
                        text = tooltip,
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.inkPrimary,
                        maxLines = 1
                    )
                }
            }
        }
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
        when {
            canClick -> listOf(palette.accentPrimary, palette.accentPressed)
            loading -> listOf(palette.accentPrimary.copy(alpha = 0.18f), palette.surfaceElevated)
            else -> listOf(palette.surfaceElevated, palette.surfaceElevated)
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
                color = when {
                    canClick -> Color.White.copy(alpha = 0.25f)
                    loading -> palette.accentPrimary.copy(alpha = 0.55f)
                    else -> palette.borderHairline
                },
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
                strokeWidth = 2.2.dp,
                color = palette.accentPrimary,
                trackColor = palette.accentPrimary.copy(alpha = 0.22f)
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
            color = when {
                canClick -> palette.onAccentPrimary
                loading -> palette.inkPrimary
                else -> palette.inkTertiary
            },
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

@Composable
fun ArzhivaIconTile(
    icon: ImageVector,
    tint: Color,
    modifier: Modifier = Modifier,
    size: Dp = 42.dp,
    iconSize: Dp = 20.dp,
    cornerRadius: Dp = 12.dp,
    backgroundColor: Color = tint.copy(alpha = 0.14f),
    borderColor: Color? = tint.copy(alpha = 0.28f),
    contentDescription: String? = null
) {
    val shape = RoundedCornerShape(cornerRadius)
    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(backgroundColor)
            .let { base ->
                if (borderColor != null) base.border(1.dp, borderColor, shape) else base
            },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(iconSize)
        )
    }
}

/**
 * Compact segmented toolbar pill grouping related icon actions into a single unified glass bar
 * with subtle vertical hairline dividers instead of space-heavy separate circular buttons.
 */
@Composable
fun ArzhivaActionPill(
    modifier: Modifier = Modifier,
    height: Dp = 34.dp,
    content: @Composable RowScope.() -> Unit
) {
    val palette = LocalArzhivaPalette.current
    val shape = RoundedCornerShape(11.dp)
    Row(
        modifier = modifier
            .height(height)
            .clip(shape)
            .background(palette.surfaceOverlay)
            .border(1.dp, palette.borderHairline, shape),
        verticalAlignment = Alignment.CenterVertically,
        content = content
    )
}

@Composable
fun ArzhivaActionDivider(modifier: Modifier = Modifier) {
    val palette = LocalArzhivaPalette.current
    Box(
        modifier = modifier
            .width(1.dp)
            .height(16.dp)
            .background(palette.borderHairline.copy(alpha = 0.85f))
    )
}

@Composable
fun ArzhivaActionSegment(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    active: Boolean = false,
    tone: ArzhivaTone = ArzhivaTone.NEUTRAL,
    size: Dp = 34.dp,
    iconSize: Dp = 18.dp,
    tooltip: String? = contentDescription
) {
    val palette = LocalArzhivaPalette.current
    val interactionSource = remember { MutableInteractionSource() }
    val isHovered by interactionSource.collectIsHoveredAsState()
    var showTooltip by remember { mutableStateOf(false) }

    LaunchedEffect(isHovered, tooltip) {
        if (isHovered && !tooltip.isNullOrBlank()) {
            delay(260L)
            showTooltip = true
        } else {
            showTooltip = false
        }
    }

    val (toneBg, toneFg, _) = tone.colors()
    val fg = when {
        !enabled -> palette.inkTertiary
        active -> palette.accentPrimary
        tone != ArzhivaTone.NEUTRAL -> toneFg
        else -> palette.inkPrimary
    }
    val bg = when {
        !enabled -> Color.Transparent
        active -> palette.accentSubtle
        tone != ArzhivaTone.NEUTRAL && isHovered -> toneBg
        isHovered -> palette.inkPrimary.copy(alpha = 0.08f)
        else -> Color.Transparent
    }

    Box(
        modifier = modifier
            .size(size)
            .background(bg)
            .clickable(
                enabled = enabled,
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = {
                    showTooltip = false
                    onClick()
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = fg,
            modifier = Modifier.size(iconSize)
        )
        if (showTooltip && !tooltip.isNullOrBlank()) {
            Popup(
                alignment = Alignment.TopCenter,
                offset = IntOffset(0, -40)
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(palette.surfaceElevated.copy(alpha = 0.96f))
                        .border(1.dp, palette.borderStrong, RoundedCornerShape(8.dp))
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                ) {
                    Text(
                        text = tooltip,
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.inkPrimary,
                        maxLines = 1
                    )
                }
            }
        }
    }
}
