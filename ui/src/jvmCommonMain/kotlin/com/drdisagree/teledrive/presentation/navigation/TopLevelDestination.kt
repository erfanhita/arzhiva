package com.drdisagree.teledrive.presentation.navigation

import com.drdisagree.teledrive.presentation.designsystem.icons.ArzhivaIcons as Icons
import com.drdisagree.teledrive.presentation.designsystem.icons.filled.Devices
import com.drdisagree.teledrive.presentation.designsystem.icons.filled.Folder
import com.drdisagree.teledrive.presentation.designsystem.icons.filled.Home
import com.drdisagree.teledrive.presentation.designsystem.icons.filled.Settings
import com.drdisagree.teledrive.presentation.designsystem.icons.filled.SwapVert
import com.drdisagree.teledrive.presentation.designsystem.icons.outlined.Devices
import com.drdisagree.teledrive.presentation.designsystem.icons.outlined.Folder
import com.drdisagree.teledrive.presentation.designsystem.icons.outlined.Home
import com.drdisagree.teledrive.presentation.designsystem.icons.outlined.Settings
import com.drdisagree.teledrive.presentation.designsystem.icons.outlined.SwapVert
import androidx.compose.ui.graphics.vector.ImageVector
import com.drdisagree.teledrive.resources.Res
import com.drdisagree.teledrive.resources.nav_home
import com.drdisagree.teledrive.resources.nav_my_data
import com.drdisagree.teledrive.resources.nav_nearby
import com.drdisagree.teledrive.resources.nav_settings
import com.drdisagree.teledrive.resources.nav_transfers
import org.jetbrains.compose.resources.StringResource

enum class TopLevelDestination(
    val route: Route,
    val labelRes: StringResource,
    val icon: ImageVector,
    val selectedIcon: ImageVector
) {
    HOME(Route.Home, Res.string.nav_home, Icons.Outlined.Home, Icons.Filled.Home),
    MY_DATA(Route.Files(), Res.string.nav_my_data, Icons.Outlined.Folder, Icons.Filled.Folder),
    NEARBY(Route.Nearby, Res.string.nav_nearby, Icons.Outlined.Devices, Icons.Filled.Devices),
    TRANSFERS(Route.Transfers, Res.string.nav_transfers, Icons.Outlined.SwapVert, Icons.Filled.SwapVert),
    SETTINGS(Route.Settings, Res.string.nav_settings, Icons.Outlined.Settings, Icons.Filled.Settings)
}
