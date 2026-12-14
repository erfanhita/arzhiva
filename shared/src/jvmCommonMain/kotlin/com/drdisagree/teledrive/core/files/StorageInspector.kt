package com.drdisagree.teledrive.core.files

import java.io.File

class StorageInspector(
    private val storagePaths: AppStoragePaths
) {

    fun availableBytes(directory: File = storagePaths.filesDir): Long = runCatching {
        directory.usableSpace
    }.getOrDefault(0L)

    fun cacheSizeBytes(): Long = directorySize(storagePaths.cacheDir) +
            (storagePaths.externalCacheDir?.let(::directorySize) ?: 0L)

    fun directorySize(directory: File): Long {
        if (!directory.exists()) return 0L
        return directory.walkTopDown()
            .filter { it.isFile }
            .sumOf { it.length() }
    }

    fun isStagedPath(path: String): Boolean {
        val parent = File(path).parentFile ?: return false
        return parent == File(storagePaths.filesDir, "imports") ||
                parent == File(storagePaths.cacheDir, "cross_imports")
    }

    /** Removes preserved encrypted staging and multipart scratch files after an explicit cancel. */
    fun clearUploadScratch(fileId: String) {
        val staging = File(storagePaths.cacheDir, "staging")
        if (staging.exists()) {
            val prefix = "$fileId.tde"
            staging.listFiles { file -> file.name.startsWith(prefix) }?.forEach { it.delete() }
        }
        val parts = File(storagePaths.cacheDir, "parts")
        if (parts.exists()) {
            val prefix = "$fileId."
            parts.listFiles { file -> file.name.startsWith(prefix) }?.forEach { it.delete() }
        }
        clearUploadThumbnail(fileId)
    }

    fun clearUploadThumbnail(fileId: String) {
        File(storagePaths.cacheDir, "upload-thumbs/$fileId.jpg").delete()
    }

    fun pruneOldestFirst(directory: File, bytesToFree: Long): Long {
        if (bytesToFree <= 0L || !directory.exists()) return 0L
        var freed = 0L
        val files = directory.walkTopDown()
            .filter { it.isFile }
            .sortedBy { it.lastModified() }
            .toList()
        for (file in files) {
            if (freed >= bytesToFree) break
            val size = file.length()
            if (file.delete()) freed += size
        }
        return freed
    }

    /**
     * Removes all temporary upload/staging scratch files (`staging`, `parts`, `cross_staging`,
     * `upload-thumbs`) plus any orphaned copies inside `filesDir/imports` and
     * `cacheDir/cross_imports` that are no longer referenced by the DB. Never touches original user
     * files outside ARZHIVA's internal cache/imports directories.
     */
    fun clearAllUploadScratch(referencedPaths: Set<String> = emptySet()): Long {
        var freed = 0L
        listOf("staging", "parts", "cross_staging", "upload-thumbs").forEach { dirName ->
            val dir = File(storagePaths.cacheDir, dirName)
            if (dir.exists()) {
                dir.listFiles()?.forEach { child ->
                    freed += if (child.isDirectory) directorySize(child) else child.length()
                    runCatching { child.deleteRecursively() }
                }
            }
        }
        listOf(
            File(storagePaths.filesDir, "imports"),
            File(storagePaths.cacheDir, "cross_imports")
        ).forEach { importsDir ->
            if (importsDir.exists()) {
                importsDir.listFiles()?.forEach { child ->
                    if (child.isFile && child.absolutePath !in referencedPaths) {
                        freed += child.length()
                        runCatching { child.delete() }
                    }
                }
            }
        }
        return freed
    }
}
