package com.arzhiva.core.downloader

/**
 * Formats Android/browser cookie headers into standard Netscape `cookies.txt` format
 * understood by `yt-dlp --cookies`, and validates YouTube authentication cookie presence.
 */
object NetscapeCookieFormatter {

    private val AUTH_COOKIE_NAMES = setOf(
        "LOGIN_INFO",
        "SAPISID",
        "__Secure-3PAPISID",
        "__Secure-1PAPISID",
        "SID",
        "__Secure-3PSID",
        "__Secure-1PSID",
        "HSID",
        "SSID",
        "APISID"
    )

    private const val HEADER = "# Netscape HTTP Cookie File"
    private const val DEFAULT_EXPIRY_EPOCH_SEC = 2147483647L

    private fun canonicalizeDomain(raw: String): String {
        val cleaned = raw.trim()
            .removePrefix("https://")
            .removePrefix("http://")
            .substringBefore('/')
            .trimStart('.')
            .lowercase()
        return when {
            cleaned == "youtube.com" || cleaned.endsWith(".youtube.com") -> ".youtube.com"
            cleaned == "google.com" || cleaned.endsWith(".google.com") -> ".google.com"
            cleaned.isEmpty() -> ""
            else -> ".$cleaned"
        }
    }

    fun formatFromDomainCookies(domainCookies: Map<String, String>): String {
        val deduped = LinkedHashMap<Pair<String, String>, String>()
        for ((rawDomain, rawHeader) in domainCookies) {
            val domain = canonicalizeDomain(rawDomain)
            if (domain.length <= 2) continue
            val includeSubdomains = "TRUE"
            val parts = rawHeader.split(';')
            for (part in parts) {
                val eq = part.indexOf('=')
                if (eq <= 0) continue
                val name = part.substring(0, eq).trim()
                val value = part.substring(eq + 1).trim()
                if (name.isEmpty() || value.isEmpty()) continue
                if (name.any { it == '\t' || it == '\n' || it == '\r' }) continue
                if (value.any { it == '\t' || it == '\n' || it == '\r' }) continue
                val secure = if (name.startsWith("__Secure-") || name.startsWith("__Host-") || name.endsWith("SAPISID") || name == "LOGIN_INFO") {
                    "TRUE"
                } else {
                    "FALSE"
                }
                deduped[domain to name] = "$domain\t$includeSubdomains\t/\t$secure\t$DEFAULT_EXPIRY_EPOCH_SEC\t$name\t$value"
            }
        }
        return buildString {
            appendLine(HEADER)
            deduped.values.forEach { appendLine(it) }
        }
    }

    fun normalizeAndValidateNetscape(raw: String): String? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null
        val deduped = LinkedHashMap<Pair<String, String>, String>()
        for (line in trimmed.lineSequence()) {
            val l = line.trimEnd('\r')
            when {
                l.isBlank() -> continue
                l.startsWith("# Netscape HTTP Cookie File") -> continue
                l.startsWith("#HttpOnly_") || (!l.startsWith("#") && l.count { it == '\t' } >= 6) -> {
                    val isHttpOnly = l.startsWith("#HttpOnly_")
                    val body = if (isHttpOnly) l.removePrefix("#HttpOnly_") else l
                    val cols = body.split('\t')
                    if (cols.size >= 7) {
                        val canonDomain = canonicalizeDomain(cols[0])
                        val name = cols[5].trim()
                        val value = cols[6].trim()
                        if (canonDomain.length <= 2 || name.isEmpty() || value.isEmpty()) continue
                        val prefix = if (isHttpOnly) "#HttpOnly_" else ""
                        val includeSub = if (canonDomain.startsWith(".")) "TRUE" else cols[1]
                        val updated = cols.toMutableList().apply {
                            this[0] = canonDomain
                            this[1] = includeSub
                        }.joinToString("\t")
                        deduped[canonDomain to name] = prefix + updated
                    }
                }
            }
        }
        if (deduped.isEmpty()) return null
        val output = buildString {
            appendLine(HEADER)
            deduped.values.forEach { appendLine(it) }
        }
        return output.takeIf { hasYouTubeAuthCookies(it) }
    }

    fun hasYouTubeAuthCookies(raw: String): Boolean {
        if (raw.isBlank()) return false
        for (line in raw.lineSequence()) {
            val l = line.trim()
            if (l.isEmpty() || (l.startsWith("#") && !l.startsWith("#HttpOnly_"))) continue
            val cols = l.split('\t')
            if (cols.size >= 7) {
                val domain = cols[0].lowercase()
                val name = cols[5].trim()
                val value = cols[6].trim()
                if (value.isNotEmpty() && name in AUTH_COOKIE_NAMES && (domain.contains("youtube.com") || domain.contains("google.com"))) {
                    return true
                }
            }
        }
        return false
    }
}
