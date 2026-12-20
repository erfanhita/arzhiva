package com.arzhiva.core.files

import java.io.OutputStream

interface DownloadWriter {

    fun write(
        fileName: String,
        mimeType: String,
        folderPath: String? = null,
        body: (OutputStream) -> Unit
    ): String?

    fun write(
        fileName: String,
        mimeType: String,
        folderPath: String? = null,
        replaceExisting: Boolean,
        body: (OutputStream) -> Unit
    ): String? = write(fileName, mimeType, folderPath, body)

    fun findExistingPath(fileName: String, folderPath: String? = null): String? = null

    fun deleteExisting(localPath: String? = null, fileName: String? = null, folderPath: String? = null): Boolean = false

    fun openPartial(
        fileName: String,
        mimeType: String,
        folderPath: String?,
        token: String?
    ): PartialDownload?

    fun freeBytes(folderPath: String?): Long?
}
