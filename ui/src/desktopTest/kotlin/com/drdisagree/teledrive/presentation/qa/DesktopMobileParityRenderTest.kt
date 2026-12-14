package com.drdisagree.teledrive.presentation.qa

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.lifecycle.SavedStateHandle
import androidx.paging.PagingData
import com.drdisagree.teledrive.core.common.AppResult
import com.drdisagree.teledrive.core.dispatchers.DispatcherProvider
import com.drdisagree.teledrive.core.files.FileImporter
import com.drdisagree.teledrive.core.files.PendingShare
import com.drdisagree.teledrive.core.network.NetworkMonitor
import com.drdisagree.teledrive.core.network.NetworkStatus
import com.drdisagree.teledrive.core.power.PowerMonitor
import com.drdisagree.teledrive.core.publish.PublishScheduler
import com.drdisagree.teledrive.core.security.AppLockManager
import com.drdisagree.teledrive.domain.localsend.LocalSendDeviceType
import com.drdisagree.teledrive.domain.localsend.LocalSendPeer
import com.drdisagree.teledrive.domain.localsend.LocalSendRepository
import com.drdisagree.teledrive.domain.localsend.LocalSendState
import com.drdisagree.teledrive.domain.model.BackupState
import com.drdisagree.teledrive.domain.model.DriveChannel
import com.drdisagree.teledrive.domain.model.DriveFile
import com.drdisagree.teledrive.domain.model.DriveFolder
import com.drdisagree.teledrive.domain.model.DriveMetrics
import com.drdisagree.teledrive.domain.model.FileCategory
import com.drdisagree.teledrive.domain.model.FileQuerySpec
import com.drdisagree.teledrive.domain.model.FileSortField
import com.drdisagree.teledrive.domain.model.GalleryDay
import com.drdisagree.teledrive.domain.model.GalleryEntry
import com.drdisagree.teledrive.domain.model.MediaAlbum
import com.drdisagree.teledrive.domain.model.PendingPublishSummary
import com.drdisagree.teledrive.domain.model.SortDirection
import com.drdisagree.teledrive.domain.model.StorageSlice
import com.drdisagree.teledrive.domain.model.TransferSection
import com.drdisagree.teledrive.domain.model.TransferTask
import com.drdisagree.teledrive.domain.model.UserPreferences
import com.drdisagree.teledrive.core.telegram.TelegramConnectionState
import com.drdisagree.teledrive.domain.repository.BackupRepository
import com.drdisagree.teledrive.domain.repository.ChannelRepository
import com.drdisagree.teledrive.domain.repository.FileRepository
import com.drdisagree.teledrive.domain.repository.SettingsRepository
import com.drdisagree.teledrive.domain.repository.StorageSourceRepository
import com.drdisagree.teledrive.domain.repository.SyncRepository
import com.drdisagree.teledrive.domain.repository.TagRepository
import com.drdisagree.teledrive.domain.repository.TelegramAuthRepository
import com.drdisagree.teledrive.domain.repository.TransferRepository
import com.drdisagree.teledrive.domain.repository.TrashRepository
import com.drdisagree.teledrive.domain.repository.UnifiedSearchHit
import com.drdisagree.teledrive.domain.repository.UnifiedSearchRepository
import com.drdisagree.teledrive.domain.storage.DeviceFileCategory
import com.drdisagree.teledrive.domain.storage.FileTag
import com.drdisagree.teledrive.domain.storage.StorageEntry
import com.drdisagree.teledrive.domain.storage.StorageProviderType
import com.drdisagree.teledrive.domain.storage.StorageSource
import com.drdisagree.teledrive.core.telegram.TelegramAuthState
import com.drdisagree.teledrive.domain.usecase.MakeAvailableOfflineUseCase
import com.drdisagree.teledrive.domain.usecase.ObserveStorageInsightsUseCase
import com.drdisagree.teledrive.domain.webdav.LocalWebDavController
import com.drdisagree.teledrive.domain.webdav.LocalWebDavState
import com.drdisagree.teledrive.presentation.channels.ChannelsScreen
import com.drdisagree.teledrive.presentation.channels.ChannelsViewModel
import com.drdisagree.teledrive.presentation.components.status.LocalCompactLayout
import com.drdisagree.teledrive.presentation.components.collection.responsiveGridColumns
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaAmbientCanvas
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaGlassDialog
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaPrimaryButton
import com.drdisagree.teledrive.presentation.files.FileClipboard
import com.drdisagree.teledrive.presentation.files.FilesScreen
import com.drdisagree.teledrive.presentation.files.FilesViewModel
import com.drdisagree.teledrive.presentation.files.MultiSourceBrowserState
import com.drdisagree.teledrive.presentation.files.MultiSourceFilesBrowser
import com.drdisagree.teledrive.presentation.home.HomeScreen
import com.drdisagree.teledrive.presentation.home.HomeViewModel
import com.drdisagree.teledrive.presentation.navigation.BottomBarHeight
import com.drdisagree.teledrive.presentation.navigation.LocalBottomBarHeight
import com.drdisagree.teledrive.presentation.navigation.LocalBottomBarInset
import com.drdisagree.teledrive.presentation.nearby.NearbyScreen
import com.drdisagree.teledrive.presentation.nearby.NearbyViewModel
import com.drdisagree.teledrive.presentation.onboarding.OnboardingScreen
import com.drdisagree.teledrive.presentation.onboarding.OnboardingViewModel
import com.drdisagree.teledrive.presentation.permissions.AppPermission
import com.drdisagree.teledrive.presentation.permissions.PermissionChecker
import com.drdisagree.teledrive.presentation.search.SearchScreen
import com.drdisagree.teledrive.presentation.search.SearchViewModel
import com.drdisagree.teledrive.presentation.platform.system.StandardFolderPaths
import com.drdisagree.teledrive.presentation.platform.system.DeleteConsentLauncher
import com.drdisagree.teledrive.presentation.platform.system.DeviceOwnerGate
import com.drdisagree.teledrive.presentation.platform.picker.FilePicker
import com.drdisagree.teledrive.presentation.platform.system.FileRevealer
import com.drdisagree.teledrive.presentation.platform.system.FileSharer
import com.drdisagree.teledrive.presentation.platform.picker.FolderPicker
import com.drdisagree.teledrive.presentation.platform.picker.ImagePicker
import com.drdisagree.teledrive.presentation.platform.system.LocalAppIcon
import com.drdisagree.teledrive.presentation.platform.system.LocalAppVersion
import com.drdisagree.teledrive.presentation.platform.system.LocalDeleteConsentLauncher
import com.drdisagree.teledrive.presentation.platform.system.LocalDeviceOwnerGate
import com.drdisagree.teledrive.presentation.platform.system.LocalDownloadLocationConfigurable
import com.drdisagree.teledrive.presentation.platform.picker.LocalFilePicker
import com.drdisagree.teledrive.presentation.platform.system.LocalFileRevealer
import com.drdisagree.teledrive.presentation.platform.system.LocalFileSharer
import com.drdisagree.teledrive.presentation.platform.picker.LocalFolderPicker
import com.drdisagree.teledrive.presentation.platform.picker.LocalImagePicker
import com.drdisagree.teledrive.presentation.platform.picker.LocalMultiFilePicker
import com.drdisagree.teledrive.presentation.platform.system.LocalPermissionRequester
import com.drdisagree.teledrive.presentation.platform.system.LocalPlatformCapabilities
import com.drdisagree.teledrive.presentation.platform.qr.LocalQrScanner
import com.drdisagree.teledrive.presentation.platform.system.LocalStandardFolders
import com.drdisagree.teledrive.presentation.platform.system.LocalSystemScreens
import com.drdisagree.teledrive.presentation.platform.system.LocalTelegramLinkOpener
import com.drdisagree.teledrive.presentation.platform.system.LocalUrlOpener
import com.drdisagree.teledrive.presentation.platform.picker.MultiFilePicker
import com.drdisagree.teledrive.presentation.platform.system.PermissionRequester
import com.drdisagree.teledrive.presentation.platform.picker.PickResult
import com.drdisagree.teledrive.presentation.platform.system.PlatformCapabilities
import com.drdisagree.teledrive.presentation.platform.qr.QrScanResult
import com.drdisagree.teledrive.presentation.platform.qr.QrScanner
import com.drdisagree.teledrive.presentation.platform.system.SystemScreens
import com.drdisagree.teledrive.presentation.platform.system.TelegramLinkOpener
import com.drdisagree.teledrive.presentation.platform.system.UrlOpener
import com.drdisagree.teledrive.presentation.theme.ArzhivaTheme
import com.drdisagree.teledrive.testing.unused
import java.io.File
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
import org.jetbrains.skia.EncodedImageFormat
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class DesktopMobileParityRenderTest {

    private val testDispatcher = UnconfinedTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `render channels webdav desktop mydata and gallery layouts without crash`() {
        assertEquals(3, responsiveGridColumns(412.dp, 3))
        assertTrue(responsiveGridColumns(1280.dp, 3, targetBaseDp = 156f, maxColumns = 8) >= 7)
        assertTrue(responsiveGridColumns(1280.dp, 3, targetBaseDp = 136f, maxColumns = 10) >= 8)

        val outDir = (System.getProperty("arzhiva.qa.screenshot.dir")
            ?: System.getenv("ARZHIVA_QA_SCREENSHOT_DIR"))
            ?.takeIf { it.isNotBlank() }
            ?.let(::File)
            ?.also { it.mkdirs() }

        val channelsVm = createChannelsVm()
        renderFrame(
            name = "channels_desktop_webdav.png",
            width = 1100,
            height = 1150,
            desktopPointer = true,
            outDir = outDir
        ) {
            ChannelsScreen(onBack = {}, viewModel = channelsVm)
        }

        val desktopFilesVm = createFilesVm()
        renderFrame(
            name = "mydata_desktop_wide.png",
            width = 1280,
            height = 800,
            desktopPointer = true,
            outDir = outDir
        ) {
            FilesScreen(
                onOpenFolder = {},
                onOpenCrumb = {},
                onOpenFile = { _, _ -> },
                onOpenSearch = {},
                onNewNote = {},
                onEditNote = { _, _ -> },
                onOpenGallery = {},
                onBack = null,
                viewModel = desktopFilesVm
            )
        }

        val selectedFilesVm = createFilesVm().apply { toggleSelection("file-2") }
        renderFrame(
            name = "mydata_desktop_selected_inspector.png",
            width = 1280,
            height = 800,
            desktopPointer = true,
            outDir = outDir
        ) {
            FilesScreen(
                onOpenFolder = {},
                onOpenCrumb = {},
                onOpenFile = { _, _ -> },
                onOpenSearch = {},
                onNewNote = {},
                onEditNote = { _, _ -> },
                onOpenGallery = {},
                onBack = null,
                viewModel = selectedFilesVm
            )
        }

        val defaultWindowFilesVm = createFilesVm()
        renderFrame(
            name = "mydata_desktop_default.png",
            width = 848,
            height = 700,
            desktopPointer = true,
            outDir = outDir
        ) {
            FilesScreen(
                onOpenFolder = {},
                onOpenCrumb = {},
                onOpenFile = { _, _ -> },
                onOpenSearch = {},
                onNewNote = {},
                onEditNote = { _, _ -> },
                onOpenGallery = {},
                onBack = null,
                viewModel = defaultWindowFilesVm
            )
        }

        val mobileFilesVm = createFilesVm()
        renderFrame(
            name = "mydata_mobile.png",
            width = 412,
            height = 915,
            desktopPointer = false,
            outDir = outDir
        ) {
            FilesScreen(
                onOpenFolder = {},
                onOpenCrumb = {},
                onOpenFile = { _, _ -> },
                onOpenSearch = {},
                onNewNote = {},
                onEditNote = { _, _ -> },
                onOpenGallery = {},
                onBack = null,
                viewModel = mobileFilesVm
            )
        }

        val onboardingWelcomeVm = createOnboardingVm()
        renderFrame(
            name = "onboarding_step1_mobile.png",
            width = 412,
            height = 915,
            desktopPointer = false,
            outDir = outDir
        ) {
            OnboardingScreen(onOpenProxy = {}, onFinished = {}, viewModel = onboardingWelcomeVm)
        }

        val onboardingCredsVm = createOnboardingVm().apply { start() }
        renderFrame(
            name = "onboarding_step2_mobile.png",
            width = 412,
            height = 915,
            desktopPointer = false,
            outDir = outDir
        ) {
            OnboardingScreen(onOpenProxy = {}, onFinished = {}, viewModel = onboardingCredsVm)
        }

        val onboardingDesktopVm = createOnboardingVm().apply { start() }
        renderFrame(
            name = "onboarding_step2_desktop.png",
            width = 1280,
            height = 800,
            desktopPointer = true,
            outDir = outDir
        ) {
            OnboardingScreen(onOpenProxy = {}, onFinished = {}, viewModel = onboardingDesktopVm)
        }

        val onboardingCreateDriveVm = createOnboardingVm(readyAuth = true, existingChannels = emptyList())
        renderFrame(
            name = "onboarding_step6_create_mobile.png",
            width = 412,
            height = 915,
            desktopPointer = false,
            outDir = outDir
        ) {
            OnboardingScreen(onOpenProxy = {}, onFinished = {}, viewModel = onboardingCreateDriveVm)
        }

        renderFrame(
            name = "dialog_desktop_centered.png",
            width = 1280,
            height = 800,
            desktopPointer = true,
            outDir = outDir
        ) {
            ArzhivaGlassDialog(
                onDismissRequest = {},
                title = "Sync Phone / Desktop",
                subtitle = "Neatly centered modal instead of stretching full width.",
                maxWidth = 480.dp,
                actions = {
                    ArzhivaPrimaryButton(text = "Done", onClick = {})
                }
            ) {
                androidx.compose.material3.Text("Centered dialog content")
            }
        }

        if (outDir != null) {
            assertTrue(File(outDir, "channels_desktop_webdav.png").length() > 0)
            assertTrue(File(outDir, "mydata_desktop_wide.png").length() > 0)
            assertTrue(File(outDir, "mydata_mobile.png").length() > 0)
            assertTrue(File(outDir, "onboarding_step1_mobile.png").length() > 0)
            assertTrue(File(outDir, "onboarding_step2_mobile.png").length() > 0)
            assertTrue(File(outDir, "onboarding_step6_create_mobile.png").length() > 0)
            assertTrue(File(outDir, "dialog_desktop_centered.png").length() > 0)
        }
    }

    @Test
    fun `renders arzhiva 2 local-first home nearby sources and unified search on desktop and mobile`() {
        val homeVm = createHomeVm()
        val nearbyVm = createNearbyVm()
        val searchVm = createSearchVm().apply { setQuery("invoice") }
        val sourcesChannelsVm = createChannelsVm()

        renderFrame("home_local_desktop.png", 1280, 800, desktopPointer = true, outDir = null) {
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
        renderFrame("home_local_mobile.png", 412, 915, desktopPointer = false, outDir = null) {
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
        renderFrame("nearby_desktop.png", 1280, 800, desktopPointer = true, outDir = null) {
            NearbyScreen(onBack = {}, viewModel = nearbyVm)
        }
        renderFrame("nearby_mobile.png", 412, 915, desktopPointer = false, outDir = null) {
            NearbyScreen(onBack = {}, viewModel = nearbyVm)
        }
        renderFrame("sources_hub_mobile.png", 412, 915, desktopPointer = false, outDir = null) {
            ChannelsScreen(onBack = {}, viewModel = sourcesChannelsVm)
        }
        renderFrame("unified_search_desktop.png", 1280, 800, desktopPointer = true, outDir = null) {
            SearchScreen(
                onBack = {},
                onOpenFile = { _, _ -> },
                onOpenFolder = { _, _ -> },
                viewModel = searchVm
            )
        }
    }

    @Test
    fun `renders device category quick grid and pdf list cleanly on desktop and mobile`() {
        val localSource = StorageSource(
            id = "local:device",
            type = StorageProviderType.LOCAL,
            displayName = "This Device"
        )
        val photoEntries = listOf(
            StorageEntry(
                entryId = "local:device::/DCIM/Camera/IMG_001.jpg",
                sourceId = "local:device",
                sourceType = StorageProviderType.LOCAL,
                parentPath = "/DCIM/Camera",
                path = "/DCIM/Camera/IMG_001.jpg",
                name = "IMG_001.jpg",
                isDirectory = false,
                sizeBytes = 2_400_000L,
                mimeType = "image/jpeg",
                localPath = "/DCIM/Camera/IMG_001.jpg"
            ),
            StorageEntry(
                entryId = "local:device::/Download/scan.png",
                sourceId = "local:device",
                sourceType = StorageProviderType.LOCAL,
                parentPath = "/Download",
                path = "/Download/scan.png",
                name = "scan.png",
                isDirectory = false,
                sizeBytes = 850_000L,
                mimeType = "image/png",
                localPath = "/Download/scan.png"
            )
        )
        val photosState = MultiSourceBrowserState(
            activeSource = localSource,
            entries = photoEntries,
            selectedPaths = setOf(photoEntries.first().path),
            deviceCategory = DeviceFileCategory.PHOTOS,
            categoryGridView = true,
            missingCategoryPermission = AppPermission.MEDIA_IMAGES
        )
        renderFrame("device_photos_grid_mobile.png", 412, 915, desktopPointer = false, outDir = null) {
            MultiSourceFilesBrowser(
                browserState = photosState,
                allSources = listOf(localSource),
                nearbyPeers = emptyList(),
                bottomPadding = 0.dp,
                onNavigatePath = { _, _ -> },
                onNavigateUp = {},
                onRefresh = {},
                onOpenFile = {},
                onCreateFolder = {},
                onRenameEntry = { _, _ -> },
                onDeleteEntry = {},
                onTransferEntry = { _, _, _ -> },
                onSendViaLocalSend = { _, _ -> },
                onOpenNearby = {}
            )
        }

        val pdfState = MultiSourceBrowserState(
            activeSource = localSource,
            entries = listOf(
                StorageEntry(
                    entryId = "local:device::/Documents/Tax_2026.pdf",
                    sourceId = "local:device",
                    sourceType = StorageProviderType.LOCAL,
                    parentPath = "/Documents",
                    path = "/Documents/Tax_2026.pdf",
                    name = "Tax_2026.pdf",
                    isDirectory = false,
                    sizeBytes = 1_240_000L,
                    mimeType = "application/pdf",
                    localPath = "/Documents/Tax_2026.pdf"
                )
            ),
            deviceCategory = DeviceFileCategory.PDFS
        )
        renderFrame("device_pdfs_desktop.png", 1280, 800, desktopPointer = true, outDir = null) {
            MultiSourceFilesBrowser(
                browserState = pdfState,
                allSources = listOf(localSource),
                nearbyPeers = emptyList(),
                bottomPadding = 0.dp,
                onNavigatePath = { _, _ -> },
                onNavigateUp = {},
                onRefresh = {},
                onOpenFile = {},
                onCreateFolder = {},
                onRenameEntry = { _, _ -> },
                onDeleteEntry = {},
                onTransferEntry = { _, _, _ -> },
                onSendViaLocalSend = { _, _ -> },
                onOpenNearby = {}
            )
        }
    }

    @OptIn(ExperimentalComposeUiApi::class)
    private fun renderFrame(
        name: String,
        width: Int,
        height: Int,
        desktopPointer: Boolean,
        outDir: File?,
        content: @Composable () -> Unit
    ) {
        val scene = ImageComposeScene(
            width = width,
            height = height,
            density = Density(1f)
        ) {
            ProvideTestLocals(desktopPointer = desktopPointer) {
                ArzhivaTheme(darkTheme = true) {
                    ArzhivaAmbientCanvas(modifier = Modifier.fillMaxSize()) {
                        content()
                    }
                }
            }
        }
        try {
            repeat(6) { step ->
                scene.render(step * 100_000_000L)
                Thread.sleep(15)
            }
            val image = scene.render(650_000_000L)
            if (outDir != null) {
                val bytes = image.encodeToData(EncodedImageFormat.PNG)?.bytes
                if (bytes != null) {
                    File(outDir, name).writeBytes(bytes)
                }
            }
        } finally {
            scene.close()
        }
    }

    @Composable
    private fun ProvideTestLocals(
        desktopPointer: Boolean,
        content: @Composable () -> Unit
    ) {
        val caps = object : PlatformCapabilities {
            override val supportsAutoBackup = true
            override val supportsBackupConditions = !desktopPointer
            override val supportsStartWithComputer = desktopPointer
            override val requiresPermissions = false
            override val supportsPullToRefresh = !desktopPointer
            override val supportsAppLock = !desktopPointer
            override val supportsScreenCaptureBlocking = !desktopPointer
            override val supportsDynamicColor = false
            override val usesPointerSelection = desktopPointer
            override val usesRemoteControl = false
        }
        CompositionLocalProvider(
            LocalPlatformCapabilities provides caps,
            LocalCompactLayout provides false,
            LocalBottomBarHeight provides if (desktopPointer) 0.dp else BottomBarHeight,
            LocalBottomBarInset provides if (desktopPointer) 0.dp else BottomBarHeight,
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
            LocalFileRevealer provides FileRevealer { false },
            content = content
        )
    }

    private fun createChannelsVm(): ChannelsViewModel {
        val settings = FakeSettingsRepository()
        val channels = listOf(
            DriveChannel(
                chatId = 100L,
                title = "ARZHIVA Primary",
                fileCount = 42,
                remoteFileCount = 42,
                storedBytes = 1_450_000_000L,
                backupFolders = setOf("/Photos"),
                photoPath = null,
                isActive = true,
                isIndexed = true,
                lastOpenedAt = 1_700_000_000_000L
            ),
            DriveChannel(
                chatId = 200L,
                title = "ARZHIVA Archive",
                fileCount = 1,
                remoteFileCount = 1,
                storedBytes = 1_500_000L,
                backupFolders = emptySet(),
                photoPath = null,
                isActive = false,
                isIndexed = true,
                lastOpenedAt = 1_699_000_000_000L
            )
        )
        val channelRepo = object : ChannelRepository by unused() {
            override fun observeChannels(): Flow<List<DriveChannel>> = flowOf(channels)
            override suspend fun pruneDeleted(): AppResult<Int> = AppResult.Success(0)
            override suspend fun refresh(): AppResult<List<DriveChannel>> = AppResult.Success(channels)
        }
        val fileRepo = object : FileRepository by unused() {
            override fun observeActiveFilesForInsights(): Flow<List<DriveFile>> =
                flowOf(emptyList())
        }
        val webDav = object : LocalWebDavController {
            private val _state = MutableStateFlow(
                LocalWebDavState(supported = true, running = false, port = 8551)
            )
            override val state: StateFlow<LocalWebDavState> = _state.asStateFlow()
            override fun start(port: Int) = true
            override fun stop() = Unit
            override fun regenerateToken(): String? = null
        }
        val sourceRepo = FakeStorageSourceRepository()
        return ChannelsViewModel(channelRepo, ObserveStorageInsightsUseCase(fileRepo), webDav, sourceRepo)
    }

    private fun createHomeVm(): HomeViewModel {
        val fileRepo = FakeFileRepository()
        val transferRepo = FakeTransferRepository()
        val settings = FakeSettingsRepository()
        val backupRepo = object : BackupRepository by unused() {
            override fun observeActiveSession() = flowOf(null)
            override fun observeLastBackupAt() = flowOf<Long?>(null)
        }
        val syncRepo = object : SyncRepository by unused() {
            override val syncing = MutableStateFlow(false)
            override val indexedSoFar = MutableStateFlow(0)
            override val lockedFileCounts = flowOf(emptyMap<Long, Int>())
        }
        val authRepo = object : TelegramAuthRepository by unused() {
            override val authState = MutableStateFlow<TelegramAuthState>(TelegramAuthState.Initializing)
            override val connectionState = MutableStateFlow(TelegramConnectionState.CONNECTING)
            override fun hasEnvCredentials() = false
        }
        val net = object : NetworkMonitor {
            override val status = MutableStateFlow(NetworkStatus.UNMETERED)
            override fun currentStatus() = NetworkStatus.UNMETERED
        }
        val perms = object : PermissionChecker by unused() {
            override fun missingCritical() = emptyList<AppPermission>()
        }
        val lock = AppLockManager(settings)
        val chRepo = object : ChannelRepository by unused() {
            override fun observeChannels() = flowOf(emptyList<DriveChannel>())
            override fun observeActiveChannel() = flowOf<DriveChannel?>(null)
            override fun observeActiveChannelId() = flowOf<Long?>(null)
        }
        val pwr = object : PowerMonitor {
            override val charging = MutableStateFlow(true)
            override fun isCharging() = true
        }
        val pub = object : PublishScheduler {
            override fun kick() = Unit
        }
        val dispatchers = object : DispatcherProvider {
            override val io = testDispatcher
            override val default = testDispatcher
            override val main = testDispatcher
        }
        return HomeViewModel(
            fileRepository = fileRepo,
            transferRepository = transferRepo,
            backupRepository = backupRepo,
            syncRepository = syncRepo,
            telegramAuthRepository = authRepo,
            networkMonitor = net,
            permissionChecker = perms,
            appLockManager = lock,
            settingsRepository = settings,
            channelRepository = chRepo,
            powerMonitor = pwr,
            publishScheduler = pub,
            fileImporter = unused(),
            trashRepository = unused(),
            observeStorageInsights = ObserveStorageInsightsUseCase(fileRepo),
            dispatchers = dispatchers,
            storageSourceRepository = FakeStorageSourceRepository()
        )
    }

    private fun createNearbyVm(): NearbyViewModel {
        val localSendRepo = object : LocalSendRepository by unused() {
            override val state = MutableStateFlow(
                LocalSendState(
                    receivingEnabled = true,
                    quickSave = false,
                    deviceAlias = "ARZHIVA-Test",
                    port = 53317,
                    localAddresses = listOf("192.168.1.42"),
                    vpnActive = true,
                    vpnBlockingLan = false,
                    peers = listOf(
                        LocalSendPeer(
                            alias = "Pixel 9",
                            deviceModel = "Pixel",
                            deviceType = LocalSendDeviceType.MOBILE,
                            fingerprint = "fp-1",
                            ipAddress = "192.168.1.55",
                            port = 53317
                        )
                    )
                )
            )
            override suspend fun startReceiving(preferredPort: Int) = AppResult.Success(Unit)
            override suspend fun scanPeers() = Unit
        }
        return NearbyViewModel(localSendRepo, FakeStorageSourceRepository())
    }

    private fun createSearchVm(): SearchViewModel {
        val fileRepo = FakeFileRepository()
        val transferRepo = FakeTransferRepository()
        val searchRepo = object : UnifiedSearchRepository {
            override suspend fun indexEntries(sourceId: String, entries: List<com.drdisagree.teledrive.domain.storage.StorageEntry>) = Unit
            override suspend fun removeSourceIndex(sourceId: String) = Unit
            override suspend fun search(
                query: String,
                sourceIdFilter: String?,
                tagIdFilter: String?,
                limit: Int
            ) = listOf(
                UnifiedSearchHit(
                    entryId = "local:device::/Docs/invoice.pdf",
                    sourceId = "local:device",
                    sourceName = "This Device",
                    sourceType = StorageProviderType.LOCAL,
                    name = "invoice.pdf",
                    relativePath = "/Docs/invoice.pdf",
                    isDirectory = false,
                    sizeBytes = 24_000L,
                    mimeType = "application/pdf",
                    localPath = "/Docs/invoice.pdf"
                )
            )
        }
        val tagRepo = object : TagRepository by unused() {
            override fun observeAllTags() = flowOf(listOf(FileTag("t1", "finance", "#14B8A6")))
        }
        return SearchViewModel(
            fileRepository = fileRepo,
            trashRepository = unused(),
            transferRepository = transferRepo,
            makeAvailableOffline = MakeAvailableOfflineUseCase(fileRepo, transferRepo),
            unifiedSearchRepository = searchRepo,
            tagRepository = tagRepo,
            storageSourceRepository = FakeStorageSourceRepository()
        )
    }

    private class FakeStorageSourceRepository : StorageSourceRepository by unused() {
        private val sampleSources = listOf(
            StorageSource(
                id = "local:device",
                type = StorageProviderType.LOCAL,
                displayName = "This Device",
                rootPath = "/home/user",
                isEnabled = true,
                isDefault = true
            ),
            StorageSource(
                id = "s3:r2",
                type = StorageProviderType.S3,
                displayName = "Cloudflare R2",
                endpoint = "https://r2.example.com",
                isEnabled = true
            )
        )
        override fun observeSources() = flowOf(sampleSources)
        override fun observeEnabledSources() = flowOf(sampleSources)
        override suspend fun getSources() = sampleSources
        override suspend fun ensureLocalSource() = sampleSources.first()
    }

    private fun createFilesVm(): FilesViewModel {
        val settings = FakeSettingsRepository()
        val filesRepo = FakeFileRepository()
        val transfers = FakeTransferRepository()
        val pendingShare = object : PendingShare {
            override val uris = MutableStateFlow<List<String>>(emptyList())
            override val text = MutableStateFlow<String?>(null)
            override val pairingCode = MutableStateFlow<String?>(null)
            override fun offer(incoming: List<String>) = Unit
            override fun clear() = Unit
            override fun offerText(incoming: String?) = Unit
            override fun clearText() = Unit
            override fun offerPairingCode(incoming: String?) = Unit
            override fun clearPairingCode() = Unit
        }
        return FilesViewModel(
            savedStateHandle = SavedStateHandle(),
            fileRepository = filesRepo,
            trashRepository = unused(),
            transferRepository = transfers,
            settingsRepository = settings,
            syncRepository = unused(),
            fileImporter = unused<FileImporter>(),
            pendingShare = pendingShare,
            makeAvailableOffline = MakeAvailableOfflineUseCase(filesRepo, transfers),
            clipboard = FileClipboard()
        )
    }

    private fun createOnboardingVm(
        readyAuth: Boolean = false,
        existingChannels: List<DriveChannel> = emptyList()
    ): OnboardingViewModel {
        val authFlow = MutableStateFlow<TelegramAuthState>(
            if (readyAuth) TelegramAuthState.Ready else TelegramAuthState.Initializing
        )
        val authRepo = object : TelegramAuthRepository by unused() {
            override val authState: StateFlow<TelegramAuthState> = authFlow
            override fun hasEnvCredentials(): Boolean = false
            override suspend fun requestQrCodeAuthentication(): AppResult<Unit> = AppResult.Success(Unit)
        }
        val channelRepo = object : ChannelRepository by unused() {
            override suspend fun refresh(): AppResult<List<DriveChannel>> = AppResult.Success(existingChannels)
        }
        val folders = object : StandardFolderPaths {
            override val camera = "/Camera"
            override val pictures = "/Pictures"
            override val movies = "/Movies"
        }
        val caps = object : PlatformCapabilities {
            override val supportsAutoBackup = true
            override val supportsBackupConditions = true
            override val supportsStartWithComputer = false
            override val requiresPermissions = false
            override val supportsPullToRefresh = false
            override val supportsAppLock = false
            override val supportsScreenCaptureBlocking = false
            override val supportsDynamicColor = false
            override val usesPointerSelection = false
            override val usesRemoteControl = false
        }
        return OnboardingViewModel(
            telegramAuthRepository = authRepo,
            settingsRepository = FakeSettingsRepository(),
            syncRepository = unused(),
            maintenanceScheduler = unused(),
            channelRepository = channelRepo,
            standardFolderPaths = folders,
            platformCapabilities = caps
        )
    }

    private class FakeSettingsRepository : SettingsRepository {
        private val _prefs = MutableStateFlow(UserPreferences(storageChatId = 100L))
        override val preferences: Flow<UserPreferences> = _prefs.asStateFlow()
        override suspend fun update(transform: (UserPreferences) -> UserPreferences) {
            _prefs.update(transform)
        }
        override suspend fun getTelegramCredentials() = null
        override suspend fun setTelegramCredentials(credentials: com.drdisagree.teledrive.core.telegram.TelegramCredentials) = Unit
        override suspend fun hasStoredTelegramCredentials() = false
        override suspend fun clearTelegramCredentials() = Unit
    }

    private class FakeTransferRepository : TransferRepository by unused() {
        override fun observeSection(section: TransferSection, limit: Int): Flow<List<TransferTask>> =
            flowOf(emptyList())
        override fun observeSectionCount(section: TransferSection): Flow<Int> = flowOf(0)
        override fun observeActiveCount(): Flow<Int> = flowOf(0)
    }

    private class FakeFileRepository : FileRepository by unused() {
        private val dayMillis = 1_733_500_800_000L
        private val folders = listOf(
            DriveFolder("fld-1", null, "Camera Roll", false, false, true, false, null, 1L, 1L, 14, 1),
            DriveFolder("fld-2", null, "Documents", false, false, false, true, null, 1L, 1L, 9, 0),
            DriveFolder("fld-3", null, "Design Assets", false, false, false, false, null, 1L, 1L, 21, 3),
            DriveFolder("fld-4", null, "Releases", false, false, false, false, null, 1L, 1L, 6, 0)
        )
        private val files = (1..12).map { i ->
            val isVid = i % 4 == 0
            DriveFile(
                id = "file-$i",
                folderId = null,
                name = if (isVid) "clip_2026_$i.mp4" else if (i % 3 == 0) "report_$i.pdf" else "DSC_00$i.jpg",
                sizeBytes = (i * 2_450_000L),
                mimeType = if (isVid) "video/mp4" else if (i % 3 == 0) "application/pdf" else "image/jpeg",
                category = when {
                    isVid -> FileCategory.VIDEO
                    i % 3 == 0 -> FileCategory.DOCUMENT
                    else -> FileCategory.IMAGE
                },
                localPath = null,
                contentHash = null,
                chatId = 100L,
                messageId = i.toLong(),
                remoteFileId = "r-$i",
                remoteUniqueId = "u-$i",
                backupState = BackupState.BACKED_UP,
                isHidden = false,
                isArchived = false,
                isFavorite = i % 2 == 0,
                isAvailableOffline = i % 3 == 0,
                isEncrypted = i % 5 == 0,
                width = 1920,
                height = 1080,
                durationMs = if (isVid) 42_000L else null,
                trashedAt = null,
                partCount = if (i == 2) 3 else 1,
                createdAt = dayMillis + i * 1000L,
                modifiedAt = dayMillis + i * 1000L,
                addedAt = dayMillis + i * 1000L
            )
        }
        private val albums = listOf(
            MediaAlbum("fld-1", "Camera Roll", 128, "file-1", dayMillis),
            MediaAlbum("fld-3", "Design Assets", 64, "file-2", dayMillis),
            MediaAlbum("fld-4", "Travel 2026", 43, "file-5", dayMillis),
            MediaAlbum(null, "Unsorted Media", 19, "file-4", dayMillis)
        )

        override fun pagedFiles(spec: FileQuerySpec): Flow<PagingData<DriveFile>> =
            flowOf(PagingData.from(files))

        override fun pagedGallery(spec: FileQuerySpec): Flow<PagingData<GalleryEntry>> =
            flowOf(
                PagingData.from(
                    listOf(GalleryEntry.Day(dayMillis)) +
                        files.filter { it.category == FileCategory.IMAGE || it.category == FileCategory.VIDEO }
                            .map { GalleryEntry.Item(it) }
                )
            )

        override fun galleryDays(spec: FileQuerySpec): Flow<List<GalleryDay>> =
            flowOf(listOf(GalleryDay(dayMillis, 8)))

        override fun observeAlbums(showHidden: Boolean, showArchived: Boolean): Flow<List<MediaAlbum>> =
            flowOf(albums)

        override fun observeFolders(
            parentId: String?,
            showHidden: Boolean,
            showArchived: Boolean,
            sortField: FileSortField,
            sortDirection: SortDirection
        ): Flow<List<DriveFolder>> = flowOf(if (parentId == null) folders else emptyList())

        override fun observeFolder(id: String): Flow<DriveFolder?> =
            flowOf(folders.firstOrNull { it.id == id })

        override suspend fun getFolder(id: String): DriveFolder? =
            folders.firstOrNull { it.id == id }

        override suspend fun getFiles(ids: List<String>): List<DriveFile> =
            files.filter { it.id in ids }

        override fun observeFilesByIds(ids: List<String>): Flow<List<DriveFile>> =
            flowOf(files.filter { it.id in ids })

        override suspend fun filesByIds(ids: List<String>): List<DriveFile> =
            files.filter { it.id in ids }

        override suspend fun reconcileLocalCopies(ids: List<String>) = Unit

        override suspend fun fileIds(spec: FileQuerySpec): List<String> = files.map { it.id }

        override fun observeDriveMetrics(): Flow<DriveMetrics> = flowOf(DriveMetrics())

        override fun observeStorageByCategory(): Flow<List<StorageSlice>> = flowOf(emptyList())

        override fun observeRecent(limit: Int): Flow<List<DriveFile>> = flowOf(files.take(limit))

        override fun observeFavoriteFolders(): Flow<List<DriveFolder>> = flowOf(folders.filter { it.isFavorite })

        override fun observeActiveFilesForInsights(): Flow<List<DriveFile>> = flowOf(files)

        override fun observeFiles(spec: FileQuerySpec): Flow<List<DriveFile>> = flowOf(files)

        override fun searchFolders(
            nameQuery: String,
            showHidden: Boolean,
            showArchived: Boolean
        ): Flow<List<DriveFolder>> =
            flowOf(folders.filter { it.name.contains(nameQuery, ignoreCase = true) })

        override fun observePendingPublishSummary(): Flow<PendingPublishSummary> =
            flowOf(PendingPublishSummary())

        override fun observeReclaimableBytes(): Flow<Long> = flowOf(0L)
    }
}
