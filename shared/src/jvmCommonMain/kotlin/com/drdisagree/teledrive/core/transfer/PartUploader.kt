package com.drdisagree.teledrive.core.transfer

import com.drdisagree.teledrive.core.common.SafeLog
import com.drdisagree.teledrive.core.crypto.CryptoKeys
import com.drdisagree.teledrive.core.crypto.StreamCrypto
import com.drdisagree.teledrive.core.crypto.WrappedKeyRepository
import com.drdisagree.teledrive.core.dispatchers.DispatcherProvider
import com.drdisagree.teledrive.core.files.AppStoragePaths
import com.drdisagree.teledrive.core.files.HashAccumulator
import com.drdisagree.teledrive.core.telegram.TelegramClient
import com.drdisagree.teledrive.core.telegram.TelegramUploadEvent
import com.drdisagree.teledrive.data.local.dao.FilePartDao
import com.drdisagree.teledrive.data.local.entity.FileEntity
import com.drdisagree.teledrive.data.local.entity.FilePartEntity
import com.drdisagree.teledrive.data.remote.telegram.ManifestCodec
import com.drdisagree.teledrive.data.remote.telegram.RemoteFileManifest
import java.io.File
import java.io.InputStream
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withContext

/**
 * Prepares encrypted/raw parts with 1-ahead pipelining when disk headroom allows, preserves
 * completed scratch parts across pause/network failures so TDLib can resume without re-encrypting,
 * and skips already-recorded remote parts on retry.
 */
