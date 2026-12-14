package com.drdisagree.teledrive.providers.local

import com.drdisagree.teledrive.domain.storage.DeviceFileCategory
import java.io.InputStream

data class LocalFileEntry(
    val path: String,
    val parentPath: String,
    val name: String,
    val isDirectory: Boolean,
    val sizeBytes: Long,
    val modifiedAt: Long
)

/**
 * Platform-abstracted local filesystem bridge so Desktop (NIO / OS roots) and Android
 * (internal storage + SD/USB SAF via SimpleStorage) share [LocalStorageProvider].
 */
interface LocalFileSystemBridge {

    suspend fun roots(customRootPath: String?, includeHidden: Boolean = false): List<LocalFileEntry>

    suspend fun list(path: String, includeHidden: Boolean = false): List<LocalFileEntry>

    suspend fun scanByCategory(
        customRootPath: String?,
        category: DeviceFileCategory,
        includeHidden: Boolean = false,
        limit: Int = 1200
    ): List<LocalFileEntry> = emptyList()

    suspend fun mkdir(parentPath: String, name: String): LocalFileEntry

    suspend fun rename(path: String, newName: String): LocalFileEntry

    suspend fun delete(path: String): Boolean

    suspend fun move(sourcePath: String, targetParentPath: String): LocalFileEntry

    suspend fun openRead(path: String, offset: Long = 0L): InputStream

    suspend fun write(
        parentPath: String,
        name: String,
        input: InputStream,
        onProgress: (Long) -> Unit = {}
    ): LocalFileEntry

    suspend fun exists(path: String): Boolean
}
