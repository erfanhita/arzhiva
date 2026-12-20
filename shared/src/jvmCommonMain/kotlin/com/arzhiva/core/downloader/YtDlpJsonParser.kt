package com.arzhiva.core.downloader

import com.arzhiva.domain.downloader.ExtractedMediaInfo
import com.arzhiva.domain.downloader.MediaFormatOption
import com.arzhiva.domain.downloader.MediaSourceKind
import com.arzhiva.domain.downloader.QualityPreset
import com.arzhiva.domain.downloader.QualityPresetOption
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull

object YtDlpJsonParser {

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    private data class ParsedFormat(
        val option: MediaFormatOption,
        val isSegmentedHls: Boolean,
        val hasExactFileSize: Boolean
    )

    private val VIDEO_CONTAINERS = setOf("mp4", "m4v", "webm", "mkv", "mov", "flv", "ts", "3gp")
    private val AUDIO_CONTAINERS = setOf("m4a", "mp3", "aac", "opus", "ogg", "oga", "wav", "flac")

    fun parse(
        rawJson: String,
        fallbackUrl: String,
        supportsSeparateMuxing: Boolean
    ): ExtractedMediaInfo {
        val root = json.parseToJsonElement(rawJson).jsonObject
        val type = root.string("_type")
        val entries = root["entries"] as? JsonArray
        val isPlaylist = type == "playlist" || (entries != null && entries.size > 1)
        val representative = if (entries != null && entries.isNotEmpty() && root["formats"] == null) {
            (entries.firstOrNull() as? JsonObject) ?: root
        } else {
            root
        }

        val title = root.string("title")
            ?: representative.string("title")
            ?: "Video"
        val uploader = root.string("uploader")
            ?: root.string("channel")
            ?: root.string("uploader_id")
            ?: representative.string("uploader")
            ?: representative.string("channel")
        val duration = root.long("duration")
            ?: representative.long("duration")
        val thumbnail = extractBestThumbnail(root)
            ?: extractBestThumbnail(representative)
        val extractor = root.string("extractor_key")
            ?: root.string("extractor")
            ?: representative.string("extractor_key")
            ?: representative.string("extractor")
            ?: "Web Media"
        val resolvedUrl = root.string("webpage_url")
            ?: representative.string("webpage_url")
            ?: fallbackUrl

        val parsedRaw = (representative["formats"] as? JsonArray)
            .orEmpty()
            .mapNotNull { it as? JsonObject }
            .mapNotNull { parseFormat(it, duration) }
            .filter { it.option.ext != "mhtml" && it.option.vcodec != "images" }

        val sortedParsed = deduplicateAndSortFormats(parsedRaw)
        val sortedFormats = sortedParsed.map { it.option }
        val presets = buildPresets(sortedParsed, supportsSeparateMuxing)

        return ExtractedMediaInfo(
            url = resolvedUrl,
            title = title,
            uploader = uploader,
            durationSeconds = duration,
            thumbnailUrl = thumbnail,
            extractorName = extractor,
            sourceKind = MediaSourceKind.VIDEO_SITE,
            isPlaylist = isPlaylist,
            playlistCount = entries?.size ?: 0,
            presets = presets,
            formats = sortedFormats
        )
    }

    private fun extractBestThumbnail(obj: JsonObject): String? {
        obj.string("thumbnail")?.let { return it }
        val thumbs = obj["thumbnails"] as? JsonArray ?: return null
        val parsed = thumbs.mapNotNull { it as? JsonObject }
            .mapNotNull { thumb ->
                val url = thumb.string("url") ?: return@mapNotNull null
                val pref = thumb.int("preference") ?: 0
                val area = (thumb.int("width") ?: 0) * (thumb.int("height") ?: 0)
                Triple(pref, area, url)
            }
        return parsed.maxWithOrNull(compareBy<Triple<Int, Int, String>> { it.first }.thenBy { it.second })?.third
    }

