package com.drdisagree.teledrive.presentation.preview

import com.drdisagree.teledrive.core.files.ExtractedRichDocument
import java.io.File

/**
 * Decodes desktop-only or specialized raster image formats (TIFF, PSD, TGA, ICO, PCX, PNM)
 * into PNG bytes so Coil can display them in both thumbnails and the zoomable previewer.
 */
interface PlatformImageTranscoder {
    fun toPngBytes(file: File, maxDimension: Int? = null): ByteArray?
}

object NoopPlatformImageTranscoder : PlatformImageTranscoder {
    override fun toPngBytes(file: File, maxDimension: Int?): ByteArray? = null
}

/**
 * Renders PDF pages on-demand on Desktop via Apache PDFBox (Android uses native PdfRenderer).
 */
interface PlatformPdfRenderer {
    fun pageCount(file: File): Int
    fun renderPagePng(file: File, pageIndex: Int, widthPx: Int = 1440): ByteArray?
}

object NoopPlatformPdfRenderer : PlatformPdfRenderer {
    override fun pageCount(file: File): Int = 0
    override fun renderPagePng(file: File, pageIndex: Int, widthPx: Int): ByteArray? = null
}

/**
 * Reads table names and row counts from SQLite databases in read-only mode.
 */
interface PlatformSqliteInspector {
    fun inspect(file: File): ExtractedRichDocument?
}

object NoopPlatformSqliteInspector : PlatformSqliteInspector {
    override fun inspect(file: File): ExtractedRichDocument? = null
}

/**
 * Extracts a compact JPEG thumbnail frame from local videos (e.g. Desktop ffmpeg or Android MediaMetadataRetriever)
 * so Coil never attempts to read multi-gigabyte video streams into heap memory.
 */
interface PlatformVideoThumbnailer {
    suspend fun extractFrameJpeg(file: File, maxDimension: Int = 360): ByteArray?
}

object NoopPlatformVideoThumbnailer : PlatformVideoThumbnailer {
    override suspend fun extractFrameJpeg(file: File, maxDimension: Int): ByteArray? = null
}
