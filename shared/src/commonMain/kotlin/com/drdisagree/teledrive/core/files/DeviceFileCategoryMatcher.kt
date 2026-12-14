package com.drdisagree.teledrive.core.files

import com.drdisagree.teledrive.domain.storage.DeviceFileCategory

object DeviceFileCategoryMatcher {

    private val docExtensions = setOf(
        "doc", "docx", "odt", "rtf",
        "xls", "xlsx", "ods", "csv", "tsv",
        "ppt", "pptx", "odp",
        "txt", "md", "markdown", "log", "json", "xml", "yml", "yaml", "ini", "toml",
        "epub", "mobi", "sqlite", "db", "sqlite3",
        "html", "htm", "eml", "ics", "vcf"
    )

    private val archiveExtensions = setOf(
        "zip", "rar", "7z", "tar", "gz", "tgz", "bz2", "tbz2", "xz", "txz", "zst", "apk"
    )

    private val skippedDirNames = setOf(
        "node_modules", ".git", ".hg", ".svn", ".gradle", ".m2", "build", "target",
        "__pycache__", ".venv", "venv", ".idea", ".dart_tool", ".pub-cache",
        ".cargo", ".rustup", ".npm", ".nvm", "pods", ".next", ".nuxt",
        "00-toolchains", "toolchains", "android-sdk",
        ".thumbnails", ".trash", ".trash-1000", "lost+found"
    )

    fun matches(
        category: DeviceFileCategory,
        mimeType: String,
        fileName: String
    ): Boolean {
        val mime = MimeTypes.effective(mimeType, fileName)
        val ext = fileName.substringAfterLast('.', "").lowercase()
        return when (category) {
            DeviceFileCategory.FOLDERS -> false
            DeviceFileCategory.PHOTOS ->
                MimeTypes.isImage(mime, fileName) ||
                    MimeTypes.isRawImage(mime, fileName) ||
                    MimeTypes.isSvg(mime, fileName) ||
                    MimeTypes.isRasterExtraImage(mime, fileName)

            DeviceFileCategory.VIDEOS ->
                MimeTypes.isVideo(mime)

            DeviceFileCategory.PDFS ->
                MimeTypes.isPdf(mime, fileName) || ext == "pdf"

            DeviceFileCategory.DOCUMENTS ->
                !MimeTypes.isPdf(mime, fileName) &&
                    ext != "pdf" &&
                    (
                        MimeTypes.isRichDocument(mime, fileName) ||
                            MimeTypes.isSpreadsheet(mime, fileName) ||
                            MimeTypes.isDatabase(mime, fileName) ||
                            MimeTypes.isText(mime) ||
                            mime.contains("presentation") ||
                            mime.contains("epub") ||
                            ext in docExtensions
                        )

            DeviceFileCategory.AUDIO ->
                MimeTypes.isAudio(mime)

            DeviceFileCategory.ARCHIVES ->
                MimeTypes.isArchive(mime, fileName) ||
                    MimeTypes.isApk(mime, fileName) ||
                    ext in archiveExtensions
        }
    }

    fun shouldSkipDirectoryName(dirName: String, includeHidden: Boolean): Boolean {
        if (dirName.isBlank()) return true
        val lower = dirName.lowercase()
        if (lower in skippedDirNames) return true
        if (!includeHidden && dirName.startsWith(".")) return true
        return false
    }

    fun shouldSkipRelativeSubpath(fullPath: String): Boolean {
        val normalized = fullPath.replace('\\', '/').lowercase()
        return normalized.contains("/android/data/") ||
            normalized.endsWith("/android/data") ||
            normalized.contains("/android/obb/") ||
            normalized.endsWith("/android/obb") ||
            normalized.contains("/android/sdk/") ||
            normalized.endsWith("/android/sdk") ||
            normalized.contains("/cmake-build-") ||
            normalized.contains("/windows/winsxs") ||
            normalized.contains("/windows/system32")
    }
}
