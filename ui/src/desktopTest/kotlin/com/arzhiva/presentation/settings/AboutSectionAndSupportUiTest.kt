package com.arzhiva.presentation.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.arzhiva.presentation.platform.system.LocalAppVersion
import com.arzhiva.presentation.platform.system.LocalPlatformCapabilities
import com.arzhiva.presentation.platform.system.PlatformCapabilities
import com.arzhiva.presentation.theme.ArzhivaTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class AboutSectionAndSupportUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val desktopCaps = object : PlatformCapabilities {
        override val supportsAutoBackup = false
        override val supportsBackupConditions = false
        override val supportsStartWithComputer = true
        override val requiresPermissions = false
        override val supportsPullToRefresh = false
        override val supportsAppLock = false
        override val supportsScreenCaptureBlocking = false
        override val supportsDynamicColor = false
        override val usesPointerSelection = true
        override val usesRemoteControl = false
    }

    @Test
    fun aboutSectionOpensSupportDialogDisplaysExactAddressAndCopiesIt() {
        val openedUrls = mutableListOf<String>()
        composeRule.setContent {
            CompositionLocalProvider(
                LocalPlatformCapabilities provides desktopCaps,
                LocalAppVersion provides "2.0.0"
            ) {
                ArzhivaTheme {
                    Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                        AboutContent(
                            state = SettingsUiState(loading = false),
                            updateState = UpdateState.Idle,
                            onCheckForUpdates = {},
                            onShareDebugLog = {},
                            onOpenExternalUrl = { openedUrls += it }
                        )
                    }
                }
            }
        }

        composeRule.onNodeWithText("Official Website").performScrollTo().assertIsDisplayed().performClick()
        assertEquals(listOf("https://erfanhita.com"), openedUrls)

        composeRule.onNodeWithText("Support Development").performScrollTo().assertIsDisplayed().performClick()

        composeRule.onNodeWithText("USDT (Tether)").assertIsDisplayed()
        composeRule.onNodeWithText("BNB Smart Chain").assertIsDisplayed()
        composeRule.onNodeWithText("BEP20").assertIsDisplayed()
        composeRule.onNodeWithText("0x8035a4dEbC778803934A343FF27a2C702eb70BcA").assertIsDisplayed()
        composeRule.onNodeWithText(
            "Only send USDT via BNB Smart Chain (BEP20). Sending assets through another network may result in permanent loss of funds."
        ).assertIsDisplayed()

        composeRule.onNodeWithText("Copy Address").performScrollTo().assertIsDisplayed().performClick()
        composeRule.onNodeWithText("Copied").assertIsDisplayed()
    }

    @Test
    fun aboutSectionShowsRetryActionWhenUpdateCheckFails() {
        var retried = 0
        composeRule.setContent {
            CompositionLocalProvider(
                LocalPlatformCapabilities provides desktopCaps,
                LocalAppVersion provides "2.0.0"
            ) {
                ArzhivaTheme {
                    Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                        AboutContent(
                            state = SettingsUiState(loading = false),
                            updateState = UpdateState.Failed("Network unreachable"),
                            onCheckForUpdates = { retried++ },
                            onShareDebugLog = {},
                            onOpenExternalUrl = {}
                        )
                    }
                }
            }
        }

        composeRule.onNodeWithText("Check for updates").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Could not check for updates: Network unreachable").assertIsDisplayed()
        composeRule.onNodeWithText("Retry").assertIsDisplayed().performClick()
        assertEquals(1, retried)
    }
}
