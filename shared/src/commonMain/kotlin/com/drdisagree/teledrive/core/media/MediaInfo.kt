package com.drdisagree.teledrive.core.media

data class MediaInfo(
    val width: Int?,
    val height: Int?,
    val durationMs: Long?,
    val capturedAt: Long? = null,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val cameraModel: String? = null
)
