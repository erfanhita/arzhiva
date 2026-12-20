package com.arzhiva.presentation

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import com.arzhiva.presentation.designsystem.icons.ArzhivaIcons as Icons
import com.arzhiva.presentation.designsystem.icons.filled.CloudOff
import com.arzhiva.presentation.designsystem.icons.filled.CloudSync
import com.arzhiva.presentation.designsystem.icons.filled.Delete
import com.arzhiva.presentation.designsystem.icons.filled.Devices
import com.arzhiva.presentation.designsystem.icons.filled.Favorite
import com.arzhiva.presentation.designsystem.icons.filled.Folder
import com.arzhiva.presentation.designsystem.icons.filled.Home
import com.arzhiva.presentation.designsystem.icons.filled.Inventory2
import com.arzhiva.presentation.designsystem.icons.filled.Search
import com.arzhiva.presentation.designsystem.icons.filled.Settings
import com.arzhiva.presentation.designsystem.icons.filled.Storage
import com.arzhiva.presentation.designsystem.icons.filled.SwapVert
import com.arzhiva.presentation.designsystem.icons.filled.VisibilityOff
import com.arzhiva.presentation.designsystem.icons.outlined.CloudOff
import com.arzhiva.presentation.designsystem.icons.outlined.CloudSync
import com.arzhiva.presentation.designsystem.icons.outlined.Delete
import com.arzhiva.presentation.designsystem.icons.outlined.Devices
import com.arzhiva.presentation.designsystem.icons.outlined.FavoriteBorder
import com.arzhiva.presentation.designsystem.icons.outlined.Folder
import com.arzhiva.presentation.designsystem.icons.outlined.Home
import com.arzhiva.presentation.designsystem.icons.outlined.Inventory2
import com.arzhiva.presentation.designsystem.icons.outlined.Search
import com.arzhiva.presentation.designsystem.icons.outlined.Settings
import com.arzhiva.presentation.designsystem.icons.outlined.Storage
import com.arzhiva.presentation.designsystem.icons.outlined.SwapVert
import com.arzhiva.presentation.designsystem.icons.outlined.VisibilityOff
import com.arzhiva.presentation.designsystem.icons.rounded.ChevronRight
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hasRoute
import com.arzhiva.core.telegram.ConnectionHealth
import com.arzhiva.core.telegram.TelegramAuthState
import com.arzhiva.core.telegram.TelegramConnectionState
import com.arzhiva.presentation.collection.CollectionType
import com.arzhiva.presentation.components.pointer.enterFromSideOnly
import com.arzhiva.presentation.designsystem.LocalArzhivaPalette
import com.arzhiva.presentation.designsystem.ArzhivaBadgeChip
import com.arzhiva.presentation.designsystem.ArzhivaBrandMark
import com.arzhiva.presentation.designsystem.ArzhivaGlassSurface
import com.arzhiva.presentation.designsystem.ArzhivaGlassVariant
import com.arzhiva.presentation.designsystem.ArzhivaMotion
import com.arzhiva.presentation.designsystem.ArzhivaScrollEdgeFade
import com.arzhiva.presentation.designsystem.ArzhivaSpacing
import com.arzhiva.presentation.designsystem.ArzhivaTone
import com.arzhiva.presentation.designsystem.arzhivaPressScale
import com.arzhiva.presentation.navigation.Route
import com.arzhiva.presentation.navigation.TopLevelDestination
import com.arzhiva.presentation.settings.SettingsSectionType
import com.arzhiva.resources.Res
import com.arzhiva.resources.app_name
import com.arzhiva.resources.common_search
import com.arzhiva.resources.nav_archived
import com.arzhiva.resources.nav_backup_and_sync
import com.arzhiva.resources.nav_clouds_and_drives
import com.arzhiva.resources.nav_clouds_and_drives_caps
import com.arzhiva.resources.nav_favorites
import com.arzhiva.resources.nav_group_collections
import com.arzhiva.resources.nav_group_operations
import com.arzhiva.resources.nav_group_system
import com.arzhiva.resources.nav_group_workspace
import com.arzhiva.resources.nav_hidden
import com.arzhiva.resources.nav_home
import com.arzhiva.resources.nav_lan_qr_pairing
import com.arzhiva.resources.nav_my_data
import com.arzhiva.resources.nav_offline_files
import com.arzhiva.resources.nav_send_nearby
import com.arzhiva.resources.nav_settings
import com.arzhiva.resources.nav_sync_phone_pc
import com.arzhiva.resources.nav_transfers
import com.arzhiva.resources.nav_trash
import com.arzhiva.resources.home_status_connecting
import com.arzhiva.resources.home_status_unreachable
import com.arzhiva.resources.status_local_ready
import com.arzhiva.resources.status_mtproto_connected
import com.arzhiva.resources.status_offline_vault
import com.arzhiva.resources.status_reconnecting
import com.arzhiva.resources.status_sign_in_needed
import com.arzhiva.resources.status_sources_ready
import com.arzhiva.resources.status_syncing_index
import com.arzhiva.resources.source_this_device
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun ArzhivaFloatingWorkspaceSidebar(
    appState: AppUiState,
    currentDestination: NavDestination?,
    activeCollectionType: String?,
    activeSettingsSection: String?,
    onNavigateRoute: (Route) -> Unit,
    onOpenPairDevices: () -> Unit,
    onRetryConnection: () -> Unit = {}
) {
    val palette = LocalArzhivaPalette.current
    val (statusLabel, statusDotColor) = liveStatusMeta(
        isTelegramConfigured = appState.isTelegramConfigured,
        sourceCount = appState.sourceCount,
        authState = appState.authState,
        connectionState = appState.connectionState,
        connectionHealth = appState.connectionHealth
    )
    val canRetryFromStatus = appState.isTelegramConfigured && (
        appState.connectionHealth == ConnectionHealth.UNREACHABLE ||
            appState.connectionHealth == ConnectionHealth.OFFLINE
        )

    Box(
        modifier = Modifier
            .width(ArzhivaSpacing.SidebarWidth + 20.dp)
            .fillMaxHeight()
            .enterFromSideOnly()
            .windowInsetsPadding(
                WindowInsets.systemBars.only(WindowInsetsSides.Vertical + WindowInsetsSides.Start)
            )
            .padding(start = 12.dp, top = 12.dp, bottom = 12.dp, end = 6.dp)
    ) {
        ArzhivaGlassSurface(
            variant = ArzhivaGlassVariant.CHROME,
            shape = RoundedCornerShape(22.dp),
            shadowElevation = 16.dp,
            modifier = Modifier.fillMaxSize()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 14.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Brand Mark + Product Title
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(role = Role.Button) { onNavigateRoute(Route.Channels) }
                        .padding(horizontal = 4.dp, vertical = 4.dp)
                ) {
                    ArzhivaBrandMark(size = 38.dp)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(Res.string.app_name),
                            style = MaterialTheme.typography.titleMedium,
                            color = palette.inkPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = statusLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = statusDotColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = if (canRetryFromStatus) {
                                Modifier.clickable(onClick = onRetryConnection)
                            } else {
                                Modifier
                            }
                        )
                    }
                }

                // Active Vault Switcher Glass Card
                ArzhivaGlassSurface(
                    variant = ArzhivaGlassVariant.ELEVATED,
                    shape = RoundedCornerShape(14.dp),
                    accentBorder = currentDestination?.hasRoute(Route.Channels::class) == true,
                    onClick = { onNavigateRoute(Route.Channels) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(RoundedCornerShape(9.dp))
                                .background(palette.accentSubtle),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Storage,
                                contentDescription = null,
                                tint = palette.accentPrimary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(Res.string.nav_clouds_and_drives_caps),
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                color = palette.inkTertiary
                            )
                            Text(
                                text = appState.activeSourceName ?: appState.activeDriveName ?: stringResource(Res.string.source_this_device),
                                style = MaterialTheme.typography.labelLarge,
                                color = palette.inkPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Icon(
                            imageVector = Icons.Rounded.ChevronRight,
                            contentDescription = null,
                            tint = palette.inkTertiary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    SidebarGroupLabel(stringResource(Res.string.nav_group_workspace))
                    SidebarNavItem(
                        label = stringResource(Res.string.nav_home),
                        icon = Icons.Outlined.Home,
                        selectedIcon = Icons.Filled.Home,
                        selected = currentDestination?.hasRoute(Route.Home::class) == true,
                        onClick = { onNavigateRoute(Route.Home) }
                    )
                    SidebarNavItem(
                        label = stringResource(Res.string.nav_my_data),
                        icon = Icons.Outlined.Folder,
                        selectedIcon = Icons.Filled.Folder,
                        selected = currentDestination?.hasRoute(Route.Files::class) == true,
                        onClick = { onNavigateRoute(Route.Files()) }
                    )
                    SidebarNavItem(
                        label = stringResource(Res.string.common_search),
                        icon = Icons.Outlined.Search,
                        selectedIcon = Icons.Filled.Search,
                        selected = currentDestination?.hasRoute(Route.Search::class) == true,
                        onClick = { onNavigateRoute(Route.Search) }
                    )
                    SidebarNavItem(
                        label = stringResource(Res.string.nav_send_nearby),
                        icon = Icons.Outlined.Devices,
                        selectedIcon = Icons.Filled.Devices,
                        selected = currentDestination?.hasRoute(Route.Nearby::class) == true,
                        onClick = { onNavigateRoute(Route.Nearby) }
                    )

                    Spacer(Modifier.height(8.dp))
                    SidebarGroupLabel(stringResource(Res.string.nav_group_operations))
                    SidebarNavItem(
                        label = stringResource(Res.string.nav_transfers),
                        icon = Icons.Outlined.SwapVert,
                        selectedIcon = Icons.Filled.SwapVert,
                        selected = currentDestination?.hasRoute(Route.Transfers::class) == true,
                        badge = appState.activeTransferCount.takeIf { it > 0 }?.toString(),
                        onClick = { onNavigateRoute(Route.Transfers) }
                    )
                    SidebarNavItem(
                        label = stringResource(Res.string.nav_backup_and_sync),
                        icon = Icons.Outlined.CloudSync,
                        selectedIcon = Icons.Filled.CloudSync,
                        selected = currentDestination?.hasRoute(Route.SettingsSection::class) == true &&
                            activeSettingsSection == SettingsSectionType.BACKUP.name,
                        onClick = {
                            onNavigateRoute(Route.SettingsSection(SettingsSectionType.BACKUP.name))
                        }
                    )
                    SidebarNavItem(
                        label = stringResource(Res.string.nav_clouds_and_drives),
                        icon = Icons.Outlined.Storage,
                        selectedIcon = Icons.Filled.Storage,
                        selected = currentDestination?.hasRoute(Route.Channels::class) == true,
                        onClick = { onNavigateRoute(Route.Channels) }
                    )

                    Spacer(Modifier.height(8.dp))
                    SidebarGroupLabel(stringResource(Res.string.nav_group_collections))
                    SidebarNavItem(
                        label = stringResource(Res.string.nav_favorites),
                        icon = Icons.Outlined.FavoriteBorder,
                        selectedIcon = Icons.Filled.Favorite,
                        selected = activeCollectionType == CollectionType.FAVORITES.name,
                        onClick = { onNavigateRoute(Route.Collection(CollectionType.FAVORITES.name)) }
                    )
                    SidebarNavItem(
                        label = stringResource(Res.string.nav_offline_files),
                        icon = Icons.Outlined.CloudOff,
                        selectedIcon = Icons.Filled.CloudOff,
                        selected = activeCollectionType == CollectionType.AVAILABLE_OFFLINE.name,
                        onClick = {
                            onNavigateRoute(Route.Collection(CollectionType.AVAILABLE_OFFLINE.name))
                        }
                    )
                    SidebarNavItem(
                        label = stringResource(Res.string.nav_archived),
                        icon = Icons.Outlined.Inventory2,
                        selectedIcon = Icons.Filled.Inventory2,
                        selected = activeCollectionType == CollectionType.ARCHIVED.name,
                        onClick = { onNavigateRoute(Route.Collection(CollectionType.ARCHIVED.name)) }
                    )
                    SidebarNavItem(
                        label = stringResource(Res.string.nav_hidden),
                        icon = Icons.Outlined.VisibilityOff,
                        selectedIcon = Icons.Filled.VisibilityOff,
                        selected = activeCollectionType == CollectionType.HIDDEN.name,
                        onClick = { onNavigateRoute(Route.Collection(CollectionType.HIDDEN.name)) }
                    )

                    Spacer(Modifier.height(8.dp))
                    SidebarGroupLabel(stringResource(Res.string.nav_group_system))
                    SidebarNavItem(
                        label = stringResource(Res.string.nav_trash),
                        icon = Icons.Outlined.Delete,
                        selectedIcon = Icons.Filled.Delete,
                        selected = currentDestination?.hasRoute(Route.Trash::class) == true,
                        onClick = { onNavigateRoute(Route.Trash()) }
                    )
                    SidebarNavItem(
                        label = stringResource(Res.string.nav_settings),
                        icon = Icons.Outlined.Settings,
                        selectedIcon = Icons.Filled.Settings,
                        selected = currentDestination?.hasRoute(Route.Settings::class) == true ||
                            (currentDestination?.hasRoute(Route.SettingsSection::class) == true &&
                                activeSettingsSection != SettingsSectionType.BACKUP.name) ||
                            currentDestination?.hasRoute(Route.Exclusions::class) == true ||
                            currentDestination?.hasRoute(Route.Proxy::class) == true,
                        onClick = { onNavigateRoute(Route.Settings) }
                    )
                }

                // Bottom Pair Device Glass Trigger
                ArzhivaGlassSurface(
                    variant = ArzhivaGlassVariant.TINTED,
                    shape = RoundedCornerShape(14.dp),
                    onClick = onOpenPairDevices,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Devices,
                            contentDescription = null,
                            tint = palette.accentPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(Res.string.nav_sync_phone_pc),
                                style = MaterialTheme.typography.labelLarge,
                                color = palette.inkPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = stringResource(Res.string.nav_lan_qr_pairing),
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.inkSecondary,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SidebarGroupLabel(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.labelSmall.copy(
            fontSize = 10.sp,
            letterSpacing = 0.9.sp,
            fontWeight = FontWeight.SemiBold
        ),
        color = LocalArzhivaPalette.current.inkTertiary,
        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
    )
}

@Composable
private fun SidebarNavItem(
    label: String,
    icon: ImageVector,
    selectedIcon: ImageVector,
    selected: Boolean,
    badge: String? = null,
    onClick: () -> Unit
) {
    val palette = LocalArzhivaPalette.current
    val interactionSource = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(12.dp)
    val bg by animateColorAsState(
        targetValue = if (selected) palette.accentSubtle else Color.Transparent,
        animationSpec = ArzhivaMotion.microTween(),
        label = "navBg"
    )
    val fg = if (selected) palette.accentPrimary else palette.inkSecondary

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .arzhivaPressScale(interactionSource)
            .clip(shape)
            .background(bg)
            .then(
                if (selected) {
                    Modifier.border(
                        width = 1.dp,
                        brush = Brush.verticalGradient(
                            listOf(
                                palette.accentPrimary.copy(alpha = 0.55f),
                                palette.accentPrimary.copy(alpha = 0.16f)
                            )
                        ),
                        shape = shape
                    )
                } else Modifier
            )
            .selectable(
                selected = selected,
                interactionSource = interactionSource,
                indication = null,
                role = Role.Tab,
                onClick = onClick
            )
            .padding(horizontal = 10.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = if (selected) selectedIcon else icon,
            contentDescription = null,
            tint = fg,
            modifier = Modifier.size(18.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge.copy(
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
            ),
            color = if (selected) palette.inkPrimary else fg,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        if (badge != null) {
            ArzhivaBadgeChip(
                text = badge,
                tone = ArzhivaTone.COBALT,
                forceLtrText = true
            )
        }
    }
}

@Composable
private fun liveStatusMeta(
    isTelegramConfigured: Boolean,
    sourceCount: Int,
    authState: TelegramAuthState,
    connectionState: TelegramConnectionState,
    connectionHealth: ConnectionHealth
): Pair<String, Color> {
    val palette = LocalArzhivaPalette.current
    if (!isTelegramConfigured) {
        val label = if (sourceCount > 1) {
            stringResource(Res.string.status_sources_ready, sourceCount)
        } else {
            stringResource(Res.string.status_local_ready)
        }
        return label to palette.accentPrimary
    }
    return when {
        authState != TelegramAuthState.Ready -> stringResource(Res.string.status_sign_in_needed) to palette.vaultAmber
        connectionHealth == ConnectionHealth.UNREACHABLE -> stringResource(Res.string.home_status_unreachable) to palette.statusDanger
        connectionHealth == ConnectionHealth.OFFLINE -> stringResource(Res.string.status_offline_vault) to palette.statusDanger
        connectionHealth == ConnectionHealth.RECONNECTING -> stringResource(Res.string.status_reconnecting) to palette.vaultAmber
        connectionState == TelegramConnectionState.READY -> stringResource(Res.string.status_mtproto_connected) to palette.accentPrimary
        connectionState == TelegramConnectionState.UPDATING -> stringResource(Res.string.status_syncing_index) to palette.telemetryCobalt
        connectionState == TelegramConnectionState.CONNECTING -> stringResource(Res.string.home_status_connecting) to palette.vaultAmber
        else -> stringResource(Res.string.status_offline_vault) to palette.statusDanger
    }
}

/**
 * Floating iOS Liquid Glass capsule bottom dock for phone viewports:
 * sits gently above bottom SafeArea gestures over a progressive scroll-edge fade.
 */
@Composable
internal fun ArzhivaFloatingTabDock(
    selectedIndex: Int,
    activeTransferCount: Int,
    onNavigate: (TopLevelDestination) -> Unit
) {
    val entries = TopLevelDestination.entries
    val palette = LocalArzhivaPalette.current
    val safeBottomInsets = WindowInsets.navigationBars.union(
        WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom)
    )

    Box(
        modifier = Modifier.fillMaxWidth(),
        contentAlignment = Alignment.BottomCenter
    ) {
        ArzhivaScrollEdgeFade(
            atBottom = true,
            height = 96.dp,
            modifier = Modifier.align(Alignment.BottomCenter)
        )

        ArzhivaGlassSurface(
            variant = ArzhivaGlassVariant.CHROME,
            shape = CircleShape,
            shadowElevation = 20.dp,
            modifier = Modifier
                .windowInsetsPadding(safeBottomInsets)
                .padding(horizontal = 10.dp, vertical = 10.dp)
                .widthIn(max = 500.dp)
                .fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 5.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                entries.forEachIndexed { index, destination ->
                    val selected = index == selectedIndex
                    val interactionSource = remember { MutableInteractionSource() }
                    val pillBg by animateColorAsState(
                        targetValue = if (selected) palette.accentSubtle else Color.Transparent,
                        animationSpec = ArzhivaMotion.microTween(),
                        label = "dockBg"
                    )
                    val tint by animateColorAsState(
                        targetValue = if (selected) palette.accentPrimary else palette.inkSecondary,
                        animationSpec = ArzhivaMotion.microTween(),
                        label = "dockTint"
                    )

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 50.dp)
                            .arzhivaPressScale(interactionSource)
                            .clip(CircleShape)
                            .background(pillBg)
                            .then(
                                if (selected) {
                                    Modifier.border(
                                        1.dp,
                                        palette.accentPrimary.copy(alpha = 0.45f),
                                        CircleShape
                                    )
                                } else Modifier
                            )
                            .selectable(
                                selected = selected,
                                interactionSource = interactionSource,
                                indication = null,
                                role = Role.Tab,
                                onClick = { if (!selected) onNavigate(destination) }
                            )
                            .padding(horizontal = 6.dp, vertical = 6.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Box {
                                Icon(
                                    imageVector = if (selected) destination.selectedIcon else destination.icon,
                                    contentDescription = null,
                                    tint = tint,
                                    modifier = Modifier.size(20.dp)
                                )
                                if (destination == TopLevelDestination.TRANSFERS && activeTransferCount > 0) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .clip(CircleShape)
                                            .background(palette.telemetryCobalt)
                                            .padding(horizontal = 4.dp, vertical = 1.dp)
                                    ) {
                                        Text(
                                            text = if (activeTransferCount > 9) "9+" else activeTransferCount.toString(),
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontSize = 8.sp,
                                                lineHeight = 9.sp,
                                                fontFeatureSettings = "tnum"
                                            ),
                                            color = Color.White
                                        )
                                    }
                                }
                            }
                            Text(
                                text = stringResource(destination.labelRes),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 10.sp,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                                ),
                                color = if (selected) palette.inkPrimary else tint,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}
