package com.arzhiva.data.repository

import androidx.room.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import com.arzhiva.core.crypto.StreamCrypto
import com.arzhiva.core.crypto.WrappedKeyRepository
import com.arzhiva.core.files.NoteStore
import com.arzhiva.data.local.database.TeleDriveDatabase
import com.arzhiva.data.remote.telegram.ManifestCodec
import com.arzhiva.data.remote.telegram.RemoteFileManifest
import com.arzhiva.domain.model.UserPreferences
import com.arzhiva.testing.unused
import java.io.File
import kotlinx.coroutines.Dispatchers
import com.arzhiva.data.sync.ActiveChannel
import com.arzhiva.data.sync.ChannelOwnership
import com.arzhiva.data.sync.FolderMerger
import com.arzhiva.data.sync.FolderPathResolver
import com.arzhiva.data.sync.FolderStateSynchronizer
import com.arzhiva.data.sync.IndexSnapshot

internal class SyncHarness : AutoCloseable {
    private val dbFile = File.createTempFile("teledrive-sync", ".db")
    val database: TeleDriveDatabase = Room.databaseBuilder<TeleDriveDatabase>(name = dbFile.absolutePath)
        .setDriver(BundledSQLiteDriver())
        .setQueryCoroutineContext(Dispatchers.IO)
        .build()

    val settings = FakeSettings(UserPreferences(storageChatId = TEST_CHAT))
    val telegram = FakeTelegram()
    val scheduler = CountingScheduler()
    val codec = ManifestCodec(
        StreamCrypto(),
        object : WrappedKeyRepository by unused() {
            override fun exists(name: String): Boolean = false
        }
    )
    val activeChannel = ActiveChannel(settings)
    val folderPaths = FolderPathResolver(
        database.folderDao(),
        activeChannel,
        database.folderTombstoneDao()
    )
    val storagePaths = FakeStoragePaths()
    val folderMerger = FolderMerger(
        database.folderDao(),
        database.fileDao(),
        database.folderTombstoneDao(),
        database
    )
    val folderState = FolderStateSynchronizer(
        storagePaths,
        telegram,
        database.folderDao(),
        database.folderTombstoneDao(),
        settings,
        StreamCrypto(),
        unused<WrappedKeyRepository>(),
        folderMerger
    )
    val indexSnapshot = IndexSnapshot(storagePaths, telegram, folderState)
    val noteStore = NoteStore(storagePaths)

    fun newSync() = SyncRepositoryImpl(
        telegramClient = telegram,
        fileDao = database.fileDao(),
        manifestCodec = codec,
        pendingDeleteDao = database.pendingDeleteDao(),
        filePartDao = database.filePartDao(),
        folderDao = database.folderDao(),
        folderPathResolver = folderPaths,
        activeChannel = activeChannel,
        channelOwnership = ChannelOwnership(
            database.fileDao(),
            database.folderDao(),
            database.exclusionDao()
        ),
        folderStateSynchronizer = folderState,
        folderMerger = folderMerger,
        indexSnapshot = indexSnapshot,
        publishScheduler = scheduler,
        settingsRepository = settings,
        noteStore = noteStore,
        transferDao = database.transferDao(),
        database = database
    )

    fun caption(manifest: RemoteFileManifest) = codec.encode(manifest, encrypt = false)

    override fun close() {
        database.close()
        dbFile.delete()
        telegram.cleanUp()
        storagePaths.cacheDir.deleteRecursively()
        storagePaths.filesDir.deleteRecursively()
    }
}
