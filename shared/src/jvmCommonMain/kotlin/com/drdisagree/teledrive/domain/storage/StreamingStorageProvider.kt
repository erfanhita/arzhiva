package com.drdisagree.teledrive.domain.storage

import com.drdisagree.teledrive.core.common.AppResult
import java.io.InputStream

/**
 * JVM-level streaming extension of [StorageProvider] used by [CrossSourceTransferCoordinator],
 * WebDAV bridges, and Android SAF [DocumentsProvider] without polluting pure KMP `commonMain`.
 */
interface StreamingStorageProvider : StorageProvider {

    suspend fun openReadStream(
        source: StorageSource,
        entry: StorageEntry,
        offset: Long = 0L
    ): AppResult<InputStream>

    suspend fun writeStream(
        source: StorageSource,
        parentPath: String,
        name: String,
        mimeType: String,
        sizeBytes: Long,
        input: InputStream,
        onProgress: (Long) -> Unit = {}
    ): AppResult<StorageEntry>
}
