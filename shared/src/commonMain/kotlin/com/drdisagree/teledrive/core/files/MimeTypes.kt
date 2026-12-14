package com.drdisagree.teledrive.core.files

object MimeTypes {

    const val GENERIC = "application/octet-stream"

    val byExtension: Map<String, String> = mapOf(
        // Video
        "mp4" to "video/mp4",
        "m4v" to "video/x-m4v",
        "mov" to "video/quicktime",
        "webm" to "video/webm",
        "ts" to "video/mp2t",
        "m2ts" to "video/mp2t",
        "mts" to "video/mp2t",
        "m2t" to "video/mp2t",
        "avi" to "video/x-msvideo",
        "wmv" to "video/x-ms-wmv",
        "flv" to "video/x-flv",
        "f4v" to "video/x-f4v",
        "asf" to "video/x-ms-asf",
        "vob" to "video/mpeg",
        "mpg" to "video/mpeg",
        "mpeg" to "video/mpeg",
        "ogv" to "video/ogg",
        "3gp" to "video/3gpp",
        "3g2" to "video/3gpp2",
        "mkv" to "video/x-matroska",
        // Audio
        "mp3" to "audio/mpeg",
        "m4a" to "audio/mp4",
        "aac" to "audio/aac",
        "ogg" to "audio/ogg",
        "oga" to "audio/ogg",
        "wav" to "audio/wav",
        "mka" to "audio/x-matroska",
        "wma" to "audio/x-ms-wma",
        "amr" to "audio/amr",
        "mid" to "audio/midi",
        "midi" to "audio/midi",
        "aif" to "audio/aiff",
        "aiff" to "audio/aiff",
        "m4b" to "audio/mp4",
        "flac" to "audio/flac",
        "opus" to "audio/opus",
        // Images & Vector & RAW
        "jpg" to "image/jpeg",
        "jpeg" to "image/jpeg",
        "png" to "image/png",
        "gif" to "image/gif",
        "bmp" to "image/bmp",
        "wbmp" to "image/vnd.wap.wbmp",
        "heic" to "image/heic",
        "heif" to "image/heif",
        "webp" to "image/webp",
        "avif" to "image/avif",
        "svg" to "image/svg+xml",
        "svgz" to "image/svg+xml",
        "tif" to "image/tiff",
        "tiff" to "image/tiff",
        "ico" to "image/x-icon",
        "cur" to "image/x-icon",
        "psd" to "image/vnd.adobe.photoshop",
        "tga" to "image/x-tga",
        "cr2" to "image/x-canon-cr2",
        "cr3" to "image/x-canon-cr3",
        "nef" to "image/x-nikon-nef",
        "arw" to "image/x-sony-arw",
        "dng" to "image/x-adobe-dng",
        "orf" to "image/x-olympus-orf",
        "rw2" to "image/x-panasonic-rw2",
        "raf" to "image/x-fuji-raf",
        "pef" to "image/x-pentax-pef",
        "srw" to "image/x-samsung-srw",
        // Documents & Spreadsheets & E-books
        "pdf" to "application/pdf",
        "docx" to "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
        "xlsx" to "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
        "pptx" to "application/vnd.openxmlformats-officedocument.presentationml.presentation",
        "odt" to "application/vnd.oasis.opendocument.text",
        "ods" to "application/vnd.oasis.opendocument.spreadsheet",
        "odp" to "application/vnd.oasis.opendocument.presentation",
        "epub" to "application/epub+zip",
        "rtf" to "application/rtf",
        "csv" to "text/csv",
        "tsv" to "text/tab-separated-values",
        "eml" to "message/rfc822",
        "vcf" to "text/vcard",
        "ics" to "text/calendar",
        // Text, Code, Config & Data
        "txt" to "text/plain",
        "log" to "text/plain",
        "md" to "text/markdown",
        "markdown" to "text/markdown",
        "mdx" to "text/markdown",
        "json" to "application/json",
        "jsonc" to "application/json",
        "json5" to "application/json",
        "xml" to "application/xml",
        "html" to "text/html",
        "htm" to "text/html",
        "xhtml" to "application/xhtml+xml",
        "css" to "text/css",
        "scss" to "text/plain",
        "sass" to "text/plain",
        "less" to "text/plain",
        "yml" to "application/yaml",
        "yaml" to "application/yaml",
        "toml" to "text/plain",
        "ini" to "text/plain",
        "conf" to "text/plain",
        "cfg" to "text/plain",
        "env" to "text/plain",
        "properties" to "text/plain",
        "kt" to "text/plain",
        "kts" to "text/plain",
        "java" to "text/plain",
        "py" to "text/plain",
        "js" to "text/javascript",
        "jsx" to "text/plain",
        "tsx" to "text/plain",
        "mjs" to "text/javascript",
        "cjs" to "text/javascript",
        "go" to "text/plain",
        "rs" to "text/plain",
        "c" to "text/plain",
        "h" to "text/plain",
        "cpp" to "text/plain",
        "hpp" to "text/plain",
        "cc" to "text/plain",
        "cs" to "text/plain",
        "dart" to "text/plain",
        "swift" to "text/plain",
        "rb" to "text/plain",
        "php" to "text/plain",
        "sh" to "text/plain",
        "bash" to "text/plain",
        "zsh" to "text/plain",
        "ps1" to "text/plain",
        "bat" to "text/plain",
        "cmd" to "text/plain",
        "sql" to "text/plain",
        "gradle" to "text/plain",
        "groovy" to "text/plain",
        "scala" to "text/plain",
        "lua" to "text/plain",
        "r" to "text/plain",
        "proto" to "text/plain",
        "graphql" to "text/plain",
        "gql" to "text/plain",
        "tf" to "text/plain",
        "hcl" to "text/plain",
        "nix" to "text/plain",
        "cmake" to "text/plain",
        "diff" to "text/plain",
        "patch" to "text/plain",
        "srt" to "text/plain",
        "vtt" to "text/vtt",
        "ass" to "text/plain",
        "sub" to "text/plain",
        "nfo" to "text/plain",
        "tex" to "text/plain",
        "rst" to "text/plain",
        "pem" to "text/plain",
        "crt" to "text/plain",
        "pub" to "text/plain",
        // Archives & Packages
        "zip" to "application/zip",
        "cbz" to "application/zip",
        "jar" to "application/java-archive",
        "war" to "application/zip",
        "ear" to "application/zip",
        "aar" to "application/zip",
        "ipa" to "application/zip",
        "7z" to "application/x-7z-compressed",
        "rar" to "application/vnd.rar",
        "cbr" to "application/vnd.rar",
        "tar" to "application/x-tar",
        "tgz" to "application/gzip",
        "tbz2" to "application/x-bzip2",
        "txz" to "application/x-xz",
        "gz" to "application/gzip",
        "bz2" to "application/x-bzip2",
        "xz" to "application/x-xz",
        "deb" to "application/vnd.debian.binary-package",
        "ar" to "application/x-archive",
        "cpio" to "application/x-cpio",
        "apk" to "application/vnd.android.package-archive",
        // Databases
        "db" to "application/x-sqlite3",
        "sqlite" to "application/x-sqlite3",
        "sqlite3" to "application/x-sqlite3"
    )

