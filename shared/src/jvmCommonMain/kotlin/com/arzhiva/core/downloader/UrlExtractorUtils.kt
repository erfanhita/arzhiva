package com.arzhiva.core.downloader

import java.net.URI

object UrlExtractorUtils {

    private val URL_REGEX = Regex("""https?://[^\s<>"'\])\}]+""", RegexOption.IGNORE_CASE)

    private val VIDEO_SITE_HOSTS = setOf(
        "youtube.com",
        "youtu.be",
        "music.youtube.com",
        "m.youtube.com",
        "instagram.com",
        "tiktok.com",
        "vm.tiktok.com",
        "vt.tiktok.com",
        "twitter.com",
        "x.com",
        "vimeo.com",
        "dailymotion.com",
        "twitch.tv",
        "clips.twitch.tv",
        "facebook.com",
        "fb.watch",
        "reddit.com",
        "v.redd.it",
        "aparat.com",
        "soundcloud.com",
        "bilibili.com",
        "pinterest.com"
    )

    private val DIRECT_FILE_EXTENSIONS = setOf(
        "mp4", "m4v", "mkv", "webm", "mov", "avi", "flv", "ts",
        "mp3", "m4a", "aac", "opus", "ogg", "flac", "wav",
        "jpg", "jpeg", "png", "webp", "gif",
        "pdf", "zip", "rar", "7z", "tar", "gz", "apk"
    )

    fun extractFirstHttpUrl(raw: String?): String? {
        if (raw.isNullOrBlank()) return null
        val match = URL_REGEX.find(raw) ?: return null
        val cleaned = match.value.trimEnd('.', ',', '!', '?', ';', ':', ')', ']', '}')
        return cleaned.takeIf(::isValidHttpUrl)
    }

    fun isValidHttpUrl(url: String): Boolean {
        val trimmed = url.trim()
        if (!trimmed.startsWith("http://", ignoreCase = true) &&
            !trimmed.startsWith("https://", ignoreCase = true)
        ) {
            return false
        }
        return runCatching {
            val uri = URI(trimmed)
            !uri.host.isNullOrBlank()
        }.getOrDefault(false)
    }

    fun canonicalUrl(rawUrl: String): String {
        val trimmed = rawUrl.trim()
        val uri = runCatching { URI(trimmed) }.getOrNull() ?: return trimmed
        val host = uri.host?.lowercase()?.removePrefix("www.")?.removePrefix("m.") ?: return trimmed

        // Normalize YouTube links (youtu.be/ID, youtube.com/watch?v=ID, youtube.com/shorts/ID)
        if (host == "youtu.be") {
            val videoId = uri.path?.trim('/')?.substringBefore('/')?.takeIf { it.isNotBlank() }
            if (videoId != null) return "https://www.youtube.com/watch?v=$videoId"
        }
        if (host == "youtube.com" || host == "music.youtube.com" || host == "youtube-nocookie.com") {
            val path = uri.path.orEmpty()
            if (path.startsWith("/watch")) {
                val v = queryParam(uri.rawQuery, "v")
                if (!v.isNullOrBlank()) return "https://www.youtube.com/watch?v=$v"
            }
            if (path.startsWith("/shorts/")) {
                val id = path.removePrefix("/shorts/").substringBefore('/').takeIf { it.isNotBlank() }
                if (id != null) return "https://www.youtube.com/watch?v=$id"
            }
        }

        // Strip common ephemeral tracking query parameters from social/video share links
        val cleanedQuery = uri.rawQuery
            ?.split('&')
            ?.filter { param ->
                val key = param.substringBefore('=').lowercase()
                key.isNotBlank() && key !in TRACKING_QUERY_PARAMS
            }
            ?.takeIf { it.isNotEmpty() }
            ?.joinToString("&")
        val normalizedPath = uri.path.orEmpty().trimEnd('/')
        return buildString {
            append(uri.scheme?.lowercase() ?: "https")
            append("://")
            append(host)
            if (uri.port != -1 && uri.port != 80 && uri.port != 443) append(":${uri.port}")
            append(normalizedPath)
            if (!cleanedQuery.isNullOrBlank()) append("?$cleanedQuery")
        }
    }

    /**
     * Expands batch multi-line URLs AND ADM-style numeric range patterns such as
     * `https://cdn.example.com/archive/part[01-05].zip`.
     */
    fun expandBatchUrls(rawInput: String, maxUrls: Int = 50): List<String> {
        val patternRegex = Regex("""\[(\d+)-(\d+)]""")
        val out = LinkedHashSet<String>()
        rawInput.lines().forEach { line ->
            val trimmed = line.trim()
            if (trimmed.isBlank()) return@forEach
            val match = patternRegex.find(trimmed)
            if (match != null) {
                val startStr = match.groupValues[1]
                val endStr = match.groupValues[2]
                val start = startStr.toIntOrNull()
                val end = endStr.toIntOrNull()
                if (start != null && end != null && end >= start) {
                    val padWidth = if (startStr.startsWith('0') && startStr.length > 1) startStr.length else 1
                    val stepEnd = minOf(end, start + maxUrls - 1)
                    for (num in start..stepEnd) {
                        val replacement = num.toString().padStart(padWidth, '0')
                        val expanded = trimmed.replaceRange(match.range, replacement)
                        if (isValidHttpUrl(expanded)) out += expanded
                        if (out.size >= maxUrls) return out.toList()
                    }
                    return@forEach
                }
            }
            val single = extractFirstHttpUrl(trimmed) ?: trimmed
            if (isValidHttpUrl(single)) out += single
            if (out.size >= maxUrls) return out.toList()
        }
        return out.toList()
    }

    private fun queryParam(rawQuery: String?, key: String): String? {
        if (rawQuery.isNullOrBlank()) return null
        return rawQuery.split('&')
            .firstOrNull { it.substringBefore('=') == key }
            ?.substringAfter('=', "")
            ?.takeIf { it.isNotBlank() }
    }

    fun isLikelyDirectFileUrl(url: String): Boolean {
        val uri = runCatching { URI(url.trim()) }.getOrNull() ?: return false
        val host = uri.host?.lowercase()?.removePrefix("www.") ?: return false
        if (VIDEO_SITE_HOSTS.any { host == it || host.endsWith(".$it") }) {
            return false
        }
        val path = uri.path.orEmpty()
        val ext = path.substringAfterLast('/', "").substringAfterLast('.', "").lowercase()
        return ext in DIRECT_FILE_EXTENSIONS
    }

    private val TRACKING_QUERY_PARAMS = setOf(
        "si", "is", "feature", "igsh", "igshid", "fbclid", "utm_source",
        "utm_medium", "utm_campaign", "utm_term", "utm_content", "ref", "s", "t"
    )
}
