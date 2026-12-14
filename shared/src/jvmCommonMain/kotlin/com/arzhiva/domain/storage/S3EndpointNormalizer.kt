package com.arzhiva.domain.storage

import java.net.URI

data class NormalizedS3Input(
    val endpointUrl: String,
    val bucket: String,
    val region: String,
    val basePrefix: String
)

/**
 * Normalizes user-entered S3 endpoints (missing `https://`, pasted virtual-hosted bucket URLs like
 * `https://mybucket.s3.ir-central1.arvanstorage.ir`, or path-style bucket URLs) so S3 requests
 * never fail with `null` hosts or malformed prefixes.
 */
object S3EndpointNormalizer {

    private val PROVIDER_REGION_REGEX = Regex(
        """^(?:([a-z0-9][a-z0-9.-]*)\.)?s3\.([a-z0-9-]+)\.(arvanstorage\.ir|arvanstorage\.com|amazonaws\.com|backblazeb2\.com)$""",
        RegexOption.IGNORE_CASE
    )

    fun normalize(
        rawEndpoint: String,
        rawBucket: String = "",
        rawRegion: String = "",
        rawPrefix: String = ""
    ): NormalizedS3Input {
        val trimmedEndpoint = rawEndpoint.trim()
        var bucket = rawBucket.trim().trim('/')
        var region = rawRegion.trim()
        val prefix = sanitizePrefix(rawPrefix)

        if (trimmedEndpoint.isBlank()) {
            return NormalizedS3Input(
                endpointUrl = "",
                bucket = bucket,
                region = region.ifBlank { "us-east-1" },
                basePrefix = prefix
            )
        }

        val withScheme = ensureScheme(trimmedEndpoint)
        val uri = runCatching { URI(withScheme) }.getOrNull()
        val host = uri?.host?.trim()?.lowercase().orEmpty()
        if (uri == null || host.isBlank()) {
            return NormalizedS3Input(
                endpointUrl = withScheme.trimEnd('/'),
                bucket = bucket,
                region = region.ifBlank { "us-east-1" },
                basePrefix = prefix
            )
        }

        val scheme = uri.scheme?.lowercase()?.takeIf { it == "http" || it == "https" } ?: "https"
        val portPart = if (uri.port > 0 && uri.port != 80 && uri.port != 443) ":${uri.port}" else ""
        var normalizedHost = host
        var pathPart = uri.path.orEmpty().trimEnd('/')

        val match = PROVIDER_REGION_REGEX.matchEntire(host)
        if (match != null) {
            val embeddedBucket = match.groupValues[1]
            val detectedRegion = match.groupValues[2]
            val providerDomain = match.groupValues[3]
            if (embeddedBucket.isNotBlank()) {
                if (bucket.isBlank()) {
                    bucket = embeddedBucket
                }
                normalizedHost = "s3.$detectedRegion.$providerDomain"
            }
            if (region.isBlank() || region == "us-east-1" || region == "auto") {
                region = detectedRegion
            }
        }

        // If user pasted `https://s3.ir-central1.arvanstorage.ir/mybucket`, extract bucket from path.
        if (pathPart.isNotEmpty()) {
            val segments = pathPart.trim('/').split('/').filter { it.isNotBlank() }
            if (segments.size == 1 && (bucket.isBlank() || bucket.equals(segments[0], ignoreCase = true))) {
                bucket = segments[0]
                pathPart = ""
            }
        }

        val finalEndpoint = "$scheme://$normalizedHost$portPart$pathPart"
        return NormalizedS3Input(
            endpointUrl = finalEndpoint,
            bucket = bucket,
            region = region.ifBlank { "us-east-1" },
            basePrefix = prefix
        )
    }

    fun ensureScheme(rawUrl: String): String {
        val trimmed = rawUrl.trim()
        if (trimmed.isBlank()) return ""
        return if (trimmed.startsWith("http://", ignoreCase = true) ||
            trimmed.startsWith("https://", ignoreCase = true)
        ) {
            trimmed
        } else {
            "https://$trimmed"
        }
    }

    /**
     * Prevents a full URL accidentally pasted into the optional subfolder field from breaking S3 listing.
     */
    fun sanitizePrefix(rawPrefix: String): String {
        val trimmed = rawPrefix.trim()
        if (trimmed.isBlank()) return ""
        if (trimmed.startsWith("http://", ignoreCase = true) ||
            trimmed.startsWith("https://", ignoreCase = true)
        ) {
            return ""
        }
        return trimmed.trim('/')
    }
}
