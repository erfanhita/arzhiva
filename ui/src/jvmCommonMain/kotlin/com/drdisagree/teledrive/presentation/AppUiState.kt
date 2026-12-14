package com.drdisagree.teledrive.presentation

import com.drdisagree.teledrive.core.telegram.ConnectionHealth
import com.drdisagree.teledrive.core.telegram.TelegramAuthState
import com.drdisagree.teledrive.core.telegram.TelegramConnectionState
import com.drdisagree.teledrive.domain.model.AppLanguage
import com.drdisagree.teledrive.domain.model.AppTheme

data class AppUiState(
    val loading: Boolean = true,
    val onboardingComplete: Boolean = false,
    val theme: AppTheme = AppTheme.SYSTEM,
    val language: AppLanguage = AppLanguage.SYSTEM,
    val dynamicColor: Boolean = false,
    val compactLayout: Boolean = false,
    val locked: Boolean = false,
    val authState: TelegramAuthState = TelegramAuthState.Uninitialized,
    val connectionState: TelegramConnectionState = TelegramConnectionState.CONNECTING,
    val connectionHealth: ConnectionHealth = ConnectionHealth.CONNECTING,
    val activeTransferCount: Int = 0,
    val activeDriveName: String? = null,
    val isTelegramConfigured: Boolean = false,
    val activeSourceName: String? = null,
    val sourceCount: Int = 1
)
