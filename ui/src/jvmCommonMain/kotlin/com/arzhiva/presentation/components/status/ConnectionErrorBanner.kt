package com.arzhiva.presentation.components.status

import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.arzhiva.core.telegram.ConnectionHealth
import com.arzhiva.presentation.designsystem.LocalArzhivaPalette
import com.arzhiva.presentation.designsystem.ArzhivaSpacing
import com.arzhiva.presentation.designsystem.ArzhivaTone
import com.arzhiva.presentation.designsystem.colors
import com.arzhiva.presentation.designsystem.icons.ArzhivaIcons as Icons
import com.arzhiva.presentation.designsystem.icons.outlined.CloudOff
import com.arzhiva.presentation.designsystem.icons.outlined.VpnKey
import com.arzhiva.presentation.designsystem.icons.rounded.Close
import com.arzhiva.presentation.designsystem.icons.rounded.Refresh
import com.arzhiva.resources.Res
import com.arzhiva.resources.common_retry
import com.arzhiva.resources.connection_action_proxy
import com.arzhiva.resources.connection_offline_subtitle
import com.arzhiva.resources.connection_offline_title
import com.arzhiva.resources.connection_reconnecting_subtitle
import com.arzhiva.resources.connection_reconnecting_title
import com.arzhiva.resources.connection_unreachable_subtitle
import com.arzhiva.resources.connection_unreachable_title
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import com.arzhiva.resources.common_dismiss

val LocalConnectionHealth = compositionLocalOf { ConnectionHealth.CONNECTED }

/**
 * Global banner shown when Telegram cannot be reached (e.g. VPN off / blocked) or OS is offline,
 * giving immediate error feedback plus one-tap Retry and Proxy actions.
 */
