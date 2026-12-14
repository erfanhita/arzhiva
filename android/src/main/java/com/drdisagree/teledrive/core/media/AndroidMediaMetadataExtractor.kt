package com.drdisagree.teledrive.core.media

import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import androidx.exifinterface.media.ExifInterface
import com.drdisagree.teledrive.core.files.MimeTypes
import java.io.File

class AndroidMediaMetadataExtractor : MediaMetadataExtractor {

    override fun extract(file: File, mimeType: String): MediaInfo = when {
        MimeTypes.isImage(mimeType) -> imageInfo(file)
        MimeTypes.isVideo(mimeType) || MimeTypes.isAudio(mimeType) -> videoInfo(file)
        else -> MediaInfo(null, null, null)
    }

    private fun imageInfo(file: File): MediaInfo = runCatching {
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, options)
        val exifMeta = imageExifMeta(file)
        MediaInfo(
            width = options.outWidth.takeIf { it > 0 },
            height = options.outHeight.takeIf { it > 0 },
            durationMs = null,
            capturedAt = exifMeta.capturedAt,
            latitude = exifMeta.latitude,
            longitude = exifMeta.longitude,
            cameraModel = exifMeta.cameraModel
        )
    }.getOrDefault(MediaInfo(null, null, null))

    private data class ExifMeta(
        val capturedAt: Long?,
        val latitude: Double?,
        val longitude: Double?,
        val cameraModel: String?
    )

    private fun imageExifMeta(file: File): ExifMeta = runCatching {
        val exif = ExifInterface(file)
        val captured = CaptureTime.fromExif(
            exif.getAttribute(ExifInterface.TAG_DATETIME_ORIGINAL),
            exif.getAttribute(ExifInterface.TAG_OFFSET_TIME_ORIGINAL)
        ) ?: CaptureTime.fromExif(
            exif.getAttribute(ExifInterface.TAG_DATETIME_DIGITIZED),
            exif.getAttribute(ExifInterface.TAG_OFFSET_TIME_DIGITIZED)
        )
        val latLong = exif.latLong
        val make = exif.getAttribute(ExifInterface.TAG_MAKE)?.trim().orEmpty()
        val model = exif.getAttribute(ExifInterface.TAG_MODEL)?.trim().orEmpty()
        val camera = when {
            model.isBlank() -> make.takeIf { it.isNotBlank() }
            make.isBlank() || model.startsWith(make, ignoreCase = true) -> model
            else -> "$make $model"
        }
        ExifMeta(
            capturedAt = captured,
            latitude = latLong?.getOrNull(0),
            longitude = latLong?.getOrNull(1),
            cameraModel = camera
        )
    }.getOrDefault(ExifMeta(null, null, null, null))

    private fun videoInfo(file: File): MediaInfo = runCatching {
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(file.absolutePath)
            MediaInfo(
                width = retriever.extractMetadata(
                    MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH
                )?.toIntOrNull(),
                height = retriever.extractMetadata(
                    MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT
                )?.toIntOrNull(),
                durationMs = retriever.extractMetadata(
                    MediaMetadataRetriever.METADATA_KEY_DURATION
                )?.toLongOrNull(),
                capturedAt = CaptureTime.fromMediaDate(
                    retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DATE)
                )
            )
        } finally {
            retriever.release()
        }
    }.getOrDefault(MediaInfo(null, null, null))
}
