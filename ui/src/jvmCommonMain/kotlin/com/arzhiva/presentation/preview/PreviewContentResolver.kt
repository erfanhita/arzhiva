package com.arzhiva.presentation.preview

import com.arzhiva.core.media.ThumbnailStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import com.arzhiva.resources.Res
import com.arzhiva.resources.preview_archive_failed
import com.arzhiva.resources.preview_fetch_failed
import com.arzhiva.resources.preview_no_copy_available
import com.arzhiva.resources.preview_no_preview_for_type
import com.arzhiva.resources.preview_only_zip
import com.arzhiva.resources.preview_read_failed
import com.arzhiva.core.common.SafeLog
import com.arzhiva.core.files.AppStoragePaths
import com.arzhiva.core.crypto.CryptoKeys
import com.arzhiva.core.crypto.StreamCrypto
import com.arzhiva.core.crypto.WrappedKeyRepository
import com.arzhiva.core.dispatchers.DispatcherProvider
import com.arzhiva.core.files.MimeTypes
import com.arzhiva.core.files.RichDocumentExtractor
import com.arzhiva.core.media.ApkIconExtractor
import com.arzhiva.core.media.MediaPart
import com.arzhiva.core.media.RawPreviewExtractor
import com.arzhiva.core.telegram.TelegramClient
import com.arzhiva.core.telegram.TelegramConnectionState
import com.arzhiva.core.telegram.TelegramDownloadEvent
import com.arzhiva.domain.model.DriveFile
import com.arzhiva.domain.model.FileCategory
import com.arzhiva.domain.repository.CacheRepository
import com.arzhiva.domain.repository.FileRepository
import com.arzhiva.domain.repository.SettingsRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import java.io.File