class PartUploader(
    private val storagePaths: AppStoragePaths,
    private val telegramClient: TelegramClient,
    private val filePartDao: FilePartDao,
    private val manifestCodec: ManifestCodec,
    private val streamCrypto: StreamCrypto,
    private val wrappedKeyRepository: WrappedKeyRepository,
    private val dispatchers: DispatcherProvider,
    private val apkIconUploader: ApkIconUploader
) {

    private data class PreparedPart(
        val index: Int,
        val plainOffset: Long,
        val plainSize: Long,
        val file: File,
        val reused: Boolean
    )

    fun upload(
        entity: FileEntity,
        source: File,
        chatId: Long,
        manifest: RemoteFileManifest,
        encrypt: Boolean,
        thumbnailPath: String? = null,
        partSizeBytes: Long = FileParts.PART_SIZE
    ): Flow<PartUploadEvent> = flow {
        val totalSize = source.length()
        val partCount = partCountFor(totalSize, partSizeBytes)
        val done = filePartDao.partsOf(entity.id)
            .filter { it.messageId != null }
            .associateBy { it.partIndex }
            .toMutableMap()

        var uploadedBefore = done.values.sumOf { it.plainSize }
        emit(PartUploadEvent.Progress(uploadedBefore))

        val remaining = (0 until partCount).filter { it !in done }
        if (remaining.isEmpty()) {
            emit(PartUploadEvent.Completed(done.values.sortedBy { it.partIndex }, null))
            return@flow
        }

        val hasher = if (done.isEmpty()) HashAccumulator() else null
        val pipelineEnabled = remaining.size > 1 && hasPipelineHeadroom(partSizeBytes)

        coroutineScope {
            var nextPrepared: Deferred<Result<PreparedPart>>? = null
            try {
                for (pos in remaining.indices) {
                    val index = remaining[pos]
                    val prepared = if (nextPrepared != null) {
                        val deferred = nextPrepared
                        nextPrepared = null
                        val showSealing = encrypt && !deferred.isCompleted
                        if (showSealing) emit(PartUploadEvent.Sealing(index))
                        val result = deferred.await().getOrThrow()
                        if (showSealing) emit(PartUploadEvent.PartDone(index, partCount))
                        result
                    } else {
                        val showSealing = encrypt && !withContext(dispatchers.io) {
                            hasValidScratch(entity.id, source, index, totalSize, partSizeBytes, encrypt)
                        }
                        if (showSealing) emit(PartUploadEvent.Sealing(index))
                        val result = withContext(dispatchers.io) {
                            preparePart(entity.id, source, index, totalSize, partSizeBytes, encrypt, hasher)
                        }
                        if (showSealing) emit(PartUploadEvent.PartDone(index, partCount))
                        result
                    }

                    // Hasher finished reading `index` before starting `nextIndex`, preserving exact
                    // sequential SHA-256 order with zero concurrency on HashAccumulator.
                    if (pipelineEnabled && pos + 1 < remaining.size) {
                        val nextIndex = remaining[pos + 1]
                        nextPrepared = async(dispatchers.io) {
                            try {
                                Result.success(
                                    preparePart(
                                        entity.id,
                                        source,
                                        nextIndex,
                                        totalSize,
                                        partSizeBytes,
                                        encrypt,
                                        hasher
                                    )
                                )
                            } catch (e: CancellationException) {
                                throw e
                            } catch (e: Throwable) {
                                Result.failure(e)
                            }
                        }
                    }

                    val iconFileId = if (index == 0) {
                        apkIconUploader.uploadIconIfApk(entity, chatId, encrypt)
                    } else null

                    val partManifest = manifest.copy(
                        version = RemoteFileManifest.PART_VERSION,
                        partCount = partCount,
                        partIndex = index,
                        partOffset = prepared.plainOffset,
                        partSize = prepared.plainSize,
                        iconFileId = if (index == 0) iconFileId ?: manifest.iconFileId else null
                    )
                    val partName = if (encrypt) {
                        FileParts.nameFor(entity.id, index)
                    } else {
                        FileParts.nameFor(entity.name, index)
                    }

                    var stored: FilePartEntity? = null
                    val alreadySent = uploadedBefore
                    telegramClient.uploadDocument(
                        chatId = chatId,
                        localPath = prepared.file.absolutePath,
                        fileName = partName,
                        mimeType = if (encrypt) OCTET_STREAM else entity.mimeType,
                        caption = manifestCodec.encode(partManifest, encrypt),
                        thumbnailPath = if (index == 0) thumbnailPath else null
                    ).collect { event ->
                        when (event) {
                            is TelegramUploadEvent.Started -> Unit
                            is TelegramUploadEvent.Progress -> {
                                val within = event.transferredBytes
                                    .coerceAtMost(prepared.plainSize)
                                emit(PartUploadEvent.Progress(alreadySent + within))
                            }

                            is TelegramUploadEvent.Completed -> {
                                val document = event.document
                                stored = FilePartEntity(
                                    fileId = entity.id,
                                    partIndex = index,
                                    chatId = document.chatId,
                                    messageId = document.messageId,
                                    remoteFileId = document.remoteFileId,
                                    remoteUniqueId = document.uniqueFileId,
                                    plainOffset = prepared.plainOffset,
                                    plainSize = prepared.plainSize,
                                    storedSize = prepared.file.length(),
                                    uploadedAt = System.currentTimeMillis()
                                )
                            }
                        }
                    }

                    val part = stored ?: error("Part ${index + 1} did not finish")
                    filePartDao.upsert(part)
                    withContext(NonCancellable + dispatchers.io) { deleteScratch(prepared.file) }
                    done[index] = part
                    uploadedBefore += prepared.plainSize
                    emit(PartUploadEvent.Progress(uploadedBefore))
                    emit(PartUploadEvent.PartDone(index, partCount))
                }
            } finally {
                // Keep completed scratch parts on Pause / network drops for immediate TDLib resume.
                // Only explicit cancellation or damaged uploads clean them via discardParts().
                nextPrepared?.cancel()
            }
        }

        emit(PartUploadEvent.Completed(done.values.sortedBy { it.partIndex }, hasher?.result()))
    }

    suspend fun discardParts(fileId: String) {
        val parts = filePartDao.partsOf(fileId)
        for ((chatId, group) in parts.groupBy { it.chatId }) {
            if (chatId == null) continue
            val messageIds = group.mapNotNull { it.messageId }
            if (messageIds.isEmpty()) continue
            runCatching { telegramClient.deleteMessages(chatId, messageIds) }
                .onFailure { SafeLog.w(TAG, "Could not drop ${messageIds.size} orphan parts", it) }
        }
        filePartDao.deleteFor(listOf(fileId))
        withContext(NonCancellable + dispatchers.io) { discardLocalScratch(fileId) }
    }

    fun discardLocalScratch(fileId: String) {
        val dir = File(storagePaths.cacheDir, SCRATCH_DIR)
        if (!dir.exists()) return
        val prefix = "$fileId."
        dir.listFiles { file -> file.name.startsWith(prefix) }?.forEach { it.delete() }
    }

    private suspend fun preparePart(
        fileId: String,
        source: File,
        index: Int,
        totalSize: Long,
        partSizeBytes: Long,
        encrypt: Boolean,
        hasher: HashAccumulator?
    ): PreparedPart {
        val plainOffset = offsetOf(index, partSizeBytes)
        val plainSize = sizeOf(index, totalSize, partSizeBytes)
        val scratch = scratchFile(fileId, index)
        val expectedStoredSize = if (encrypt) streamCrypto.storedSize(plainSize) else plainSize
        val fingerprint = partFingerprint(source, plainOffset, plainSize, encrypt, expectedStoredSize)

        if (isScratchValid(scratch, expectedStoredSize, fingerprint)) {
            // Reusing cached bytes skips feeding plaintext to hasher, so abandon full-file hash.
            hasher?.abandon()
            return PreparedPart(index, plainOffset, plainSize, scratch, reused = true)
        }

        val tmp = tempScratchFile(scratch)
        deleteScratch(scratch)
        tmp.delete()
        val ctx = currentCoroutineContext()
        try {
            writePart(source, plainOffset, plainSize, tmp, encrypt, hasher) {
                ctx.ensureActive()
            }
            ctx.ensureActive()
            if (!tmp.renameTo(scratch)) {
                tmp.copyTo(scratch, overwrite = true)
                tmp.delete()
            }
            metaFile(scratch).writeText(fingerprint)
            return PreparedPart(index, plainOffset, plainSize, scratch, reused = false)
        } catch (e: Throwable) {
            tmp.delete()
            deleteScratch(scratch)
            throw e
        }
    }

    private fun hasValidScratch(
        fileId: String,
        source: File,
        index: Int,
        totalSize: Long,
        partSizeBytes: Long,
        encrypt: Boolean
    ): Boolean {
        val plainOffset = offsetOf(index, partSizeBytes)
        val plainSize = sizeOf(index, totalSize, partSizeBytes)
        val expectedStoredSize = if (encrypt) streamCrypto.storedSize(plainSize) else plainSize
        val fingerprint = partFingerprint(source, plainOffset, plainSize, encrypt, expectedStoredSize)
        return isScratchValid(scratchFile(fileId, index), expectedStoredSize, fingerprint)
    }

    private fun isScratchValid(
        scratch: File,
        expectedStoredSize: Long,
        fingerprint: String
    ): Boolean {
        if (!scratch.isFile || scratch.length() != expectedStoredSize) return false
        val meta = metaFile(scratch)
        return meta.isFile && runCatching { meta.readText() }.getOrNull() == fingerprint
    }

    private fun partFingerprint(
        source: File,
        plainOffset: Long,
        plainSize: Long,
        encrypt: Boolean,
        expectedStoredSize: Long
    ): String = "${source.length()}:${source.lastModified()}:$plainOffset:$plainSize:$encrypt:$expectedStoredSize"

    private fun hasPipelineHeadroom(partSizeBytes: Long): Boolean {
        if (partSizeBytes < FileParts.PART_SIZE) return true
        val usable = runCatching { scratchDir().usableSpace }.getOrDefault(0L)
        return usable == 0L || usable >= PIPELINE_FREE_PART_MULTIPLIER * partSizeBytes
    }

    private fun partCountFor(sizeBytes: Long, partSizeBytes: Long): Int {
        if (sizeBytes <= 0) return 1
        val whole = sizeBytes / partSizeBytes
        val remainder = sizeBytes % partSizeBytes
        return (whole + if (remainder > 0) 1 else 0).toInt().coerceAtLeast(1)
    }

    private fun offsetOf(partIndex: Int, partSizeBytes: Long): Long =
        partIndex.toLong() * partSizeBytes

    private fun sizeOf(partIndex: Int, totalSize: Long, partSizeBytes: Long): Long =
        (totalSize - offsetOf(partIndex, partSizeBytes)).coerceAtMost(partSizeBytes).coerceAtLeast(0)

    private fun writePart(
        source: File,
        plainOffset: Long,
        plainSize: Long,
        target: File,
        encrypt: Boolean,
        hasher: HashAccumulator?,
        checkActive: () -> Unit
    ) {
        target.parentFile?.mkdirs()
        source.inputStream().use { input ->
            skipExactly(input, plainOffset)
            val ranged = RangeInputStream(input, plainSize)
            val buffered = ranged.buffered(IO_BUFFER_BYTES)
            val cancellable = CancellableInputStream(buffered, checkActive)
            val hashed = hasher?.wrap(cancellable) ?: cancellable
            target.outputStream().buffered(IO_BUFFER_BYTES).use { output ->
                if (encrypt) {
                    val key = wrappedKeyRepository.getOrCreate(CryptoKeys.CONTENT)
                    streamCrypto.encryptStream(key, hashed, output)
                } else {
                    hashed.copyTo(output, IO_BUFFER_BYTES)
                }
            }
        }
    }

    private class CancellableInputStream(
        private val delegate: InputStream,
        private val checkActive: () -> Unit
    ) : InputStream() {
        override fun read(): Int {
            checkActive()
            return delegate.read()
        }

        override fun read(b: ByteArray, off: Int, len: Int): Int {
            checkActive()
            return delegate.read(b, off, len)
        }

        override fun close() = delegate.close()
    }

    private fun skipExactly(input: InputStream, count: Long) {
        var remaining = count
        while (remaining > 0) {
            val skipped = input.skip(remaining)
            if (skipped <= 0) {
                if (input.read() == -1) return
                remaining--
            } else {
                remaining -= skipped
            }
        }
    }

    private fun scratchDir(): File = File(storagePaths.cacheDir, SCRATCH_DIR).apply { mkdirs() }

    private fun scratchFile(fileId: String, index: Int): File =
        File(scratchDir(), "$fileId.$index.part")

    private fun metaFile(scratch: File): File = File(scratch.parentFile, "${scratch.name}.meta")

    private fun tempScratchFile(scratch: File): File =
        File(scratch.parentFile, "${scratch.name}.tmp")

    private fun deleteScratch(scratch: File) {
        scratch.delete()
        metaFile(scratch).delete()
        tempScratchFile(scratch).delete()
    }

    private companion object {
        const val TAG = "PartUploader"
        const val SCRATCH_DIR = "parts"
        const val OCTET_STREAM = "application/octet-stream"
        const val IO_BUFFER_BYTES = 256 * 1024
        const val PIPELINE_FREE_PART_MULTIPLIER = 3L
    }
}
