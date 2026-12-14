package com.drdisagree.teledrive.core.transfer

import com.drdisagree.teledrive.core.common.AppError
import com.drdisagree.teledrive.core.common.AppResult
import com.drdisagree.teledrive.core.common.runCatchingCancellable
import com.drdisagree.teledrive.core.files.AppStoragePaths
import com.drdisagree.teledrive.core.files.Hashing
import com.drdisagree.teledrive.domain.repository.StorageSourceRepository
import com.drdisagree.teledrive.domain.storage.CrossSourceTransferMode
import com.drdisagree.teledrive.domain.storage.CrossSourceTransferProgress
import com.drdisagree.teledrive.domain.storage.CrossSourceTransferRequest
import com.drdisagree.teledrive.domain.storage.StorageProviderRegistry
import com.drdisagree.teledrive.domain.storage.StreamingStorageProvider
import java.io.File
import java.io.InputStream
import java.security.DigestInputStream
import java.security.MessageDigest
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext

/**
 * Orchestrates copy and move operations between any two [StreamingStorageProvider] backends
 * (e.g., Local <-> Telegram, Local <-> S3, SMB <-> WebDAV), preserving SHA-256 verification
 * and indexing the resulting multi-location mapping in [StorageSourceRepository].
 */
class CrossSourceTransferCoordinator(
    private val providerRegistry: StorageProviderRegistry,
    private val sourceRepository: StorageSourceRepository,
    private val storagePaths: AppStoragePaths
) {

    fun transfer(request: CrossSourceTransferRequest): Flow<AppResult<CrossSourceTransferProgress>> = flow {
        if (request.entry.isDirectory) {
            emit(AppResult.Failure(AppError.UnsupportedOperation("Directory cross-source transfer requires recursive expansion")))
            return@flow
        }
        val srcProvider = providerRegistry.providerOf(request.source.type) as? StreamingStorageProvider
            ?: run {
                emit(AppResult.Failure(AppError.UnsupportedOperation("Source provider ${request.source.type.displayName} does not support streaming")))
                return@flow
            }
        val dstProvider = providerRegistry.providerOf(request.destination.type) as? StreamingStorageProvider
            ?: run {
                emit(AppResult.Failure(AppError.UnsupportedOperation("Destination provider ${request.destination.type.displayName} does not support streaming")))
                return@flow
            }

        val totalBytes = request.entry.sizeBytes.coerceAtLeast(0L)
        emit(
            AppResult.Success(
                CrossSourceTransferProgress.InProgress(
                    transferredBytes = 0L,
                    totalBytes = totalBytes,
                    stage = "Reading from ${request.source.displayName}"
                )
            )
        )

        val stageDir = File(storagePaths.cacheDir, "cross_staging").apply { mkdirs() }
        val tempFile = File(stageDir, "${UUID.randomUUID()}.stage")
        var computedSha256: String? = null
        try {
            val readResult = srcProvider.openReadStream(request.source, request.entry, offset = 0L)
            val input = when (readResult) {
                is AppResult.Success -> readResult.value
                is AppResult.Failure -> {
                    emit(readResult)
                    return@flow
                }
            }
            val digest = MessageDigest.getInstance("SHA-256")
            var copied = 0L
            input.use { raw ->
                DigestInputStream(raw, digest).use { dis ->
                    tempFile.outputStream().buffered(IO_BUFFER_BYTES).use { out ->
                        val buf = ByteArray(IO_BUFFER_BYTES)
                        while (true) {
                            val n = dis.read(buf)
                            if (n <= 0) break
                            out.write(buf, 0, n)
                            copied += n
                        }
                    }
                }
            }
            computedSha256 = digest.digest().joinToString("") { "%02x".format(it) }
            val expectedHash = request.entry.contentHashSha256
            if (!expectedHash.isNullOrBlank() && !expectedHash.equals(computedSha256, ignoreCase = true)) {
                emit(AppResult.Failure(AppError.TransferFailed("SHA-256 integrity mismatch")))
                return@flow
            }

            // Index source location with verified SHA-256
            sourceRepository.indexEntryLocation(request.entry, computedSha256)

            emit(
                AppResult.Success(
                    CrossSourceTransferProgress.InProgress(
                        transferredBytes = copied / 2,
                        totalBytes = totalBytes.coerceAtLeast(copied),
                        stage = "Writing to ${request.destination.displayName}"
                    )
                )
            )

            val writeResult = tempFile.inputStream().buffered(IO_BUFFER_BYTES).use { stagedInput ->
                dstProvider.writeStream(
                    source = request.destination,
                    parentPath = request.destinationParentPath,
                    name = request.entry.name,
                    mimeType = request.entry.mimeType,
                    sizeBytes = tempFile.length(),
                    input = stagedInput,
                    onProgress = {}
                )
            }
            when (writeResult) {
                is AppResult.Success -> {
                    val destEntry = writeResult.value.copy(contentHashSha256 = computedSha256)
                    sourceRepository.indexEntryLocation(destEntry, computedSha256)
                    if (request.mode == CrossSourceTransferMode.MOVE) {
                        srcProvider.deleteEntry(request.source, request.entry.path)
                    }
                    emit(
                        AppResult.Success(
                            CrossSourceTransferProgress.Completed(
                                destinationEntry = destEntry,
                                verifiedSha256 = computedSha256
                            )
                        )
                    )
                }
                is AppResult.Failure -> emit(writeResult)
            }
        } catch (t: Throwable) {
            val result = runCatchingCancellable { throw t }
            if (result.isFailure) {
                emit(AppResult.Failure(AppError.Unknown(t.message ?: "Cross-source transfer failed")))
            }
        } finally {
            tempFile.delete()
        }
    }.flowOn(Dispatchers.IO)

    suspend fun copyOrMove(request: CrossSourceTransferRequest): AppResult<CrossSourceTransferProgress.Completed> =
        withContext(Dispatchers.IO) {
            var completed: CrossSourceTransferProgress.Completed? = null
            var failure: AppResult.Failure? = null
            transfer(request).collect { result ->
                when (result) {
                    is AppResult.Success -> {
                        val value = result.value
                        if (value is CrossSourceTransferProgress.Completed) {
                            completed = value
                        }
                    }
                    is AppResult.Failure -> failure = result
                }
            }
            failure ?: completed?.let { AppResult.Success(it) }
                ?: AppResult.Failure(AppError.Unknown("Transfer did not complete"))
        }

    companion object {
        private const val IO_BUFFER_BYTES = 256 * 1024
    }
}
