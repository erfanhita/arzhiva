package com.drdisagree.teledrive.presentation.home

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.paging.PagingData
import org.junit.rules.RuleChain
import org.junit.rules.TestWatcher
import org.junit.runner.Description
import com.drdisagree.teledrive.core.common.AppResult
import com.drdisagree.teledrive.core.dispatchers.DispatcherProvider
import com.drdisagree.teledrive.core.network.NetworkMonitor
import com.drdisagree.teledrive.core.network.NetworkStatus
import com.drdisagree.teledrive.core.power.PowerMonitor
import com.drdisagree.teledrive.core.publish.PublishScheduler
import com.drdisagree.teledrive.core.security.AppLockManager
import com.drdisagree.teledrive.core.telegram.TelegramAuthState
import com.drdisagree.teledrive.core.telegram.TelegramConnectionState
import com.drdisagree.teledrive.domain.model.BackupHold
import com.drdisagree.teledrive.domain.model.DriveChannel
import com.drdisagree.teledrive.domain.model.DriveFile
import com.drdisagree.teledrive.domain.model.DriveFolder
import com.drdisagree.teledrive.domain.model.DriveMetrics
import com.drdisagree.teledrive.domain.model.FileQuerySpec
import com.drdisagree.teledrive.domain.model.PendingPublishSummary
import com.drdisagree.teledrive.domain.model.StorageSlice
import com.drdisagree.teledrive.domain.model.TransferSection
import com.drdisagree.teledrive.domain.model.TransferTask
import com.drdisagree.teledrive.domain.model.UserPreferences
import com.drdisagree.teledrive.domain.repository.BackupRepository
import com.drdisagree.teledrive.domain.repository.ChannelRepository
import com.drdisagree.teledrive.domain.repository.FileRepository
import com.drdisagree.teledrive.domain.repository.SettingsRepository
import com.drdisagree.teledrive.domain.repository.StorageSourceRepository
import com.drdisagree.teledrive.domain.repository.SyncRepository
import com.drdisagree.teledrive.domain.repository.TagRepository
import com.drdisagree.teledrive.domain.repository.TelegramAuthRepository
import com.drdisagree.teledrive.domain.repository.TransferRepository
import com.drdisagree.teledrive.domain.repository.UnifiedSearchHit
import com.drdisagree.teledrive.domain.repository.UnifiedSearchRepository
import com.drdisagree.teledrive.domain.storage.FileTag
import com.drdisagree.teledrive.domain.storage.StorageProviderType
import com.drdisagree.teledrive.domain.storage.StorageSource
import com.drdisagree.teledrive.domain.usecase.MakeAvailableOfflineUseCase
import com.drdisagree.teledrive.domain.usecase.ObserveStorageInsightsUseCase
import com.drdisagree.teledrive.domain.webdav.LocalWebDavController
import com.drdisagree.teledrive.domain.webdav.LocalWebDavState
import com.drdisagree.teledrive.presentation.channels.ChannelsScreen
import com.drdisagree.teledrive.presentation.channels.ChannelsViewModel
import com.drdisagree.teledrive.presentation.search.SearchScreen
import com.drdisagree.teledrive.presentation.search.SearchViewModel
import com.drdisagree.teledrive.presentation.components.menu.DriveAvatarSwitcher
import com.drdisagree.teledrive.presentation.components.status.LocalCompactLayout
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaAmbientCanvas
import com.drdisagree.teledrive.presentation.navigation.LocalBottomBarHeight
import com.drdisagree.teledrive.presentation.navigation.LocalBottomBarInset
import com.drdisagree.teledrive.presentation.permissions.AppPermission
import com.drdisagree.teledrive.presentation.permissions.PermissionChecker
import com.drdisagree.teledrive.presentation.platform.picker.FilePicker
import com.drdisagree.teledrive.presentation.platform.picker.FolderPicker
import com.drdisagree.teledrive.presentation.platform.picker.ImagePicker
import com.drdisagree.teledrive.presentation.platform.picker.LocalFilePicker
import com.drdisagree.teledrive.presentation.platform.picker.LocalFolderPicker
import com.drdisagree.teledrive.presentation.platform.picker.LocalImagePicker
import com.drdisagree.teledrive.presentation.platform.picker.LocalMultiFilePicker
import com.drdisagree.teledrive.presentation.platform.picker.MultiFilePicker
import com.drdisagree.teledrive.presentation.platform.picker.PickResult
import com.drdisagree.teledrive.presentation.platform.qr.LocalQrScanner
import com.drdisagree.teledrive.presentation.platform.qr.QrScanResult
import com.drdisagree.teledrive.presentation.platform.qr.QrScanner
import com.drdisagree.teledrive.presentation.platform.system.DeleteConsentLauncher
import com.drdisagree.teledrive.presentation.platform.system.DeviceOwnerGate
import com.drdisagree.teledrive.presentation.platform.system.FileRevealer
import com.drdisagree.teledrive.presentation.platform.system.FileSharer
import com.drdisagree.teledrive.presentation.platform.system.LocalAppIcon
import com.drdisagree.teledrive.presentation.platform.system.LocalAppVersion
import com.drdisagree.teledrive.presentation.platform.system.LocalDeleteConsentLauncher
import com.drdisagree.teledrive.presentation.platform.system.LocalDeviceOwnerGate
import com.drdisagree.teledrive.presentation.platform.system.LocalDownloadLocationConfigurable
import com.drdisagree.teledrive.presentation.platform.system.LocalFileRevealer
import com.drdisagree.teledrive.presentation.platform.system.LocalFileSharer
import com.drdisagree.teledrive.presentation.platform.system.LocalPermissionRequester
import com.drdisagree.teledrive.presentation.platform.system.LocalPlatformCapabilities
import com.drdisagree.teledrive.presentation.platform.system.LocalStandardFolders
import com.drdisagree.teledrive.presentation.platform.system.LocalSystemScreens
import com.drdisagree.teledrive.presentation.platform.system.LocalTelegramLinkOpener
import com.drdisagree.teledrive.presentation.platform.system.LocalUrlOpener
import com.drdisagree.teledrive.presentation.platform.system.PermissionRequester
import com.drdisagree.teledrive.presentation.platform.system.PlatformCapabilities
import com.drdisagree.teledrive.presentation.platform.system.SystemScreens
import com.drdisagree.teledrive.presentation.platform.system.TelegramLinkOpener
import com.drdisagree.teledrive.presentation.platform.system.UrlOpener
import com.drdisagree.teledrive.presentation.theme.ArzhivaTheme
import com.drdisagree.teledrive.testing.unused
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
        composeRule.onNodeWithText("This Device").assertExists()
        composeRule.onNodeWithText("Cloudflare R2").assertExists()
        composeRule.onNodeWithText("Storage Health").assertExists()
        composeRule.onNodeWithText("Local WebDAV Server").assertExists()

        composeRule.onNodeWithText("Main Vault").performClick()
        assertEquals(listOf("tg:100"), openedSources)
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
    private fun ProvideUiTestEnvironment(content: @Composable () -> Unit) {
        val caps = object : PlatformCapabilities {
            override val supportsAutoBackup = true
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

    private fun buildHomeVm(): HomeViewModel {
        val fileRepo = StubFileRepository()
        val transferRepo = StubTransferRepository()
        val settings = StubSettingsRepository()
        val chRepo = object : ChannelRepository by unused() {
            override fun observeChannels() = flowOf(emptyList<DriveChannel>())
            override fun observeActiveChannel() = flowOf<DriveChannel?>(null)
            override fun observeActiveChannelId() = flowOf<Long?>(null)
        }
        val sourceRepo = StubStorageSourceRepository()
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
                override fun missingCritical() = emptyList<AppPermission>()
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

    private class StubSettingsRepository : SettingsRepository {
        private val state = MutableStateFlow(UserPreferences(storageChatId = null))
        override val preferences: Flow<UserPreferences> = state.asStateFlow()
        override suspend fun update(transform: (UserPreferences) -> UserPreferences) {
            state.update(transform)
        }
        override suspend fun getTelegramCredentials() = null
        override suspend fun setTelegramCredentials(credentials: com.drdisagree.teledrive.core.telegram.TelegramCredentials) = Unit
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

    private class StubStorageSourceRepository : StorageSourceRepository by unused() {
        private val items = listOf(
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
    }
}
