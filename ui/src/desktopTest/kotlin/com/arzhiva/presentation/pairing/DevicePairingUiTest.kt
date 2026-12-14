package com.arzhiva.presentation.pairing

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.dp
import java.io.File
import java.nio.file.Files
import com.arzhiva.core.common.AppError
import com.arzhiva.core.common.AppResult
import com.arzhiva.core.pairing.DevicePairingCodec
import com.arzhiva.domain.localsend.LocalSendDestination
import com.arzhiva.domain.localsend.LocalSendDeviceType
import com.arzhiva.domain.localsend.LocalSendPeer
import com.arzhiva.domain.localsend.LocalSendRepository
import com.arzhiva.domain.localsend.LocalSendState
import com.arzhiva.domain.localsend.LocalSendTransferItem
import com.arzhiva.domain.localsend.LocalSendTransferStatus
import com.arzhiva.domain.pairing.DevicePairingHostSession
import com.arzhiva.domain.pairing.DevicePairingImportResult
import com.arzhiva.domain.pairing.DevicePairingReceiveSession
import com.arzhiva.domain.pairing.DeviceSyncRepository
import com.arzhiva.domain.pairing.DiscoveredPairingHost
import com.arzhiva.domain.pairing.SyncedDeviceRecord
import com.arzhiva.domain.repository.StorageSourceRepository
import com.arzhiva.domain.storage.FileLocationBadge
import com.arzhiva.domain.storage.StorageEntry
import com.arzhiva.domain.storage.StorageProviderType
import com.arzhiva.domain.storage.StorageSource
import com.arzhiva.domain.webdav.LocalWebDavController
import com.arzhiva.domain.webdav.LocalWebDavState
import com.arzhiva.presentation.designsystem.ArzhivaAmbientCanvas
import com.arzhiva.presentation.navigation.LocalBottomBarInset
import com.arzhiva.presentation.nearby.NearbyScreen
import com.arzhiva.presentation.nearby.NearbyViewModel
import com.arzhiva.presentation.permissions.AppPermission
import com.arzhiva.presentation.platform.picker.ImagePicker
import com.arzhiva.presentation.platform.picker.LocalImagePicker
import com.arzhiva.presentation.platform.picker.LocalMultiFilePicker
import com.arzhiva.presentation.platform.picker.MultiFilePicker
import com.arzhiva.presentation.platform.picker.PickResult
import com.arzhiva.presentation.platform.qr.LocalQrScanner
import com.arzhiva.presentation.platform.qr.QrScanResult
import com.arzhiva.presentation.platform.qr.QrScanner
import com.arzhiva.presentation.platform.system.LocalPermissionRequester
import com.arzhiva.presentation.platform.system.LocalPlatformCapabilities
import com.arzhiva.presentation.platform.system.LocalSystemScreens
import com.arzhiva.presentation.platform.system.PermissionRequester
import com.arzhiva.presentation.platform.system.PlatformCapabilities
import com.arzhiva.presentation.platform.system.SystemScreens
import com.arzhiva.presentation.theme.ArzhivaTheme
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
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.rules.TestWatcher
import org.junit.runner.Description

@OptIn(ExperimentalCoroutinesApi::class)
class DevicePairingUiTest {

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
    fun shareDialogShowsSendAndScanReceiveTabsAndAllowsScanning() {
        val repo = FakeDeviceSyncRepository(hasCredentials = true)
        val vm = DevicePairingViewModel(repo)

        composeRule.setContent {
            TestHost {
                ShareDevicePairingDialog(
                    onDismiss = {},
                    onOpenSignIn = {},
                    viewModel = vm
                )
            }
        }

        composeRule.onNodeWithText("Show QR & PIN").assertExists()
        composeRule.onNodeWithText("Scan / Receive").assertExists()
        composeRule.onNodeWithText("123 456").assertExists()

        composeRule.onNodeWithText("Scan / Receive").performClick()
        composeRule.waitForIdle()

        assertTrue(repo.stoppedHosting)
        assertTrue(repo.scannedNearby)
        composeRule.onAllNodesWithText("Scan QR").assertCountEquals(2)
        composeRule.onNodeWithText("Wi-Fi").assertExists()
        composeRule.onNodeWithText("Code").assertExists()
        composeRule.onNodeWithText("Connect & Import").assertExists()
    }

