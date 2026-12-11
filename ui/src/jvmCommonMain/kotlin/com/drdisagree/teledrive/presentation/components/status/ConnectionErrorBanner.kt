package com.drdisagree.teledrive.presentation.components.status

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.drdisagree.teledrive.core.telegram.ConnectionHealth
import com.drdisagree.teledrive.presentation.designsystem.LocalArzhivaPalette
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaSpacing
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaTone
import com.drdisagree.teledrive.presentation.designsystem.colors
import com.drdisagree.teledrive.presentation.designsystem.icons.ArzhivaIcons as Icons
import com.drdisagree.teledrive.presentation.designsystem.icons.outlined.CloudOff
import com.drdisagree.teledrive.presentation.designsystem.icons.outlined.VpnKey
import com.drdisagree.teledrive.presentation.designsystem.icons.rounded.Refresh
import com.drdisagree.teledrive.resources.Res
import com.drdisagree.teledrive.resources.common_retry
import com.drdisagree.teledrive.resources.connection_action_proxy
import com.drdisagree.teledrive.resources.connection_offline_subtitle
import com.drdisagree.teledrive.resources.connection_offline_title
import com.drdisagree.teledrive.resources.connection_reconnecting_subtitle
import com.drdisagree.teledrive.resources.connection_reconnecting_title
import com.drdisagree.teledrive.resources.connection_unreachable_subtitle
import com.drdisagree.teledrive.resources.connection_unreachable_title
import org.jetbrains.compose.resources.stringResource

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

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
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
