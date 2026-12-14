package com.drdisagree.teledrive.core.media

/**
 * Coil model for rendering inline thumbnails directly from a local/mounted file path
 * before the user clicks on it (photos, RAW camera files, SVGs, videos, APKs, PDFs).
 */
data class LocalEntryThumbnailModel(
    val path: String,
    val name: String,
    val mimeType: String,
    val modifiedAt: Long
)
