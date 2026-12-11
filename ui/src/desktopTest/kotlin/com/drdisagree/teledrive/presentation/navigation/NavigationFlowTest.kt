package com.drdisagree.teledrive.presentation.navigation

import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class NavigationFlowTest {

    @get:Rule
    val rule = createComposeRule()

    @Test
    fun `home to transfers to home returns to Home cleanly on mobile`() {
        lateinit var controller: NavHostController
        rule.setContent {
            val navController = rememberNavController()
            controller = navController
            NavHost(navController = navController, startDestination = Route.Home) {
                composable<Route.Home> {}
                composable<Route.Files> {}
                composable<Route.Transfers> {}
                composable<Route.Settings> {}
            }
        }
        rule.waitForIdle()

        rule.runOnUiThread {
            controller.navigate(Route.Transfers)
        }
        rule.waitForIdle()
        assertTrue(controller.currentDestination?.hasRoute(Route.Transfers::class) == true)

        rule.runOnUiThread {
            navigateTopLevel(controller, TopLevelDestination.HOME, checkLifecycle = false)
        }
        rule.waitForIdle()
        assertTrue(controller.currentDestination?.hasRoute(Route.Home::class) == true)

        rule.runOnUiThread {
            controller.navigate(Route.Transfers)
            navigateTopLevel(controller, TopLevelDestination.MY_DATA, checkLifecycle = false)
        }
        rule.waitForIdle()
        assertTrue(controller.currentDestination?.hasRoute(Route.Files::class) == true)

        rule.runOnUiThread {
            navigateTopLevel(controller, TopLevelDestination.HOME, checkLifecycle = false)
        }
        rule.waitForIdle()
        assertTrue(controller.currentDestination?.hasRoute(Route.Home::class) == true)
    }

    @Test
    fun `desktop sidebar home returns cleanly without stacking duplicate routes`() {
        lateinit var controller: NavHostController
        rule.setContent {
            val navController = rememberNavController()
            controller = navController
            NavHost(navController = navController, startDestination = Route.Home) {
                composable<Route.Home> {}
                composable<Route.Files> {}
                composable<Route.Transfers> {}
                composable<Route.Settings> {}
            }
        }
        rule.waitForIdle()

        rule.runOnUiThread {
            navigateWorkspaceRoute(controller, Route.Transfers, checkLifecycle = false)
            navigateWorkspaceRoute(controller, Route.Transfers, checkLifecycle = false)
        }
        rule.waitForIdle()
        assertTrue(controller.currentDestination?.hasRoute(Route.Transfers::class) == true)
        assertEquals(
            1,
            controller.currentBackStack.value.count { it.destination.hasRoute(Route.Transfers::class) }
        )

        rule.runOnUiThread {
            navigateWorkspaceRoute(controller, Route.Home, checkLifecycle = false)
        }
        rule.waitForIdle()
        assertTrue(controller.currentDestination?.hasRoute(Route.Home::class) == true)
        assertEquals(
            1,
            controller.currentBackStack.value.count { it.destination.hasRoute(Route.Home::class) }
        )
    }
}
