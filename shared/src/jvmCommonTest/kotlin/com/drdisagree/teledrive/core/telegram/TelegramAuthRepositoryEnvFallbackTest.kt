package com.drdisagree.teledrive.core.telegram

import com.drdisagree.teledrive.core.common.AppResult
import com.drdisagree.teledrive.data.repository.TelegramAuthRepositoryImpl
import com.drdisagree.teledrive.domain.repository.ProxyRepository
import com.drdisagree.teledrive.domain.repository.SettingsRepository
import com.drdisagree.teledrive.testing.unused
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TelegramAuthRepositoryEnvFallbackTest {

    @Test
    fun `starts TelegramClient from env credentials when stored credentials are absent`() = runBlocking {
        val envCreds = TelegramCredentials(
            apiId = 987654,
            apiHash = "fedcba9876543210fedcba9876543210"
        )
        val fakeClient = RecordingAuthTelegramClient()
        val repo = TelegramAuthRepositoryImpl(
            telegramClient = fakeClient,
            settingsRepository = EmptySettingsRepository(),
            proxyRepository = NoOpProxyRepository(),
            envCredentialsProvider = TelegramEnvCredentialsProvider { envCreds }
        )

        assertTrue(repo.hasEnvCredentials())
        assertTrue(repo.hasCredentials().first())

        val result = repo.startFromStoredCredentials()
        assertEquals(AppResult.Success(true), result)
        assertEquals(envCreds, fakeClient.startedWith)
        assertEquals(TelegramAuthState.WaitingForPhoneNumber, repo.authState.value)
    }

    @Test
    fun `stored credentials take precedence over env credentials`() = runBlocking {
        val storedCreds = TelegramCredentials(
            apiId = 111222,
            apiHash = "aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa"
        )
        val envCreds = TelegramCredentials(
            apiId = 987654,
            apiHash = "fedcba9876543210fedcba9876543210"
        )
        val fakeClient = RecordingAuthTelegramClient()
        val repo = TelegramAuthRepositoryImpl(
            telegramClient = fakeClient,
            settingsRepository = EmptySettingsRepository(stored = storedCreds),
            proxyRepository = NoOpProxyRepository(),
            envCredentialsProvider = TelegramEnvCredentialsProvider { envCreds }
        )

        val result = repo.startFromStoredCredentials()
        assertEquals(AppResult.Success(true), result)
        assertEquals(storedCreds, fakeClient.startedWith)
    }

    private class RecordingAuthTelegramClient : TelegramClient by unused() {
        private val _authState = MutableStateFlow<TelegramAuthState>(TelegramAuthState.Initializing)
        override val authState: StateFlow<TelegramAuthState> = _authState
        override val sessionRevoked: Flow<Unit> = flowOf()
        override val connectionState: StateFlow<TelegramConnectionState> =
            MutableStateFlow(TelegramConnectionState.CONNECTING)

        var startedWith: TelegramCredentials? = null

        override suspend fun start(credentials: TelegramCredentials) {
            startedWith = credentials
            _authState.value = TelegramAuthState.WaitingForPhoneNumber
        }
    }

    private class EmptySettingsRepository(
        private val stored: TelegramCredentials? = null
    ) : SettingsRepository by unused() {
        override suspend fun hasStoredTelegramCredentials(): Boolean = stored != null
        override suspend fun getTelegramCredentials(): TelegramCredentials? = stored
    }

    private class NoOpProxyRepository : ProxyRepository by unused() {
        override suspend fun applyActive() = Unit
    }
}