    @Test
    fun shareDialogAutoSwitchesToScanReceiveWhenTelegramKeysMissing() {
        val repo = FakeDeviceSyncRepository(hasCredentials = false)
        val vm = DevicePairingViewModel(repo)

        composeRule.setContent {
            TestHost {
                ShareDevicePairingDialog(
                    onDismiss = {},
                    onOpenSignIn = {},
                    viewModel = vm
                )
            }
        }

        composeRule.waitUntil(timeoutMillis = 3_000L) {
            composeRule.onAllNodesWithText("Connect & Import").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("Connect & Import").assertExists()
        assertTrue(repo.scannedNearby)
    }

    @Test
    fun desktopScanReceiveShowsPushQrWithoutCameraAndCompletesOnIncomingPush() {
        val repo = FakeDeviceSyncRepository(hasCredentials = true)
        val vm = DevicePairingViewModel(repo)
        var importedCallback: DevicePairingImportResult? = null

        composeRule.setContent {
            TestHost(supportsCameraScan = false) {
                ShareDevicePairingDialog(
                    onDismiss = {},
                    onImported = { importedCallback = it },
                    onOpenSignIn = {},
                    viewModel = vm
                )
            }
        }

        composeRule.onNodeWithText("Scan / Receive").performClick()
        composeRule.waitUntil(timeoutMillis = 3_000L) {
            composeRule.onAllNodesWithText("LET YOUR OTHER DEVICE SCAN THIS QR")
                .fetchSemanticsNodes()
                .isNotEmpty()
        }

        assertTrue(repo.startedReceiving)
        composeRule.onNodeWithText("778 899").assertExists()

        val incoming = DevicePairingImportResult(
            sourceDeviceName = "Phone-S24",
            importedEncryptionKey = true,
            syncedVaultChatId = -100123L,
            requiresTelegramSignIn = false
        )
        repo.emitIncomingImport(incoming)

        composeRule.waitUntil(timeoutMillis = 3_000L) {
            composeRule.onAllNodesWithText("Account settings imported from Phone-S24.")
                .fetchSemanticsNodes()
                .isNotEmpty()
        }
        assertEquals(incoming, importedCallback)
    }

    @Test
    fun sendTabDiscoversReceiverAndPushesViaPinOrPushQrScan() {
        val pushQr = DevicePairingCodec.toPushQrUri(
            hosts = listOf("10.62.68.109"),
            port = 45822,
            pin = "778899",
            deviceName = "Linux-Laptop"
        )
        val repo = FakeDeviceSyncRepository(
            hasCredentials = true,
            initialDiscovered = listOf(
                DiscoveredPairingHost("Linux-Desktop", "10.62.68.88", 45822, isReceiver = true)
            )
        )
        val vm = DevicePairingViewModel(repo)

        composeRule.setContent {
            TestHost(
                supportsCameraScan = true,
                qrScanResult = QrScanResult.Scanned(pushQr)
            ) {
                ShareDevicePairingDialog(
                    onDismiss = {},
                    onOpenSignIn = {},
                    viewModel = vm
                )
            }
        }

        composeRule.waitUntil(timeoutMillis = 3_000L) {
            composeRule.onAllNodesWithText("Linux-Desktop")
                .fetchSemanticsNodes()
                .isNotEmpty()
        }

        // First push by tapping "Scan Other Device QR" (Desktop QR scanned on Phone).
        composeRule.onNodeWithText("Scan Other Device QR")
            .performScrollTo()
            .performClick()
        composeRule.waitUntil(timeoutMillis = 3_000L) {
            composeRule.onAllNodesWithText("Account sent to Linux-Laptop")
                .fetchSemanticsNodes()
                .isNotEmpty()
        }
        assertEquals(pushQr, repo.lastPushedQrUri)

        // Then push directly by entering Receiver PIN against discovered LAN receiver.
        composeRule.onNode(hasSetTextAction())
            .performScrollTo()
            .performTextInput("778899")
        composeRule.onNodeWithText("Send Account")
            .performScrollTo()
            .performClick()
        composeRule.waitUntil(timeoutMillis = 3_000L) {
            composeRule.onAllNodesWithText("Account sent to Linux-Desktop")
                .fetchSemanticsNodes()
                .isNotEmpty()
        }
        assertEquals("10.62.68.88:45822@778899", repo.lastPushedReceiver)
    }

    @Test
    fun shareDialogDisplaysPersistedSyncedDevicesAndAllowsRemovingThem() {
        val repo = FakeDeviceSyncRepository(
            hasCredentials = true,
            initialSynced = listOf(
                SyncedDeviceRecord(
                    deviceName = "hita-ROG-G18",
                    syncedAtEpochMs = System.currentTimeMillis() - 120_000L,
                    direction = "SENT",
                    encryptionKeySynced = true
                )
            )
        )
        val vm = DevicePairingViewModel(repo)

        composeRule.setContent {
            TestHost(supportsCameraScan = true) {
                ShareDevicePairingDialog(
                    onDismiss = {},
                    onOpenSignIn = {},
                    viewModel = vm
                )
            }
        }

        composeRule.onNodeWithText("Synced with hita-ROG-G18").assertExists()
        composeRule.onNodeWithText("Synced").assertExists()
        composeRule.onNodeWithText("Sent · 2m ago · Vault key synced").assertExists()
        composeRule.onNodeWithContentDescription("Remove synced device").performClick()
        composeRule.waitUntil(timeoutMillis = 3_000L) {
            composeRule.onAllNodesWithText("Not synced with another device yet")
                .fetchSemanticsNodes()
                .isNotEmpty()
        }
    }

    @Test
    fun nearbyScreenAutoStartsReceivingAndShowsWifiIpAddress() {
        val repo = FakeLocalSendRepository()
        val webDav = FakeWebDavController()
        val vm = NearbyViewModel(repo, FakeSourceRepo(), webDav)

        composeRule.setContent {
            TestHost {
                NearbyScreen(viewModel = vm)
            }
        }

        composeRule.waitUntil(timeoutMillis = 3_000L) {
            composeRule.onAllNodesWithText("This device on Wi-Fi: 10.62.68.109:53317")
                .fetchSemanticsNodes()
                .isNotEmpty()
        }
        assertTrue(repo.state.value.receivingEnabled)
        composeRule.onNodeWithText("This device on Wi-Fi: 10.62.68.109:53317").assertExists()
        composeRule.onNodeWithText("Share via Browser & WebDAV").assertExists()
        composeRule.onNodeWithText("Off").assertExists()
        composeRule.onNodeWithText("Start WebDAV").performClick()
        composeRule.waitUntil(timeoutMillis = 3_000L) {
            composeRule.onAllNodesWithText("Running")
                .fetchSemanticsNodes()
                .isNotEmpty()
        }
        composeRule.onNodeWithText("http://10.62.68.109:8551/dav/tok123/").assertExists()
    }

    @Test
    fun nearbyScreenRequestsLocalNetworkPermissionOnAndroid() {
        val repo = FakeLocalSendRepository()
        val vm = NearbyViewModel(repo, FakeSourceRepo())
        val requested = mutableListOf<AppPermission>()

        composeRule.setContent {
            TestHost(
                requiresPerm = true,
                onRequestPermissions = { perms -> requested += perms }
            ) {
                NearbyScreen(viewModel = vm)
            }
        }

        composeRule.waitUntil(timeoutMillis = 3_000L) {
            AppPermission.LOCAL_NETWORK in requested
        }
        assertTrue(AppPermission.LOCAL_NETWORK in requested)
    }

    @Test
    fun nearbyScreenShowsSavePathOpensCompletedFileAndOpensInAppPicker() {
        val tempFile = Files.createTempFile("arzhiva-ui-rx-", "-vacation.jpg").toFile().apply {
            writeText("img")
            deleteOnExit()
        }
        val repo = FakeLocalSendRepository().apply {
            seedRichUiState(tempFile)
        }
        val sources = FakeSourceRepo(
            photoEntries = listOf(
                StorageEntry(
                    entryId = "p1",
                    sourceId = "local:device",
                    sourceType = StorageProviderType.LOCAL,
                    parentPath = tempFile.parent.orEmpty(),
                    path = tempFile.absolutePath,
                    name = tempFile.name,
                    isDirectory = false,
                    sizeBytes = tempFile.length(),
                    mimeType = "image/jpeg",
                    localPath = tempFile.absolutePath
                )
            )
        )
        val vm = NearbyViewModel(repo, sources)
        var openedLocalPath: String? = null

        composeRule.setContent {
            // Constrain height to compact 560.dp Desktop viewport to verify picker Send CTA never clips off-screen.
            Box(modifier = Modifier.size(960.dp, 560.dp)) {
                TestHost {
                    NearbyScreen(
                        onOpenLocalFile = { openedLocalPath = it },
                        viewModel = vm
                    )
                }
            }
        }

        composeRule.waitUntil(timeoutMillis = 3_000L) {
            composeRule.onAllNodesWithText("/storage/emulated/0/Download/ARZHIVA")
                .fetchSemanticsNodes()
                .isNotEmpty()
        }
        composeRule.onNodeWithText("Incoming files save to").assertExists()
        composeRule.onNodeWithText("/storage/emulated/0/Download/ARZHIVA").assertExists()
        composeRule.onNodeWithText("Saved in: /storage/emulated/0/Download/ARZHIVA").assertExists()

        // Click completed incoming transfer row to open received file in preview.
        composeRule.onNodeWithText(tempFile.name).performClick()
        assertEquals(tempFile.absolutePath, openedLocalPath)

        // Click Send Files -> opens ARZHIVA in-app multi-source file picker dialog.
        composeRule.onNodeWithText("Send Files").performClick()
        composeRule.waitUntil(timeoutMillis = 3_000L) {
            composeRule.onAllNodesWithText(tempFile.name)
                .fetchSemanticsNodes()
                .size >= 2
        }
        // Add a brand-new photo on disk and click the visible Refresh button in the picker.
        val freshPhoto = StorageEntry(
            entryId = "p2",
            sourceId = "local:device",
            sourceType = StorageProviderType.LOCAL,
            parentPath = tempFile.parent.orEmpty(),
            path = "${tempFile.parent}/IMG_NEW_CAMERA.jpg",
            name = "IMG_NEW_CAMERA.jpg",
            isDirectory = false,
            sizeBytes = 2048L,
            mimeType = "image/jpeg",
            localPath = tempFile.absolutePath
        )
        sources.photoEntries = listOf(freshPhoto) + sources.photoEntries
        composeRule.onNodeWithContentDescription("Refresh files").assertIsDisplayed().performClick()
        composeRule.waitUntil(timeoutMillis = 3_000L) {
            composeRule.onAllNodesWithText("IMG_NEW_CAMERA.jpg")
                .fetchSemanticsNodes()
                .isNotEmpty()
        }
        // Select the file in picker and verify "Send (1)" button is displayed (not clipped off bottom!) and clickable.
        composeRule.onAllNodesWithText(tempFile.name)[1].performClick()
        composeRule.onNodeWithText("Send (1)").assertIsDisplayed()
        composeRule.onNodeWithText("System Picker").assertIsDisplayed()
        composeRule.onNodeWithText("Send (1)").performClick()
        composeRule.waitUntil(timeoutMillis = 3_000L) {
            repo.sentEntries.size == 1
        }
        assertEquals(tempFile.name, repo.sentEntries.single().name)
    }

    @Composable
    private fun TestHost(
        requiresPerm: Boolean = false,
        supportsCameraScan: Boolean = true,
        qrScanResult: QrScanResult = QrScanResult.Canceled,
        onRequestPermissions: (List<AppPermission>) -> Unit = {},
        content: @Composable () -> Unit
    ) {
        val caps = object : PlatformCapabilities {
            override val supportsAutoBackup = false
            override val supportsBackupConditions = false
            override val supportsStartWithComputer = true
            override val requiresPermissions = requiresPerm
            override val supportsPullToRefresh = false
            override val supportsAppLock = false
            override val supportsScreenCaptureBlocking = false
            override val supportsDynamicColor = false
            override val usesPointerSelection = !requiresPerm
            override val usesRemoteControl = false
        }
        CompositionLocalProvider(
            LocalPlatformCapabilities provides caps,
            LocalBottomBarInset provides 0.dp,
            LocalPermissionRequester provides PermissionRequester { perms, cb ->
                onRequestPermissions(perms)
                cb()
            },
            LocalQrScanner provides object : QrScanner {
                override val supportsCameraScan = supportsCameraScan
                override fun scan(onResult: (QrScanResult) -> Unit) = onResult(qrScanResult)
            },
            LocalImagePicker provides ImagePicker { it(PickResult.Canceled) },
            LocalMultiFilePicker provides MultiFilePicker { it(emptyList()) },
            LocalSystemScreens provides object : SystemScreens {
                override fun openAppSettings() = Unit
                override fun openAllFilesAccess() = Unit
                override fun openBatteryOptimization() = Unit
            }
        ) {
            ArzhivaTheme(darkTheme = true) {
                ArzhivaAmbientCanvas(modifier = Modifier.fillMaxSize()) {
                    content()
                }
            }
        }
    }

    private class FakeDeviceSyncRepository(
        private val hasCredentials: Boolean,
        initialDiscovered: List<DiscoveredPairingHost> = listOf(
            DiscoveredPairingHost("Other-PC", "10.62.68.84", 45822)
        ),
        initialSynced: List<SyncedDeviceRecord> = emptyList()
    ) : DeviceSyncRepository {
        private val _hostSession = MutableStateFlow(DevicePairingHostSession())
        override val hostSession: StateFlow<DevicePairingHostSession> = _hostSession.asStateFlow()

        private val _receiveSession = MutableStateFlow(DevicePairingReceiveSession())
        override val receiveSession: StateFlow<DevicePairingReceiveSession> = _receiveSession.asStateFlow()

        private val _incomingImported = MutableStateFlow<DevicePairingImportResult?>(null)
        override val incomingImported: StateFlow<DevicePairingImportResult?> = _incomingImported.asStateFlow()

        private val _discovered = MutableStateFlow(initialDiscovered)
        override val discoveredHosts: StateFlow<List<DiscoveredPairingHost>> = _discovered.asStateFlow()

        private val _scanning = MutableStateFlow(false)
        override val scanning: StateFlow<Boolean> = _scanning.asStateFlow()

        private val _syncedDevices = MutableStateFlow(initialSynced)
        override val syncedDevices: StateFlow<List<SyncedDeviceRecord>> = _syncedDevices.asStateFlow()

        var stoppedHosting = false
        var startedReceiving = false
        var stoppedReceiving = false
        var scannedNearby = false
        var lastPushedReceiver: String? = null
        var lastPushedQrUri: String? = null

        override suspend fun forgetSyncedDevice(deviceName: String) {
            _syncedDevices.update { list -> list.filterNot { it.deviceName == deviceName } }
        }

        fun emitIncomingImport(result: DevicePairingImportResult) {
            _incomingImported.value = result
        }

        override suspend fun startHosting(includeEncryptionKey: Boolean): AppResult<DevicePairingHostSession> {
            if (!hasCredentials) {
                return AppResult.Failure(
                    AppError.UnsupportedOperation("Sign in with your Telegram API keys before pairing another device.")
                )
            }
            val token = "${DevicePairingCodec.TOKEN_PREFIX}sample-token"
            val session = DevicePairingHostSession(
                active = true,
                pin = "123456",
                offlineToken = token,
                qrUri = DevicePairingCodec.toQrUri(token),
                endpoints = listOf("10.62.68.109:45822"),
                tcpPort = 45822,
                includeEncryptionKey = includeEncryptionKey,
                hasEncryptionKeyAvailable = true
            )
            _hostSession.value = session
            return AppResult.Success(session)
        }

        override fun stopHosting() {
            stoppedHosting = true
            _hostSession.value = DevicePairingHostSession()
        }

        override suspend fun startReceivingSession(): AppResult<DevicePairingReceiveSession> {
            startedReceiving = true
            val session = DevicePairingReceiveSession(
                active = true,
                pin = "778899",
                qrUri = DevicePairingCodec.toPushQrUri(
                    hosts = listOf("10.62.68.109"),
                    port = 45822,
                    pin = "778899",
                    deviceName = "Linux-Laptop"
                ),
                endpoints = listOf("10.62.68.109:45822"),
                tcpPort = 45822
            )
            _receiveSession.value = session
            return AppResult.Success(session)
        }

        override fun stopReceivingSession() {
            stoppedReceiving = true
            _receiveSession.value = DevicePairingReceiveSession()
        }

        override suspend fun scanNearbyHosts() {
            scannedNearby = true
        }

        override suspend fun importFromLan(address: String, port: Int, pin: String) =
            AppResult.Success(DevicePairingImportResult("Peer", true, -100L, true))

        override suspend fun importFromToken(token: String, pin: String) =
            AppResult.Success(DevicePairingImportResult("Peer", true, -100L, true))

        override suspend fun pushToReceiver(
            address: String,
            port: Int,
            pin: String,
            includeEncryptionKey: Boolean
        ): AppResult<String> {
            lastPushedReceiver = "$address:$port@$pin"
            val matchedName = _discovered.value.firstOrNull {
                it.address == address && it.port == port
            }?.deviceName ?: address
            return AppResult.Success(matchedName)
        }

        override suspend fun pushToQrUri(
            qrUri: String,
            includeEncryptionKey: Boolean
        ): AppResult<String> {
            lastPushedQrUri = qrUri
            val target = DevicePairingCodec.parsePushQrUri(qrUri)
                ?: return AppResult.Failure(AppError.UnsupportedOperation("Bad QR"))
            return AppResult.Success(target.deviceName)
        }
    }

    private class FakeWebDavController : LocalWebDavController {
        private val _state = MutableStateFlow(
            LocalWebDavState(supported = true, running = false, port = 8551, lanAccessEnabled = true)
        )
        override val state: StateFlow<LocalWebDavState> = _state.asStateFlow()

        override fun start(port: Int): Boolean {
            _state.value = LocalWebDavState(
                supported = true,
                running = true,
                port = port,
                endpointUrl = "http://127.0.0.1:$port/dav/tok123/",
                lanAccessEnabled = true,
                lanUrls = listOf("http://10.62.68.109:$port/dav/tok123/")
            )
            return true
        }

        override fun stop() {
            _state.update { it.copy(running = false, endpointUrl = null, lanUrls = emptyList()) }
        }

        override fun regenerateToken(): String? = "tok123"
        override fun setLanAccessEnabled(enabled: Boolean) {
            _state.update { it.copy(lanAccessEnabled = enabled) }
        }
    }

    private class FakeLocalSendRepository : LocalSendRepository {
        private val _state = MutableStateFlow(
            LocalSendState(
                receivingEnabled = false,
                deviceAlias = "Linux-Laptop",
                port = 53317,
                localAddresses = listOf("10.62.68.109")
            )
        )
        override val state: StateFlow<LocalSendState> = _state.asStateFlow()

        val sentEntries = mutableListOf<StorageEntry>()

        fun seedRichUiState(receivedFile: File) {
            val peer = LocalSendPeer("Galaxy S24", "SM-S928B", LocalSendDeviceType.MOBILE, "fp-phone", "192.168.100.47", 53317, "http")
            val transfer = LocalSendTransferItem(
                sessionId = "s-in-1",
                peerAlias = "Galaxy S24",
                isIncoming = true,
                fileNames = listOf(receivedFile.name),
                totalBytes = receivedFile.length(),
                transferredBytes = receivedFile.length(),
                status = LocalSendTransferStatus.COMPLETED,
                savedPaths = listOf(receivedFile.absolutePath),
                destinationLabel = "/storage/emulated/0/Download/ARZHIVA"
            )
            _state.update {
                it.copy(
                    resolvedDestinationPath = "/storage/emulated/0/Download/ARZHIVA",
                    peers = listOf(peer),
                    transfers = listOf(transfer)
                )
            }
        }

        override suspend fun startReceiving(preferredPort: Int): AppResult<Unit> {
            _state.update { it.copy(receivingEnabled = true, port = preferredPort) }
            return AppResult.Success(Unit)
        }

        override suspend fun stopReceiving() {
            _state.update { it.copy(receivingEnabled = false) }
        }

        override suspend fun setQuickSave(enabled: Boolean) = Unit
        override suspend fun setDeviceAlias(alias: String) = Unit
        override suspend fun setPinCode(pin: String?) = Unit
        override suspend fun setDestination(destination: LocalSendDestination) = Unit
        override suspend fun scanPeers() = Unit
        override suspend fun probePeer(ipAddress: String, port: Int, protocol: String) =
            AppResult.Success(LocalSendPeer("P", "D", LocalSendDeviceType.MOBILE, "f", ipAddress, port, protocol))
        override suspend fun respondToIncoming(sessionId: String, accept: Boolean) = Unit
        override suspend fun sendLocalFiles(peer: LocalSendPeer, filePaths: List<String>, pin: String?) = AppResult.Success("1")
        override suspend fun sendStorageEntries(peer: LocalSendPeer, sourceId: String, entries: List<StorageEntry>, pin: String?): AppResult<String> {
            sentEntries += entries
            return AppResult.Success("2")
        }
        override suspend fun cancelTransfer(sessionId: String) = Unit
    }

    private class FakeSourceRepo(
        var photoEntries: List<StorageEntry> = emptyList()
    ) : StorageSourceRepository {
        private val local = StorageSource("local:device", StorageProviderType.LOCAL, "This Device")
        override fun observeSources(): Flow<List<StorageSource>> = flowOf(listOf(local))
        override fun observeEnabledSources(): Flow<List<StorageSource>> = flowOf(listOf(local))
        override suspend fun getSources() = listOf(local)
        override suspend fun getSource(id: String) = local
        override suspend fun ensureLocalSource() = local
        override suspend fun addOrUpdateSource(source: StorageSource, rawSecretJson: String?) = AppResult.Success(source)
        override suspend fun getDecryptedSecret(source: StorageSource): String? = null
        override suspend fun renameSource(id: String, newName: String) = AppResult.Success(Unit)
        override suspend fun setDefaultSource(id: String) = AppResult.Success(Unit)
        override suspend fun removeSource(id: String) = AppResult.Success(Unit)
        override suspend fun testConnection(source: StorageSource, rawSecretJson: String?) = AppResult.Success(Unit)
        override suspend fun listEntries(sourceId: String, path: String, includeHidden: Boolean) = AppResult.Success(emptyList<StorageEntry>())
        override suspend fun scanLocalCategory(
            sourceId: String,
            category: com.arzhiva.domain.storage.DeviceFileCategory,
            includeHidden: Boolean,
            limit: Int
        ) = AppResult.Success(
            if (category == com.arzhiva.domain.storage.DeviceFileCategory.PHOTOS) photoEntries else emptyList()
        )
        override suspend fun createFolder(sourceId: String, parentPath: String, name: String) = error("unused")
        override suspend fun renameEntry(sourceId: String, path: String, newName: String) = error("unused")
        override suspend fun deleteEntry(sourceId: String, path: String) = AppResult.Success(Unit)
        override suspend fun moveEntry(sourceId: String, sourcePath: String, targetParentPath: String) = error("unused")
        override suspend fun indexEntryLocation(entry: StorageEntry, sha256: String?) = Unit
        override fun observeLocationsForHash(sha256: String) = flowOf(emptyList<FileLocationBadge>())
        override suspend fun locationsForHash(sha256: String) = emptyList<FileLocationBadge>()
        override fun observeAllLocations() = flowOf(emptyList<FileLocationBadge>())
    }
}
