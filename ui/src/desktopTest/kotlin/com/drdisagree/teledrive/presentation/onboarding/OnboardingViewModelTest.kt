package com.drdisagree.teledrive.presentation.onboarding

import com.drdisagree.teledrive.core.common.AppError
import com.drdisagree.teledrive.core.common.AppResult
import com.drdisagree.teledrive.core.telegram.TelegramAuthState
import com.drdisagree.teledrive.domain.model.DriveChannel
import com.drdisagree.teledrive.domain.model.UserPreferences
import com.drdisagree.teledrive.domain.repository.ChannelRepository
import com.drdisagree.teledrive.domain.repository.SettingsRepository
import com.drdisagree.teledrive.domain.repository.TelegramAuthRepository
import com.drdisagree.teledrive.presentation.platform.system.PlatformCapabilities
import com.drdisagree.teledrive.presentation.platform.system.StandardFolderPaths
import com.drdisagree.teledrive.testing.unused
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
    fun `a failed drive refresh is shown instead of creating a duplicate drive`() = runTest(dispatcher) {
        val auth = FakeAuth()
        val channels = FakeChannels(
            refreshResult = AppResult.Failure(
                AppError.TelegramError(408, "Telegram did not respond")
            )
        )
        val viewModel = OnboardingViewModel(
            telegramAuthRepository = auth,
            settingsRepository = unused(),
            syncRepository = unused(),
            maintenanceScheduler = unused(),
            channelRepository = channels,
            standardFolderPaths = unused(),
            platformCapabilities = FakeCapabilities
        )

        auth.state.value = TelegramAuthState.Ready
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(OnboardingStep.CHANNEL_SELECT, state.step)
        assertNotNull(state.error)
        assertEquals(0, channels.createCalls)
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
    fun `pressing back from step 2 returns to welcome instead of exiting`() = runTest(dispatcher) {
        val viewModel = OnboardingViewModel(
            telegramAuthRepository = FakeAuth(hasEnv = false),
            settingsRepository = unused(),
            syncRepository = unused(),
            maintenanceScheduler = unused(),
            channelRepository = FakeChannels(AppResult.Success(emptyList())),
            standardFolderPaths = unused(),
            platformCapabilities = FakeCapabilities
        )

        assertEquals(OnboardingStep.WELCOME, viewModel.uiState.value.step)
        assertFalse(viewModel.goBack())

        viewModel.start()
        assertEquals(OnboardingStep.API_CREDENTIALS, viewModel.uiState.value.step)
        assertTrue(viewModel.uiState.value.canGoBack)

        assertTrue(viewModel.goBack())
        assertEquals(OnboardingStep.WELCOME, viewModel.uiState.value.step)
    }

    @Test
    fun `when account has no drives step 6 asks for optional name and photo and step 7 defaults all toggles off`() = runTest(dispatcher) {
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

        val selectState = viewModel.uiState.value
        assertEquals(OnboardingStep.CHANNEL_SELECT, selectState.step)
        assertTrue(selectState.needsDriveCreation)
        assertEquals(0, channels.createCalls)

        viewModel.createFirstDrive("My Vault", "/tmp/avatar.jpg")
        advanceUntilIdle()

        assertEquals(1, channels.createCalls)
        assertEquals("My Vault", channels.lastCreatedLabel)
        assertEquals("/tmp/avatar.jpg", channels.lastPhotoPath)

        val backupState = viewModel.uiState.value
        assertEquals(OnboardingStep.BACKUP_SETUP, backupState.step)
        assertFalse(backupState.backupDcim)
        assertFalse(backupState.backupPictures)
        assertFalse(backupState.backupMovies)
        assertFalse(backupState.autoBackupEnabled)
        assertFalse(backupState.wifiOnly)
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
        override val authState: StateFlow<TelegramAuthState> = state
        override fun hasEnvCredentials(): Boolean = hasEnv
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
        override suspend fun setTelegramCredentials(credentials: com.drdisagree.teledrive.core.telegram.TelegramCredentials) = Unit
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
