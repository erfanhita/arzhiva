package com.drdisagree.teledrive.presentation.media

import coil3.fetch.SourceFetchResult
import com.drdisagree.teledrive.core.media.LocalEntryThumbnailModel
import com.drdisagree.teledrive.presentation.preview.PlatformVideoThumbnailer
import java.io.File
import java.nio.file.Files
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LocalThumbnailFetcherTest {

    @Test
    fun `never returns raw multi-GB video file to image decoder when allowRawVideoDecode is false`() = runBlocking {
        val dir = Files.createTempDirectory("arzhiva-thumb-video-guard").toFile()
        try {
            val mkv = File(dir, "movie.mkv").apply { writeBytes(ByteArray(1024)) }
            val mp4 = File(dir, "clip.mp4").apply { writeBytes(ByteArray(1024)) }

            val mkvFetcher = LocalThumbnailFetcher(
                model = LocalEntryThumbnailModel(mkv.absolutePath, mkv.name, "video/x-matroska", 1L),
                allowRawVideoDecode = false
            )
            val mp4Fetcher = LocalThumbnailFetcher(
                model = LocalEntryThumbnailModel(mp4.absolutePath, mp4.name, "video/mp4", 1L),
                allowRawVideoDecode = false
            )
            assertNull(mkvFetcher.fetch())
            assertNull(mp4Fetcher.fetch())

            // When a PlatformVideoThumbnailer produces JPEG bytes, emit those compact JPEG bytes directly.
            val jpegStub = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xD9.toByte())
            val thumbFetcher = LocalThumbnailFetcher(
                model = LocalEntryThumbnailModel(mkv.absolutePath, mkv.name, "video/x-matroska", 1L),
                videoThumbnailer = object : PlatformVideoThumbnailer {
                    override suspend fun extractFrameJpeg(file: File, maxDimension: Int) = jpegStub
                },
                allowRawVideoDecode = false
            )
            val result = thumbFetcher.fetch() as? SourceFetchResult
            assertEquals("image/jpeg", result?.mimeType)

            // When allowRawVideoDecode is true (Android VideoFrameDecoder path), raw file source is permitted cleanly.
            val androidFetcher = LocalThumbnailFetcher(
                model = LocalEntryThumbnailModel(mp4.absolutePath, mp4.name, "video/mp4", 1L),
                allowRawVideoDecode = true
            )
            assertTrue(androidFetcher.fetch() is SourceFetchResult)

            // Unknown non-image files never reach SkiaImageDecoder via LocalThumbnailFetcher.
            val bin = File(dir, "archive.bin").apply { writeBytes(ByteArray(256)) }
            val binFetcher = LocalThumbnailFetcher(
                model = LocalEntryThumbnailModel(bin.absolutePath, bin.name, "application/octet-stream", 1L)
            )
            assertNull(binFetcher.fetch())
        } finally {
            dir.deleteRecursively()
        }
    }
}
