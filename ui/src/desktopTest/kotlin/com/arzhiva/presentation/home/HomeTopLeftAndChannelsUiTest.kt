package com.arzhiva.presentation.home

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasScrollToKeyAction
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToKey
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.dp
import androidx.paging.PagingData
import org.junit.rules.RuleChain
import org.junit.rules.TestWatcher
import org.junit.runner.Description
import com.arzhiva.core.common.AppResult
import com.arzhiva.core.dispatchers.DispatcherProvider
import com.arzhiva.core.network.NetworkMonitor
import com.arzhiva.core.network.NetworkStatus
import com.arzhiva.core.power.PowerMonitor
import com.arzhiva.core.publish.PublishScheduler
import com.arzhiva.core.security.AppLockManager
import com.arzhiva.core.telegram.TelegramAuthState
import com.arzhiva.core.telegram.TelegramConnectionState
import com.arzhiva.domain.model.BackupHold
import com.arzhiva.domain.model.DriveChannel
import com.arzhiva.domain.model.DriveFile
import com.arzhiva.domain.model.DriveFolder
import com.arzhiva.domain.model.DriveMetrics
import com.arzhiva.domain.model.FileQuerySpec
import com.arzhiva.domain.model.PendingPublishSummary
import com.arzhiva.domain.model.StorageSlice
import com.arzhiva.domain.model.TransferSection
import com.arzhiva.domain.model.TransferTask
import com.arzhiva.domain.model.UserPreferences
import com.arzhiva.domain.repository.BackupRepository
import com.arzhiva.domain.repository.ChannelRepository
import com.arzhiva.domain.repository.FileRepository
import com.arzhiva.domain.repository.SettingsRepository
import com.arzhiva.domain.repository.StorageSourceRepository
import com.arzhiva.domain.repository.SyncRepository
import com.arzhiva.domain.repository.TagRepository
import com.arzhiva.domain.repository.TelegramAuthRepository
import com.arzhiva.domain.repository.TransferRepository
import com.arzhiva.domain.repository.UnifiedSearchHit
import com.arzhiva.domain.repository.UnifiedSearchRepository
import com.arzhiva.domain.storage.FileTag
import com.arzhiva.domain.storage.StorageProviderType
import com.arzhiva.domain.storage.StorageSource
import com.arzhiva.domain.usecase.MakeAvailableOfflineUseCase
import com.arzhiva.domain.usecase.ObserveStorageInsightsUseCase
import com.arzhiva.domain.webdav.LocalWebDavController
import com.arzhiva.domain.webdav.LocalWebDavState
import com.arzhiva.presentation.channels.ChannelsScreen
import com.arzhiva.presentation.channels.ChannelsViewModel
import com.arzhiva.presentation.search.SearchScreen
import com.arzhiva.presentation.search.SearchViewModel
import com.arzhiva.presentation.components.menu.DriveAvatarSwitcher
import com.arzhiva.presentation.components.status.LocalCompactLayout
import com.arzhiva.presentation.designsystem.ArzhivaAmbientCanvas
import com.arzhiva.presentation.navigation.LocalBottomBarHeight
import com.arzhiva.presentation.navigation.LocalBottomBarInset
import com.arzhiva.presentation.permissions.AppPermission
import com.arzhiva.presentation.permissions.PermissionChecker
import com.arzhiva.presentation.platform.picker.FilePicker
import com.arzhiva.presentation.platform.picker.FolderPicker
import com.arzhiva.presentation.platform.picker.ImagePicker
import com.arzhiva.presentation.platform.picker.LocalFilePicker
import com.arzhiva.presentation.platform.picker.LocalFolderPicker
import com.arzhiva.presentation.platform.picker.LocalImagePicker
import com.arzhiva.presentation.platform.picker.LocalMultiFilePicker
import com.arzhiva.presentation.platform.picker.MultiFilePicker
import com.arzhiva.presentation.platform.picker.PickResult
import com.arzhiva.presentation.platform.qr.LocalQrScanner
import com.arzhiva.presentation.platform.qr.QrScanResult
import com.arzhiva.presentation.platform.qr.QrScanner
import com.arzhiva.presentation.platform.system.DeleteConsentLauncher
import com.arzhiva.presentation.platform.system.DeviceOwnerGate
import com.arzhiva.presentation.platform.system.FileRevealer
import com.arzhiva.presentation.platform.system.FileSharer
import com.arzhiva.presentation.platform.system.LocalAppIcon
import com.arzhiva.presentation.platform.system.LocalAppVersion
import com.arzhiva.presentation.platform.system.LocalDeleteConsentLauncher
import com.arzhiva.presentation.platform.system.LocalDeviceOwnerGate
import com.arzhiva.presentation.platform.system.LocalDownloadLocationConfigurable
import com.arzhiva.presentation.platform.system.LocalFileRevealer
import com.arzhiva.presentation.platform.system.LocalFileSharer
import com.arzhiva.presentation.platform.system.LocalPermissionRequester
import com.arzhiva.presentation.platform.system.LocalPlatformCapabilities
import com.arzhiva.presentation.platform.system.LocalStandardFolders
import com.arzhiva.presentation.platform.system.LocalSystemScreens
import com.arzhiva.presentation.platform.system.LocalTelegramLinkOpener
import com.arzhiva.presentation.platform.system.LocalUrlOpener
import com.arzhiva.presentation.platform.system.PermissionRequester
import com.arzhiva.presentation.platform.system.PlatformCapabilities
import com.arzhiva.presentation.platform.system.SystemScreens
import com.arzhiva.presentation.platform.system.TelegramLinkOpener
import com.arzhiva.presentation.platform.system.UrlOpener
import com.arzhiva.presentation.theme.ArzhivaTheme
import com.arzhiva.testing.unused
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalTestApi::class, ExperimentalCoroutinesApi::class)
class HomeTopLeftAndChannelsUiTest {

