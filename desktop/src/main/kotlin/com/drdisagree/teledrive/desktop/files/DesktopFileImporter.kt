package com.drdisagree.teledrive.desktop.files

import com.drdisagree.teledrive.core.files.AppStoragePaths
import com.drdisagree.teledrive.core.files.ImportSource
import com.drdisagree.teledrive.core.files.expandDirectory
import com.drdisagree.teledrive.core.files.FileImporter
import com.drdisagree.teledrive.core.files.FileNameUtils
import com.drdisagree.teledrive.core.files.ImportedFile
import java.io.File

/**
 * Desktop references are plain readable paths, so imports use the original file and never stage a
 * copy.
 */
class DesktopFileImporter(
    private val storagePaths: AppStoragePaths
) : FileImporter {

    override fun import(reference: String): ImportedFile? {
        val file = File(reference)
        if (!file.isFile || !file.canRead()) return null
        return ImportedFile(
            path = file.absolutePath,
            name = FileNameUtils.sanitize(file.name),
            sizeBytes = file.length()
        )
    }

    override fun inspect(reference: String): Pair<String, Long>? {
        val file = File(reference)
        if (!file.isFile || !file.canRead()) return null
        return FileNameUtils.sanitize(file.name) to file.length()
    }

    override fun discard(imported: ImportedFile) {
        if (isStaged(imported.path)) File(imported.path).delete()
    }

    override fun expand(reference: String): List<ImportSource> =
        expandDirectory(reference) ?: listOf(ImportSource(reference, ""))

    override fun isStaged(path: String): Boolean {
        val parent = File(path).parentFile ?: return false
        return parent == File(storagePaths.filesDir, IMPORT_DIR) ||
                parent == File(storagePaths.cacheDir, CROSS_IMPORT_DIR)
    }

    override fun sweepOrphans(referencedPaths: Set<String>) {
        listOf(
            File(storagePaths.filesDir, IMPORT_DIR),
            File(storagePaths.cacheDir, CROSS_IMPORT_DIR)
        ).forEach { dir ->
            val staged = dir.listFiles() ?: return@forEach
            staged.filter { it.isFile && it.absolutePath !in referencedPaths }
                .forEach { it.delete() }
        }
    }

    private companion object {
        const val IMPORT_DIR = "imports"
        const val CROSS_IMPORT_DIR = "cross_imports"
    }
}
