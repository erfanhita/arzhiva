package com.drdisagree.teledrive.desktop.media.player

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asComposeImageBitmap
import java.nio.ByteBuffer
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference
import javax.swing.SwingUtilities
import javax.swing.Timer
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.ColorAlphaType
import org.jetbrains.skia.ColorType
import org.jetbrains.skia.ImageInfo
import uk.co.caprica.vlcj.player.base.MediaPlayer
import uk.co.caprica.vlcj.player.embedded.videosurface.CallbackVideoSurface
import uk.co.caprica.vlcj.player.embedded.videosurface.VideoSurfaceAdapters
import uk.co.caprica.vlcj.player.embedded.videosurface.callback.BufferFormat
import uk.co.caprica.vlcj.player.embedded.videosurface.callback.BufferFormatCallbackAdapter
import uk.co.caprica.vlcj.player.embedded.videosurface.callback.RenderCallback
import uk.co.caprica.vlcj.player.embedded.videosurface.callback.format.RV32BufferFormat

internal class ComposeVideoSurfaceHandle(
    val videoSurface: CallbackVideoSurface,
    private val closeFn: () -> Unit
) {
    fun close() = closeFn()
}

private class RawVideoFrame(
    val bytes: ByteArray,
    val width: Int,
    val height: Int
)

/**
 * Memory-bounded frame sink shared by VLC's [CallbackVideoSurface] and unit tests:
 * - Reuses a 3-slot ping-pong pixel array on the producer thread (drops frames if UI lags).
 * - Marshals Compose snapshot writes cleanly to AWT EDT via a coalesced `invokeLater`.
 * - Allocates Skia [Bitmap] directly via `installPixels` (no duplicate `allocPixels`) and explicitly
 *   closes retired native bitmaps in a 4-frame ring so 1080p/4K playback stays flat in RAM.
 */
internal class ComposeVideoFrameSink(
    private val dispatchToEdt: Boolean = true,
    private val onFrame: (ImageBitmap) -> Unit
) {
    private val disposed = AtomicBoolean(false)
    private val uiScheduled = AtomicBoolean(false)
    private val pendingFrame = AtomicReference<RawVideoFrame?>(null)
    private val bufferLock = Any()

    private var width = 0
    private var height = 0
    private var rawRing = Array(RAW_RING_SIZE) { ByteArray(0) }
    private var rawIndex = 0

    private val bitmapRing = arrayOfNulls<Bitmap>(BITMAP_RING_SIZE)
    private var bitmapIndex = 0

    fun updateFormat(sourceWidth: Int, sourceHeight: Int): Pair<Int, Int> {
        val safeW = sourceWidth.coerceAtLeast(1)
        val safeH = sourceHeight.coerceAtLeast(1)
        val neededBytes = safeW * safeH * 4
        synchronized(bufferLock) {
            width = safeW
            height = safeH
            if (rawRing[0].size != neededBytes) {
                rawRing = Array(RAW_RING_SIZE) { ByteArray(neededBytes) }
            }
        }
        return safeW to safeH
    }

    fun pushFrame(source: ByteBuffer) {
        if (disposed.get()) return
        val w: Int
        val h: Int
        val target: ByteArray
        synchronized(bufferLock) {
            w = width
            h = height
            if (w <= 0 || h <= 0) return
            target = rawRing[rawIndex]
            rawIndex = (rawIndex + 1) % RAW_RING_SIZE
        }
        source.rewind()
        val toCopy = minOf(target.size, source.remaining())
        if (toCopy <= 0) return
        source.get(target, 0, toCopy)

        pendingFrame.set(RawVideoFrame(target, w, h))
        if (!dispatchToEdt) {
            drainFrameToUi()
        } else if (uiScheduled.compareAndSet(false, true)) {
            SwingUtilities.invokeLater { drainFrameToUi() }
        }
    }

    fun close() {
        if (!disposed.compareAndSet(false, true)) return
        pendingFrame.set(null)
        if (!dispatchToEdt) {
            closeAllBitmaps()
        } else {
            SwingUtilities.invokeLater {
                Timer(RETIRE_DELAY_MS) { closeAllBitmaps() }.apply {
                    isRepeats = false
                    start()
                }
            }
        }
    }

    private fun drainFrameToUi() {
        uiScheduled.set(false)
        if (disposed.get()) return
        val next = pendingFrame.getAndSet(null) ?: return
        val info = ImageInfo(next.width, next.height, ColorType.BGRA_8888, ColorAlphaType.OPAQUE)
        val bmp = Bitmap()
        if (!bmp.installPixels(info, next.bytes, next.width * 4)) {
            runCatching { bmp.close() }
            return
        }
        val old = bitmapRing[bitmapIndex]
        bitmapRing[bitmapIndex] = bmp
        bitmapIndex = (bitmapIndex + 1) % BITMAP_RING_SIZE
        runCatching { old?.close() }

        if (!disposed.get()) {
            onFrame(bmp.asComposeImageBitmap())
        }
    }

    private fun closeAllBitmaps() {
        for (i in bitmapRing.indices) {
            runCatching { bitmapRing[i]?.close() }
            bitmapRing[i] = null
        }
    }
}

internal fun createComposeVideoSurface(
    dispatchToEdt: Boolean = true,
    onFrame: (ImageBitmap) -> Unit
): ComposeVideoSurfaceHandle {
    val sink = ComposeVideoFrameSink(dispatchToEdt = dispatchToEdt, onFrame = onFrame)

    val bufferFormat = object : BufferFormatCallbackAdapter() {
        override fun getBufferFormat(sourceWidth: Int, sourceHeight: Int): BufferFormat {
            val (safeW, safeH) = sink.updateFormat(sourceWidth, sourceHeight)
            return RV32BufferFormat(safeW, safeH)
        }
    }

    val render = object : RenderCallback {
        override fun lock(mediaPlayer: MediaPlayer) = Unit

        override fun unlock(mediaPlayer: MediaPlayer) = Unit

        override fun display(
            mediaPlayer: MediaPlayer,
            nativeBuffers: Array<ByteBuffer>,
            bufferFormat: BufferFormat,
            displayWidth: Int,
            displayHeight: Int
        ) {
            if (nativeBuffers.isEmpty()) return
            sink.pushFrame(nativeBuffers[0])
        }
    }

    val surface = CallbackVideoSurface(
        bufferFormat,
        render,
        true,
        VideoSurfaceAdapters.getVideoSurfaceAdapter()
    )

    return ComposeVideoSurfaceHandle(surface) { sink.close() }
}

internal fun composeVideoSurface(onFrame: (ImageBitmap) -> Unit): CallbackVideoSurface =
    createComposeVideoSurface(dispatchToEdt = true, onFrame = onFrame).videoSurface

private const val RAW_RING_SIZE = 3
private const val BITMAP_RING_SIZE = 4
private const val RETIRE_DELAY_MS = 250