    fun fromFileName(fileName: String): String {
        val lower = fileName.lowercase()
        when {
            lower.endsWith(".tar.gz") -> return "application/gzip"
            lower.endsWith(".tar.bz2") -> return "application/x-bzip2"
            lower.endsWith(".tar.xz") -> return "application/x-xz"
            lower in SPECIAL_TEXT_FILENAMES -> return "text/plain"
        }
        val extension = lower.substringAfterLast('.', "")
        if (extension.isEmpty()) return GENERIC
        return byExtension[extension] ?: platformMimeTypeFromExtension(extension) ?: GENERIC
    }

    fun effective(mimeType: String?, fileName: String): String =
        mimeType?.takeIf { it.isNotBlank() && it != GENERIC } ?: fromFileName(fileName)

    fun isImage(mimeType: String): Boolean = mimeType.startsWith("image/")

    fun isImage(mimeType: String, fileName: String?): Boolean {
        val ext = extensionOf(fileName)
        return isImage(mimeType) || ext in STANDARD_IMAGE_EXTENSIONS || ext in RASTER_EXTRA_EXTENSIONS || isSvg(mimeType, fileName)
    }

    fun isSvg(mimeType: String, fileName: String? = null): Boolean {
        val ext = extensionOf(fileName)
        return mimeType == "image/svg+xml" || ext == "svg" || ext == "svgz"
    }

    fun isRasterExtraImage(mimeType: String, fileName: String? = null): Boolean {
        val ext = extensionOf(fileName)
        return ext in RASTER_EXTRA_EXTENSIONS || mimeType in RASTER_EXTRA_MIMES
    }

