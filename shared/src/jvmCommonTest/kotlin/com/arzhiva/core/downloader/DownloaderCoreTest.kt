package com.arzhiva.core.downloader

import com.arzhiva.core.downloader.pro.DownloadSegment
import com.arzhiva.core.downloader.pro.OkioSpeedLimiter
import com.arzhiva.core.downloader.pro.PartSplitSupport
import com.arzhiva.core.downloader.pro.SegmentedHttpDownloader
import com.arzhiva.core.downloader.pro.splitToRanges
import com.arzhiva.core.files.AppStoragePaths
import com.arzhiva.core.files.DeviceFileCategoryMatcher
import com.arzhiva.core.files.DownloadWriter
import com.arzhiva.core.files.MimeTypes
import com.arzhiva.core.files.PartialDownload
import com.arzhiva.data.local.dao.MediaDownloadDao
import com.arzhiva.data.local.entity.MediaDownloadEntity
import com.arzhiva.data.repository.MediaDownloadRepositoryImpl
import com.arzhiva.domain.downloader.DuplicateConflictStrategy
import com.arzhiva.domain.downloader.MediaDownloadRequest
import com.arzhiva.domain.downloader.MediaDownloadScheduler
import com.arzhiva.domain.downloader.MediaDownloadStatus
import com.arzhiva.domain.downloader.MediaDownloaderEngine
import com.arzhiva.domain.downloader.MediaSourceKind
import com.arzhiva.domain.downloader.QualityPreset
import com.arzhiva.domain.model.UserPreferences
import com.arzhiva.domain.repository.SettingsRepository
import com.arzhiva.domain.storage.DeviceFileCategory
import com.sun.net.httpserver.HttpServer
import java.io.File
import java.io.OutputStream
import java.lang.reflect.Proxy
import java.net.InetSocketAddress
import java.nio.file.Files
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import okio.Buffer
import okio.Source
import okio.Timeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DownloaderCoreTest {

    @Test
    fun extractsHttpUrlFromSharedYouTubeText() {
        val raw = "Check out this video!\nhttps://youtu.be/dQw4w9WgXcQ?si=abc123."
        assertEquals(
            "https://youtu.be/dQw4w9WgXcQ?si=abc123",
            UrlExtractorUtils.extractFirstHttpUrl(raw)
        )
        assertNull(UrlExtractorUtils.extractFirstHttpUrl("Just a plain text note without links"))
    }

    @Test
    fun distinguishesDirectFileUrlsFromVideoSites() {
        assertFalse(UrlExtractorUtils.isLikelyDirectFileUrl("https://www.youtube.com/watch?v=abc"))
        assertFalse(UrlExtractorUtils.isLikelyDirectFileUrl("https://instagram.com/reel/xyz/"))
        assertTrue(UrlExtractorUtils.isLikelyDirectFileUrl("https://cdn.example.com/archive/clip.mp4"))
        assertTrue(UrlExtractorUtils.isLikelyDirectFileUrl("https://example.org/files/song.mp3?token=1"))
    }

    @Test
    fun parsesYtDlpMetadataAndBuildsSimpleAndAdvancedOptions() {
        val sampleJson = """
            {
              "title": "Sample 4K Clip",
              "uploader": "Arzhiva Lab",
              "duration": 185,
              "thumbnail": "https://i.ytimg.com/vi/abc/hqdefault.jpg",
              "extractor_key": "Youtube",
              "webpage_url": "https://www.youtube.com/watch?v=abc",
              "formats": [
                { "format_id": "140", "ext": "m4a", "vcodec": "none", "acodec": "mp4a.40.2", "abr": 128, "filesize": 3000000 },
                { "format_id": "18", "ext": "mp4", "vcodec": "avc1.42001E", "acodec": "mp4a.40.2", "width": 640, "height": 360, "fps": 30, "filesize": 8000000 },
                { "format_id": "22", "ext": "mp4", "vcodec": "avc1.64001F", "acodec": "mp4a.40.2", "width": 1280, "height": 720, "fps": 30, "filesize": 20000000 },
                { "format_id": "137", "ext": "mp4", "vcodec": "avc1.640028", "acodec": "none", "width": 1920, "height": 1080, "fps": 60, "filesize": 55000000 },
                { "format_id": "401", "ext": "mp4", "vcodec": "av01.0.12M.08", "acodec": "none", "width": 3840, "height": 2160, "fps": 60, "filesize": 180000000 }
              ]
            }
        """.trimIndent()

        val parsedWithMux = YtDlpJsonParser.parse(sampleJson, "https://youtu.be/abc", supportsSeparateMuxing = true)
        assertEquals("Sample 4K Clip", parsedWithMux.title)
        assertEquals("Arzhiva Lab", parsedWithMux.uploader)
        assertEquals(185L, parsedWithMux.durationSeconds)
        assertEquals("Youtube", parsedWithMux.extractorName)

        val presets = parsedWithMux.presets.associateBy { it.preset }
        assertNotNull(presets[QualityPreset.HIGHEST])
        assertNotNull(presets[QualityPreset.BEST_1080P])
        assertNotNull(presets[QualityPreset.BALANCED_720P])
        assertNotNull(presets[QualityPreset.AUDIO_ONLY])
        assertTrue(presets[QualityPreset.BEST_1080P]!!.selectorExpression == "137+bestaudio[ext=m4a]/137+bestaudio/137")

        val f1080 = parsedWithMux.formats.first { it.formatId == "137" }
        assertTrue(f1080.isMuxRequired)
        assertEquals("137+bestaudio[ext=m4a]/137+bestaudio/137", f1080.selectorExpression)

        val parsedNoMux = YtDlpJsonParser.parse(sampleJson, "https://youtu.be/abc", supportsSeparateMuxing = false)
        val noMux1080 = parsedNoMux.presets.first { it.preset == QualityPreset.BEST_1080P }
        assertFalse(noMux1080.selectorExpression.contains("+"))
    }

    @Test
    fun parsesPortraitReelWithOmittedCodecsAndThumbnailsArray() {
        val igJson = """
            {
              "title": "Video by parhameshan",
              "uploader": "parhameshan",
              "duration": 62,
              "extractor_key": "Instagram",
              "thumbnails": [
                { "url": "https://cdn.example.com/small.jpg", "width": 320, "height": 568 },
                { "url": "https://cdn.example.com/large.jpg", "width": 1080, "height": 1920 }
              ],
              "formats": [
                { "format_id": "dash-1", "ext": "mp4", "width": 1080, "height": 1920, "tbr": 2400 },
                { "format_id": "dash-2", "ext": "mp4", "width": 720, "height": 1280, "tbr": 1200 }
              ]
            }
        """.trimIndent()

        val parsed = YtDlpJsonParser.parse(igJson, "https://instagram.com/reel/xyz", supportsSeparateMuxing = true)
        assertEquals("https://cdn.example.com/large.jpg", parsed.thumbnailUrl)
        assertEquals(2, parsed.formats.size)
        assertEquals("1080p", parsed.formats.first().resolutionLabel)
        assertTrue((parsed.formats.first().fileSizeBytes ?: 0L) > 0L)
        assertEquals("dash-1", parsed.presets.first { it.preset == QualityPreset.BEST_1080P }.selectorExpression)
        assertEquals("dash-2", parsed.presets.first { it.preset == QualityPreset.BALANCED_720P }.selectorExpression)
    }

    @Test
    fun prefersDirectHttpsDashAndH264OverInflatedHlsM3u8Streams() {
        val youtubeJson = """
            {
              "title": "Florida Crash",
              "duration": 529,
              "extractor_key": "Youtube",
              "formats": [
                { "format_id": "140", "ext": "m4a", "protocol": "https", "vcodec": "none", "acodec": "mp4a.40.2", "tbr": 129.5, "filesize": 8569609 },
                { "format_id": "18", "ext": "mp4", "protocol": "https", "vcodec": "avc1.42001E", "acodec": "mp4a.40.2", "width": 640, "height": 360, "filesize": 26600000 },
                { "format_id": "135", "ext": "mp4", "protocol": "https", "vcodec": "avc1.4D401E", "acodec": "none", "width": 854, "height": 480, "tbr": 275.3, "filesize": 18221059 },
                { "format_id": "231", "ext": "mp4", "protocol": "m3u8_native", "vcodec": "avc1.4D401E", "acodec": "mp4a.40.2", "width": 854, "height": 480, "tbr": 1000.0 },
                { "format_id": "136", "ext": "mp4", "protocol": "https", "vcodec": "avc1.4D401F", "acodec": "none", "width": 1280, "height": 720, "tbr": 483.5, "filesize": 31994751 },
                { "format_id": "232", "ext": "mp4", "protocol": "m3u8_native", "vcodec": "avc1.4D401F", "acodec": "mp4a.40.2", "width": 1280, "height": 720, "tbr": 1650.0 },
                { "format_id": "137", "ext": "mp4", "protocol": "https", "vcodec": "avc1.640028", "acodec": "none", "width": 1920, "height": 1080, "tbr": 1835.0, "filesize": 121430948 },
                { "format_id": "399", "ext": "mp4", "protocol": "https", "vcodec": "av01.0.08M.08", "acodec": "none", "width": 1920, "height": 1080, "tbr": 845.9, "filesize": 55977456 },
                { "format_id": "616", "ext": "mp4", "protocol": "m3u8_native", "vcodec": "vp09.00.40.08", "acodec": "mp4a.40.2", "width": 1920, "height": 1080, "tbr": 11000.0 }
              ]
            }
        """.trimIndent()

        val parsed = YtDlpJsonParser.parse(youtubeJson, "https://youtu.be/FPal5xR5Fzg", supportsSeparateMuxing = true)
        val presets = parsed.presets.associateBy { it.preset }
        val p1080 = presets[QualityPreset.BEST_1080P]!!
        val p720 = presets[QualityPreset.BALANCED_720P]!!
        val p480 = presets[QualityPreset.DATA_SAVER_480P]!!

        assertEquals("137+bestaudio[ext=m4a]/137+bestaudio/137", p1080.selectorExpression)
        assertEquals("136+bestaudio[ext=m4a]/136+bestaudio/136", p720.selectorExpression)
        assertEquals("135+bestaudio[ext=m4a]/135+bestaudio/135", p480.selectorExpression)
        assertTrue((p1080.estimatedSizeBytes ?: Long.MAX_VALUE) < 150_000_000L)
        assertTrue((p720.estimatedSizeBytes ?: Long.MAX_VALUE) < 50_000_000L)
        assertTrue((p480.estimatedSizeBytes ?: Long.MAX_VALUE) < 35_000_000L)
    }

    @Test
    fun releaseCheckerDetectsOnlyRealNewerVersions() {
        assertFalse(EngineReleaseChecker.isNewer("2026.12.17", "2026.12.17"))
        assertFalse(EngineReleaseChecker.isNewer("2026.11.30", "2026.12.17"))
        assertTrue(EngineReleaseChecker.isNewer("2026.12.18", "2026.12.17"))
        assertTrue(EngineReleaseChecker.isNewer("2027.01.01", "2026.12.17"))
    }

    @Test
    fun canonicalizesYouTubeAndBatchRangePatterns() {
        val shareShort = "https://youtu.be/FPal5xR5Fzg?is=Qm4dhP9p1J5Dppi2"
        val webWatch = "https://www.youtube.com/watch?v=FPal5xR5Fzg&feature=share"
        val shorts = "https://m.youtube.com/shorts/FPal5xR5Fzg?si=xyz"

        val expected = "https://www.youtube.com/watch?v=FPal5xR5Fzg"
        assertEquals(expected, UrlExtractorUtils.canonicalUrl(shareShort))
        assertEquals(expected, UrlExtractorUtils.canonicalUrl(webWatch))
        assertEquals(expected, UrlExtractorUtils.canonicalUrl(shorts))

        val expanded = UrlExtractorUtils.expandBatchUrls(
            """
            https://cdn.example.com/archive/part[01-03].zip
            https://example.org/file.mp4
            """.trimIndent()
        )
        assertEquals(
            listOf(
                "https://cdn.example.com/archive/part01.zip",
                "https://cdn.example.com/archive/part02.zip",
                "https://cdn.example.com/archive/part03.zip",
                "https://example.org/file.mp4"
            ),
            expanded
        )
    }

    @Test
    fun abdmSplitToRangesAndDynamicWorkStealingPreserveExactCoverage() {
        val ranges = splitToRanges(size = 10_000_000L, minPartSize = 512L * 1024L, maxPartCount = 8)
        assertEquals(8, ranges.size)
        assertEquals(0L, ranges.first().first)
        assertEquals(9_999_999L, ranges.last().last)

        val slow = DownloadSegment(index = 0, from = 0L, to = 8_000_000L - 1L, current = 100_000L)
        val splitter = PartSplitSupport(slow, Any(), minPartSizeBytes = 512L * 1024L)
        splitter.howMuchCanRead(32_768L)
        assertTrue(splitter.canSplit())
        val stolen = splitter.splitSegment(nextIndex = 8)
        assertNotNull(stolen)
        assertEquals(slow.to!! + 1L, stolen!!.from)
        assertEquals(8_000_000L - 1L, stolen.to)
    }

    @Test
    fun okioSpeedLimiterAndSubfolderCategorizationBehaveProperly() {
        val limiter = OkioSpeedLimiter()
        limiter.setBytesPerSecond(64L * 1024L)
        assertEquals(64L * 1024L, limiter.bytesPerSecondLimit())

        val infiniteSource = object : Source {
            override fun read(sink: Buffer, byteCount: Long): Long {
                sink.write(ByteArray(byteCount.toInt()))
                return byteCount
            }
            override fun timeout(): Timeout = Timeout.NONE
            override fun close() = Unit
        }
        val throttled = limiter.wrap(infiniteSource)
        val buf = Buffer()
        val read = throttled.read(buf, 8192L)
        assertTrue(read in 1L..8192L)

        assertEquals(
            "Downloads/Archives",
            MediaDownloadCoordinator.resolveLocalSubfolder("backup.zip", "application/zip", autoCategorize = true)
        )
        assertEquals(
            "Downloads/Videos",
            MediaDownloadCoordinator.resolveLocalSubfolder("clip.mp4", "video/mp4", autoCategorize = true)
        )
        assertEquals(
            "Downloads",
            MediaDownloadCoordinator.resolveLocalSubfolder("clip.mp4", "video/mp4", autoCategorize = false)
        )
    }

    @Test
    fun duplicateCheckSeparatesQualitiesEvenWithUntaggedDiskFile() = runBlocking {
        val tmpRoot = Files.createTempDirectory("arzhiva_dup_test").toFile()
        try {
            val legacy720pFile = File(tmpRoot, "Florida Crash.mp4").apply {
                writeBytes(ByteArray(2048))
            }
            val canonical = "https://www.youtube.com/watch?v=FPal5xR5Fzg"
            val rows = mutableListOf(
                MediaDownloadEntity(
                    id = "old-720p",
                    url = canonical,
                    canonicalUrl = canonical,
                    title = "Florida Crash",
                    extractorName = "Youtube",
                    sourceKind = MediaSourceKind.VIDEO_SITE,
                    formatId = "136+bestaudio[ext=m4a]/136+bestaudio/136",
                    formatLabel = "HD (720p)",
                    outputExt = "mp4",
                    totalBytes = 38_700_000L,
                    status = MediaDownloadStatus.COMPLETED,
                    localPath = legacy720pFile.absolutePath,
                    createdAt = 1L,
                    updatedAt = 1L
                )
            )

            val fakeDao = Proxy.newProxyInstance(
                MediaDownloadDao::class.java.classLoader,
                arrayOf(MediaDownloadDao::class.java)
            ) { _, method, args ->
                when (method.name) {
                    "findByUrl" -> {
                        val cUrl = args?.get(0) as String
                        val rUrl = args[1] as String
                        rows.filter { it.canonicalUrl == cUrl || it.url == rUrl }
                    }
                    "upsert" -> {
                        rows += args?.get(0) as MediaDownloadEntity
                        Unit
                    }
                    "deleteById" -> {
                        val id = args?.get(0) as String
                        rows.removeAll { it.id == id }
                        Unit
                    }
                    else -> null
                }
            } as MediaDownloadDao

            val fakeSettings = Proxy.newProxyInstance(
                SettingsRepository::class.java.classLoader,
                arrayOf(SettingsRepository::class.java)
            ) { _, method, _ ->
                if (method.name == "getPreferences") flowOf(UserPreferences()) else null
            } as SettingsRepository

            val fakeEngine = Proxy.newProxyInstance(
                MediaDownloaderEngine::class.java.classLoader,
                arrayOf(MediaDownloaderEngine::class.java)
            ) { _, _, _ -> Unit } as MediaDownloaderEngine

            val writer = object : DownloadWriter {
                override fun findExistingPath(fileName: String, folderPath: String?): String? {
                    val f = File(tmpRoot, fileName)
                    return if (f.exists()) f.absolutePath else null
                }

                override fun write(
                    fileName: String,
                    mimeType: String,
                    folderPath: String?,
                    body: (OutputStream) -> Unit
                ): String? = null

                override fun openPartial(
                    fileName: String,
                    mimeType: String,
                    folderPath: String?,
                    token: String?
                ): PartialDownload? = null

                override fun freeBytes(folderPath: String?): Long? = 1_000_000_000L
            }

            val paths = object : AppStoragePaths {
                override val filesDir: File = tmpRoot
                override val cacheDir: File = tmpRoot
                override val externalCacheDir: File? = null
                override val externalStorageRoot: File? = tmpRoot
            }

            val repo = MediaDownloadRepositoryImpl(
                dao = fakeDao,
                scheduler = object : MediaDownloadScheduler {
                    override fun kick() = Unit
                    override fun cancel(taskId: String) = Unit
                },
                engine = fakeEngine,
                directHttpEngine = DirectHttpDownloadEngine(),
                downloadWriter = writer,
                storagePaths = paths,
                settingsRepository = fakeSettings
            )

            // 1080p of the same video MUST NOT trigger duplicate conflict when only 720p is downloaded
            val req1080 = MediaDownloadRequest(
                url = "https://youtu.be/FPal5xR5Fzg",
                title = "Florida Crash",
                extractorName = "Youtube",
                sourceKind = MediaSourceKind.VIDEO_SITE,
                formatId = "137+bestaudio[ext=m4a]/137+bestaudio/137",
                formatLabel = "Full HD (1080p)",
                outputExt = "mp4",
                estimatedSizeBytes = 124_000_000L
            )
            assertNull(repo.findDuplicate(req1080))
            val queued = repo.enqueueWithStrategy(req1080, DuplicateConflictStrategy.KEEP_BOTH)
            assertEquals("Florida Crash [1080p]", queued.title)

            // Re-downloading 720p MUST trigger true same-quality conflict
            val req720 = req1080.copy(
                formatId = "bestvideo[height<=720]+bestaudio/best",
                formatLabel = "HD (720p)",
                estimatedSizeBytes = 38_700_000L
            )
            val dup720 = repo.findDuplicate(req720)
            assertNotNull(dup720)
            assertTrue(dup720!!.matchedBySameQuality)
        } finally {
            tmpRoot.deleteRecursively()
        }
    }

    @Test
    fun excludesTypeScriptSourceFilesFromDeviceVideosCategory() {
        val tsMime = MimeTypes.fromFileName("articlesContent.ts")
        assertFalse(DeviceFileCategoryMatcher.matches(DeviceFileCategory.VIDEOS, tsMime, "articlesContent.ts"))
        assertFalse(DeviceFileCategoryMatcher.matches(DeviceFileCategory.VIDEOS, tsMime, "Config.ts"))
        assertTrue(DeviceFileCategoryMatcher.matches(DeviceFileCategory.VIDEOS, MimeTypes.fromFileName("movie.mp4"), "movie.mp4"))
        assertTrue(DeviceFileCategoryMatcher.matches(DeviceFileCategory.VIDEOS, MimeTypes.fromFileName("clip.m2ts"), "clip.m2ts"))
    }

    @Test
    fun segmentedDownloaderHandlesRedirectsDecodedNamesAndExactPauseResume() = runBlocking {
        val payload = ByteArray(2_400_000) { idx -> ((idx * 31 + 7) and 0xFF).toByte() }
        val rangeCalls = AtomicInteger(0)
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/redir") { ex ->
            ex.responseHeaders.add("Location", "http://127.0.0.1:${server.address.port}/files/Pat.and.Mat.%28HD-720p%29.mp4")
            ex.sendResponseHeaders(302, -1)
            ex.close()
        }
        server.createContext("/files/") { ex ->
            val etag = "\"test-etag-v1\""
            ex.responseHeaders.add("Accept-Ranges", "bytes")
            ex.responseHeaders.add("ETag", etag)
            ex.responseHeaders.add("Content-Type", "video/mp4")
            if (ex.requestMethod.equals("HEAD", ignoreCase = true)) {
                ex.responseHeaders.add("Content-Length", payload.size.toString())
                ex.sendResponseHeaders(200, -1)
                ex.close()
                return@createContext
            }
            val rangeHdr = ex.requestHeaders.getFirst("Range")
            if (rangeHdr != null && rangeHdr.startsWith("bytes=")) {
                rangeCalls.incrementAndGet()
                val spec = rangeHdr.removePrefix("bytes=").split("-")
                val start = spec[0].toInt()
                val end = spec.getOrNull(1)?.toIntOrNull()?.coerceAtMost(payload.lastIndex) ?: payload.lastIndex
                val len = (end - start + 1).coerceAtLeast(0)
                ex.responseHeaders.add("Content-Range", "bytes $start-$end/${payload.size}")
                ex.responseHeaders.add("Content-Length", len.toString())
                ex.sendResponseHeaders(206, len.toLong())
                // Stream slowly enough to allow a deterministic mid-flight Pause
                val os = ex.responseBody
                var pos = start
                while (pos <= end) {
                    val step = minOf(16_384, end - pos + 1)
                    os.write(payload, pos, step)
                    os.flush()
                    pos += step
                    Thread.sleep(4)
                }
                os.close()
            } else {
                ex.responseHeaders.add("Content-Length", payload.size.toString())
                ex.sendResponseHeaders(200, payload.size.toLong())
                ex.responseBody.use { it.write(payload) }
            }
        }
        server.start()

        val tmpDir = Files.createTempDirectory("arzhiva_seg_resume").toFile()
        try {
            val url = "http://127.0.0.1:${server.address.port}/redir"
            val engine = DirectHttpDownloadEngine()
            val extracted = engine.extractInfo(url)
            assertTrue(extracted is com.arzhiva.core.common.AppResult.Success)
            val info = (extracted as com.arzhiva.core.common.AppResult.Success).value
            assertEquals("Pat.and.Mat.(HD-720p)", info.title)
            assertEquals("mp4", info.presets.first().outputExt)

            val downloader = SegmentedHttpDownloader()
            val pausedFlag = AtomicBoolean(false)
            val savedJson = AtomicReference<String?>(null)
            val savedEtag = AtomicReference<String?>(null)
            val savedBytes = AtomicInteger(0)

            val firstAttemptCancelled = try {
                downloader.download(
                    taskId = "task-pause-1",
                    url = url,
                    title = info.title,
                    outputExt = "mp4",
                    stagingDir = tmpDir,
                    connectionCount = 4,
                    initialSegmentsJson = null,
                    previousEtag = null,
                    expectedSizeHint = payload.size.toLong(),
                    isCancelled = { pausedFlag.get() },
                    onProgress = { upd ->
                        savedBytes.set(upd.downloadedBytes.toInt())
                        savedJson.set(downloader.encodeSegmentsState(upd.etag, upd.totalBytes, upd.segments))
                        savedEtag.set(upd.etag)
                        if (upd.downloadedBytes >= 150_000L && !pausedFlag.getAndSet(true)) {
                            downloader.cancelTask("task-pause-1")
                        }
                    }
                )
                false
            } catch (_: CancellationException) {
                true
            }

            assertTrue("Expected first download attempt to pause/cancel", firstAttemptCancelled)
            assertTrue("Expected flushed downloaded bytes > 0", savedBytes.get() > 0)
            assertNotNull("Expected persisted segmentsJson on pause", savedJson.get())

            // Resume from persisted segments & part file
            val resumed = downloader.download(
                taskId = "task-pause-1",
                url = url,
                title = info.title,
                outputExt = "mp4",
                stagingDir = tmpDir,
                connectionCount = 4,
                initialSegmentsJson = savedJson.get(),
                previousEtag = savedEtag.get(),
                expectedSizeHint = payload.size.toLong(),
                isCancelled = { false },
                onProgress = { }
            )
            assertTrue(resumed is com.arzhiva.core.common.AppResult.Success)
            val artifact = (resumed as com.arzhiva.core.common.AppResult.Success).value
            val outBytes = File(artifact.stagedFilePath).readBytes()
            assertEquals(payload.size, outBytes.size)
            assertTrue(payload.contentEquals(outBytes))
            assertTrue(rangeCalls.get() >= 4)
        } finally {
            server.stop(0)
            tmpDir.deleteRecursively()
        }
    }
}
