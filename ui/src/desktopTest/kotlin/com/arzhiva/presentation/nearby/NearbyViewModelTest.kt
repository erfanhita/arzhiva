package com.arzhiva.presentation.nearby

import com.arzhiva.core.common.AppResult
import com.arzhiva.domain.localsend.LocalSendDestination
import com.arzhiva.domain.localsend.LocalSendDeviceType
import com.arzhiva.domain.localsend.LocalSendPeer
import com.arzhiva.domain.localsend.LocalSendRepository
import com.arzhiva.domain.localsend.LocalSendState
import com.arzhiva.domain.repository.StorageSourceRepository
import com.arzhiva.domain.storage.DeviceFileCategory
import com.arzhiva.domain.storage.FileLocationBadge
import com.arzhiva.domain.storage.StorageEntry
import com.arzhiva.domain.storage.StorageProviderType
import com.arzhiva.domain.storage.StorageSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class NearbyViewModelTest {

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
    fun `toggles receiving, probes manual peer, and updates destination`() = runTest(dispatcher) {
        val repo = FakeLocalSendRepository()
        val sources = FakeSourceRepository()
        val vm = NearbyViewModel(repo, sources)
        advanceUntilIdle()

        vm.toggleReceiving(true)
        advanceUntilIdle()
        assertTrue(vm.state.value.receivingEnabled)

        vm.setQuickSave(true)
        advanceUntilIdle()
        assertTrue(vm.state.value.quickSave)

        vm.connectManualPeer("192.168.1.55", "53317")
        advanceUntilIdle()
        assertEquals("192.168.1.55", vm.selectedPeer.value?.ipAddress)

        val dest = LocalSendDestination.StorageSourceTarget("tg:1", "", "Main Vault")
        vm.setDestination(dest)
        advanceUntilIdle()
        assertEquals(dest, vm.state.value.destination)
    }

    @Test
    fun `auto-enables receiving on initialization and respects manual disable`() = runTest(dispatcher) {
        val repo = FakeLocalSendRepository()
        val sources = FakeSourceRepository()
        val vm = NearbyViewModel(repo, sources)
        advanceUntilIdle()
        assertTrue(vm.state.value.receivingEnabled)

        vm.toggleReceiving(false)
        advanceUntilIdle()
        vm.ensureDiscoveryActive()
        advanceUntilIdle()
        assertTrue(!vm.state.value.receivingEnabled)
    }

    @Test
    fun `in-app picker loads categories, toggles multi-select, and dispatches storage entries`() = runTest(dispatcher) {
        val repo = FakeLocalSendRepository()
        val photo1 = StorageEntry(
            entryId = "p1",
            sourceId = "local:device",
            sourceType = StorageProviderType.LOCAL,
            parentPath = "/storage/emulated/0/DCIM",
            path = "/storage/emulated/0/DCIM/img1.jpg",
            name = "img1.jpg",
            isDirectory = false,
            sizeBytes = 2048L,
            mimeType = "image/jpeg",
            localPath = "/storage/emulated/0/DCIM/img1.jpg"
        )
        val photo2 = StorageEntry(
            entryId = "p2",
            sourceId = "local:device",
            sourceType = StorageProviderType.LOCAL,
            parentPath = "/storage/emulated/0/DCIM",
            path = "/storage/emulated/0/DCIM/img2.png",
            name = "img2.png",
            isDirectory = false,
            sizeBytes = 4096L,
            mimeType = "image/png",
            localPath = "/storage/emulated/0/DCIM/img2.png"
        )
        val sources = FakeSourceRepository(
            photoEntries = listOf(photo1, photo2)
        )
        val vm = NearbyViewModel(repo, sources)
        advanceUntilIdle()

        val peer = LocalSendPeer("Laptop", "Linux", LocalSendDeviceType.DESKTOP, "fp1", "192.168.100.15", 53317, "http")
        vm.openFilePicker(peer)
        advanceUntilIdle()

        val openState = vm.pickerState.value
        assertEquals(2, openState?.entries?.size)
        vm.togglePickerEntry(photo1)
        vm.togglePickerEntry(photo2)
        assertEquals(2, vm.pickerState.value?.selectedCount)

        vm.sendSelectedPickerEntries()
        advanceUntilIdle()
        assertEquals(null, vm.pickerState.value)
        assertEquals(listOf("img1.jpg", "img2.png"), repo.sentEntries.map { it.name })
    }

    private class FakeLocalSendRepository : LocalSendRepository {
        private val _state = MutableStateFlow(LocalSendState())
        override val state: StateFlow<LocalSendState> = _state.asStateFlow()

        override suspend fun startReceiving(preferredPort: Int): AppResult<Unit> {
            _state.update { it.copy(receivingEnabled = true, port = preferredPort) }
            return AppResult.Success(Unit)
        }

        override suspend fun stopReceiving() {
            _state.update { it.copy(receivingEnabled = false) }
        }

        override suspend fun setQuickSave(enabled: Boolean) {
            _state.update { it.copy(quickSave = enabled) }
        }

        override suspend fun setDeviceAlias(alias: String) {
            _state.update { it.copy(deviceAlias = alias) }
        }

        override suspend fun setPinCode(pin: String?) {
            _state.update { it.copy(pinCode = pin) }
        }

        override suspend fun setDestination(destination: LocalSendDestination) {
            _state.update { it.copy(destination = destination) }
        }

        override suspend fun scanPeers() = Unit

        override suspend fun probePeer(ipAddress: String, port: Int, protocol: String): AppResult<LocalSendPeer> {
            val peer = LocalSendPeer("Manual Peer", "Desktop", LocalSendDeviceType.DESKTOP, "fp", ipAddress, port, protocol)
            _state.update { it.copy(peers = listOf(peer)) }
            return AppResult.Success(peer)
        }

        val sentEntries = mutableListOf<StorageEntry>()

        override suspend fun respondToIncoming(sessionId: String, accept: Boolean) = Unit
        override suspend fun sendLocalFiles(peer: LocalSendPeer, filePaths: List<String>, pin: String?) = AppResult.Success("s1")
        override suspend fun sendStorageEntries(peer: LocalSendPeer, sourceId: String, entries: List<StorageEntry>, pin: String?): AppResult<String> {
            sentEntries += entries
            return AppResult.Success("s2")
        }
        override suspend fun cancelTransfer(sessionId: String) = Unit
    }

    private class FakeSourceRepository(
        private val photoEntries: List<StorageEntry> = emptyList()
    ) : StorageSourceRepository {
        private val local = StorageSource("local:device", StorageProviderType.LOCAL, "This Device")
        override fun observeSources(): Flow<List<StorageSource>> = flowOf(listOf(local))
        override fun observeEnabledSources(): Flow<List<StorageSource>> = flowOf(listOf(local))
        override suspend fun getSources() = listOf(local)
        override suspend fun getSource(id: String) = if (id == local.id) local else null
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
            category: DeviceFileCategory,
            includeHidden: Boolean,
            limit: Int
        ) = AppResult.Success(if (category == DeviceFileCategory.PHOTOS) photoEntries else emptyList())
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
