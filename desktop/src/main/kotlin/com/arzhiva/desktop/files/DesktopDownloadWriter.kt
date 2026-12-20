package com.arzhiva.desktop.files

import com.arzhiva.core.files.DownloadWriter
import com.arzhiva.core.files.FileNameUtils
import com.arzhiva.core.files.FilePartialDownload
import com.arzhiva.core.files.PartialDownload
import com.arzhiva.domain.repository.SettingsRepository
import java.io.File
import java.io.OutputStream
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking

class DesktopDownloadWriter(
    private val settingsRepository: SettingsRepository
) : DownloadWriter {

    override fun write(
        fileName: String,
        mimeType: String,
        folderPath: String?,
        body: (OutputStream) -> Unit
    ): String? = write(fileName, mimeType, folderPath, replaceExisting = false, body = body)

    override fun write(
        fileName: String,
        mimeType: String,
        folderPath: String?,
        replaceExisting: Boolean,
        body: (OutputStream) -> Unit
    ): String? = runCatching {
        val target = directoryFor(folderPath)
        target.mkdirs()
        val sanitized = FileNameUtils.sanitize(fileName)
        val resolvedName = if (replaceExisting) {
            File(target, sanitized).delete()
            sanitized
        } else {
            FileNameUtils.uniqueName(sanitized) { candidate ->
                File(target, candidate).exists()
            }
        }
        val destination = File(target, resolvedName)
        destination.outputStream().use(body)
        destination.absolutePath
    }.getOrNull()

    override fun findExistingPath(fileName: String, folderPath: String?): String? {
        val target = File(directoryFor(folderPath), FileNameUtils.sanitize(fileName))
        return target.takeIf { it.exists() && it.isFile }?.absolutePath
    }

    override fun deleteExisting(localPath: String?, fileName: String?, folderPath: String?): Boolean {
        var deleted = false
        if (!localPath.isNullOrBlank()) {
            val f = File(localPath)
            if (f.exists() && f.delete()) deleted = true
        }
        if (!fileName.isNullOrBlank()) {
            val f = File(directoryFor(folderPath), FileNameUtils.sanitize(fileName))
            if (f.exists() && f.delete()) deleted = true
        }
        return deleted
    }

    override fun openPartial(
        fileName: String,
        mimeType: String,
        folderPath: String?,
        token: String?
    ): PartialDownload? = runCatching {
        FilePartialDownload.open(directoryFor(folderPath), fileName, token)
    }.getOrNull()

    override fun freeBytes(folderPath: String?): Long? = runCatching {
        val target = directoryFor(folderPath)
        target.mkdirs()
        target.usableSpace.takeIf { it > 0 }
    }.getOrNull()

    private fun directoryFor(folderPath: String?): File {
        val configured = runBlocking { settingsRepository.preferences.first() }.downloadDirectory
        val base = configured?.let(::File)
            ?: File(System.getProperty("user.home"), "Downloads")
        val root = File(base, ROOT_DIR)
        return folderPath
            ?.split('/')
            ?.filter { it.isNotBlank() }
            ?.fold(root) { parent, segment -> File(parent, FileNameUtils.sanitize(segment)) }
            ?: root
    }

    private companion object {
        const val ROOT_DIR = "Arzhiva"
    }
}
