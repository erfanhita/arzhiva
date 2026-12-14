package com.arzhiva.domain.repository

import com.arzhiva.core.common.AppResult
import com.arzhiva.core.telegram.TelegramAuthState
import com.arzhiva.core.telegram.TelegramConnectionState
import com.arzhiva.core.telegram.TelegramCredentials
import com.arzhiva.core.telegram.TelegramUser
import com.arzhiva.domain.model.CountryList
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

interface TelegramAuthRepository {

    val authState: StateFlow<TelegramAuthState>

    val sessionRevoked: Flow<Unit>

    val connectionState: StateFlow<TelegramConnectionState>

    fun hasCredentials(): Flow<Boolean>

    fun hasEnvCredentials(): Boolean = false

    suspend fun configure(credentials: TelegramCredentials): AppResult<Unit>

    suspend fun startFromStoredCredentials(): AppResult<Boolean>

    suspend fun countries(): AppResult<CountryList>

    suspend fun submitPhoneNumber(phoneNumber: String): AppResult<Unit>

    suspend fun requestQrCodeAuthentication(): AppResult<Unit>

    suspend fun restartAuthentication(): AppResult<Unit>

    suspend fun submitEmailAddress(email: String): AppResult<Unit>

    suspend fun submitEmailCode(code: String): AppResult<Unit>

    suspend fun submitCode(code: String): AppResult<Unit>

    suspend fun submitPassword(password: String): AppResult<Unit>

    suspend fun resendCode(): AppResult<Unit>

    suspend fun logout(): AppResult<Unit>

    suspend fun getCurrentUser(): AppResult<TelegramUser>

    /** Forces TDLib to reset its sockets and attempt a fresh connection. */
    suspend fun reconnect() = Unit
}
