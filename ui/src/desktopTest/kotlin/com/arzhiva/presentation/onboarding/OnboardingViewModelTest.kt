package com.arzhiva.presentation.onboarding

import com.arzhiva.core.common.AppError
import com.arzhiva.core.common.AppResult
import com.arzhiva.core.telegram.TelegramAuthState
import com.arzhiva.domain.model.DriveChannel
import com.arzhiva.domain.model.UserPreferences
import com.arzhiva.domain.repository.ChannelRepository
import com.arzhiva.domain.repository.SettingsRepository
import com.arzhiva.domain.repository.TelegramAuthRepository
import com.arzhiva.presentation.platform.system.PlatformCapabilities
import com.arzhiva.presentation.platform.system.StandardFolderPaths
import com.arzhiva.testing.unused
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class OnboardingViewModelTest {

    private val dispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `when TelegramAuthState becomes Ready onboarding finishes immediately`() = runTest(dispatcher) {
        val auth = FakeAuth()
        val channels = FakeChannels(AppResult.Success(emptyList()))
        val settings = FakeSettings()
        val viewModel = OnboardingViewModel(
            telegramAuthRepository = auth,
            settingsRepository = settings,
            syncRepository = unused(),
            maintenanceScheduler = unused(),
            channelRepository = channels,
            standardFolderPaths = FakeFolders,
            platformCapabilities = FakeBackupCapabilities
        )

        auth.state.value = TelegramAuthState.Ready
        advanceUntilIdle()

        assertEquals(OnboardingStep.DONE, viewModel.uiState.value.step)
    }

    @Test
    fun `on desktop when env credentials exist start enters QR primary login`() = runTest(dispatcher) {
        val auth = FakeAuth(hasEnv = true)
        val viewModel = OnboardingViewModel(
            telegramAuthRepository = auth,
            settingsRepository = unused(),
            syncRepository = unused(),
            maintenanceScheduler = unused(),
            channelRepository = FakeChannels(AppResult.Success(emptyList())),
            standardFolderPaths = unused(),
            platformCapabilities = FakeDesktopCapabilities
        )

        assertEquals(true, viewModel.uiState.value.envCredentialsAvailable)
        viewModel.start()
        advanceUntilIdle()

        assertEquals(1, auth.startFromStoredCalls)
        assertEquals(OnboardingStep.PHONE, viewModel.uiState.value.step)
        assertTrue(viewModel.uiState.value.qrMode)
        assertTrue(auth.qrRequestCalls >= 1)
    }

    @Test
    fun `on mobile when env credentials exist start enters phone login first and allows optional QR`() = runTest(dispatcher) {
        val auth = FakeAuth(hasEnv = true)
        val viewModel = OnboardingViewModel(
            telegramAuthRepository = auth,
            settingsRepository = unused(),
            syncRepository = unused(),
            maintenanceScheduler = unused(),
            channelRepository = FakeChannels(AppResult.Success(emptyList())),
            standardFolderPaths = unused(),
            platformCapabilities = FakeCapabilities
        )

        viewModel.start()
        advanceUntilIdle()

        assertEquals(1, auth.startFromStoredCalls)
        assertEquals(OnboardingStep.PHONE, viewModel.uiState.value.step)
        assertFalse(viewModel.uiState.value.qrMode)
        assertEquals(0, auth.qrRequestCalls)

        viewModel.startQrLogin()
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.qrMode)
        assertEquals(1, auth.qrRequestCalls)
    }

    @Test
    fun `initial step is API_CREDENTIALS and cannot go back`() = runTest(dispatcher) {
        val viewModel = OnboardingViewModel(
            telegramAuthRepository = FakeAuth(hasEnv = false),
            settingsRepository = unused(),
            syncRepository = unused(),
            maintenanceScheduler = unused(),
            channelRepository = FakeChannels(AppResult.Success(emptyList())),
            standardFolderPaths = unused(),
            platformCapabilities = FakeCapabilities
        )

        assertEquals(OnboardingStep.API_CREDENTIALS, viewModel.uiState.value.step)
        assertFalse(viewModel.uiState.value.canGoBack)
        assertFalse(viewModel.goBack())
    }



    @Test
    fun `goBack is ignored and never restarts authentication once Ready`() = runTest(dispatcher) {
        val auth = FakeAuth()
        auth.state.value = TelegramAuthState.WaitingForCode(
            phoneNumber = "+15551234",
            channel = com.arzhiva.core.telegram.CodeDeliveryChannel.TELEGRAM_APP,
            codeLength = 5,
            resendTimeoutSeconds = 60
        )
        val channels = FakeChannels(AppResult.Success(emptyList()))
        val settings = FakeSettings()
        val syncRepo = object : com.arzhiva.domain.repository.SyncRepository by unused() {
            override suspend fun fullResync(): AppResult<com.arzhiva.domain.repository.SyncStats> =
                AppResult.Success(com.arzhiva.domain.repository.SyncStats(0, 0, 0, 0))
        }
        val scheduler = object : com.arzhiva.core.transfer.MaintenanceScheduler by unused() {
            override fun scheduleAll(
                backupEnabled: Boolean,
                backupIntervalHours: Int,
                wifiOnly: Boolean,
                chargingOnly: Boolean,
                instantBackup: Boolean,
                updateChecks: Boolean
            ) = Unit
        }
        val viewModel = OnboardingViewModel(
            telegramAuthRepository = auth,
            settingsRepository = settings,
            syncRepository = syncRepo,
            maintenanceScheduler = scheduler,
            channelRepository = channels,
            standardFolderPaths = FakeFolders,
            platformCapabilities = FakeBackupCapabilities
        )
        advanceUntilIdle()
        assertEquals(OnboardingStep.CODE, viewModel.uiState.value.step)

        auth.state.value = TelegramAuthState.Ready
        assertFalse(viewModel.goBack())
        assertEquals(0, auth.restartCalls)

        advanceUntilIdle()
        assertEquals(OnboardingStep.DONE, viewModel.uiState.value.step)
        assertFalse(viewModel.uiState.value.canGoBack)
        assertFalse(viewModel.goBack())
        assertEquals(0, auth.restartCalls)
    }

    @Test
    fun `extractVerificationCode detects bare and message-wrapped codes`() {
        assertEquals("54321", extractVerificationCode("54321", 5))
        assertEquals("98765", extractVerificationCode("Login code: 98765. Do not give this code to anyone.", 5))
        assertEquals("123456", extractVerificationCode("کد ورود: 123456", 6))
        assertNull(extractVerificationCode("hello world", 5))
    }

    private class FakeAuth(
        private val hasEnv: Boolean = false
    ) : TelegramAuthRepository by unused() {
        val state = MutableStateFlow<TelegramAuthState>(TelegramAuthState.Initializing)
        var startFromStoredCalls = 0
        var qrRequestCalls = 0
        var restartCalls = 0
        override val authState: StateFlow<TelegramAuthState> = state
        override fun hasEnvCredentials(): Boolean = hasEnv
        override suspend fun restartAuthentication(): AppResult<Unit> {
            restartCalls++
            return AppResult.Success(Unit)
        }
        override suspend fun startFromStoredCredentials(): AppResult<Boolean> {
            startFromStoredCalls++
            state.value = TelegramAuthState.WaitingForPhoneNumber
            return AppResult.Success(true)
        }
        override suspend fun requestQrCodeAuthentication(): AppResult<Unit> {
            qrRequestCalls++
            state.value = TelegramAuthState.WaitingForQrScan("tg://login?token=demo")
            return AppResult.Success(Unit)
        }
    }

    private class FakeChannels(
        private val refreshResult: AppResult<List<DriveChannel>>
    ) : ChannelRepository by unused() {
        var createCalls = 0
        var lastCreatedLabel: String? = null
        var lastPhotoPath: String? = null

        override suspend fun refresh(): AppResult<List<DriveChannel>> = refreshResult

        override suspend fun create(label: String): AppResult<DriveChannel> {
            createCalls++
            lastCreatedLabel = label
            return AppResult.Success(
                DriveChannel(
                    chatId = 999L,
                    title = if (label.isBlank()) "ARZHIVA" else "ARZHIVA $label",
                    fileCount = 0,
                    remoteFileCount = 0,
                    storedBytes = 0L,
                    backupFolders = emptySet(),
                    photoPath = null,
                    isActive = true,
                    isIndexed = true,
                    lastOpenedAt = 0L
                )
            )
        }

        override suspend fun setPhoto(chatId: Long, imagePath: String?): AppResult<Unit> {
            lastPhotoPath = imagePath
            return AppResult.Success(Unit)
        }

        override suspend fun switchTo(chatId: Long, index: Boolean): AppResult<Unit> = AppResult.Success(Unit)
    }

    private class FakeSettings : SettingsRepository {
        private val _prefs = MutableStateFlow(UserPreferences())
        override val preferences: Flow<UserPreferences> = _prefs.asStateFlow()
        override suspend fun update(transform: (UserPreferences) -> UserPreferences) {
            _prefs.update(transform)
        }
        override suspend fun getTelegramCredentials() = null
        override suspend fun setTelegramCredentials(credentials: com.arzhiva.core.telegram.TelegramCredentials) = Unit
        override suspend fun hasStoredTelegramCredentials() = false
        override suspend fun clearTelegramCredentials() = Unit
    }

    private object FakeFolders : StandardFolderPaths {
        override val camera: String? = "/Camera"
        override val pictures: String? = "/Pictures"
        override val movies: String? = "/Movies"
    }

    private object FakeBackupCapabilities : PlatformCapabilities {
        override val supportsAutoBackup = true
        override val supportsBackupConditions = true
        override val supportsStartWithComputer = false
        override val requiresPermissions = false
        override val supportsPullToRefresh = false
        override val supportsAppLock = false
        override val usesRemoteControl = false
        override val supportsScreenCaptureBlocking = false
        override val supportsDynamicColor = false
        override val usesPointerSelection = false
    }

    private object FakeCapabilities : PlatformCapabilities {
        override val supportsAutoBackup = false
        override val supportsBackupConditions = false
        override val supportsStartWithComputer = false
        override val requiresPermissions = false
        override val supportsPullToRefresh = false
        override val supportsAppLock = false
        override val usesRemoteControl = false
        override val supportsScreenCaptureBlocking = false
        override val supportsDynamicColor = false
        override val usesPointerSelection = false
    }

    private object FakeDesktopCapabilities : PlatformCapabilities {
        override val supportsAutoBackup = false
        override val supportsBackupConditions = false
        override val supportsStartWithComputer = true
        override val requiresPermissions = false
        override val supportsPullToRefresh = false
        override val supportsAppLock = false
        override val usesRemoteControl = false
        override val supportsScreenCaptureBlocking = false
        override val supportsDynamicColor = false
        override val usesPointerSelection = true
    }
}