@Composable
fun ConnectionErrorBanner(
    health: ConnectionHealth,
    showProxyAction: Boolean,
    onRetry: () -> Unit,
    onOpenProxy: () -> Unit,
    onDismiss: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val palette = LocalArzhivaPalette.current
    val reconnecting = health == ConnectionHealth.RECONNECTING
    val tone = if (reconnecting) ArzhivaTone.AMBER else ArzhivaTone.DANGER
    val (bg, fg, border) = tone.colors()
    val shape = RoundedCornerShape(ArzhivaSpacing.RadiusCard)

    val title = stringResource(
        when (health) {
            ConnectionHealth.OFFLINE -> Res.string.connection_offline_title
            ConnectionHealth.RECONNECTING -> Res.string.connection_reconnecting_title
            else -> Res.string.connection_unreachable_title
        }
    )
    val subtitle = stringResource(
        when (health) {
            ConnectionHealth.OFFLINE -> Res.string.connection_offline_subtitle
            ConnectionHealth.RECONNECTING -> Res.string.connection_reconnecting_subtitle
            else -> Res.string.connection_unreachable_subtitle
        }
    )

    val scope = rememberCoroutineScope()
    var dragOffset by remember { mutableFloatStateOf(0f) }
    var bannerWidthPx by remember { mutableFloatStateOf(0f) }
    val density = LocalDensity.current
    val velocityThresholdPx = with(density) { 280.dp.toPx() }
    val draggableState = rememberDraggableState { delta ->
        if (onDismiss != null) {
            dragOffset += delta
        }
    }

    LaunchedEffect(health) {
        dragOffset = 0f
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .onSizeChanged { bannerWidthPx = it.width.toFloat() }
            .then(
                if (onDismiss != null) {
                    Modifier.draggable(
                        state = draggableState,
                        orientation = Orientation.Horizontal,
                        onDragStopped = { velocity ->
                            val width = bannerWidthPx.coerceAtLeast(with(density) { 260.dp.toPx() })
                            val shouldDismiss = abs(dragOffset) > width * 0.22f ||
                                abs(velocity) > velocityThresholdPx
                            val start = dragOffset
                            if (shouldDismiss) {
                                val target = if (dragOffset >= 0f) width else -width
                                scope.launch {
                                    animate(start, target, animationSpec = tween(150)) { v, _ ->
                                        dragOffset = v
                                    }
                                    onDismiss()
                                }
                            } else {
                                scope.launch {
                                    animate(start, 0f, animationSpec = tween(180)) { v, _ ->
                                        dragOffset = v
                                    }
                                }
                            }
                        }
                    )
                } else {
                    Modifier
                }
            )
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (onDismiss != null) {
                        Modifier
                            .offset { IntOffset(dragOffset.roundToInt(), 0) }
                            .graphicsLayer {
                                val width = bannerWidthPx.coerceAtLeast(1f)
                                alpha = (1f - (abs(dragOffset) / (width * 0.72f))).coerceIn(0.15f, 1f)
                            }
                    } else {
                        Modifier
                    }
                )
                .clip(shape)
                .background(bg)
                .border(1.dp, border, shape)
                .padding(horizontal = 14.dp, vertical = 11.dp)
        ) {
            val wide = maxWidth >= 520.dp
        if (wide) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                BannerIcon(reconnecting = reconnecting, tint = fg)
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        color = palette.inkPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.inkSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (!reconnecting) {
                    BannerActions(
                        showProxyAction = showProxyAction && health == ConnectionHealth.UNREACHABLE,
                        accent = fg,
                        secondaryTint = palette.inkPrimary,
                        onRetry = onRetry,
                        onOpenProxy = onOpenProxy
                    )
                }
                if (onDismiss != null) {
                    BannerCloseButton(tint = palette.inkSecondary, onClick = onDismiss)
                }
            }
        } else {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    BannerIcon(reconnecting = reconnecting, tint = fg)
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleSmall,
                            color = palette.inkPrimary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.inkSecondary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (onDismiss != null) {
                        BannerCloseButton(tint = palette.inkSecondary, onClick = onDismiss)
                    }
                }
                if (!reconnecting) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        BannerActions(
                            showProxyAction = showProxyAction && health == ConnectionHealth.UNREACHABLE,
                            accent = fg,
                            secondaryTint = palette.inkPrimary,
                            onRetry = onRetry,
                            onOpenProxy = onOpenProxy
                        )
                    }
                }
            }
        }
    }
    }
}

@Composable
private fun BannerCloseButton(
    tint: Color,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(28.dp)
            .clip(CircleShape)
            .background(tint.copy(alpha = 0.12f))
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Rounded.Close,
            contentDescription = stringResource(Res.string.common_dismiss),
            tint = tint,
            modifier = Modifier.size(16.dp)
        )
    }
}

@Composable
private fun BannerIcon(reconnecting: Boolean, tint: Color) {
    if (reconnecting) {
        CircularProgressIndicator(
            modifier = Modifier.size(18.dp),
            strokeWidth = 2.dp,
            color = tint
        )
    } else {
        Icon(
            imageVector = Icons.Outlined.CloudOff,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
private fun BannerActions(
    showProxyAction: Boolean,
    accent: Color,
    secondaryTint: Color,
    onRetry: () -> Unit,
    onOpenProxy: () -> Unit
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (showProxyAction) {
            BannerChipButton(
                label = stringResource(Res.string.connection_action_proxy),
                icon = Icons.Outlined.VpnKey,
                tint = secondaryTint,
                background = secondaryTint.copy(alpha = 0.08f),
                onClick = onOpenProxy
            )
        }
        BannerChipButton(
            label = stringResource(Res.string.common_retry),
            icon = Icons.Rounded.Refresh,
            tint = accent,
            background = accent.copy(alpha = 0.18f),
            onClick = onRetry
        )
    }
}

@Composable
private fun BannerChipButton(
    label: String,
    icon: ImageVector,
    tint: Color,
    background: Color,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(background)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(14.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
            color = tint,
            maxLines = 1
        )
    }
}
