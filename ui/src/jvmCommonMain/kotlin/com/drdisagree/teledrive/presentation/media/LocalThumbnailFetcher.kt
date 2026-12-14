package com.drdisagree.teledrive.presentation.media

import coil3.ImageLoader
import coil3.decode.DataSource
import coil3.decode.ImageSource
import coil3.fetch.FetchResult
import coil3.fetch.Fetcher
import coil3.fetch.SourceFetchResult
import coil3.request.Options
import com.drdisagree.teledrive.core.files.MimeTypes
import com.drdisagree.teledrive.core.files.RichDocumentExtractor
import com.drdisagree.teledrive.core.media.ApkIconExtractor
import com.drdisagree.teledrive.core.media.LocalEntryThumbnailModel
import com.drdisagree.teledrive.core.media.RawPreviewExtractor
import com.drdisagree.teledrive.presentation.preview.NoopPlatformImageTranscoder
import com.drdisagree.teledrive.presentation.preview.NoopPlatformPdfRenderer
import com.drdisagree.teledrive.presentation.preview.NoopPlatformVideoThumbnailer
import com.drdisagree.teledrive.presentation.preview.PlatformImageTranscoder
import com.drdisagree.teledrive.presentation.preview.PlatformPdfRenderer
import com.drdisagree.teledrive.presentation.preview.PlatformVideoThumbnailer
import java.io.File
import okio.Buffer
import okio.FileSystem
import okio.Path.Companion.toOkioPath

/**
 * Fetches inline thumbnails for local/mounted files while browsing folders in MultiSourceFilesBrowser
 * (standard photos, SVG vectors, camera RAW embedded JPEGs, APK icons, PSD/ICO/TIFF, PDF page 1, videos).
 * Never passes raw multi-GB video or binary files to Coil's default image decoders on Desktop.
 */
class LocalThumbnailFetcher(
    private val model: LocalEntryThumbnailModel,
    private val imageTranscoder: PlatformImageTranscoder = NoopPlatformImageTranscoder,
    private val pdfRenderer: PlatformPdfRenderer = NoopPlatformPdfRenderer,
    private val videoThumbnailer: PlatformVideoThumbnailer = NoopPlatformVideoThumbnailer,
    private val allowRawVideoDecode: Boolean = false
) : Fetcher {

    override suspend fun fetch(): FetchResult? {
        val file = File(model.path)
        if (!file.isFile || file.length() <= 0L) return null
        val mime = MimeTypes.effective(model.mimeType, model.name)

        return when {
            MimeTypes.isVideo(mime, model.name) -> {
                val frame = runCatching { videoThumbnailer.extractFrameJpeg(file, maxDimension = 360) }
                    .getOrNull()
                if (frame != null && frame.isNotEmpty()) {
                    bytesResult(frame, "image/jpeg")
                } else if (allowRawVideoDecode) {
                    fileResult(file, mime)
                } else {
                    null
                }
            }

            MimeTypes.isRawImage(mime, model.name) -> {
                val bytes = RawPreviewExtractor.extractPreviewJpeg(file) ?: return null
                bytesResult(bytes, "image/jpeg")
            }

            MimeTypes.isApk(mime, model.name) -> {
                val bytes = ApkIconExtractor.extractIconBytes(file) ?: return null
                bytesResult(bytes, "image/png")
            }

            MimeTypes.isRasterExtraImage(mime, model.name) -> {
                val transcoded = runCatching { imageTranscoder.toPngBytes(file, maxDimension = 256) }.getOrNull()
                if (transcoded != null && transcoded.isNotEmpty()) {
                    bytesResult(transcoded, "image/png")
                } else {
                    val embedded = RichDocumentExtractor.extractEmbeddedRasterImage(file, model.name)
                    if (embedded != null && embedded.isNotEmpty()) {
                        bytesResult(embedded, null)
                    } else if (file.length() <= MAX_DIRECT_IMAGE_BYTES) {
                        fileResult(file, mime)
                    } else {
                        null
                    }
                }
            }

            MimeTypes.isPdf(mime, model.name) -> {
                val bytes = runCatching { pdfRenderer.renderPagePng(file, 0, widthPx = 280) }.getOrNull()
                    ?: return null
                bytesResult(bytes, "image/png")
            }

            MimeTypes.isSvg(mime, model.name) -> {
                if (file.length() <= MAX_DIRECT_IMAGE_BYTES) fileResult(file, "image/svg+xml") else null
            }

            MimeTypes.isImage(mime, model.name) && file.length() <= MAX_DIRECT_IMAGE_BYTES -> {
                fileResult(file, mime)
            }

            else -> null
        }
    }

    private fun bytesResult(bytes: ByteArray, mimeType: String?): FetchResult =
        SourceFetchResult(
            source = ImageSource(
                source = Buffer().write(bytes),
                fileSystem = FileSystem.SYSTEM
            ),
            mimeType = mimeType,
            dataSource = DataSource.DISK
        )

    private fun fileResult(file: File, mimeType: String?): FetchResult =
        SourceFetchResult(
            source = ImageSource(
                file = file.toOkioPath(),
                fileSystem = FileSystem.SYSTEM
            ),
            mimeType = mimeType,
            dataSource = DataSource.DISK
        )

    private companion object {
        const val MAX_DIRECT_IMAGE_BYTES = 48L * 1024 * 1024
    }
}

class LocalThumbnailFetcherFactory(
    private val imageTranscoder: PlatformImageTranscoder = NoopPlatformImageTranscoder,
    private val pdfRenderer: PlatformPdfRenderer = NoopPlatformPdfRenderer,
    private val videoThumbnailer: PlatformVideoThumbnailer = NoopPlatformVideoThumbnailer,
    private val allowRawVideoDecode: Boolean = false
) : Fetcher.Factory<LocalEntryThumbnailModel> {
    override fun create(
        data: LocalEntryThumbnailModel,
        options: Options,
        imageLoader: ImageLoader
    ): Fetcher = LocalThumbnailFetcher(
        model = data,
        imageTranscoder = imageTranscoder,
        pdfRenderer = pdfRenderer,
        videoThumbnailer = videoThumbnailer,
        allowRawVideoDecode = allowRawVideoDecode
    )
}