    fun isRawImage(mimeType: String, fileName: String? = null): Boolean {
        val ext = extensionOf(fileName)
        return mimeType in RAW_IMAGE_MIMES || ext in RAW_IMAGE_EXTENSIONS
    }

    fun isVideo(mimeType: String, fileName: String? = null): Boolean {
        val ext = extensionOf(fileName)
        if (ext == "ts") return false // Avoid confusing TypeScript files unless proven video by path/MIME
        return mimeType.startsWith("video/") || ext in VIDEO_EXTENSIONS
    }

    fun isVideo(mimeType: String): Boolean = mimeType.startsWith("video/")

    fun isAudio(mimeType: String, fileName: String? = null): Boolean =
        mimeType.startsWith("audio/") || extensionOf(fileName) in AUDIO_EXTENSIONS

    fun isAudio(mimeType: String): Boolean = mimeType.startsWith("audio/")

    fun isPdf(mimeType: String, fileName: String? = null): Boolean =
        mimeType == "application/pdf" || extensionOf(fileName) == "pdf"

    fun isPdf(mimeType: String): Boolean = mimeType == "application/pdf"

    fun isSpreadsheet(mimeType: String, fileName: String? = null): Boolean {
        val ext = extensionOf(fileName)
        return ext in SPREADSHEET_EXTENSIONS || mimeType in SPREADSHEET_MIMES
    }

    fun isRichDocument(mimeType: String, fileName: String? = null): Boolean {
        val ext = extensionOf(fileName)
        return ext in RICH_DOC_EXTENSIONS || mimeType in RICH_DOC_MIMES
    }

    fun isDatabase(mimeType: String, fileName: String? = null): Boolean {
        val ext = extensionOf(fileName)
        return ext in DATABASE_EXTENSIONS || mimeType == "application/x-sqlite3" || mimeType == "application/vnd.sqlite3"
    }

    fun isMarkdown(mimeType: String): Boolean = mimeType == "text/markdown"

    fun isMarkdown(mimeType: String, fileName: String?): Boolean =
        mimeType == "text/markdown" || extensionOf(fileName) in setOf("md", "markdown", "mdx")

    fun isApk(mimeType: String, fileName: String? = null): Boolean =
        mimeType == "application/vnd.android.package-archive" ||
                extensionOf(fileName) == "apk"

    fun isText(mimeType: String, fileName: String? = null): Boolean {
        if (isSpreadsheet(mimeType, fileName) || isRichDocument(mimeType, fileName) || isSvg(mimeType, fileName)) {
            return false
        }
        val lower = fileName?.lowercase().orEmpty()
        val ext = extensionOf(fileName)
        return isText(mimeType) ||
                ext in TEXT_CODE_EXTENSIONS ||
                lower in SPECIAL_TEXT_FILENAMES
    }

    fun isText(mimeType: String): Boolean =
        mimeType.startsWith("text/") ||
                mimeType == "application/json" ||
                mimeType == "application/xml" ||
                mimeType == "application/yaml" ||
                mimeType == "application/javascript" ||
                mimeType == "application/x-sh"

    fun isArchive(mimeType: String, fileName: String? = null): Boolean {
        val lower = fileName?.lowercase().orEmpty()
        val ext = extensionOf(fileName)
        return isArchive(mimeType) ||
                ext in ARCHIVE_EXTENSIONS ||
                lower.endsWith(".tar.gz") ||
                lower.endsWith(".tar.bz2") ||
                lower.endsWith(".tar.xz")
    }

    fun isArchive(mimeType: String): Boolean = mimeType in ARCHIVE_MIMES

    fun supportsInlineThumbnail(mimeType: String, fileName: String? = null): Boolean {
        val eff = if (fileName != null) effective(mimeType, fileName) else mimeType
        return isRawImage(eff, fileName) ||
                isSvg(eff, fileName) ||
                isImage(eff, fileName) ||
                isVideo(eff, fileName) ||
                isApk(eff, fileName) ||
                isPdf(eff, fileName)
    }

    private fun extensionOf(fileName: String?): String =
        fileName?.substringAfterLast('.', "")?.lowercase().orEmpty()

    private val STANDARD_IMAGE_EXTENSIONS = setOf(
        "jpg", "jpeg", "png", "gif", "webp", "bmp", "wbmp", "heic", "heif", "avif"
    )

    private val RASTER_EXTRA_EXTENSIONS = setOf(
        "tif", "tiff", "psd", "tga", "ico", "cur", "pcx", "pbm", "pgm", "ppm", "pnm", "xbm", "xpm"
    )

