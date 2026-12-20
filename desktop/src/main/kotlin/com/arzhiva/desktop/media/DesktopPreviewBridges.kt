package com.arzhiva.desktop.media

import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import com.arzhiva.core.files.AppStoragePaths
import com.arzhiva.core.files.ExtractedRichDocument
import com.arzhiva.core.files.Hashing
import com.arzhiva.presentation.preview.PlatformImageTranscoder
import com.arzhiva.presentation.preview.PlatformPdfRenderer
import com.arzhiva.presentation.preview.PlatformSqliteInspector
import com.arzhiva.presentation.preview.PlatformVideoThumbnailer
import java.awt.Image
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.concurrent.CompletableFuture
import java.util.concurrent.TimeUnit
import javax.imageio.ImageIO
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import org.apache.commons.imaging.Imaging
import org.apache.pdfbox.Loader
import org.apache.pdfbox.rendering.PDFRenderer

class DesktopImageTranscoder : PlatformImageTranscoder {
    override fun toPngBytes(file: File, maxDimension: Int?): ByteArray? = runCatching {
        if (!file.isFile || file.length() > 64L * 1024 * 1024) return null
        val decoded = Imaging.getBufferedImage(file) ?: ImageIO.read(file) ?: return null
        val target = if (maxDimension != null && maxOf(decoded.width, decoded.height) > maxDimension) {
            val scale = maxDimension.toDouble() / maxOf(decoded.width, decoded.height)
            val w = (decoded.width * scale).toInt().coerceAtLeast(1)
            val h = (decoded.height * scale).toInt().coerceAtLeast(1)
            val scaled = decoded.getScaledInstance(w, h, Image.SCALE_SMOOTH)
            BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB).also { canvas ->
                val g = canvas.createGraphics()
                g.drawImage(scaled, 0, 0, null)
                g.dispose()
            }
        } else {
            decoded
        }
        ByteArrayOutputStream().use { out ->
            ImageIO.write(target, "png", out)
            out.toByteArray()
        }
    }.getOrNull()
}

class DesktopPdfRenderer : PlatformPdfRenderer {
    override fun pageCount(file: File): Int = runCatching {
        if (!file.isFile) return 0
        Loader.loadPDF(file).use { doc -> doc.numberOfPages }
    }.getOrDefault(0)

    override fun renderPagePng(file: File, pageIndex: Int, widthPx: Int): ByteArray? = runCatching {
        if (!file.isFile || pageIndex < 0) return null
        Loader.loadPDF(file).use { doc ->
            if (pageIndex >= doc.numberOfPages) return null
            val page = doc.getPage(pageIndex)
            val pageWidthPt = page.cropBox.width.coerceAtLeast(72f)
            val dpi = ((widthPx.toFloat() / pageWidthPt) * 72f).coerceIn(72f, 220f)
            val image = PDFRenderer(doc).renderImageWithDPI(pageIndex, dpi)
            ByteArrayOutputStream().use { out ->
                ImageIO.write(image, "png", out)
                out.toByteArray()
            }
        }
    }.getOrNull()
}

class DesktopSqliteInspector : PlatformSqliteInspector {
    override fun inspect(file: File): ExtractedRichDocument? = runCatching {
        if (!file.isFile || file.length() < 16L) return null
        val connection = BundledSQLiteDriver().open(file.absolutePath)
        try {
            val tables = mutableListOf<String>()
            val views = mutableListOf<String>()
            connection.prepare(
                "SELECT type, name FROM sqlite_master WHERE name NOT LIKE 'sqlite_%' ORDER BY type, name LIMIT 200"
            ).use { stmt ->
                while (stmt.step()) {
                    val type = stmt.getText(0)
                    val name = stmt.getText(1)
                    if (type == "table") tables += name else if (type == "view") views += name
                }
            }
            val md = buildString {
                if (tables.isNotEmpty()) {
                    append("## Tables (${tables.size})\n\n")
                    tables.forEach { tbl ->
                        val count = runCatching {
                            connection.prepare("SELECT COUNT(*) FROM \"${tbl.replace("\"", "\"\"")}\"").use { cStmt ->
                                if (cStmt.step()) cStmt.getLong(0) else null
                            }
                        }.getOrNull()
                        if (count != null) append("- `$tbl` — $count rows\n") else append("- `$tbl`\n")
                    }
                    append("\n")
                }
                if (views.isNotEmpty()) {
                    append("## Views (${views.size})\n\n")
                    views.forEach { v -> append("- `$v`\n") }
                }
            }.trim().ifBlank { "Empty SQLite database (no user tables yet)." }
            ExtractedRichDocument(
                title = file.name,
                markdown = md,
                metadata = listOf("Format" to "SQLite", "Tables" to tables.size.toString())
            )
        } finally {
            connection.close()
        }
    }.getOrNull()
}