    private val testDispatcher = UnconfinedTestDispatcher()
    private val composeRule = createComposeRule()

    @get:Rule
    val ruleChain: RuleChain = RuleChain
        .outerRule(
            object : TestWatcher() {
                override fun starting(description: Description) {
                    Dispatchers.setMain(testDispatcher)
                }

                override fun finished(description: Description) {
                    Dispatchers.resetMain()
                }
            }
        )
        .around(composeRule)

    @Test
    fun `clicking top-left Home brand mark in local mode opens Clouds & Drives`() {
        val homeVm = buildHomeVm()
        var openedChannels = 0

        composeRule.setContent {
            ProvideUiTestEnvironment {
                HomeScreen(
                    onOpenFile = { _, _ -> },
                    onOpenFolder = {},
                    onOpenMyData = {},
                    onOpenTransfers = {},
                    onOpenChannels = { openedChannels++ },
                    onOpenBackupSettings = {},
                    onOpenSecuritySettings = {},
                    viewModel = homeVm
                )
            }
        }

        composeRule.onNodeWithContentDescription("Switch drive").performClick()
        assertEquals(1, openedChannels)
    }

    @Test
    fun `Home top bar shows Support icon and explicit Clouds button, and unlocks Supporter badge`() {
        val homeVm = buildHomeVm(hasSupportedDevelopment = false)
        var openedChannels = 0

        composeRule.setContent {
            ProvideUiTestEnvironment {
                HomeScreen(
                    onOpenFile = { _, _ -> },
                    onOpenFolder = {},
                    onOpenMyData = {},
                    onOpenTransfers = {},
                    onOpenChannels = { openedChannels++ },
                    onOpenBackupSettings = {},
                    onOpenSecuritySettings = {},
                    viewModel = homeVm
                )
            }
        }

        testDispatcher.scheduler.advanceTimeBy(200L)
        testDispatcher.scheduler.runCurrent()
        composeRule.waitForIdle()

        composeRule.onNodeWithContentDescription("Support ARZHIVA").assertExists()
        composeRule.onNodeWithContentDescription("Clouds & Drives").performClick()
        assertEquals(1, openedChannels)

        homeVm.markSupportedDevelopment()
        testDispatcher.scheduler.advanceTimeBy(200L)
        testDispatcher.scheduler.runCurrent()
        composeRule.waitForIdle()
        composeRule.onNodeWithContentDescription("Supporter ✨").assertExists()
    }

