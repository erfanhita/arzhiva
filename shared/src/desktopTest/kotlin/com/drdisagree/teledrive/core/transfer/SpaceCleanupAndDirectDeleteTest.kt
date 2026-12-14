package com.drdisagree.teledrive.core.transfer

import com.drdisagree.teledrive.core.common.AppResult
import com.drdisagree.teledrive.core.crypto.CryptoKeys
import com.drdisagree.teledrive.core.crypto.SecureFileDeleter
import com.drdisagree.teledrive.core.crypto.StreamCrypto
import com.drdisagree.teledrive.core.crypto.WrappedKeyRepository
import com.drdisagree.teledrive.core.dispatchers.DispatcherProvider
import com.drdisagree.teledrive.core.files.AppStoragePaths
import com.drdisagree.teledrive.core.files.FileImporter
import com.drdisagree.teledrive.core.files.LocalCleanup
import com.drdisagree.teledrive.core.files.LocalCopyDeleter
import com.drdisagree.teledrive.core.files.StorageInspector
import com.drdisagree.teledrive.core.media.MediaPart
import com.drdisagree.teledrive.core.media.ThumbnailMemoryCache
import com.drdisagree.teledrive.core.media.ThumbnailStore
import com.drdisagree.teledrive.core.telegram.RemoteDocument
import com.drdisagree.teledrive.core.telegram.TelegramClient
import com.drdisagree.teledrive.core.telegram.TelegramDownloadEvent
import com.drdisagree.teledrive.core.telegram.TelegramFileInfo
import com.drdisagree.teledrive.core.telegram.TelegramLimits
import com.drdisagree.teledrive.core.telegram.TelegramUploadEvent
import com.drdisagree.teledrive.data.local.entity.FileEntity
import com.drdisagree.teledrive.data.local.entity.FolderEntity
import com.drdisagree.teledrive.data.local.entity.TransferEntity
import com.drdisagree.teledrive.data.remote.telegram.ManifestCodec
import com.drdisagree.teledrive.data.repository.CacheRepositoryImpl
import com.drdisagree.teledrive.data.repository.FakeSettings
import com.drdisagree.teledrive.data.repository.SyncHarness
import com.drdisagree.teledrive.data.repository.TEST_CHAT
import com.drdisagree.teledrive.data.repository.TransferRepositoryImpl
import com.drdisagree.teledrive.data.repository.TrashRepositoryImpl
import com.drdisagree.teledrive.data.sync.ActiveChannel
import com.drdisagree.teledrive.data.sync.FolderPathResolver
import com.drdisagree.teledrive.domain.model.BackupState
import com.drdisagree.teledrive.domain.model.FileCategory
import com.drdisagree.teledrive.domain.model.TransferState
import com.drdisagree.teledrive.domain.model.TransferType
import com.drdisagree.teledrive.domain.model.UserPreferences
import com.drdisagree.teledrive.domain.repository.TransferRepository
import com.drdisagree.teledrive.domain.usecase.ValidateUploadUseCase
import com.drdisagree.teledrive.testing.unused
import java.io.File
import java.nio.file.Files
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import kotlin.random.Random
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SpaceCleanupAndDirectDeleteTest {

    private val harness = SyncHarness()
    private val database = harness.database
    private val workDir: File = Files.createTempDirectory("space-cleanup").toFile()

    @After
    fun tearDown() {
        harness.close()
        workDir.deleteRecursively()
    }

    @Test
    fun `StorageInspector and CacheRepository enforceLimit clean scratch and trim idle tdlib cache`() =
        runBlocking {
            val paths = harness.storagePaths
            val inspector = StorageInspector(paths)
            val unreferencedCross = File(paths.cacheDir, "cross_imports/unref.bin").apply {
                parentFile!!.mkdirs()
                writeBytes(ByteArray(512))
            }
            val referencedCross = File(paths.cacheDir, "cross_imports/kept.bin").apply {
                parentFile!!.mkdirs()
                writeBytes(ByteArray(256))
            }
            val uploadThumb = File(paths.cacheDir, "upload-thumbs/f-kept.jpg").apply {
                parentFile!!.mkdirs()
                writeBytes(ByteArray(512))
            }
            val localVideoThumb = File(paths.cacheDir, "local-video-thumbs/v1.jpg").apply {
                parentFile!!.mkdirs()
                writeBytes(ByteArray(512))
            }
            File(paths.cacheDir, "staging/in-flight.tmp").apply {
                parentFile!!.mkdirs()
                writeBytes(ByteArray(512))
            }
            assertTrue(inspector.isStagedPath(unreferencedCross.absolutePath))

            database.fileDao().upsert(
                fileEntity(
                    id = "f-kept",
                    folderId = null,
                    localPath = referencedCross.absolutePath,
                    messageId = null
                )
            )
            val activeTransfer = TransferEntity(
                id = "t-active",
                type = TransferType.UPLOAD,
                fileId = "f-kept",
                displayName = "kept.bin",
                localPath = referencedCross.absolutePath,
                chatId = TEST_CHAT,
                messageId = null,
                remoteFileId = null,
                sizeBytes = 256L,
                state = TransferState.RUNNING,
                createdAt = 1L,
                updatedAt = 1L
            )
            database.transferDao().upsert(activeTransfer)

            val tdlibClears = AtomicInteger(0)
            val telegram = object : TelegramClient by unused() {
                override suspend fun clearDownloadedFiles() {
                    tdlibClears.incrementAndGet()
                }
            }
            val cacheRepo = CacheRepositoryImpl(
                storagePaths = paths,
                telegramClient = telegram,
                cacheDao = database.cacheDao(),
                thumbnailDao = database.thumbnailDao(),
                storageInspector = inspector,
                thumbnailMemoryCache = object : ThumbnailMemoryCache {
                    override fun remove(fileId: String) = Unit
                    override fun clear() = Unit
                },
                fileDao = database.fileDao(),
                transferDao = database.transferDao()
            )

            // Active transfer must prevent clearing TDLib cache while scratch & stale thumbs still prune.
            cacheRepo.enforceLimit(maxBytes = 100L)
            assertFalse(unreferencedCross.exists())
            assertTrue(referencedCross.exists())
            assertFalse(uploadThumb.exists())
            assertFalse(localVideoThumb.exists())
            assertEquals(0, tdlibClears.get())

            // Once transfers go idle and usage still exceeds maxBytes, TDLib cache trim is invoked.
            database.transferDao().upsert(
                activeTransfer.copy(state = TransferState.COMPLETED, completedAt = 2L, updatedAt = 2L)
            )
            cacheRepo.enforceLimit(maxBytes = 100L)
            assertEquals(1, tdlibClears.get())
        }

    @Test
    fun `TransferExecutor deletes non-staged source file only on move upload and clears upload thumb`() =
        runBlocking {
            val keepFile = File(workDir, "keep-doc.bin").apply {
                writeBytes(Random(7).nextBytes(64 * 1024))
            }
            val moveFile = File(workDir, "move-doc.bin").apply {
                writeBytes(Random(11).nextBytes(64 * 1024))
            }
            database.fileDao().upsert(
                fileEntity("f-keep", null, keepFile.absolutePath, null, keepFile.length(), BackupState.QUEUED)
            )
            database.fileDao().upsert(
                fileEntity("f-move", null, moveFile.absolutePath, null, moveFile.length(), BackupState.QUEUED)
            )

            val cacheDir = File(workDir, "cache").apply { mkdirs() }
            val paths = object : AppStoragePaths by unused() {
                override val filesDir: File = workDir
                override val cacheDir: File = cacheDir
            }
            val keepThumb = File(cacheDir, "upload-thumbs/f-keep.jpg").apply {
                parentFile!!.mkdirs()
                writeBytes(byteArrayOf(1, 2, 3))
            }
            val moveThumb = File(cacheDir, "upload-thumbs/f-move.jpg").apply {
                parentFile!!.mkdirs()
                writeBytes(byteArrayOf(4, 5, 6))
            }

            val deletedPaths = mutableListOf<String>()
            val deleter = object : LocalCopyDeleter {
                override fun delete(paths: List<String>): LocalCleanup {
                    var count = 0
                    paths.forEach { p ->
                        if (File(p).delete()) {
                            deletedPaths += p
                            count++
                        }
                    }
                    return LocalCleanup(deletedCount = count)
                }

                override fun needsUserConsent(): Boolean = false
                override fun isGone(path: String): Boolean = !File(path).exists()
            }

            val uploaded = File(workDir, "uploaded.tde")
            val msgSeq = AtomicLong(10L)
            val key = ByteArray(32) { (it + 3).toByte() }
            val keys = object : WrappedKeyRepository {
                override fun getOrCreate(name: String, sizeBytes: Int) = key
                override fun wasRecreated(name: String) = false
                override fun get(name: String) = if (name == CryptoKeys.CONTENT) key else null
                override fun exists(name: String) = true
                override fun store(name: String, key: ByteArray) = Unit
            }
            val settings = FakeSettings(
                UserPreferences(
                    storageChatId = 1L,
                    encryptFiles = true,
                    keyBackupCreated = true,
                    deleteAfterUpload = false
                )
            )
            val telegram = object : TelegramClient by unused() {
                override suspend fun getLimits() = TelegramLimits.REGULAR

                override fun uploadDocument(
                    chatId: Long,
                    localPath: String,
                    fileName: String,
                    mimeType: String,
                    caption: String,
                    thumbnailPath: String?
                ): Flow<TelegramUploadEvent> {
                    File(localPath).copyTo(uploaded, overwrite = true)
                    val msgId = msgSeq.incrementAndGet()
                    return flowOf(
                        TelegramUploadEvent.Completed(
                            RemoteDocument(
                                chatId = chatId,
                                messageId = msgId,
                                remoteFileId = "r-$msgId",
                                uniqueFileId = "u-$msgId",
                                fileName = fileName,
                                mimeType = mimeType,
                                sizeBytes = uploaded.length(),
                                caption = caption,
                                dateSeconds = 1
                            )
                        )
                    )
                }

                override suspend fun getDocument(chatId: Long, messageId: Long) = RemoteDocument(
                    chatId = chatId,
                    messageId = messageId,
                    remoteFileId = "r-$messageId",
                    uniqueFileId = "u-$messageId",
                    fileName = "uploaded.tde",
                    mimeType = "application/octet-stream",
                    sizeBytes = uploaded.length(),
                    caption = "",
                    dateSeconds = 1
                )

                override suspend fun resolveFile(remoteFileId: String) = telegramFileInfo(uploaded.length())
                override suspend fun getFileInfo(fileId: Int) = telegramFileInfo(uploaded.length())
                override suspend fun requestFileRange(fileId: Int, offset: Long, limit: Long) = Unit
                override suspend fun readFilePart(fileId: Int, offset: Long, count: Long): ByteArray =
                    uploaded.readBytes().copyOfRange(offset.toInt(), (offset + count).toInt())

                override fun fileUpdates(fileId: Int): Flow<TelegramFileInfo> = emptyFlow()
                override suspend fun cancelFileDownload(fileId: Int) = Unit
                override suspend fun deleteLocalCopy(remoteFileId: String) = Unit
            }

            val transferRepo = TransferRepositoryImpl(
                transferDao = database.transferDao(),
                fileDao = database.fileDao(),
                telegramClient = telegram,
                transferScheduler = NoOpTransferScheduler(),
                settingsRepository = settings,
                validateUpload = ValidateUploadUseCase(),
                storageInspector = StorageInspector(paths),
                backupSessionTracker = NoOpBackupSessionTracker()
            )
            val keepTransferId = (transferRepo.enqueueUpload("f-keep") as AppResult.Success).value
            val moveTransferId = (transferRepo.enqueueMoveUpload("f-move") as AppResult.Success).value
            assertFalse(database.transferDao().byId(keepTransferId)!!.deleteAfterUpload)
            assertTrue(database.transferDao().byId(moveTransferId)!!.deleteAfterUpload)

            val executor = buildExecutor(paths, settings, telegram, keys, deleter)

            assertEquals(
                TransferOutcome.Completed,
                executor.execute(database.transferDao().byId(keepTransferId)!!)
            )
            assertFalse(keepThumb.exists())
            assertTrue(keepFile.exists())
            assertTrue(deletedPaths.isEmpty())

            assertEquals(
                TransferOutcome.Completed,
                executor.execute(database.transferDao().byId(moveTransferId)!!)
            )
            assertFalse(moveThumb.exists())
            assertFalse(moveFile.exists())
            assertEquals(listOf(moveFile.absolutePath), deletedPaths)
            assertNull(database.fileDao().byId("f-move")!!.localPath)
        }

    @Test
    fun `TrashRepository deleteFolderPermanently deletes untrashed folder and Telegram messages directly`() =
        runBlocking {
            val crossStaged = File(harness.storagePaths.cacheDir, "cross_imports/staged-doc.pdf").apply {
                parentFile!!.mkdirs()
                writeText("staged")
            }
            database.folderDao().upsert(
                FolderEntity(
                    id = "fld-direct",
                    chatId = TEST_CHAT,
                    parentId = null,
                    name = "Invoices",
                    createdAt = 100L,
                    modifiedAt = 100L,
                    changedAt = 100L
                )
            )
            database.fileDao().upsert(
                fileEntity("d1", "fld-direct", null, 701L)
            )
            database.fileDao().upsert(
                fileEntity("d2", "fld-direct", crossStaged.absolutePath, 702L)
            )

            val transferRepo = object : TransferRepository by unused() {
                override suspend fun cancelForFiles(fileIds: List<String>) = Unit
            }
            val trash = TrashRepositoryImpl(
                storagePaths = harness.storagePaths,
                fileDao = database.fileDao(),
                folderDao = database.folderDao(),
                backupDao = database.backupDao(),
                thumbnailDao = database.thumbnailDao(),
                telegramClient = harness.telegram,
                secureFileDeleter = SecureFileDeleter(),
                publishScheduler = harness.scheduler,
                pendingDeleteDao = database.pendingDeleteDao(),
                filePartDao = database.filePartDao(),
                activeChannel = harness.activeChannel,
                transferRepository = transferRepo,
                tombstoneDao = database.folderTombstoneDao()
            )

            val result = trash.deleteFolderPermanently("fld-direct")
            assertTrue(result is AppResult.Success)
            assertEquals(setOf(701L, 702L), harness.telegram.deletedMessages.toSet())
            assertNull(database.folderDao().byId("fld-direct"))
            assertNull(database.fileDao().byId("d1"))
            assertNull(database.fileDao().byId("d2"))
            assertFalse(crossStaged.exists())
        }

    private fun buildExecutor(
        paths: AppStoragePaths,
        settings: FakeSettings,
        telegram: TelegramClient,
        keys: WrappedKeyRepository,
        deleter: LocalCopyDeleter
    ): TransferExecutor {
        val crypto = StreamCrypto()
        val codec = ManifestCodec(crypto, keys)
        val dispatchers = object : DispatcherProvider {
            override val main = Dispatchers.Unconfined
            override val io = Dispatchers.IO
            override val default = Dispatchers.Default
        }
        val thumbnails = object : ThumbnailStore {
            override suspend fun thumbnailBytes(fileId: String): ByteArray? = null
            override suspend fun uploadThumbnailFile(fileId: String): File? = null
            override suspend fun storeFromDecrypted(fileId: String, plain: File) = Unit
            override suspend fun storeFromStream(fileId: String, parts: List<MediaPart>, encrypted: Boolean) = Unit
        }
        val importer = object : FileImporter by unused() {
            override fun isStaged(path: String) = false
        }
        val icons = ApkIconUploader(unused(), unused(), crypto, unused(), unused())
        return TransferExecutor(
            messages = namedErrorMessages(),
            storagePaths = paths,
            telegramClient = telegram,
            transferDao = database.transferDao(),
            fileDao = database.fileDao(),
            backupDao = database.backupDao(),
            manifestCodec = codec,
            folderPathResolver = FolderPathResolver(
                database.folderDao(),
                ActiveChannel(settings),
                database.folderTombstoneDao()
            ),
            thumbnailStore = thumbnails,
            streamCrypto = crypto,
            wrappedKeyRepository = keys,
            downloadWriter = unused(),
            fileImporter = importer,
            settingsRepository = settings,
            filePartDao = database.filePartDao(),
            partUploader = PartUploader(
                paths, telegram, database.filePartDao(), codec, crypto, keys, dispatchers, icons
            ),
            partDownloader = PartDownloader(
                telegram, database.filePartDao(), crypto, keys, dispatchers
            ),
            apkIconUploader = icons,
            localCopyDeleter = deleter,
            uploadVerifier = UploadVerifier(telegram, crypto, keys)
        )
    }

    private fun telegramFileInfo(size: Long) = TelegramFileInfo(
        fileId = 5,
        sizeBytes = size,
        localPath = null,
        isDownloadingCompleted = false,
        isDownloadingActive = true,
        downloadOffset = 0,
        downloadedPrefixSize = size
    )

    private fun fileEntity(
        id: String,
        folderId: String?,
        localPath: String?,
        messageId: Long?,
        sizeBytes: Long = 10L,
        backupState: BackupState = BackupState.BACKED_UP
    ) = FileEntity(
        id = id,
        folderId = folderId,
        name = "$id.bin",
        sizeBytes = sizeBytes,
        mimeType = "application/octet-stream",
        category = FileCategory.OTHER,
        localPath = localPath,
        contentHash = null,
        chatId = TEST_CHAT,
        messageId = messageId,
        remoteFileId = messageId?.let { "r-$it" },
        remoteUniqueId = messageId?.let { "u-$it" },
        backupState = backupState,
        createdAt = 1L,
        modifiedAt = 1L,
        addedAt = 1L
    )

    private class NoOpTransferScheduler : TransferScheduler {
        override fun kick(allowMetered: Boolean) = Unit
        override fun rekick(allowMetered: Boolean) = Unit
    }
}