    private fun parseFormat(obj: JsonObject, durationSeconds: Long?): ParsedFormat? {
        val formatId = obj.string("format_id")?.takeIf { it.isNotBlank() } ?: return null
        val ext = obj.string("ext")?.lowercase() ?: "mp4"
        val protocol = obj.string("protocol")?.lowercase()
        val formatUrl = obj.string("url")?.lowercase()
        val isSegmentedHls = protocol?.contains("m3u8") == true || formatUrl?.contains(".m3u8") == true
        val rawVcodec = obj.string("vcodec")
        val rawAcodec = obj.string("acodec")
        val vcodec = rawVcodec?.takeIf { !it.equals("none", ignoreCase = true) }
        val acodec = rawAcodec?.takeIf { !it.equals("none", ignoreCase = true) }

        val width = obj.int("width")?.takeIf { it > 0 }
        val height = obj.int("height")?.takeIf { it > 0 }
        val hasVideoDimension = width != null || height != null

        // Many extractors (Instagram, TikTok, X, HLS) omit vcodec/acodec on combined MP4/HLS streams.
        val explicitlyNoVideo = rawVcodec.equals("none", ignoreCase = true)
        val explicitlyNoAudio = rawAcodec.equals("none", ignoreCase = true)

        val hasVideo = when {
            explicitlyNoVideo -> false
            vcodec != null -> true
            hasVideoDimension -> true
            ext in VIDEO_CONTAINERS && rawAcodec == null -> true
            else -> false
        }
        val hasAudio = when {
            explicitlyNoAudio -> false
            acodec != null -> true
            hasVideo && rawVcodec == null && rawAcodec == null -> true
            ext in AUDIO_CONTAINERS -> true
            else -> false
        }
        if (!hasVideo && !hasAudio) return null

        val fps = obj.double("fps")?.toInt()?.takeIf { it > 0 }
        val tbr = obj.double("tbr")?.toInt() ?: obj.double("abr")?.toInt()
        val explicitSize = obj.long("filesize") ?: obj.long("filesize_approx")
        val estimatedSize = explicitSize ?: if (tbr != null && tbr > 0 && durationSeconds != null && durationSeconds > 0L) {
            (tbr.toLong() * 1000L / 8L) * durationSeconds
        } else null
        val formatNote = obj.string("format_note")

        val qualityP = qualityResolutionP(width, height)
        val resolutionLabel = when {
            !hasVideo && hasAudio -> "Audio ${tbr?.let { "${it}kbps" } ?: ext.uppercase()}"
            qualityP != null -> "${qualityP}p"
            else -> formatNote ?: ext.uppercase()
        }

        val isMuxRequired = hasVideo && !hasAudio
        val selector = if (isMuxRequired) {
            "$formatId+bestaudio[ext=m4a]/$formatId+bestaudio/$formatId"
        } else {
            formatId
        }

        return ParsedFormat(
            option = MediaFormatOption(
                formatId = formatId,
                selectorExpression = selector,
                ext = if (isMuxRequired) "mp4" else ext,
                resolutionLabel = resolutionLabel,
                width = width,
                height = height,
                fps = fps,
                vcodec = vcodec,
                acodec = acodec,
                fileSizeBytes = estimatedSize,
                approxBitrateKbps = tbr,
                hasVideo = hasVideo,
                hasAudio = hasAudio,
                isMuxRequired = isMuxRequired,
                note = formatNote
            ),
            isSegmentedHls = isSegmentedHls,
            hasExactFileSize = explicitSize != null
        )
    }

    private fun qualityResolutionP(width: Int?, height: Int?): Int? = when {
        width != null && height != null -> minOf(width, height)
        height != null -> height
        width != null -> width
        else -> null
    }

    private fun videoCodecPriority(vcodec: String?): Int {
        val lower = vcodec?.lowercase().orEmpty()
        return when {
            lower.startsWith("avc") || lower.contains("h264") -> 4
            lower.startsWith("hev") || lower.startsWith("hvc") || lower.contains("265") -> 3
            lower.startsWith("vp9") || lower.startsWith("vp09") -> 2
            lower.startsWith("av01") -> 0
            else -> 1
        }
    }