    private val RASTER_EXTRA_MIMES = setOf(
        "image/tiff", "image/x-icon", "image/vnd.microsoft.icon", "image/vnd.adobe.photoshop", "image/x-tga"
    )

    private val VIDEO_EXTENSIONS = setOf(
        "mp4", "m4v", "mov", "webm", "mkv", "avi", "wmv", "flv", "f4v", "asf", "vob", "mpg", "mpeg", "ogv", "3gp", "3g2", "m2ts", "mts", "m2t"
    )

    private val AUDIO_EXTENSIONS = setOf(
        "mp3", "m4a", "aac", "ogg", "oga", "wav", "mka", "wma", "amr", "mid", "midi", "aif", "aiff", "m4b", "flac", "opus"
    )

    private val SPREADSHEET_EXTENSIONS = setOf("csv", "tsv", "xlsx", "ods")

    private val SPREADSHEET_MIMES = setOf(
        "text/csv",
        "text/tab-separated-values",
        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
        "application/vnd.oasis.opendocument.spreadsheet"
    )

    private val RICH_DOC_EXTENSIONS = setOf(
        "docx", "pptx", "odt", "odp", "epub", "rtf", "eml", "vcf", "ics", "html", "htm", "xhtml"
    )

    private val RICH_DOC_MIMES = setOf(
        "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
        "application/vnd.openxmlformats-officedocument.presentationml.presentation",
        "application/vnd.oasis.opendocument.text",
        "application/vnd.oasis.opendocument.presentation",
        "application/epub+zip",
        "application/rtf",
        "text/rtf",
        "message/rfc822",
        "text/vcard",
        "text/calendar",
        "text/html",
        "application/xhtml+xml"
    )

    private val DATABASE_EXTENSIONS = setOf("db", "sqlite", "sqlite3")

    private val TEXT_CODE_EXTENSIONS = setOf(
        "txt", "log", "md", "markdown", "mdx", "json", "jsonc", "json5", "xml", "yml", "yaml",
        "toml", "ini", "conf", "cfg", "env", "properties", "kt", "kts", "java", "py", "js",
        "jsx", "tsx", "mjs", "cjs", "vue", "svelte", "css", "scss", "sass", "less", "go",
        "rs", "c", "h", "cpp", "hpp", "cc", "cs", "fs", "dart", "swift", "m", "mm", "rb", "php",
        "sh", "bash", "zsh", "fish", "ps1", "bat", "cmd", "sql", "gradle", "groovy", "scala",
        "lua", "r", "proto", "graphql", "gql", "tf", "hcl", "nix", "cmake", "diff", "patch",
        "srt", "vtt", "ass", "sub", "nfo", "tex", "rst", "pem", "crt", "pub", "asc", "gitignore"
    )

    private val SPECIAL_TEXT_FILENAMES = setOf(
        "makefile", "dockerfile", "jenkinsfile", "procfile", "license", "notice", "readme",
        "changelog", "authors", "contributors", ".gitignore", ".gitattributes", ".editorconfig",
        ".env", ".bashrc", ".zshrc", ".profile", ".dockerignore"
    )

    private val ARCHIVE_EXTENSIONS = setOf(
        "zip", "cbz", "jar", "war", "ear", "aar", "ipa", "7z", "tar", "tgz", "tbz2", "txz",
        "gz", "bz2", "xz", "deb", "ar", "cpio", "rar", "cbr"
    )

    private val ARCHIVE_MIMES = setOf(
        "application/zip",
        "application/java-archive",
        "application/x-7z-compressed",
        "application/vnd.rar",
        "application/x-tar",
        "application/gzip",
        "application/x-bzip2",
        "application/x-xz",
        "application/vnd.debian.binary-package",
        "application/x-archive",
        "application/x-cpio"
    )

    private val RAW_IMAGE_EXTENSIONS = setOf(
        "cr2", "cr3", "nef", "arw", "dng", "orf", "rw2", "raf", "pef", "srw"
    )

    private val RAW_IMAGE_MIMES = setOf(
        "image/x-canon-cr2",
        "image/x-canon-cr3",
        "image/x-nikon-nef",
        "image/x-sony-arw",
        "image/x-adobe-dng",
        "image/x-olympus-orf",
        "image/x-panasonic-rw2",
        "image/x-fuji-raf",
        "image/x-pentax-pef",
        "image/x-samsung-srw"
    )
}
