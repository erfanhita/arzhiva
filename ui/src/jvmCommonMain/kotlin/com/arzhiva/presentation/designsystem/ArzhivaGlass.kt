package com.arzhiva.presentation.designsystem

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import com.arzhiva.presentation.designsystem.icons.ArzhivaIcons as Icons
import com.arzhiva.presentation.designsystem.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfoV2
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.window.core.layout.WindowSizeClass
import com.arzhiva.resources.Res
import org.jetbrains.compose.resources.stringResource
import com.arzhiva.resources.common_close

enum class ArzhivaGlassVariant {
    SOLID,
    ELEVATED,
    FROSTED,
    CHROME,
    TINTED,
    DANGER_TINTED
}

/**
 * Tactile spring scale feedback tuned to Emil / Apple HIG micro-interaction feel (`0.97f` press).
 */
fun Modifier.arzhivaPressScale(
    interactionSource: MutableInteractionSource,
    enabled: Boolean = true,
    pressedScale: Float = ArzhivaMotion.PRESS_SCALE,
    hoverScale: Float = 1f
): Modifier = composed {
    val pressed by interactionSource.collectIsPressedAsState()
    val hovered by interactionSource.collectIsHoveredAsState()
    val target = when {
        !enabled -> 1f
        pressed -> pressedScale
        hovered -> hoverScale
        else -> 1f
    }
    val scale by animateFloatAsState(
        targetValue = target,
        animationSpec = ArzhivaMotion.detentSpring(),
        label = "arzhivaPressScale"
    )
    graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

/**
 * Applies smooth background blur to content behind active modal dialogs, bottom sheets, or app lock.
 * Compose's `Modifier.blur` blurs the decorated layer itself (not behind it), so applying it cleanly
 * to the root content layer creates genuine hardware backdrop frost on Android 12+ and Desktop Skia.
 */
@Composable
fun Modifier.arzhivaBackdropBlur(active: Boolean, maxBlur: Dp = ArzhivaMotion.OVERLAY_BLUR_RADIUS.dp): Modifier {
    val blurRadius by animateDpAsState(
        targetValue = if (active) maxBlur else 0.dp,
        animationSpec = ArzhivaMotion.detentSpring(),
        label = "arzhivaBackdropBlur"
    )
    return if (blurRadius > 0.5.dp) blur(blurRadius) else this
}

/**
 * Calibrated root atmospheric canvas for ARZHIVA:
 * restrained upper prism glow so translucent Liquid Glass navigation & sheets refract gentle luminosity
 * without distracting from files, thumbnails, or dense tables.
 */
@Composable
fun ArzhivaAmbientCanvas(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val palette = LocalArzhivaPalette.current
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(palette.bgCanvas)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(palette.ambientAuraPrimary, Color.Transparent),
                    center = Offset(w * 0.16f, h * 0.04f),
                    radius = (maxOf(w, h) * 0.55f).coerceAtLeast(1f)
                ),
                radius = (maxOf(w, h) * 0.55f).coerceAtLeast(1f),
                center = Offset(w * 0.16f, h * 0.04f)
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(palette.ambientAuraSecondary, Color.Transparent),
                    center = Offset(w * 0.88f, h * 0.18f),
                    radius = (maxOf(w, h) * 0.48f).coerceAtLeast(1f)
                ),
                radius = (maxOf(w, h) * 0.48f).coerceAtLeast(1f),
                center = Offset(w * 0.88f, h * 0.18f)
            )
        }
        content()
    }
}

/**
 * Progressive optical scroll-edge fade used behind floating Liquid Glass headers and mobile dock bars
 * so scrolled cards dissolve smoothly underneath translucent chrome.
 */
@Composable
fun ArzhivaScrollEdgeFade(
    atBottom: Boolean,
    height: Dp = 44.dp,
    modifier: Modifier = Modifier
) {
    val palette = LocalArzhivaPalette.current
    val colors = if (atBottom) {
        listOf(Color.Transparent, palette.bgCanvas.copy(alpha = 0.72f), palette.bgCanvas.copy(alpha = 0.96f))
    } else {
        listOf(palette.bgCanvas.copy(alpha = 0.96f), palette.bgCanvas.copy(alpha = 0.72f), Color.Transparent)
    }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .background(Brush.verticalGradient(colors))
    )
}

/**
 * Multi-variant Arzhiva Liquid Glass container with calibrated top specular catchlight bezel,
 * multi-stop translucent depth gradient, and crisp contrast.
 */