    private fun deduplicateAndSortFormats(formats: List<ParsedFormat>): List<ParsedFormat> {
        val videoFormats = formats
            .filter { it.option.hasVideo }
            .sortedWith(
                compareByDescending<ParsedFormat> { qualityResolutionP(it.option.width, it.option.height) ?: 0 }
                    .thenByDescending { if (!it.isSegmentedHls) 1 else 0 }
                    .thenByDescending { if (it.hasExactFileSize) 1 else 0 }
                    .thenByDescending { videoCodecPriority(it.option.vcodec) }
                    .thenByDescending { if (it.option.hasAudio) 1 else 0 }
                    .thenByDescending { if (it.option.ext == "mp4") 1 else 0 }
                    .thenByDescending { it.option.approxBitrateKbps ?: 0 }
            )
            .distinctBy {
                Triple(
                    qualityResolutionP(it.option.width, it.option.height) ?: it.option.resolutionLabel,
                    it.option.ext,
                    it.option.hasAudio && !it.isSegmentedHls
                )
            }

        val audioFormats = formats
            .filter { !it.option.hasVideo && it.option.hasAudio }
            .sortedWith(
                compareByDescending<ParsedFormat> { if (!it.isSegmentedHls) 1 else 0 }
                    .thenByDescending { if (it.option.ext == "m4a") 1 else 0 }
                    .thenByDescending { it.option.approxBitrateKbps ?: 0 }
            )
            .distinctBy { Pair(it.option.ext, it.option.approxBitrateKbps ?: 0) }
            .take(5)

        return videoFormats + audioFormats
    }

    private fun buildPresets(
        formats: List<ParsedFormat>,
        supportsSeparateMuxing: Boolean
    ): List<QualityPresetOption> {
        val bestAudio = formats
            .filter { !it.option.hasVideo && it.option.hasAudio }
            .maxWithOrNull(
                compareBy<ParsedFormat> { if (!it.isSegmentedHls) 1 else 0 }
                    .thenBy { if (it.option.ext == "m4a") 1 else 0 }
                    .thenBy { it.option.approxBitrateKbps ?: 0 }
            )?.option

        val videoCandidates = formats.filter { it.option.hasVideo && (supportsSeparateMuxing || it.option.hasAudio) }
            .ifEmpty { formats.filter { it.option.hasVideo } }

        val presets = mutableListOf<QualityPresetOption>()
        val usedSelectors = mutableSetOf<String>()

        fun addPresetIfDistinct(
            preset: QualityPreset,
            id: String,
            picked: ParsedFormat?,
            fallbackSelector: String,
            subtitlePrefix: String
        ) {
            val opt = picked?.option
            val selector = opt?.selectorExpression ?: fallbackSelector
            if (!usedSelectors.add(selector)) return
            val q = opt?.let { qualityResolutionP(it.width, it.height) }
            val ext = opt?.ext ?: "mp4"
            val dynamicTitle = when {
                q != null && q >= 2160 -> "4K Ultra HD (${q}p)"
                q != null && q >= 1440 -> "2K QHD (${q}p)"
                q != null && q >= 1080 -> "Full HD (${q}p)"
                q != null && q >= 720 -> "HD (${q}p)"
                q != null && q >= 480 -> "Standard (${q}p)"
                q != null -> "${q}p"
                else -> subtitlePrefix
            }
            val fpsSuffix = opt?.fps?.takeIf { it > 30 }?.let { " · ${it}fps" }.orEmpty()
            val subtitle = when {
                q != null -> "${q}p · ${ext.uppercase()}$fpsSuffix"
                else -> subtitlePrefix
            }
            presets += QualityPresetOption(
                preset = preset,
                formatId = id,
                selectorExpression = selector,
                outputExt = ext,
                title = dynamicTitle,
                subtitle = subtitle,
                estimatedSizeBytes = estimateSize(opt, bestAudio),
                isMuxRequired = opt?.isMuxRequired ?: false
            )
        }

        val topVideo = pickBestVideoForCap(videoCandidates, maxCap = null)
        val topQ = topVideo?.option?.let { qualityResolutionP(it.width, it.height) }
        if (topQ != null && topQ > 1080) {
            addPresetIfDistinct(
                preset = QualityPreset.HIGHEST,
                id = "preset_max",
                picked = topVideo,
                fallbackSelector = selectorForCap(null, supportsSeparateMuxing),
                subtitlePrefix = "${topQ}p Ultra HD"
            )
        }

        val hd1080 = pickBestVideoForCap(videoCandidates, maxCap = 1080)
        if (hd1080 != null || videoCandidates.isEmpty()) {
            addPresetIfDistinct(
                preset = QualityPreset.BEST_1080P,
                id = "preset_1080",
                picked = hd1080,
                fallbackSelector = selectorForCap(1080, supportsSeparateMuxing),
                subtitlePrefix = "Best Quality (MP4)"
            )
        } else if (topVideo != null) {
            addPresetIfDistinct(
                preset = QualityPreset.BEST_1080P,
                id = "preset_best",
                picked = topVideo,
                fallbackSelector = selectorForCap(null, supportsSeparateMuxing),
                subtitlePrefix = "Best Quality"
            )
        }

        val hd720 = pickBestVideoForCap(videoCandidates, maxCap = 720)
        if (hd720 != null) {
            addPresetIfDistinct(
                preset = QualityPreset.BALANCED_720P,
                id = "preset_720",
                picked = hd720,
                fallbackSelector = selectorForCap(720, supportsSeparateMuxing),
                subtitlePrefix = "720p HD"
            )
        }

        val sd480 = pickBestVideoForCap(videoCandidates, maxCap = 480)
        if (sd480 != null) {
            addPresetIfDistinct(
                preset = QualityPreset.DATA_SAVER_480P,
                id = "preset_480",
                picked = sd480,
                fallbackSelector = selectorForCap(480, supportsSeparateMuxing),
                subtitlePrefix = "480p Data Saver"
            )
        }

        if (presets.isEmpty() && topVideo != null) {
            addPresetIfDistinct(
                preset = QualityPreset.BEST_1080P,
                id = "preset_default",
                picked = topVideo,
                fallbackSelector = topVideo.option.selectorExpression,
                subtitlePrefix = "Best Available"
            )
        }

        if (bestAudio != null || formats.isEmpty()) {
            presets += QualityPresetOption(
                preset = QualityPreset.AUDIO_ONLY,
                formatId = "preset_audio",
                selectorExpression = bestAudio?.formatId ?: "bestaudio[ext=m4a]/bestaudio/best",
                outputExt = bestAudio?.ext ?: "m4a",
                title = "Audio Only (${(bestAudio?.ext ?: "m4a").uppercase()})",
                subtitle = bestAudio?.approxBitrateKbps?.let { "Audio · ${it}kbps ${bestAudio.ext.uppercase()}" }
                    ?: "Best Audio (M4A)",
                estimatedSizeBytes = bestAudio?.fileSizeBytes,
                isMuxRequired = false
            )
        }

        return presets
    }

