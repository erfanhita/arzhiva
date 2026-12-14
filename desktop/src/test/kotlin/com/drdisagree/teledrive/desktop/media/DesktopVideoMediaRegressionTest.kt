package com.drdisagree.teledrive.desktop.media

import com.drdisagree.teledrive.core.files.AppStoragePaths
import com.drdisagree.teledrive.desktop.SingleInstanceLock
import com.drdisagree.teledrive.desktop.media.player.ComposeVideoFrameSink
import java.io.File
import java.nio.ByteBuffer
import java.nio.file.Files
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DesktopVideoMediaRegressionTest {

    @Test
    fun `SingleInstanceLock retains lock until explicitly released`() {
        val dir = Files.createTempDirectory("arzhiva-lock-test").toFile()
        try {
            val first = SingleInstanceLock(dir)
            val second = SingleInstanceLock(dir)
            assertTrue(first.acquire())
            System.gc()
            Thread.sleep(30)
            assertFalse(second.acquire())

            first.release()
            assertTrue(second.acquire())
            second.release()
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun `DesktopVideoThumbnailer extracts and caches small JPEG when ffmpeg is available`() = runBlocking {
        val ffmpeg = listOf("/usr/bin/ffmpeg", "/usr/local/bin/ffmpeg", "ffmpeg").firstOrNull { bin ->
            if (bin == "ffmpeg") {
                runCatching {
                    val p = ProcessBuilder("ffmpeg", "-version").start()
                    p.waitFor(2, TimeUnit.SECONDS) && p.exitValue() == 0
                }.getOrDefault(false)
            } else {
                File(bin).canExecute()
            }
        } ?: return@runBlocking

        val tempRoot = Files.createTempDirectory("arzhiva-vidthumb-test").toFile()
        try {
            val sampleMp4 = File(tempRoot, "sample.mp4")
            val proc = ProcessBuilder(
                ffmpeg, "-y", "-f", "lavfi", "-i", "testsrc=duration=1:size=320x240:rate=10",
                "-c:v", "libx264", "-pix_fmt", "yuv420p", sampleMp4.absolutePath
            ).redirectError(ProcessBuilder.Redirect.DISCARD).start()
            assertTrue(proc.waitFor(10, TimeUnit.SECONDS) && proc.exitValue() == 0)

            val paths = object : AppStoragePaths {
                override val filesDir = File(tempRoot, "files").apply { mkdirs() }
                override val cacheDir = File(tempRoot, "cache").apply { mkdirs() }
                override val externalCacheDir: File? = null
                override val externalStorageRoot: File? = null
            }
            val thumbnailer = DesktopVideoThumbnailer(paths)
            val jpg = thumbnailer.extractFrameJpeg(sampleMp4, maxDimension = 240)
            assertNotNull(jpg)
            assertTrue(jpg!!.size in 500..250_000)
            assertEquals(0xFF.toByte(), jpg[0])
            assertEquals(0xD8.toByte(), jpg[1])

            val cachedAgain = thumbnailer.extractFrameJpeg(sampleMp4, maxDimension = 240)
            assertNotNull(cachedAgain)
            assertEquals(jpg.size, cachedAgain!!.size)
        } finally {
            tempRoot.deleteRecursively()
        }
    }

    @Test
    fun `ComposeVideoFrameSink rotates and closes Skia bitmaps cleanly over many frames`() {
        val frames = AtomicInteger(0)
        val sink = ComposeVideoFrameSink(dispatchToEdt = false) { bmp ->
            assertEquals(128, bmp.width)
            assertEquals(72, bmp.height)
            frames.incrementAndGet()
        }
        sink.updateFormat(128, 72)
        val raw = ByteArray(128 * 72 * 4) { 0x44 }
        val buf = ByteBuffer.wrap(raw)
        repeat(60) {
            sink.pushFrame(buf)
        }
        assertEquals(60, frames.get())

        sink.close()
        // Pushing after close must be a safe no-op.
        sink.pushFrame(buf)
        assertEquals(60, frames.get())
    }
}