@Composable
fun ArzhivaGlassSurface(
    modifier: Modifier = Modifier,
    variant: ArzhivaGlassVariant = ArzhivaGlassVariant.SOLID,
    shape: Shape = RoundedCornerShape(ArzhivaSpacing.RadiusCard),
    accentBorder: Boolean = false,
    shadowElevation: Dp = if (variant == ArzhivaGlassVariant.CHROME || variant == ArzhivaGlassVariant.FROSTED) 8.dp else 0.dp,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val palette = LocalArzhivaPalette.current
    val interactionSource = remember { MutableInteractionSource() }

    val fillBrush: Brush = when (variant) {
        ArzhivaGlassVariant.SOLID -> Brush.verticalGradient(
            listOf(palette.surfacePrimary, palette.surfacePrimary)
        )
        ArzhivaGlassVariant.ELEVATED -> Brush.verticalGradient(
            listOf(palette.surfaceElevated, palette.surfacePrimary)
        )
        ArzhivaGlassVariant.FROSTED -> Brush.verticalGradient(
            listOf(palette.glassFillTop, palette.glassFillBottom)
        )
        ArzhivaGlassVariant.CHROME -> Brush.verticalGradient(
            listOf(palette.glassChromeTop, palette.glassChromeBottom)
        )
        ArzhivaGlassVariant.TINTED -> Brush.verticalGradient(
            listOf(
                palette.accentPrimary.copy(alpha = if (palette.isDark) 0.22f else 0.14f),
                palette.accentPrimary.copy(alpha = if (palette.isDark) 0.10f else 0.06f)
            )
        )
        ArzhivaGlassVariant.DANGER_TINTED -> Brush.verticalGradient(
            listOf(
                palette.statusDanger.copy(alpha = if (palette.isDark) 0.22f else 0.13f),
                palette.statusDanger.copy(alpha = if (palette.isDark) 0.10f else 0.06f)
            )
        )
    }

    val borderBrush: Brush = when {
        variant == ArzhivaGlassVariant.DANGER_TINTED -> Brush.verticalGradient(
            listOf(palette.statusDanger.copy(alpha = 0.55f), palette.statusDanger.copy(alpha = 0.22f))
        )
        accentBorder || variant == ArzhivaGlassVariant.TINTED -> Brush.verticalGradient(
            listOf(palette.accentPrimary.copy(alpha = 0.72f), palette.accentPrimary.copy(alpha = 0.24f))
        )
        variant == ArzhivaGlassVariant.FROSTED || variant == ArzhivaGlassVariant.CHROME -> Brush.verticalGradient(
            listOf(palette.glassSpecularRim, palette.glassBorderBottom)
        )
        else -> Brush.verticalGradient(
            listOf(
                if (palette.isDark) Color.White.copy(alpha = 0.08f) else Color.White.copy(alpha = 0.75f),
                palette.borderHairline
            )
        )
    }

    val baseMod = modifier
        .let { if (onClick != null) it.arzhivaPressScale(interactionSource) else it }
        .let {
            if (shadowElevation > 0.dp) {
                it.shadow(
                    elevation = shadowElevation,
                    shape = shape,
                    ambientColor = Color.Black.copy(alpha = if (palette.isDark) 0.45f else 0.14f),
                    spotColor = Color.Black.copy(alpha = if (palette.isDark) 0.45f else 0.14f)
                )
            } else it
        }
        .clip(shape)
        .background(brush = fillBrush, shape = shape)
        .border(width = 1.dp, brush = borderBrush, shape = shape)
        .let {
            if (onClick != null) {
                it.clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    role = Role.Button,
                    onClick = onClick
                )
            } else it
        }

    CompositionLocalProvider(LocalContentColor provides palette.inkPrimary) {
        Column(modifier = baseMod, content = content)
    }
}

/**
 * Centered translucent Liquid Glass modal dialog frame replacing stock AlertDialog boxes
 * so confirmations, key backups, rename flows, and pairing dialogs look bespoke on Android & Desktop.
 */
@Composable
fun ArzhivaGlassDialog(
    onDismissRequest: () -> Unit,
    title: String,
    subtitle: String? = null,
    maxWidth: Dp = 460.dp,
    headerTrailing: @Composable (() -> Unit)? = null,
    actions: @Composable (RowScope.() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val palette = LocalArzhivaPalette.current
    Dialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .imePadding()
                .padding(horizontal = 20.dp, vertical = 24.dp)
                .widthIn(max = maxWidth)
                .fillMaxWidth(),
            contentAlignment = Alignment.Center
        ) {
            ArzhivaGlassSurface(
                variant = ArzhivaGlassVariant.CHROME,
                shape = RoundedCornerShape(ArzhivaSpacing.RadiusSheet),
                shadowElevation = 24.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(22.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = title,
                                style = MaterialTheme.typography.titleLarge,
                                color = palette.inkPrimary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (!subtitle.isNullOrBlank()) {
                                Text(
                                    text = subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.inkSecondary
                                )
                            }
                        }
                        if (headerTrailing != null) {
                            headerTrailing()
                        } else {
                            IconButton(
                                onClick = onDismissRequest,
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = stringResource(Res.string.common_close),
                                    tint = palette.inkSecondary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                        content = content
                    )

                    if (actions != null) {
                        Spacer(Modifier.height(2.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End,
                            verticalAlignment = Alignment.CenterVertically,
                            content = actions
                        )
                    }
                }
            }
        }
    }
}

/**
 * Framed Liquid Glass container for bottom sheets with specular crown handle & SafeArea navigation padding.
 */
@Composable
fun ArzhivaGlassSheetSurface(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    val palette = LocalArzhivaPalette.current
    val sheetShape = RoundedCornerShape(
        topStart = ArzhivaSpacing.RadiusSheet,
        topEnd = ArzhivaSpacing.RadiusSheet
    )
    ArzhivaGlassSurface(
        variant = ArzhivaGlassVariant.CHROME,
        shape = sheetShape,
        shadowElevation = 20.dp,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.navigationBars.only(WindowInsetsSides.Bottom))
                .padding(bottom = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.height(10.dp))
            Box(
                modifier = Modifier
                    .width(40.dp)
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(palette.inkTertiary.copy(alpha = 0.45f))
            )
            Spacer(Modifier.height(10.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                content = content
            )
        }
    }
}

@Composable
fun rememberArzhivaViewportClass(): ArzhivaViewportClass {
    val windowSizeClass = currentWindowAdaptiveInfoV2().windowSizeClass
    return when {
        windowSizeClass.isWidthAtLeastBreakpoint(WindowSizeClass.WIDTH_DP_EXPANDED_LOWER_BOUND) ->
            ArzhivaViewportClass.EXPANDED
        windowSizeClass.isWidthAtLeastBreakpoint(WindowSizeClass.WIDTH_DP_MEDIUM_LOWER_BOUND) ->
            ArzhivaViewportClass.MEDIUM
        else -> ArzhivaViewportClass.COMPACT
    }
}