    @Test
    fun `Home renders live Google Drive cloud quota equally alongside other clouds`() {
        val gdrive = StorageSource(
            id = "gdrive:1",
            type = StorageProviderType.GOOGLE_DRIVE,
            displayName = "My Google Drive",
            isEnabled = true
        )
        val homeVm = buildHomeVm(
            customSources = listOf(
                StorageSource(
                    id = "local:device",
                    type = StorageProviderType.LOCAL,
                    displayName = "This Device",
                    rootPath = "/home/user",
                    isEnabled = true,
                    isDefault = true
                ),
                gdrive
            ),
            quotas = mapOf("gdrive:1" to (14L * 1024 * 1024 * 1024 to 15L * 1024 * 1024 * 1024))
        )

        composeRule.setContent {
            ProvideUiTestEnvironment {
                HomeScreen(
                    onOpenFile = { _, _ -> },
                    onOpenFolder = {},
                    onOpenMyData = {},
                    onOpenTransfers = {},
                    onOpenChannels = {},
                    onOpenBackupSettings = {},
                    onOpenSecuritySettings = {},
                    viewModel = homeVm
                )
            }
        }

        testDispatcher.scheduler.advanceTimeBy(500L)
        testDispatcher.scheduler.runCurrent()
        composeRule.waitForIdle()

        composeRule.onAllNodesWithText("My Google Drive").fetchSemanticsNodes().isNotEmpty().let {
            assertEquals(true, it)
        }
        assertEquals(1L * 1024 * 1024 * 1024, homeVm.uiState.value.cloudQuotas["gdrive:1"]?.usedBytes)
        assertEquals(15L * 1024 * 1024 * 1024, homeVm.uiState.value.cloudQuotas["gdrive:1"]?.totalBytes)
    }

    @Test
    fun `backup paused banner stays hidden when auto backup is disabled by default`() {
        val homeVm = buildHomeVm(
            missingCriticalPermissions = listOf(AppPermission.MEDIA_IMAGES, AppPermission.ALL_FILES)
        )

        composeRule.setContent {
            ProvideUiTestEnvironment(requiresPermissions = true) {
                HomeScreen(
                    onOpenFile = { _, _ -> },
                    onOpenFolder = {},
                    onOpenMyData = {},
                    onOpenTransfers = {},
                    onOpenChannels = {},
                    onOpenBackupSettings = {},
                    onOpenSecuritySettings = {},
                    viewModel = homeVm
                )
            }
        }

        testDispatcher.scheduler.advanceTimeBy(200L)
        testDispatcher.scheduler.runCurrent()
        composeRule.waitForIdle()
        assertEquals(emptyList<AppPermission>(), homeVm.uiState.value.missingPermissions)
        assertEquals(null, homeVm.uiState.value.backupHold)
        composeRule.onAllNodesWithText("Backup is paused").assertCountEquals(0)
    }

    @Test
    fun `clicking DriveAvatarSwitcher invokes onClick even when vertical cycling is enabled`() {
        val channel = DriveChannel(
            chatId = 100L,
            title = "Primary Vault",
            fileCount = 3,
            remoteFileCount = 3,
            storedBytes = 1024L,
            backupFolders = emptySet(),
            photoPath = null,
            isActive = true,
            isIndexed = true,
            lastOpenedAt = 1L
        )
        var clicked = 0

        composeRule.setContent {
            ProvideUiTestEnvironment {
                DriveAvatarSwitcher(
                    channel = channel,
                    canCycle = true,
                    onCycle = {},
                    onClick = { clicked++ },
                    contentDescription = "Switch drive"
                )
            }
        }

        composeRule.onNodeWithContentDescription("Switch drive").performClick()
        assertEquals(1, clicked)
    }

    @Test
    fun `ChannelsScreen separates Telegram vaults without duplicates and opens active vault on tap`() {
        val channelsVm = buildChannelsVm()
        val openedSources = mutableListOf<String>()

        composeRule.setContent {
            ProvideUiTestEnvironment {
                ChannelsScreen(
                    onBack = {},
                    onOpenSource = { openedSources += it },
                    viewModel = channelsVm
                )
            }
        }

        // Duplicate `tg:100` StorageSource must not be rendered twice alongside Telegram channel "Main Vault".
        composeRule.onAllNodesWithText("Main Vault").assertCountEquals(1)
        composeRule.onNodeWithText("Cloudflare R2").assertExists()
        composeRule.onNodeWithText("Connect a New Cloud").assertExists()
        composeRule.onNodeWithText("Local WebDAV Drive").assertDoesNotExist()
        composeRule.onNodeWithText("Share via Browser & WebDAV").assertDoesNotExist()

        composeRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("This Device"))
        composeRule.onNodeWithText("This Device").assertExists()
        composeRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Storage Health"))
        composeRule.onNodeWithText("Storage Health").assertExists()

        composeRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Main Vault"))
        composeRule.onNodeWithText("Main Vault").performClick()
        assertEquals(listOf("tg:100"), openedSources)
    }

    @Test
    fun `ChannelsScreen omits redundant WebDAV bridge card moved to Send`() {
        val channelsVm = buildChannelsVm()

        composeRule.setContent {
            ProvideUiTestEnvironment(requiresPermissions = true) {
                ChannelsScreen(
                    onBack = {},
                    viewModel = channelsVm
                )
            }
        }

        composeRule.onNodeWithText("Phone Files App & External WebDAV").assertDoesNotExist()
        composeRule.onNodeWithText("Open System Files App").assertDoesNotExist()
        composeRule.onNodeWithText("Local WebDAV Drive").assertDoesNotExist()
    }

    @Test
    fun `SearchScreen renders source filter chip row exactly once before searching`() {
        val fileRepo = StubFileRepository()
        val transferRepo = StubTransferRepository()
        val searchRepo = object : UnifiedSearchRepository by unused() {
            override suspend fun search(
                query: String,
                sourceIdFilter: String?,
                tagIdFilter: String?,
                limit: Int
            ): List<UnifiedSearchHit> = emptyList()
        }
        val tagRepo = object : TagRepository by unused() {
            override fun observeAllTags(): Flow<List<FileTag>> = flowOf(emptyList())
        }
        val searchVm = SearchViewModel(
            fileRepository = fileRepo,
            trashRepository = unused(),
            transferRepository = transferRepo,
            makeAvailableOffline = MakeAvailableOfflineUseCase(fileRepo, transferRepo),
            unifiedSearchRepository = searchRepo,
            tagRepository = tagRepo,
            storageSourceRepository = StubStorageSourceRepository()
        )

        composeRule.setContent {
            ProvideUiTestEnvironment {
                SearchScreen(
                    onBack = {},
                    onOpenFile = { _, _ -> },
                    onOpenFolder = { _, _ -> },
                    viewModel = searchVm
                )
            }
        }

        testDispatcher.scheduler.advanceTimeBy(400L)
        testDispatcher.scheduler.runCurrent()
        composeRule.waitForIdle()
        composeRule.onAllNodesWithText("All Sources").assertCountEquals(1)
        composeRule.onAllNodesWithText("This Device").assertCountEquals(1)
    }

    @Composable
    private fun ProvideUiTestEnvironment(
        requiresPermissions: Boolean = false,
        onOpenSystemFilesApp: () -> Boolean = { false },
        content: @Composable () -> Unit
    ) {
        val caps = object : PlatformCapabilities {
            override val supportsAutoBackup = true
            override val supportsBackupConditions = requiresPermissions
            override val supportsStartWithComputer = !requiresPermissions
            override val requiresPermissions = requiresPermissions
            override val supportsPullToRefresh = false
            override val supportsAppLock = false
            override val supportsScreenCaptureBlocking = false
            override val supportsDynamicColor = false
            override val usesPointerSelection = !requiresPermissions
            override val usesRemoteControl = false
        }
        CompositionLocalProvider(
            LocalPlatformCapabilities provides caps,
            LocalCompactLayout provides false,
            LocalBottomBarHeight provides 0.dp,
            LocalBottomBarInset provides 0.dp,
            LocalAppVersion provides "1.0.0",
            LocalDownloadLocationConfigurable provides true,
            LocalAppIcon provides {},
            LocalStandardFolders provides emptyList(),
            LocalUrlOpener provides UrlOpener {},
            LocalTelegramLinkOpener provides object : TelegramLinkOpener {
                override val canOpenTelegram = false
                override fun open(link: String) = false
            },
            LocalFolderPicker provides FolderPicker { it(PickResult.Canceled) },
            LocalFilePicker provides FilePicker { it(PickResult.Canceled) },
            LocalImagePicker provides ImagePicker { it(PickResult.Canceled) },
            LocalMultiFilePicker provides MultiFilePicker { it(emptyList()) },
            LocalFileSharer provides FileSharer { _, _, _ -> },
            LocalQrScanner provides object : QrScanner {
                override val supportsCameraScan = false
                override fun scan(onResult: (QrScanResult) -> Unit) = onResult(QrScanResult.Canceled)
            },
            LocalDeleteConsentLauncher provides DeleteConsentLauncher { _, cb -> cb(true) },
            LocalPermissionRequester provides PermissionRequester { _, cb -> cb() },
            LocalSystemScreens provides object : SystemScreens {
                override fun openAppSettings() = Unit
                override fun openAllFilesAccess() = Unit
                override fun openBatteryOptimization() = Unit
                override fun openSystemFilesApp() = onOpenSystemFilesApp()
            },
            LocalDeviceOwnerGate provides DeviceOwnerGate { _, _, _, cb -> cb() },
            LocalFileRevealer provides FileRevealer { false }
        ) {
            ArzhivaTheme(darkTheme = true) {
                ArzhivaAmbientCanvas(modifier = Modifier.fillMaxSize()) {
                    content()
                }
            }
        }
    }

    private fun buildHomeVm(
        missingCriticalPermissions: List<AppPermission> = emptyList(),
        hasSupportedDevelopment: Boolean = false,
        customSources: List<StorageSource>? = null,
        quotas: Map<String, Pair<Long, Long>> = emptyMap()
    ): HomeViewModel {
        val fileRepo = StubFileRepository()
        val transferRepo = StubTransferRepository()
        val settings = StubSettingsRepository(
            UserPreferences(storageChatId = null, hasSupportedDevelopment = hasSupportedDevelopment)
        )
        val chRepo = object : ChannelRepository by unused() {
            override fun observeChannels() = flowOf(emptyList<DriveChannel>())
            override fun observeActiveChannel() = flowOf<DriveChannel?>(null)
            override fun observeActiveChannelId() = flowOf<Long?>(null)
        }
        val sourceRepo = StubStorageSourceRepository(customSources = customSources, quotas = quotas)
        val dispatchers = object : DispatcherProvider {
            override val io = testDispatcher
            override val default = testDispatcher
            override val main = testDispatcher
        }
        return HomeViewModel(
            fileRepository = fileRepo,
            transferRepository = transferRepo,
            backupRepository = object : BackupRepository by unused() {
                override fun observeActiveSession() = flowOf(null)
                override fun observeLastBackupAt() = flowOf<Long?>(null)
            },
            syncRepository = object : SyncRepository by unused() {
                override val syncing = MutableStateFlow(false)
                override val indexedSoFar = MutableStateFlow(0)
                override val lockedFileCounts = flowOf(emptyMap<Long, Int>())
            },
            telegramAuthRepository = object : TelegramAuthRepository by unused() {
                override val authState = MutableStateFlow<TelegramAuthState>(TelegramAuthState.Initializing)
                override val connectionState = MutableStateFlow(TelegramConnectionState.CONNECTING)
                override fun hasEnvCredentials() = false
            },
            networkMonitor = object : NetworkMonitor {
                override val status = MutableStateFlow(NetworkStatus.UNMETERED)
                override fun currentStatus() = NetworkStatus.UNMETERED
            },
            permissionChecker = object : PermissionChecker by unused() {
                override fun missingCritical() = missingCriticalPermissions
            },
            appLockManager = AppLockManager(settings),
            settingsRepository = settings,
            channelRepository = chRepo,
            powerMonitor = object : PowerMonitor {
                override val charging = MutableStateFlow(true)
                override fun isCharging() = true
            },
            publishScheduler = object : PublishScheduler {
                override fun kick() = Unit
            },
            fileImporter = unused(),
            trashRepository = unused(),
            observeStorageInsights = ObserveStorageInsightsUseCase(fileRepo),
            dispatchers = dispatchers,
            storageSourceRepository = sourceRepo
        )
    }

    private fun buildChannelsVm(): ChannelsViewModel {
        val channel = DriveChannel(
            chatId = 100L,
            title = "Main Vault",
            fileCount = 8,
            remoteFileCount = 8,
            storedBytes = 2_048L,
            backupFolders = emptySet(),
            photoPath = null,
            isActive = true,
            isIndexed = true,
            lastOpenedAt = 1L
        )
        val chRepo = object : ChannelRepository by unused() {
            override fun observeChannels() = flowOf(listOf(channel))
            override suspend fun pruneDeleted() = AppResult.Success(0)
            override suspend fun refresh() = AppResult.Success(listOf(channel))
        }
        val webDav = object : LocalWebDavController {
            private val _state = MutableStateFlow(LocalWebDavState(supported = true, running = false, port = 8551))
            override val state: StateFlow<LocalWebDavState> = _state.asStateFlow()
            override fun start(port: Int) = true
            override fun stop() = Unit
            override fun regenerateToken(): String? = null
        }
        return ChannelsViewModel(
            channelRepository = chRepo,
            observeStorageInsights = ObserveStorageInsightsUseCase(StubFileRepository()),
            localWebDavController = webDav,
            storageSourceRepository = StubStorageSourceRepository()
        )
    }

    private class StubSettingsRepository(
        initial: UserPreferences = UserPreferences(storageChatId = null)
    ) : SettingsRepository {
        private val state = MutableStateFlow(initial)
        override val preferences: Flow<UserPreferences> = state.asStateFlow()
        override suspend fun update(transform: (UserPreferences) -> UserPreferences) {
            state.update(transform)
        }
        override suspend fun getTelegramCredentials() = null
        override suspend fun setTelegramCredentials(credentials: com.arzhiva.core.telegram.TelegramCredentials) = Unit
        override suspend fun hasStoredTelegramCredentials() = false
        override suspend fun clearTelegramCredentials() = Unit
    }

    private class StubTransferRepository : TransferRepository by unused() {
        override fun observeSection(section: TransferSection, limit: Int): Flow<List<TransferTask>> = flowOf(emptyList())
        override fun observeSectionCount(section: TransferSection): Flow<Int> = flowOf(0)
        override fun observeActiveCount(): Flow<Int> = flowOf(0)
    }

    private class StubFileRepository : FileRepository by unused() {
        override fun pagedFiles(spec: FileQuerySpec): Flow<PagingData<DriveFile>> = flowOf(PagingData.empty())
        override fun observeDriveMetrics(): Flow<DriveMetrics> = flowOf(DriveMetrics())
        override fun observeStorageByCategory(): Flow<List<StorageSlice>> = flowOf(emptyList())
        override fun observeRecent(limit: Int): Flow<List<DriveFile>> = flowOf(emptyList())
        override fun observeFavoriteFolders(): Flow<List<DriveFolder>> = flowOf(emptyList())
        override fun observeActiveFilesForInsights(): Flow<List<DriveFile>> = flowOf(emptyList())
        override fun observePendingPublishSummary(): Flow<PendingPublishSummary> = flowOf(PendingPublishSummary())
        override fun observeReclaimableBytes(): Flow<Long> = flowOf(0L)
    }

    private class StubStorageSourceRepository(
        customSources: List<StorageSource>? = null,
        private val quotas: Map<String, Pair<Long, Long>> = emptyMap()
    ) : StorageSourceRepository by unused() {
        private val items = customSources ?: listOf(
            StorageSource(
                id = "local:device",
                type = StorageProviderType.LOCAL,
                displayName = "This Device",
                rootPath = "/home/user",
                isEnabled = true,
                isDefault = true
            ),
            StorageSource(
                id = "tg:100",
                type = StorageProviderType.TELEGRAM,
                displayName = "Main Vault",
                legacyChatId = 100L,
                isEnabled = true
            ),
            StorageSource(
                id = "s3:r2",
                type = StorageProviderType.S3,
                displayName = "Cloudflare R2",
                endpoint = "https://r2.example.com",
                isEnabled = true
            )
        )
        override fun observeSources() = flowOf(items)
        override fun observeEnabledSources() = flowOf(items)
        override suspend fun getSources() = items
        override suspend fun ensureLocalSource() = items.first()
        override suspend fun freeAndTotalBytes(sourceId: String, path: String?): Pair<Long, Long>? =
            quotas[sourceId]
    }
}
