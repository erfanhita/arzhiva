package com.drdisagree.teledrive.core.transfer

import com.drdisagree.teledrive.core.crypto.CryptoKeys
import com.drdisagree.teledrive.core.crypto.StreamCrypto
import com.drdisagree.teledrive.core.crypto.WrappedKeyRepository
import com.drdisagree.teledrive.core.dispatchers.DispatcherProvider
import com.drdisagree.teledrive.core.files.AppStoragePaths
import com.drdisagree.teledrive.core.files.FileImporter
import com.drdisagree.teledrive.core.files.FilePartialDownload
import com.drdisagree.teledrive.core.files.Hashing
import com.drdisagree.teledrive.core.files.PartialDownload
import com.drdisagree.teledrive.core.media.MediaPart
import com.drdisagree.teledrive.core.media.ThumbnailStore
import com.drdisagree.teledrive.core.network.NetworkStatus
import com.drdisagree.teledrive.core.telegram.RemoteDocument
import com.drdisagree.teledrive.core.telegram.TelegramClient
import com.drdisagree.teledrive.core.telegram.TelegramConnectionState
import com.drdisagree.teledrive.core.telegram.TelegramDownloadEvent
import com.drdisagree.teledrive.core.telegram.TelegramException
import com.drdisagree.teledrive.core.telegram.TelegramFileInfo
import com.drdisagree.teledrive.core.telegram.TelegramLimits
import com.drdisagree.teledrive.core.telegram.TelegramUploadEvent
import com.drdisagree.teledrive.data.local.entity.FileEntity
import com.drdisagree.teledrive.data.local.entity.FilePartEntity
import com.drdisagree.teledrive.data.local.entity.TransferEntity
import com.drdisagree.teledrive.data.remote.telegram.ManifestCodec
import com.drdisagree.teledrive.data.remote.telegram.RemoteFileManifest
import com.drdisagree.teledrive.data.repository.FakeSettings
import com.drdisagree.teledrive.data.repository.SyncHarness
import com.drdisagree.teledrive.data.sync.ActiveChannel
import com.drdisagree.teledrive.data.sync.FolderPathResolver
import com.drdisagree.teledrive.domain.model.BackupState
import com.drdisagree.teledrive.domain.model.FileCategory
import com.drdisagree.teledrive.domain.model.TransferState
import com.drdisagree.teledrive.domain.model.TransferType
import com.drdisagree.teledrive.domain.model.UserPreferences
import com.drdisagree.teledrive.testing.unused
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.nio.file.Files
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import kotlin.random.Random
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class TransferPipelineAndResumeTest {

    private val harness = SyncHarness()
    private val database = harness.database
    private val workDir: File = Files.createTempDirectory("pipeline-resume").toFile()
    private val cacheDir = File(workDir, "cache").apply { mkdirs() }
    private val outDir = File(workDir, "out").apply { mkdirs() }
    private val keyBytes = ByteArray(32) { (it * 13 + 5).toByte() }
    private val streamCrypto = StreamCrypto()
    private val keys = StaticKeyRepo(keyBytes)
    private val dispatchers = object : DispatcherProvider {
        override val main = Dispatchers.Unconfined
        override val io = Dispatchers.IO
        override val default = Dispatchers.Default
    }
    private val storagePaths = object : AppStoragePaths by unused() {
        override val filesDir: File = workDir
        override val cacheDir: File = this@TransferPipelineAndResumeTest.cacheDir
    }

    @After
    fun tearDown() {
        harness.close()
        workDir.deleteRecursively()
    }

    @Test
    fun `small uploads run concurrently up to upload cap of 3`() = runBlocking {
        val active = AtomicInteger(0)
        val peak = AtomicInteger(0)
        val threeRunning = CompletableDeferred<Unit>()
        val msgCounter = AtomicLong(100)

        repeat(4) { i ->
            val file = File(workDir, "small-$i.bin").apply { writeBytes(Random(i).nextBytes(4096)) }
            insertFile("f-small-$i", file)
            insertTransfer("t-small-$i", "f-small-$i", file.name, file.length())
        }

        val telegram = object : TelegramClient by unused() {
            override suspend fun getLimits() = TelegramLimits.REGULAR

            override fun uploadDocument(
                chatId: Long,
                localPath: String,
                fileName: String,
                mimeType: String,
                caption: String,
                thumbnailPath: String?
            ): Flow<TelegramUploadEvent> = flow {
                val nowActive = active.incrementAndGet()
                peak.updateAndGet { prev -> maxOf(prev, nowActive) }
                if (nowActive >= 3) threeRunning.complete(Unit)
                try {
                    withTimeout(5.seconds) { threeRunning.await() }
                    delay(40)
                    val id = msgCounter.incrementAndGet()
                    val size = File(localPath).length()
                    emit(
                        TelegramUploadEvent.Completed(
                            RemoteDocument(
                                chatId = chatId,
                                messageId = id,
                                remoteFileId = "rf-$id",
                                uniqueFileId = "ru-$id",
                                fileName = fileName,
                                mimeType = mimeType,
                                sizeBytes = size,
                                caption = caption,
                                dateSeconds = 1000
                            )
                        )
                    )
                } finally {
                    active.decrementAndGet()
                }
            }
        }

        val prefs = UserPreferences(
            storageChatId = 1L,
            transferConcurrency = 5,
            transferRetryCount = 0,
            encryptFiles = false
        )
        val drainer = buildDrainer(prefs, telegram)

        val result = withTimeout(15.seconds) {
            drainer.drain(isStopped = { false }, onTerminalFailure = {})
        }

        assertEquals(TransferDrainResult.COMPLETED, result)
        assertEquals(3, peak.get())
        repeat(4) { i ->
            assertEquals(TransferState.COMPLETED, database.transferDao().byId("t-small-$i")!!.state)
        }
    }

    @Test
    fun `large uploads of 512 MiB or more run exclusively`() = runBlocking {
        val active = AtomicInteger(0)
        val peak = AtomicInteger(0)
        val msgCounter = AtomicLong(200)

        repeat(2) { i ->
            val file = File(workDir, "large-$i.bin").apply { writeBytes(Random(i + 50).nextBytes(2048)) }
            insertFile("f-large-$i", file)
            insertTransfer("t-large-$i", "f-large-$i", file.name, FileParts.PART_SIZE)
        }

        val telegram = object : TelegramClient by unused() {
            override suspend fun getLimits() = TelegramLimits.REGULAR

            override fun uploadDocument(
                chatId: Long,
                localPath: String,
                fileName: String,
                mimeType: String,
                caption: String,
                thumbnailPath: String?
            ): Flow<TelegramUploadEvent> = flow {
                val nowActive = active.incrementAndGet()
                peak.updateAndGet { prev -> maxOf(prev, nowActive) }
                try {
                    delay(120)
                    val id = msgCounter.incrementAndGet()
                    emit(
                        TelegramUploadEvent.Completed(
                            RemoteDocument(
                                chatId = chatId,
                                messageId = id,
                                remoteFileId = "rf-$id",
                                uniqueFileId = "ru-$id",
                                fileName = fileName,
                                mimeType = mimeType,
                                sizeBytes = File(localPath).length(),
                                caption = caption,
                                dateSeconds = 1000
                            )
                        )
                    )
                } finally {
                    active.decrementAndGet()
                }
            }
        }

        val prefs = UserPreferences(
            storageChatId = 1L,
            transferConcurrency = 4,
            transferRetryCount = 0,
            encryptFiles = false
        )
        val drainer = buildDrainer(prefs, telegram)

        val result = withTimeout(15.seconds) {
            drainer.drain(isStopped = { false }, onTerminalFailure = {})
        }

        assertEquals(TransferDrainResult.COMPLETED, result)
        assertEquals(1, peak.get())
        repeat(2) { i ->
            assertEquals(TransferState.COMPLETED, database.transferDao().byId("t-large-$i")!!.state)
        }
    }

    @Test
    fun `encrypted single-file staging survives network drops and pause, reuses bytes, and cleans up on complete or cancel`() =
        runBlocking {
            val source = File(workDir, "secret.bin").apply {
                writeBytes(Random(77).nextBytes(128 * 1024 + 19))
            }
            insertFile("f-enc-1", source)
            insertTransfer("t-enc-1", "f-enc-1", source.name, source.length(), TransferState.RUNNING)

            val uploadedCopy = File(workDir, "remote-enc-1.tde")
            val observedCipherHashes = mutableListOf<String>()
            var attempt = 0

            val telegram = object : TelegramClient by unused() {
                override suspend fun getLimits() = TelegramLimits.REGULAR

                override fun uploadDocument(
                    chatId: Long,
                    localPath: String,
                    fileName: String,
                    mimeType: String,
                    caption: String,
                    thumbnailPath: String?
                ): Flow<TelegramUploadEvent> = flow {
                    attempt++
                    val staging = File(localPath)
                    observedCipherHashes += Hashing.sha256(staging)!!
                    when (attempt) {
                        1 -> {
                            emit(TelegramUploadEvent.Progress(1024, staging.length()))
                            throw TelegramException(503, "Network dropped")
                        }

                        2 -> {
                            database.transferDao().setState("t-enc-1", TransferState.PAUSED, 100L)
                            emit(TelegramUploadEvent.Progress(2048, staging.length()))
                        }

                        else -> {
                            staging.copyTo(uploadedCopy, overwrite = true)
                            emit(
                                TelegramUploadEvent.Completed(
                                    RemoteDocument(
                                        chatId = chatId,
                                        messageId = 301L,
                                        remoteFileId = "r-enc-1",
                                        uniqueFileId = "u-enc-1",
                                        fileName = fileName,
                                        mimeType = mimeType,
                                        sizeBytes = uploadedCopy.length(),
                                        caption = caption,
                                        dateSeconds = 1000
                                    )
                                )
                            )
                        }
                    }
                }

                override suspend fun getDocument(chatId: Long, messageId: Long) = RemoteDocument(
                    chatId = chatId,
                    messageId = messageId,
                    remoteFileId = "r-enc-1",
                    uniqueFileId = "u-enc-1",
                    fileName = "f-enc-1.tde",
                    mimeType = "application/octet-stream",
                    sizeBytes = uploadedCopy.length(),
                    caption = "",
                    dateSeconds = 1000
                )

                override suspend fun resolveFile(remoteFileId: String) = storedInfo(uploadedCopy)
                override suspend fun getFileInfo(fileId: Int) = storedInfo(uploadedCopy)
                override suspend fun requestFileRange(fileId: Int, offset: Long, limit: Long) = Unit
                override suspend fun readFilePart(fileId: Int, offset: Long, count: Long): ByteArray =
                    uploadedCopy.readBytes().copyOfRange(offset.toInt(), (offset + count).toInt())

                override fun fileUpdates(fileId: Int): Flow<TelegramFileInfo> = emptyFlow()
                override suspend fun cancelFileDownload(fileId: Int) = Unit
            }

            val prefs = UserPreferences(storageChatId = 1L, encryptFiles = true, keyBackupCreated = true)
            val executor = buildExecutor(prefs, telegram)
            val stagingFile = File(File(cacheDir, "staging"), "f-enc-1.tde")
            val metaFile = File(File(cacheDir, "staging"), "f-enc-1.tde.meta")

            // Attempt 1: network drop keeps staging + meta
            val firstOutcome = executor.execute(database.transferDao().byId("t-enc-1")!!)
            assertTrue(firstOutcome is TransferOutcome.Failed)
            assertTrue("Staging should survive network failure", stagingFile.isFile)
            assertTrue("Staging metadata should survive network failure", metaFile.isFile)

            // Attempt 2: user pause keeps staging + meta and reuses exact ciphertext
            val secondOutcome = executor.execute(database.transferDao().byId("t-enc-1")!!)
            assertEquals(TransferOutcome.Paused, secondOutcome)
            assertTrue("Staging should survive pause", stagingFile.isFile)
            assertTrue("Staging metadata should survive pause", metaFile.isFile)
            assertEquals(observedCipherHashes[0], observedCipherHashes[1])

            // Attempt 3: resume completes with exact same ciphertext and deletes staging + meta
            database.transferDao().setState("t-enc-1", TransferState.RUNNING, 200L)
            val thirdOutcome = executor.execute(database.transferDao().byId("t-enc-1")!!)
            assertEquals(TransferOutcome.Completed, thirdOutcome)
            assertEquals(observedCipherHashes[0], observedCipherHashes[2])
            assertFalse("Staging must be deleted after completion", stagingFile.exists())
            assertFalse("Staging metadata must be deleted after completion", metaFile.exists())

            // Source modification forces fresh encryption, and explicit Cancel cleans up staging
            val source2 = File(workDir, "cancel-me.bin").apply {
                writeBytes(Random(99).nextBytes(64 * 1024))
            }
            insertFile("f-enc-2", source2)
            insertTransfer("t-enc-2", "f-enc-2", source2.name, source2.length(), TransferState.RUNNING)

            val cancelHashes = mutableListOf<String>()
            var cancelAttempt = 0
            val cancelTelegram = object : TelegramClient by unused() {
                override suspend fun getLimits() = TelegramLimits.REGULAR

                override fun uploadDocument(
                    chatId: Long,
                    localPath: String,
                    fileName: String,
                    mimeType: String,
                    caption: String,
                    thumbnailPath: String?
                ): Flow<TelegramUploadEvent> = flow {
                    cancelAttempt++
                    cancelHashes += Hashing.sha256(File(localPath))!!
                    if (cancelAttempt == 1) {
                        database.transferDao().setState("t-enc-2", TransferState.PAUSED, 300L)
                    } else {
                        database.transferDao().setState("t-enc-2", TransferState.CANCELLED, 400L)
                    }
                    emit(TelegramUploadEvent.Progress(512, File(localPath).length()))
                }
            }
            val cancelExecutor = buildExecutor(prefs, cancelTelegram)
            val staging2 = File(File(cacheDir, "staging"), "f-enc-2.tde")
            val meta2 = File(File(cacheDir, "staging"), "f-enc-2.tde.meta")

            assertEquals(TransferOutcome.Paused, cancelExecutor.execute(database.transferDao().byId("t-enc-2")!!))
            assertTrue(staging2.isFile)

            // Mutate source file content and mtime -> must invalidate cached staging and re-encrypt
            source2.writeBytes(Random(100).nextBytes(64 * 1024))
            source2.setLastModified(source2.lastModified() + 5_000L)
            database.transferDao().setState("t-enc-2", TransferState.RUNNING, 350L)

            assertEquals(TransferOutcome.Canceled, cancelExecutor.execute(database.transferDao().byId("t-enc-2")!!))
            assertNotEquals("Modified source must be re-encrypted", cancelHashes[0], cancelHashes[1])
            assertFalse("Staging must be deleted on explicit cancel", staging2.exists())
            assertFalse("Staging metadata must be deleted on explicit cancel", meta2.exists())
        }

    @Test
    fun `PartUploader pipelines next part while uploading, preserves SHA-256, reuses scratch on retry, and cleans on discard`() =
        runBlocking {
            val partSize = 256L * 1024L
            val payload = Random(2026).nextBytes((partSize * 2 + 180 * 1024).toInt())
            val source = File(workDir, "multi.bin").apply { writeBytes(payload) }
            val expectedSha = Hashing.sha256(source)!!
            val entity = insertFile("f-pipe", source)
            val manifest = RemoteFileManifest(
                fileId = entity.id,
                name = entity.name,
                folderPath = "",
                mimeType = entity.mimeType,
                sizeBytes = source.length(),
                createdAt = 1L,
                modifiedAt = 1L
            )
            val partsDir = File(cacheDir, "parts")
            val part1PreparedDuringPart0Upload = CompletableDeferred<Boolean>()
            var uploadIndex = 0

            val pipeTelegram = object : TelegramClient by unused() {
                override fun uploadDocument(
                    chatId: Long,
                    localPath: String,
                    fileName: String,
                    mimeType: String,
                    caption: String,
                    thumbnailPath: String?
                ): Flow<TelegramUploadEvent> = flow {
                    val idx = uploadIndex++
                    if (idx == 0) {
                        // Wait briefly while part 0 is in flight to prove part 1 finishes preparing concurrently
                        val meta1 = File(partsDir, "f-pipe.1.part.meta")
                        var sawNext = false
                        repeat(100) {
                            if (meta1.isFile) {
                                sawNext = true
                                return@repeat
                            }
                            delay(20)
                        }
                        part1PreparedDuringPart0Upload.complete(sawNext)
                    }
                    val file = File(localPath)
                    emit(TelegramUploadEvent.Progress(file.length(), file.length()))
                    emit(
                        TelegramUploadEvent.Completed(
                            RemoteDocument(
                                chatId = chatId,
                                messageId = 500L + idx,
                                remoteFileId = "rf-pipe-$idx",
                                uniqueFileId = "ru-pipe-$idx",
                                fileName = fileName,
                                mimeType = mimeType,
                                sizeBytes = file.length(),
                                caption = caption,
                                dateSeconds = 1000
                            )
                        )
                    )
                }
            }

            val uploader = buildPartUploader(pipeTelegram)
            val events = uploader.upload(
                entity = entity,
                source = source,
                chatId = 1L,
                manifest = manifest,
                encrypt = true,
                partSizeBytes = partSize
            ).toList()

            assertTrue(
                "Part 1 should be prepared in parallel while part 0 is uploading",
                part1PreparedDuringPart0Upload.await()
            )
            val completed = events.last() as PartUploadEvent.Completed
            assertEquals(3, completed.parts.size)
            assertEquals("Sequential SHA-256 across pipelined parts must match full file", expectedSha, completed.contentHash)
            assertTrue(
                "All scratch files must be deleted after completion",
                partsDir.listFiles { f -> f.name.startsWith("f-pipe.") }.orEmpty().isEmpty()
            )

            // Now test Iran-internet drop on part 1 -> scratch preserved and reused with identical ciphertext
            val resumeEntity = insertFile("f-resume", source)
            val resumeManifest = manifest.copy(fileId = resumeEntity.id)
            val part1Hashes = mutableListOf<String>()
            val uploadedNames = mutableListOf<String>()
            var failPart1Once = true
            val deletedRemote = mutableListOf<Long>()

            val flakyTelegram = object : TelegramClient by unused() {
                override fun uploadDocument(
                    chatId: Long,
                    localPath: String,
                    fileName: String,
                    mimeType: String,
                    caption: String,
                    thumbnailPath: String?
                ): Flow<TelegramUploadEvent> = flow {
                    uploadedNames += fileName
                    val file = File(localPath)
                    if (fileName.endsWith(".002")) {
                        part1Hashes += Hashing.sha256(file)!!
                        if (failPart1Once) {
                            failPart1Once = false
                            throw TelegramException(503, "Mid-part drop")
                        }
                    }
                    val idx = uploadedNames.size
                    emit(
                        TelegramUploadEvent.Completed(
                            RemoteDocument(
                                chatId = chatId,
                                messageId = 700L + idx,
                                remoteFileId = "rf-res-$idx",
                                uniqueFileId = "ru-res-$idx",
                                fileName = fileName,
                                mimeType = mimeType,
                                sizeBytes = file.length(),
                                caption = caption,
                                dateSeconds = 1000
                            )
                        )
                    )
                }

                override suspend fun deleteMessages(chatId: Long, messageIds: List<Long>) {
                    deletedRemote += messageIds
                }
            }

            val resumeUploader = buildPartUploader(flakyTelegram)
            try {
                resumeUploader.upload(
                    entity = resumeEntity,
                    source = source,
                    chatId = 1L,
                    manifest = resumeManifest,
                    encrypt = true,
                    partSizeBytes = partSize
                ).toList()
                fail("Expected first attempt to fail on part 1")
            } catch (e: TelegramException) {
                assertEquals(503, e.code)
            }

            // Part 0 is committed & deleted from scratch; Part 1 scratch + meta must still exist
            assertEquals(1, database.filePartDao().partsOf("f-resume").size)
            assertFalse(File(partsDir, "f-resume.0.part").exists())
            assertTrue(File(partsDir, "f-resume.1.part").isFile)
            assertTrue(File(partsDir, "f-resume.1.part.meta").isFile)

            // Retry skips part 0 and reuses identical ciphertext bytes for part 1
            val retryEvents = resumeUploader.upload(
                entity = resumeEntity,
                source = source,
                chatId = 1L,
                manifest = resumeManifest,
                encrypt = true,
                partSizeBytes = partSize
            ).toList()
            val retryCompleted = retryEvents.last() as PartUploadEvent.Completed
            assertEquals(3, retryCompleted.parts.size)
            assertNull("Resumed upload should not emit a partial hash", retryCompleted.contentHash)
            assertEquals(
                listOf("f-resume.001", "f-resume.002", "f-resume.002", "f-resume.003"),
                uploadedNames
            )
            assertEquals(
                "Retry must reuse exact same ciphertext bytes for interrupted part",
                part1Hashes[0],
                part1Hashes[1]
            )
            assertTrue(partsDir.listFiles { f -> f.name.startsWith("f-resume.") }.orEmpty().isEmpty())

            // Verify discardParts cleans up both remote parts AND local scratch files
            File(partsDir, "f-resume.1.part").writeBytes(byteArrayOf(1, 2, 3))
            File(partsDir, "f-resume.1.part.meta").writeText("stale")
            resumeUploader.discardParts("f-resume")
            assertEquals(3, deletedRemote.size)
            assertTrue(database.filePartDao().partsOf("f-resume").isEmpty())
            assertTrue(partsDir.listFiles { f -> f.name.startsWith("f-resume.") }.orEmpty().isEmpty())
        }

    @Test
    fun `PartDownloader prefetches next part while appending, isolates failures, and keeps TDLib partial copy`() =
        runBlocking {
            val slices = listOf(
                Random(11).nextBytes(64 * 1024),
                Random(12).nextBytes(64 * 1024),
                Random(13).nextBytes(32 * 1024)
            )
            val expectedFull = slices.reduce { a, b -> a + b }
            val remoteDir = File(workDir, "dl-remote").apply { mkdirs() }
            val remoteFiles = mutableMapOf<String, File>()
            var offset = 0L
            slices.forEachIndexed { idx, bytes ->
                val enc = File(remoteDir, "r$idx.tde")
                enc.outputStream().buffered().use { out ->
                    streamCrypto.encryptStream(keyBytes, bytes.inputStream(), out)
                }
                remoteFiles["r$idx"] = enc
                database.filePartDao().upsert(
                    FilePartEntity(
                        fileId = "f-dl-pipe",
                        partIndex = idx,
                        chatId = 1L,
                        messageId = 800L + idx,
                        remoteFileId = "r$idx",
                        remoteUniqueId = "u$idx",
                        plainOffset = offset,
                        plainSize = bytes.size.toLong(),
                        storedSize = enc.length(),
                        uploadedAt = 1000L
                    )
                )
                offset += bytes.size
            }

            val r1Started = CompletableDeferred<Unit>()
            val freed = CopyOnWriteArrayList<String>()
            val dlTelegram = object : TelegramClient by unused() {
                override fun downloadDocument(remoteFileId: String): Flow<TelegramDownloadEvent> = flow {
                    if (remoteFileId == "r1") r1Started.complete(Unit)
                    val file = remoteFiles.getValue(remoteFileId)
                    emit(TelegramDownloadEvent.Progress(file.length() / 2, file.length()))
                    emit(TelegramDownloadEvent.Completed(file.absolutePath, file.length()))
                }

                override suspend fun deleteLocalCopy(remoteFileId: String) {
                    freed += remoteFileId
                }
            }

            val basePartial = FilePartialDownload.open(outDir, "reassembled.bin", null)!!
            var appendCount = 0
            var sawPrefetchOverlap = false
            val observingPartial = object : PartialDownload {
                override val token: String = basePartial.token
                override fun length(): Long = basePartial.length()
                override fun append(body: (OutputStream) -> Unit) {
                    val currentAppend = appendCount++
                    if (currentAppend == 0) {
                        // While part 0 is appending, r1 prefetch must already start on IO dispatcher
                        sawPrefetchOverlap = runBlocking {
                            runCatching { withTimeout(3.seconds) { r1Started.await() }; true }
                                .getOrDefault(false)
                        }
                    }
                    basePartial.append(body)
                }

                override fun truncate(size: Long) = basePartial.truncate(size)
                override fun read(): InputStream = basePartial.read()
                override fun finish(): String? = basePartial.finish()
                override fun discard() = basePartial.discard()
            }

            val downloader = PartDownloader(
                telegramClient = dlTelegram,
                filePartDao = database.filePartDao(),
                streamCrypto = streamCrypto,
                wrappedKeyRepository = keys,
                dispatchers = dispatchers
            )

            val events = downloader.download("f-dl-pipe", encrypted = true, target = observingPartial).toList()
            assertTrue(events.last() is PartDownloadEvent.Completed)
            assertTrue("Part r1 should start prefetching while part r0 is appending", sawPrefetchOverlap)
            assertEquals(listOf("r0", "r1", "r2"), freed.toList())
            val finalPath = observingPartial.finish()!!
            assertArrayEquals(expectedFull, File(finalPath).readBytes())

            // Failure during r1 prefetch must STILL finish appending r0 and must NOT delete r1 local copy
            val freedOnFail = CopyOnWriteArrayList<String>()
            val failingTelegram = object : TelegramClient by unused() {
                override fun downloadDocument(remoteFileId: String): Flow<TelegramDownloadEvent> = flow {
                    if (remoteFileId == "r1") {
                        emit(TelegramDownloadEvent.Progress(1024, 64 * 1024))
                        throw TelegramException(503, "Iran link dropped")
                    }
                    val file = remoteFiles.getValue(remoteFileId)
                    emit(TelegramDownloadEvent.Completed(file.absolutePath, file.length()))
                }

                override suspend fun deleteLocalCopy(remoteFileId: String) {
                    freedOnFail += remoteFileId
                }
            }
            val failPartial = FilePartialDownload.open(outDir, "partial-drop.bin", null)!!
            val failingDownloader = PartDownloader(
                telegramClient = failingTelegram,
                filePartDao = database.filePartDao(),
                streamCrypto = streamCrypto,
                wrappedKeyRepository = keys,
                dispatchers = dispatchers
            )

            try {
                failingDownloader.download("f-dl-pipe", encrypted = true, target = failPartial).toList()
                fail("Expected TelegramException on r1")
            } catch (e: TelegramException) {
                assertEquals(503, e.code)
            }

            assertEquals("Part 0 must stay safely written despite r1 prefetch failure", slices[0].size.toLong(), failPartial.length())
            assertEquals("Only committed r0 may be freed; r1 must remain for resume", listOf("r0"), freedOnFail.toList())
        }

    @Test
    fun `disconnected VPN fails transfers fast with clear error, calls reconnect on retry, and preserves staging`() =
        runBlocking {
            val source = File(workDir, "vpn-off.bin").apply {
                writeBytes(Random(404).nextBytes(32 * 1024))
            }
            insertFile("f-vpn-off", source)
            insertTransfer("t-vpn-off", "f-vpn-off", source.name, source.length(), TransferState.QUEUED)

            val connectionFlow = MutableStateFlow(TelegramConnectionState.CONNECTING)
            val reconnectCalls = AtomicInteger(0)
            val uploadAttempts = AtomicInteger(0)

            val blockedTelegram = object : TelegramClient by unused() {
                override val connectionState: StateFlow<TelegramConnectionState> = connectionFlow

                override suspend fun getLimits() = TelegramLimits.REGULAR

                override suspend fun reconnect() {
                    reconnectCalls.incrementAndGet()
                }

                override fun uploadDocument(
                    chatId: Long,
                    localPath: String,
                    fileName: String,
                    mimeType: String,
                    caption: String,
                    thumbnailPath: String?
                ): Flow<TelegramUploadEvent> = flow {
                    uploadAttempts.incrementAndGet()
                    // Simulates TDLib hanging indefinitely while VPN is off
                    awaitCancellation()
                }
            }

            val prefs = UserPreferences(
                storageChatId = 1L,
                encryptFiles = true,
                keyBackupCreated = true,
                transferRetryCount = 5
            )
            val executor = buildExecutor(prefs, blockedTelegram).apply {
                disconnectedTimeoutMs = 150L
            }
            val drainer = TransferQueueDrainer(
                transferDao = database.transferDao(),
                fileDao = database.fileDao(),
                transferExecutor = executor,
                backupSessionTracker = NoOpBackupSessionTracker(),
                settingsRepository = FakeSettings(prefs),
                networkMonitor = FakeNetworkMonitor(NetworkStatus.UNMETERED),
                powerMonitor = FakePowerMonitor(true),
                backupResumeScheduler = RecordingBackupResumeScheduler(),
                damagedUploadNotifier = {}
            )

            val result = withTimeout(10.seconds) {
                drainer.drain(isStopped = { false }, onTerminalFailure = {})
            }

            assertEquals(TransferDrainResult.COMPLETED, result)
            // Initial attempt + 1 unreachable retry (capped at MAX_UNREACHABLE_RETRIES = 1, not 5)
            assertEquals(2, uploadAttempts.get())
            assertEquals(1, reconnectCalls.get())
            val row = database.transferDao().byId("t-vpn-off")!!
            assertEquals(TransferState.FAILED, row.state)
            assertEquals("getConnectionUnavailable", row.errorMessage)
            // Encrypted staging stays intact so Retry resumes cleanly once VPN turns on
            assertTrue(File(File(cacheDir, "staging"), "f-vpn-off.tde").isFile)
            assertTrue(File(File(cacheDir, "staging"), "f-vpn-off.tde.meta").isFile)
        }

    private suspend fun insertFile(id: String, file: File): FileEntity {
        val entity = FileEntity(
            id = id,
            folderId = null,
            name = file.name,
            sizeBytes = file.length(),
            mimeType = "application/octet-stream",
            category = FileCategory.OTHER,
            localPath = file.absolutePath,
            contentHash = null,
            chatId = 1L,
            messageId = null,
            remoteFileId = null,
            remoteUniqueId = null,
            backupState = BackupState.QUEUED,
            createdAt = 1L,
            modifiedAt = 1L,
            addedAt = 1L
        )
        database.fileDao().upsert(entity)
        return entity
    }

    private suspend fun insertTransfer(
        id: String,
        fileId: String,
        displayName: String,
        sizeBytes: Long,
        state: TransferState = TransferState.QUEUED
    ) {
        database.transferDao().upsert(
            TransferEntity(
                id = id,
                type = TransferType.UPLOAD,
                fileId = fileId,
                displayName = displayName,
                localPath = null,
                chatId = 1L,
                messageId = null,
                remoteFileId = null,
                sizeBytes = sizeBytes,
                state = state,
                createdAt = 1L,
                updatedAt = 1L
            )
        )
    }

    private fun buildPartUploader(telegram: TelegramClient): PartUploader {
        val codec = ManifestCodec(streamCrypto, keys)
        val icons = ApkIconUploader(unused(), unused(), streamCrypto, unused(), unused())
        return PartUploader(
            storagePaths = storagePaths,
            telegramClient = telegram,
            filePartDao = database.filePartDao(),
            manifestCodec = codec,
            streamCrypto = streamCrypto,
            wrappedKeyRepository = keys,
            dispatchers = dispatchers,
            apkIconUploader = icons
        )
    }

    private fun buildExecutor(prefs: UserPreferences, telegram: TelegramClient): TransferExecutor {
        val settings = FakeSettings(prefs)
        val codec = ManifestCodec(streamCrypto, keys)
        val thumbnails = object : ThumbnailStore {
            override suspend fun thumbnailBytes(fileId: String): ByteArray? = null
            override suspend fun uploadThumbnailFile(fileId: String): File? = null
            override suspend fun storeFromDecrypted(fileId: String, plain: File) = Unit
            override suspend fun storeFromStream(fileId: String, parts: List<MediaPart>, encrypted: Boolean) = Unit
        }
        val importer = object : FileImporter by unused() {
            override fun isStaged(path: String) = false
        }
        val icons = ApkIconUploader(unused(), unused(), streamCrypto, unused(), unused())
        return TransferExecutor(
            messages = namedErrorMessages(),
            storagePaths = storagePaths,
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
            streamCrypto = streamCrypto,
            wrappedKeyRepository = keys,
            downloadWriter = unused(),
            fileImporter = importer,
            settingsRepository = settings,
            filePartDao = database.filePartDao(),
            partUploader = buildPartUploader(telegram),
            partDownloader = PartDownloader(
                telegramClient = telegram,
                filePartDao = database.filePartDao(),
                streamCrypto = streamCrypto,
                wrappedKeyRepository = keys,
                dispatchers = dispatchers
            ),
            apkIconUploader = icons,
            localCopyDeleter = unused(),
            uploadVerifier = UploadVerifier(telegram, streamCrypto, keys)
        )
    }

    private fun buildDrainer(prefs: UserPreferences, telegram: TelegramClient): TransferQueueDrainer {
        val settings = FakeSettings(prefs)
        return TransferQueueDrainer(
            transferDao = database.transferDao(),
            fileDao = database.fileDao(),
            transferExecutor = buildExecutor(prefs, telegram),
            backupSessionTracker = NoOpBackupSessionTracker(),
            settingsRepository = settings,
            networkMonitor = FakeNetworkMonitor(NetworkStatus.UNMETERED),
            powerMonitor = FakePowerMonitor(true),
            backupResumeScheduler = RecordingBackupResumeScheduler(),
            damagedUploadNotifier = {}
        )
    }

    private fun storedInfo(file: File) = TelegramFileInfo(
        fileId = 5,
        sizeBytes = file.length(),
        localPath = null,
        isDownloadingCompleted = false,
        isDownloadingActive = true,
        downloadOffset = 0,
        downloadedPrefixSize = file.length()
    )

    private class StaticKeyRepo(private val key: ByteArray) : WrappedKeyRepository {
        override fun getOrCreate(name: String, sizeBytes: Int) = key
        override fun wasRecreated(name: String) = false
        override fun get(name: String) = if (name == CryptoKeys.CONTENT) key else null
        override fun exists(name: String) = true
        override fun store(name: String, key: ByteArray) = Unit
    }
}
