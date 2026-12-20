package com.arzhiva.core.downloader

import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
import java.io.File
import java.nio.ByteBuffer

/**
 * Remuxes separate video and audio streams into a single MP4 or WebM container using Android's
 * native [MediaMuxer] with zero re-encoding and zero external FFmpeg dependency.
 */
object AndroidMediaMuxer {

    fun mux(
        videoFile: File,
        audioFile: File,
        outputFile: File
    ): Boolean {
        val outputFormat = detectOutputFormat(videoFile, audioFile)
        val videoExtractor = MediaExtractor()
        val audioExtractor = MediaExtractor()
        var muxer: MediaMuxer? = null
        var muxerStarted = false

        return try {
            videoExtractor.setDataSource(videoFile.absolutePath)
            audioExtractor.setDataSource(audioFile.absolutePath)

            val videoTrackIndex = findTrack(videoExtractor, "video/") ?: return false
            val audioTrackIndex = findTrack(audioExtractor, "audio/") ?: return false

            val videoFormat = videoExtractor.getTrackFormat(videoTrackIndex)
            val audioFormat = audioExtractor.getTrackFormat(audioTrackIndex)

            if (outputFile.exists()) outputFile.delete()
            outputFile.parentFile?.mkdirs()

            muxer = MediaMuxer(outputFile.absolutePath, outputFormat)
            val muxVideoIndex = muxer.addTrack(videoFormat)
            val muxAudioIndex = muxer.addTrack(audioFormat)
            muxer.start()
            muxerStarted = true

            copyTrack(videoExtractor, videoTrackIndex, videoFormat, muxer, muxVideoIndex)
            copyTrack(audioExtractor, audioTrackIndex, audioFormat, muxer, muxAudioIndex)

            outputFile.exists() && outputFile.length() > 0L
        } catch (_: Throwable) {
            runCatching { outputFile.delete() }
            false
        } finally {
            if (muxerStarted) {
                runCatching { muxer?.stop() }
            }
            runCatching { muxer?.release() }
            runCatching { videoExtractor.release() }
            runCatching { audioExtractor.release() }
        }
    }

    private fun detectOutputFormat(videoFile: File, audioFile: File): Int {
        val vExt = videoFile.extension.lowercase()
        val aExt = audioFile.extension.lowercase()
        return if (vExt == "webm" && aExt == "webm") {
            MediaMuxer.OutputFormat.MUXER_OUTPUT_WEBM
        } else {
            MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4
        }
    }

    private fun findTrack(extractor: MediaExtractor, mimePrefix: String): Int? {
        for (i in 0 until extractor.trackCount) {
            val format = extractor.getTrackFormat(i)
            val mime = format.getString(MediaFormat.KEY_MIME).orEmpty()
            if (mime.startsWith(mimePrefix)) {
                return i
            }
        }
        return null
    }

    private fun copyTrack(
        extractor: MediaExtractor,
        sourceTrackIndex: Int,
        format: MediaFormat,
        muxer: MediaMuxer,
        muxTrackIndex: Int
    ) {
        extractor.selectTrack(sourceTrackIndex)
        val maxSize = if (format.containsKey(MediaFormat.KEY_MAX_INPUT_SIZE)) {
            format.getInteger(MediaFormat.KEY_MAX_INPUT_SIZE).coerceAtLeast(DEFAULT_BUFFER_BYTES)
        } else {
            DEFAULT_BUFFER_BYTES
        }
        val buffer = ByteBuffer.allocateDirect(maxSize)
        val bufferInfo = MediaCodec.BufferInfo()

        while (true) {
            buffer.clear()
            val sampleSize = extractor.readSampleData(buffer, 0)
            if (sampleSize < 0) break
            bufferInfo.offset = 0
            bufferInfo.size = sampleSize
            bufferInfo.presentationTimeUs = extractor.sampleTime
            @Suppress("DEPRECATION")
            bufferInfo.flags = extractor.sampleFlags
            muxer.writeSampleData(muxTrackIndex, buffer, bufferInfo)
            extractor.advance()
        }
        extractor.unselectTrack(sourceTrackIndex)
    }

    private const val DEFAULT_BUFFER_BYTES = 1024 * 1024
}
