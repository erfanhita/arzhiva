package com.arzhiva.presentation.settings

import com.arzhiva.core.telegram.TelegramConnectionState
import com.arzhiva.core.telegram.TelegramUser
import com.arzhiva.domain.model.UserPreferences
import com.arzhiva.domain.repository.CacheStats

data class SettingsUiState(
    val preferences: UserPreferences = UserPreferences(),
    val user: TelegramUser? = null,
    val connection: TelegramConnectionState = TelegramConnectionState.CONNECTING,
    val connectedCloudCount: Int = 0,
    val cacheStats: CacheStats = CacheStats(0, 0, 0, 0, 0),
    val envCredentialsAvailable: Boolean = false,
    val syncing: Boolean = false,
    val loading: Boolean = true
)
