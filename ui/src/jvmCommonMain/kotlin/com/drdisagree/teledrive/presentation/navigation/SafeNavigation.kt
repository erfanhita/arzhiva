package com.drdisagree.teledrive.presentation.navigation

import androidx.lifecycle.Lifecycle
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavHostController
import androidx.navigation.NavOptionsBuilder

/**
 * Compose keeps delivering taps during exit transitions, so a double tap would stack the
 * destination twice.
 */
internal val NavHostController.isReadyForNavigation: Boolean
    get() = currentBackStackEntry?.lifecycle?.currentState?.isAtLeast(Lifecycle.State.RESUMED)
        ?: false

fun NavHostController.navigateOnce(route: Route) {
    if (isReadyForNavigation) navigate(route)
}

fun NavHostController.navigateOnce(route: Route, builder: NavOptionsBuilder.() -> Unit) {
    if (isReadyForNavigation) navigate(route, builder)
}

fun NavHostController.popBackStackOnce() {
    if (isReadyForNavigation) popBackStack()
}

/**
 * Navigates between bottom-dock top-level tabs without ever stacking or restoring another tab
 * back on top of [Route.Home].
 */
internal fun navigateTopLevel(
    navController: NavHostController,
    destination: TopLevelDestination,
    checkLifecycle: Boolean = true
) {
    if (checkLifecycle && !navController.isReadyForNavigation) return

    if (destination == TopLevelDestination.HOME) {
        if (navController.currentDestination?.hasRoute(Route.Home::class) == true) return
        if (!navController.popBackStack(Route.Home, inclusive = false)) {
            navController.navigate(Route.Home) {
                popUpTo(0) { inclusive = true }
                launchSingleTop = true
            }
        }
        return
    }

    while (navController.previousBackStackEntry?.destination?.hasRoute(Route.Home::class) == false) {
        if (!navController.popBackStack()) break
    }
    navController.navigate(destination.route) {
        popUpTo(Route.Home) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

internal fun navigateWorkspaceRoute(
    navController: NavHostController,
    route: Route,
    checkLifecycle: Boolean = true
) {
    if (checkLifecycle && !navController.isReadyForNavigation) return

    if (route is Route.Home) {
        navigateTopLevel(navController, TopLevelDestination.HOME, checkLifecycle = false)
        return
    }

    val current = navController.currentDestination
    val matchingSingleTop = when (route) {
        is Route.Transfers -> current?.hasRoute(Route.Transfers::class) == true
        is Route.Settings -> current?.hasRoute(Route.Settings::class) == true
        is Route.Gallery -> current?.hasRoute(Route.Gallery::class) == true
        is Route.Search -> current?.hasRoute(Route.Search::class) == true
        is Route.Channels -> current?.hasRoute(Route.Channels::class) == true
        is Route.Trash -> current?.hasRoute(Route.Trash::class) == true
        else -> false
    }
    if (matchingSingleTop) return

    navController.navigate(route) {
        launchSingleTop = true
    }
}