    private fun pickBestVideoForCap(
        candidates: List<ParsedFormat>,
        maxCap: Int?
    ): ParsedFormat? {
        val filtered = if (maxCap == null) {
            candidates
        } else {
            candidates.filter { fmt ->
                val q = qualityResolutionP(fmt.option.width, fmt.option.height)
                q == null || q <= maxCap
            }
        }
        return filtered.maxWithOrNull(
            compareBy<ParsedFormat> { qualityResolutionP(it.option.width, it.option.height) ?: 0 }
                .thenBy { if (!it.isSegmentedHls) 1 else 0 }
                .thenBy { if (it.hasExactFileSize) 1 else 0 }
                .thenBy { videoCodecPriority(it.option.vcodec) }
                .thenBy { if (it.option.hasAudio) 1 else 0 }
                .thenBy { if (it.option.ext == "mp4") 1 else 0 }
                .thenBy { it.option.approxBitrateKbps ?: 0 }
        )
    }

    private fun selectorForCap(maxHeight: Int?, supportsSeparateMuxing: Boolean): String {
        val heightFilter = maxHeight?.let { "[height<=$it]" }.orEmpty()
        return if (supportsSeparateMuxing) {
            "bestvideo${heightFilter}[ext=mp4]+bestaudio[ext=m4a]/" +
                "bestvideo${heightFilter}+bestaudio/" +
                "best${heightFilter}[ext=mp4]/best${heightFilter}/best"
        } else {
            "best${heightFilter}[ext=mp4][acodec!=none][vcodec!=none]/" +
                "best${heightFilter}[acodec!=none][vcodec!=none]/best"
        }
    }

    private fun estimateSize(video: MediaFormatOption?, audio: MediaFormatOption?): Long? {
        val vSize = video?.fileSizeBytes ?: return null
        if (video.hasAudio) return vSize
        return vSize + (audio?.fileSizeBytes ?: 0L)
    }

    private fun JsonObject.string(key: String): String? =
        this[key]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() && it != "null" }

    private fun JsonObject.long(key: String): Long? =
        this[key]?.jsonPrimitive?.longOrNull ?: this[key]?.jsonPrimitive?.doubleOrNull?.toLong()

    private fun JsonObject.int(key: String): Int? =
        this[key]?.jsonPrimitive?.intOrNull ?: this[key]?.jsonPrimitive?.doubleOrNull?.toInt()

    private fun JsonObject.double(key: String): Double? =
        this[key]?.jsonPrimitive?.doubleOrNull
}
