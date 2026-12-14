package com.arzhiva.presentation

import com.arzhiva.core.telegram.ConnectionHealth
import com.arzhiva.core.telegram.TelegramAuthState
import com.arzhiva.core.telegram.TelegramConnectionState
import com.arzhiva.domain.model.AppLanguage
import com.arzhiva.domain.model.AppTheme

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
