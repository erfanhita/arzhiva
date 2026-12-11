package com.drdisagree.teledrive.core.transfer

import com.drdisagree.teledrive.core.common.SafeLog
import com.drdisagree.teledrive.core.crypto.CryptoKeys
import com.drdisagree.teledrive.core.crypto.KeyUnavailableException
import com.drdisagree.teledrive.core.crypto.StreamCrypto
import com.drdisagree.teledrive.core.crypto.WrappedKeyRepository
import com.drdisagree.teledrive.core.dispatchers.DispatcherProvider
import com.drdisagree.teledrive.core.files.PartialDownload
import com.drdisagree.teledrive.core.telegram.TelegramClient
import com.drdisagree.teledrive.core.telegram.TelegramDownloadEvent
import com.drdisagree.teledrive.data.local.dao.FilePartDao
import com.drdisagree.teledrive.data.local.entity.FilePartEntity
import java.io.File
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * The partly built file is kept between attempts, so a download resumes from the part it reached.
 * When disk headroom allows, part N+1 starts downloading while part N is decrypted and appended.
 */
class PartDownloader(
    private val telegramClient: TelegramClient,
    private val filePartDao: FilePartDao,
    private val streamCrypto: StreamCrypto,
    private val wrappedKeyRepository: WrappedKeyRepository,
    private val dispatchers: DispatcherProvider
) {

    private class PrefetchHandle(
        val remoteFileId: String,
        val events: Channel<TelegramDownloadEvent>,
        val job: Job
    )

    fun download(
        fileId: String,
        encrypted: Boolean,
        target: PartialDownload
    ): Flow<PartDownloadEvent> = flow {
        val parts = filePartDao.partsOf(fileId).sortedBy { it.partIndex }
        if (parts.isEmpty()) error("File has no parts on record")

        val resumeFrom = withContext(dispatchers.io) { resumePoint(target, parts) }
        var written = resumeFrom.second
        emit(PartDownloadEvent.Progress(written))

        val remaining = parts.drop(resumeFrom.first)
        if (remaining.isEmpty()) {
            emit(PartDownloadEvent.Completed(target.token))
            return@flow
        }

        coroutineScope {
            var prefetch: PrefetchHandle? = null
            try {
                for (pos in remaining.indices) {
                    val part = remaining[pos]
                    val remoteFileId = part.remoteFileId
                        ?: error("Part ${part.partIndex + 1} is missing")

                    var downloaded: String? = null
                    val handle = prefetch?.takeIf { it.remoteFileId == remoteFileId }
                    prefetch = null

                    if (handle != null) {
                        for (event in handle.events) {
                            when (event) {
                                is TelegramDownloadEvent.Progress -> emit(
                                    PartDownloadEvent.Progress(
                                        written + event.transferredBytes.coerceAtMost(part.plainSize)
                                    )
                                )

                                is TelegramDownloadEvent.Completed -> downloaded = event.localPath
                            }
                        }
                        handle.job.join()
                    } else {
                        telegramClient.downloadDocument(remoteFileId).collect { event ->
                            when (event) {
                                is TelegramDownloadEvent.Progress -> emit(
                                    PartDownloadEvent.Progress(
                                        written + event.transferredBytes.coerceAtMost(part.plainSize)
                                    )
                                )

                                is TelegramDownloadEvent.Completed -> downloaded = event.localPath
                            }
                        }
                    }

                    val source = downloaded?.let(::File)?.takeIf { it.exists() }
                        ?: error("Part ${part.partIndex + 1} did not download")

                    emit(PartDownloadEvent.Joining(part.partIndex))

                    val nextPart = remaining.getOrNull(pos + 1)
                    val nextRemoteId = nextPart?.remoteFileId
                    if (nextPart != null && nextRemoteId != null && hasPrefetchHeadroom(source, nextPart)) {
                        prefetch = launchPrefetch(nextRemoteId)
                    }

                    withContext(dispatchers.io) {
                        appendPart(source, target, encrypted)
                        if (target.length() != written + part.plainSize) {
                            target.truncate(written)
                            error("Part ${part.partIndex + 1} was not written completely")
                        }
                    }
                    runCatching { telegramClient.deleteLocalCopy(remoteFileId) }
                        .onFailure { SafeLog.w(TAG, "Could not free part ${part.partIndex + 1}", it) }

                    written += part.plainSize
                    emit(PartDownloadEvent.Progress(written))
                }
            } finally {
                // Cancel in-flight prefetch without deleting TDLib's local file so partially
                // downloaded bytes survive pause or network drops and resume immediately.
                prefetch?.job?.cancel()
                prefetch?.events?.close()
            }
        }

        emit(PartDownloadEvent.Completed(target.token))
    }

    private fun CoroutineScope.launchPrefetch(remoteFileId: String): PrefetchHandle {
        val channel = Channel<TelegramDownloadEvent>(Channel.UNLIMITED)
        val job = launch(dispatchers.io) {
            try {
                telegramClient.downloadDocument(remoteFileId).collect { event ->
                    channel.send(event)
                }
                channel.close()
            } catch (e: CancellationException) {
                channel.close(e)
                throw e
            } catch (e: Throwable) {
                // Deliver failure lazily when the main loop advances to this part so the
                // currently-appending part still finishes and commits safely.
                channel.close(e)
            }
        }
        return PrefetchHandle(remoteFileId, channel, job)
    }

    private fun hasPrefetchHeadroom(source: File, nextPart: FilePartEntity): Boolean {
        val needed = nextPart.storedSize.coerceAtLeast(nextPart.plainSize)
        if (needed < FileParts.PART_SIZE) return true
        val usable = runCatching { source.usableSpace }.getOrDefault(0L)
        return usable == 0L || usable >= needed + PREFETCH_MARGIN_BYTES
    }

    private fun appendPart(source: File, target: PartialDownload, encrypted: Boolean) {
        target.append { output ->
            val buffered = output.buffered(IO_BUFFER_BYTES)
            if (encrypted) {
                val key = wrappedKeyRepository.get(CryptoKeys.CONTENT)
                    ?: throw KeyUnavailableException(CryptoKeys.CONTENT)
                source.inputStream().buffered(IO_BUFFER_BYTES).use { input ->
                    streamCrypto.decryptStream(key, input, buffered)
                }
            } else {
                source.inputStream().buffered(IO_BUFFER_BYTES).use { input ->
                    input.copyTo(buffered, IO_BUFFER_BYTES)
                }
            }
            buffered.flush()
        }
    }

    /** Only whole parts count: a half-written one cannot be trusted and is fetched again. */
    private fun resumePoint(target: PartialDownload, parts: List<FilePartEntity>): Pair<Int, Long> {
        val length = target.length()
        if (length == 0L) return 0 to 0L
        var covered = 0L
        var index = 0
        for (part in parts) {
            if (covered + part.plainSize > length) break
            covered += part.plainSize
            index++
        }
        if (covered != length) target.truncate(covered)
        return index to covered
    }

    private companion object {
        const val TAG = "PartDownloader"
        const val IO_BUFFER_BYTES = 256 * 1024
        const val PREFETCH_MARGIN_BYTES = 256L * 1024 * 1024
    }
}