class DesktopVideoThumbnailer(
    private val storagePaths: AppStoragePaths
) : PlatformVideoThumbnailer {

    private val semaphore = Semaphore(2)
    private val ffmpegBinary: String? by lazy {
        listOf("/usr/bin/ffmpeg", "/usr/local/bin/ffmpeg", "/opt/homebrew/bin/ffmpeg", "ffmpeg")
            .firstOrNull { candidate ->
                if (candidate == "ffmpeg") {
                    runCatching {
                        val proc = ProcessBuilder("ffmpeg", "-version")
                            .redirectOutput(ProcessBuilder.Redirect.DISCARD)
                            .redirectError(ProcessBuilder.Redirect.DISCARD)
                            .start()
                        proc.waitFor(2, TimeUnit.SECONDS) && proc.exitValue() == 0
                    }.getOrDefault(false)
                } else {
                    File(candidate).let { it.isFile && it.canExecute() }
                }
            }
    }

    override suspend fun extractFrameJpeg(file: File, maxDimension: Int): ByteArray? = withContext(Dispatchers.IO) {
        if (!file.isFile || file.length() <= 0L) return@withContext null
        val binary = ffmpegBinary ?: return@withContext null
        val cacheDir = File(storagePaths.cacheDir, "local-video-thumbs").apply { mkdirs() }
        val keySeed = "${file.absolutePath}:${file.length()}:${file.lastModified()}:$maxDimension"
        val cacheKey = Hashing.sha256(keySeed.encodeToByteArray().inputStream())
            ?: return@withContext null
        val cached = File(cacheDir, "$cacheKey.jpg")
        if (cached.isFile && cached.length() > 0L) {
            return@withContext runCatching { cached.readBytes() }.getOrNull()
        }

        semaphore.withPermit {
            if (cached.isFile && cached.length() > 0L) {
                return@withPermit runCatching { cached.readBytes() }.getOrNull()
            }
            val bytes = probeFrame(binary, file, maxDimension, seekSeconds = 2, useThumbnailFilter = true)
                ?: probeFrame(binary, file, maxDimension, seekSeconds = 2, useThumbnailFilter = false)
                ?: probeFrame(binary, file, maxDimension, seekSeconds = 0, useThumbnailFilter = false)
            if (bytes != null && bytes.isNotEmpty()) {
                runCatching { cached.writeBytes(bytes) }
            }
            bytes
        }
    }

    private fun probeFrame(
        binary: String,
        file: File,
        maxDimension: Int,
        seekSeconds: Int,
        useThumbnailFilter: Boolean
    ): ByteArray? =
        runCatching {
            val scaleExpr = if (useThumbnailFilter) {
                "thumbnail=n=24,scale='min($maxDimension,iw)':-2"
            } else {
                "scale='min($maxDimension,iw)':-2"
            }
            val proc = ProcessBuilder(
                binary,
                "-y",
                "-v", "error",
                "-ss", seekSeconds.toString(),
                "-i", file.absolutePath,
                "-frames:v", "1",
                "-vf", scaleExpr,
                "-q:v", "5",
                "-f", "image2pipe",
                "-vcodec", "mjpeg",
                "pipe:1"
            )
                .redirectError(ProcessBuilder.Redirect.DISCARD)
                .start()
            val timedOut = java.util.concurrent.atomic.AtomicBoolean(false)
            val killer = CompletableFuture.runAsync(
                {
                    if (proc.isAlive) {
                        timedOut.set(true)
                        proc.destroyForcibly()
                    }
                },
                CompletableFuture.delayedExecutor(4, TimeUnit.SECONDS)
            )
            try {
                val out = ByteArrayOutputStream()
                val buf = ByteArray(16 * 1024)
                var total = 0
                proc.inputStream.use { input ->
                    while (total < MAX_THUMB_BYTES && !timedOut.get()) {
                        val n = input.read(buf, 0, minOf(buf.size, MAX_THUMB_BYTES - total))
                        if (n <= 0) break
                        out.write(buf, 0, n)
                        total += n
                    }
                }
                val finished = !timedOut.get() && proc.waitFor(2, TimeUnit.SECONDS)
                if (!finished) {
                    proc.destroyForcibly()
                    return@runCatching null
                }
                if (proc.exitValue() != 0 || total == 0) return@runCatching null
                out.toByteArray()
            } finally {
                killer.cancel(false)
                if (proc.isAlive) proc.destroyForcibly()
            }
        }.getOrNull()

    private companion object {
        const val MAX_THUMB_BYTES = 2 * 1024 * 1024
    }
}