/** Original local files are always plaintext; only remote copies and caches are ever encrypted. */
class PreviewContentResolver(
    private val storagePaths: AppStoragePaths,
    private val telegramClient: TelegramClient,
    private val streamCrypto: StreamCrypto,
    private val wrappedKeyRepository: WrappedKeyRepository,
    private val cacheRepository: CacheRepository,
    private val fileRepository: FileRepository,
    private val settingsRepository: SettingsRepository,
    private val thumbnailStore: ThumbnailStore,
    private val dispatchers: DispatcherProvider,
    private val platformImageTranscoder: PlatformImageTranscoder = NoopPlatformImageTranscoder,
    private val platformSqliteInspector: PlatformSqliteInspector = NoopPlatformSqliteInspector
) {

    private val scope = CoroutineScope(SupervisorJob() + dispatchers.io)

    suspend fun pruneIfDeletedRemotely(file: DriveFile): Boolean = withContext(dispatchers.io) {
        if (!file.hasRemoteCopy) return@withContext false
        val chatId = file.chatId ?: return@withContext false
        val messageId = file.messageId ?: return@withContext false
        val state = runCatching { telegramClient.connectionState.value }.getOrNull()
        val missing = runCatching {
            telegramClient.chatExists(chatId) == false ||
                (state == TelegramConnectionState.READY &&
                    telegramClient.getDocument(chatId, messageId) == null)
        }.getOrDefault(false)
        if (!missing) return@withContext false
        if (!file.hasLocalCopy) {
            cacheRepository.dropOlderPreviewCaches(file.id, currentPath = "")
        }
        true
    }

    fun resolve(file: DriveFile): Flow<PreviewContent> = flow {
        emit(PreviewContent.Loading)
        val localPath = file.localPath?.takeIf { File(it).exists() }
        if (localPath != null) {
            emit(fromLocal(file, localPath))
            return@flow
        }

        val remoteFileId = file.remoteFileId
        if (!file.hasRemoteCopy || remoteFileId == null) {
            emit(PreviewContent.Failed(Res.string.preview_no_copy_available))
            return@flow
        }

        val prefs = settingsRepository.preferences.first()
        val isMedia = file.category == FileCategory.VIDEO || file.category == FileCategory.AUDIO
        val mediaParts = if (isMedia) fileRepository.getMediaParts(file.id) else emptyList()

        if (prefs.streamBeforeDownload && isMedia && !mediaParts.isNullOrEmpty()) {
            if (!file.isEncrypted || wrappedKeyRepository.exists(CryptoKeys.CONTENT)) {
                captureVideoFrame(file, mediaParts)
                emit(
                    PreviewContent.StreamedMedia(
                        remoteFileId = remoteFileId,
                        isAudio = file.category == FileCategory.AUDIO,
                        parts = mediaParts,
                        encrypted = file.isEncrypted
                    )
                )
                return@flow
            }
        }

        if (prefs.streamBeforeDownload && isMedia && mediaParts != null && mediaParts.isEmpty()) {
            if (!file.isEncrypted) {
                emit(
                    PreviewContent.StreamedMedia(
                        remoteFileId = remoteFileId,
                        isAudio = file.category == FileCategory.AUDIO
                    )
                )
                return@flow
            }

            if (wrappedKeyRepository.exists(CryptoKeys.CONTENT)) {
                val single = listOf(MediaPart(remoteFileId, 0, file.sizeBytes))
                captureVideoFrame(file, single)
                emit(
                    PreviewContent.StreamedMedia(
                        remoteFileId = remoteFileId,
                        isAudio = file.category == FileCategory.AUDIO,
                        parts = single,
                        encrypted = true
                    )
                )
                return@flow
            }
        }

        // Only small files are fetched on open, so browsing stays instant and a large transfer
        // never starts unasked.
        val autoFetchable = file.sizeBytes <= AUTO_PREVIEW_LIMIT &&
                (MimeTypes.isImage(file.mimeType, file.name) ||
                        MimeTypes.isRawImage(file.mimeType, file.name) ||
                        MimeTypes.isSvg(file.mimeType, file.name) ||
                        MimeTypes.isText(file.mimeType, file.name) ||
                        MimeTypes.isSpreadsheet(file.mimeType, file.name) ||
                        MimeTypes.isRichDocument(file.mimeType, file.name) ||
                        MimeTypes.isPdf(file.mimeType, file.name) ||
                        MimeTypes.isArchive(file.mimeType, file.name) ||
                        MimeTypes.isDatabase(file.mimeType, file.name) ||
                        MimeTypes.isApk(file.mimeType, file.name))
        if (!autoFetchable) {
            emit(PreviewContent.RequiresDownload(file.sizeBytes))
            return@flow
        }

        val cached = fetchToCache(file) { transferred, total ->
            emit(PreviewContent.DownloadProgress(transferred, total))
        }
        if (cached == null) {
            emit(PreviewContent.Failed(Res.string.preview_fetch_failed))
        } else {
            emit(fromLocal(file, cached.absolutePath))
            if (file.isEncrypted && MimeTypes.isImage(file.mimeType)) {
                runCatching { thumbnailStore.storeFromDecrypted(file.id, cached) }
            }
        }
    }
        .catch { failure ->
            SafeLog.w(TAG, "Preview failed", failure)
            emit(PreviewContent.Failed(Res.string.preview_fetch_failed))
        }
        .flowOn(dispatchers.io)

    private fun captureVideoFrame(file: DriveFile, parts: List<MediaPart>) {
        if (!file.isEncrypted || file.category != FileCategory.VIDEO) return
        scope.launch {
            runCatching { thumbnailStore.storeFromStream(file.id, parts, encrypted = true) }
        }
    }

    private fun fromLocal(file: DriveFile, path: String): PreviewContent {
        val mime = MimeTypes.effective(file.mimeType, file.name)
        val localFile = File(path)
        return when {
            file.name.lowercase().endsWith(".ts") && RichDocumentExtractor.looksLikePlainText(localFile) -> readText(path)
            MimeTypes.isRawImage(mime, file.name) -> readRawImage(path)
            MimeTypes.isSvg(mime, file.name) -> PreviewContent.Image(localFile)
            MimeTypes.isRasterExtraImage(mime, file.name) -> readExtraRasterImage(localFile, file.name)
            MimeTypes.isImage(mime, file.name) -> PreviewContent.Image(localFile)
            MimeTypes.isVideo(mime, file.name) -> PreviewContent.LocalMedia(path, isAudio = false)
            MimeTypes.isAudio(mime, file.name) -> PreviewContent.LocalMedia(path, isAudio = true)
            MimeTypes.isPdf(mime, file.name) -> PreviewContent.Pdf(path)
            MimeTypes.isSpreadsheet(mime, file.name) -> readSpreadsheet(localFile, file.name)
            MimeTypes.isRichDocument(mime, file.name) -> readRichDocument(localFile, file.name)
            MimeTypes.isDatabase(mime, file.name) -> readDatabase(localFile)
            MimeTypes.isApk(mime, file.name) -> readApkOrArchive(localFile, file.name)
            MimeTypes.isArchive(mime, file.name) -> readArchive(localFile, file.name)
            MimeTypes.isText(mime, file.name) -> readText(path)
            RichDocumentExtractor.looksLikePlainText(localFile) -> readText(path)
            else -> PreviewContent.Unsupported(Res.string.preview_no_preview_for_type)
        }
    }

    private fun readRawImage(path: String): PreviewContent = runCatching {
        val bytes = RawPreviewExtractor.extractPreviewJpeg(File(path))
        if (bytes != null && bytes.isNotEmpty()) {
            PreviewContent.Image(bytes)
        } else {
            PreviewContent.Unsupported(Res.string.preview_no_preview_for_type)
        }
    }.getOrElse { PreviewContent.Unsupported(Res.string.preview_no_preview_for_type) }

    private fun readExtraRasterImage(file: File, fileName: String): PreviewContent {
        val transcoded = runCatching { platformImageTranscoder.toPngBytes(file) }.getOrNull()
        if (transcoded != null && transcoded.isNotEmpty()) {
            return PreviewContent.Image(transcoded)
        }
        val embedded = RichDocumentExtractor.extractEmbeddedRasterImage(file, fileName)
        if (embedded != null && embedded.isNotEmpty()) {
            return PreviewContent.Image(embedded)
        }
        // Let Coil/Android attempt native decode for ICO/TIFF where supported by the OS
        return PreviewContent.Image(file)
    }

    private fun readSpreadsheet(file: File, fileName: String): PreviewContent {
        val table = RichDocumentExtractor.extractTable(file, fileName)
        if (table != null) return PreviewContent.Table(table)
        return if (RichDocumentExtractor.looksLikePlainText(file)) {
            readText(file.absolutePath)
        } else {
            PreviewContent.Unsupported(Res.string.preview_no_preview_for_type)
        }
    }

    private fun readRichDocument(file: File, fileName: String): PreviewContent {
        val doc = RichDocumentExtractor.extractRichDocument(file, fileName)
        if (doc != null) return PreviewContent.RichDocument(doc)
        return if (RichDocumentExtractor.looksLikePlainText(file)) {
            readText(file.absolutePath)
        } else {
            PreviewContent.Unsupported(Res.string.preview_no_preview_for_type)
        }
    }

    private fun readDatabase(file: File): PreviewContent {
        val inspected = runCatching { platformSqliteInspector.inspect(file) }.getOrNull()
        if (inspected != null) return PreviewContent.RichDocument(inspected)
        return PreviewContent.Unsupported(Res.string.preview_no_preview_for_type)
    }

    private fun readApkOrArchive(file: File, fileName: String): PreviewContent {
        val iconBytes = runCatching { ApkIconExtractor.extractIconBytes(file) }.getOrNull()
        if (iconBytes != null && iconBytes.isNotEmpty()) {
            return PreviewContent.Image(iconBytes)
        }
        return readArchive(file, fileName)
    }

    private fun readText(path: String): PreviewContent = runCatching {
        val target = File(path)
        val truncated = target.length() > TEXT_LIMIT
        val bytes = target.inputStream().use { stream ->
            val buffer = ByteArray(TEXT_LIMIT)
            var read = 0
            while (read < TEXT_LIMIT) {
                val count = stream.read(buffer, read, TEXT_LIMIT - read)
                if (count <= 0) break
                read += count
            }
            buffer.copyOf(read)
        }
        PreviewContent.PlainText(String(bytes, Charsets.UTF_8), truncated)
    }.getOrElse { PreviewContent.Failed(Res.string.preview_read_failed) }

    private fun readArchive(file: File, fileName: String): PreviewContent {
        ArchiveInspector.readCompressedTextIfSmall(file, fileName)?.let { (text, truncated) ->
            return PreviewContent.PlainText(text, truncated)
        }
        val result = ArchiveInspector.readArchive(file, fileName)
            ?: return PreviewContent.Unsupported(Res.string.preview_only_zip)
        return PreviewContent.Archive(result.second, result.first)
    }

    private suspend fun fetchToCache(
        file: DriveFile,
        onProgress: suspend (Long, Long) -> Unit
    ): File? {
        val previewDir = File(storagePaths.cacheDir, "previews").apply { mkdirs() }
        val version = file.remoteUniqueId ?: file.messageId?.toString()
        val target = File(previewDir, "${file.id}-$version-${file.name}")
        if (target.exists() && target.length() > 0) {
            cacheRepository.touchPreviewCache(target.absolutePath)
            return target
        }
        cacheRepository.dropOlderPreviewCaches(file.id, target.absolutePath)

        var tdlibPath: String? = null
        telegramClient.downloadDocument(file.remoteFileId ?: return null)
            .collect { event ->
                when (event) {
                    is TelegramDownloadEvent.Progress ->
                        onProgress(event.transferredBytes, event.totalBytes)

                    is TelegramDownloadEvent.Completed -> tdlibPath = event.localPath
                }
            }
        val source = tdlibPath?.let(::File)?.takeIf { it.exists() } ?: return null

        val success = runCatching {
            if (file.isEncrypted) {
                val key = wrappedKeyRepository.get(CryptoKeys.CONTENT)
                    ?: error("Encryption key missing")
                source.inputStream().buffered().use { input ->
                    target.outputStream().buffered().use { output ->
                        streamCrypto.decryptStream(key, input, output)
                    }
                }
            } else {
                source.copyTo(target, overwrite = true)
            }
        }.isSuccess

        if (!success) {
            target.delete()
            return null
        }
        runCatching { telegramClient.deleteLocalCopy(file.remoteFileId ?: return@runCatching) }
        cacheRepository.recordPreviewCache(
            fileId = file.id,
            path = target.absolutePath,
            sizeBytes = target.length()
        )
        return target
    }

    companion object {
        private const val TAG = "PreviewContent"
        private const val AUTO_PREVIEW_LIMIT = 10L * 1024 * 1024
        private const val TEXT_LIMIT = 256 * 1024
    }
}
