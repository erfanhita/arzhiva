package com.drdisagree.teledrive.core.media

import java.io.File
import java.io.RandomAccessFile
import kotlin.math.min

/**
 * Extracts embedded high-resolution JPEG previews from camera RAW files
 * (`.cr2`, `.cr3`, `.nef`, `.arw`, `.dng`, `.orf`, `.rw2`, `.raf`, `.pef`, `.srw`)
 * without native RAW decoder bloat.
 */
object RawPreviewExtractor {

    private const val MAX_PREVIEW_BYTES = 24 * 1024 * 1024
    private const val MAX_FALLBACK_SCAN_BYTES = 16 * 1024 * 1024
    private const val MIN_FALLBACK_JPEG_BYTES = 4 * 1024

    fun extractPreviewJpeg(file: File): ByteArray? = runCatching {
        if (!file.isFile || file.length() < 64L) return null
        RandomAccessFile(file, "r").use { raf ->
            extractFromTiffIfds(raf) ?: extractByJpegMarkerScan(raf, file.length())
        }
    }.getOrNull()

    private fun extractFromTiffIfds(raf: RandomAccessFile): ByteArray? {
        val fileLen = raf.length()
        if (fileLen < 16L) return null
        raf.seek(0L)
        val b0 = raf.read()
        val b1 = raf.read()
        val littleEndian = when {
            b0 == 0x49 && b1 == 0x49 -> true
            b0 == 0x4D && b1 == 0x4D -> false
            else -> return null
        }
        val magic = readU16(raf, littleEndian)
        if (magic != 42) return null

        val firstIfdOffset = readU32(raf, littleEndian)
        val visited = mutableSetOf<Long>()
        val queue = ArrayDeque<Long>()
        if (firstIfdOffset in 8L until fileLen) queue.add(firstIfdOffset)

        var bestOffset = -1L
        var bestLength = -1

        while (queue.isNotEmpty() && visited.size < 32) {
            val ifdOffset = queue.removeFirst()
            if (!visited.add(ifdOffset) || ifdOffset <= 0L || ifdOffset + 2L > fileLen) continue

            raf.seek(ifdOffset)
            val entryCount = readU16(raf, littleEndian).coerceAtMost(512)
            var stripOffset = -1L
            var stripLength = -1L
            var jpegOffset = -1L
            var jpegLength = -1L

            for (i in 0 until entryCount) {
                val entryPos = ifdOffset + 2L + i * 12L
                if (entryPos + 12L > fileLen) break
                raf.seek(entryPos)
                val tag = readU16(raf, littleEndian)
                val type = readU16(raf, littleEndian)
                val count = readU32(raf, littleEndian)
                val valueOffsetPos = entryPos + 8L

                when (tag) {
                    0x0111 -> if (count == 1L) stripOffset = readTagIntValue(raf, type, valueOffsetPos, littleEndian)
                    0x0117 -> if (count == 1L) stripLength = readTagIntValue(raf, type, valueOffsetPos, littleEndian)
                    0x0201 -> if (count == 1L) jpegOffset = readTagIntValue(raf, type, valueOffsetPos, littleEndian)
                    0x0202 -> if (count == 1L) jpegLength = readTagIntValue(raf, type, valueOffsetPos, littleEndian)
                    0x014A -> { // SubIFDs
                        val subOffsets = readU32Array(raf, count.toInt().coerceAtMost(16), valueOffsetPos, littleEndian)
                        subOffsets.forEach { sub ->
                            if (sub in 8L until fileLen && sub !in visited) queue.add(sub)
                        }
                    }
                    0x8769 -> { // ExifIFD
                        val exifIfd = readTagIntValue(raf, type, valueOffsetPos, littleEndian)
                        if (exifIfd in 8L until fileLen && exifIfd !in visited) queue.add(exifIfd)
                    }
                }
            }

            // Next IFD pointer right after directory entries
            val nextIfdPos = ifdOffset + 2L + entryCount * 12L
            if (nextIfdPos + 4L <= fileLen) {
                raf.seek(nextIfdPos)
                val nextIfd = readU32(raf, littleEndian)
                if (nextIfd in 8L until fileLen && nextIfd !in visited) queue.add(nextIfd)
            }

            listOf(stripOffset to stripLength, jpegOffset to jpegLength).forEach { (off, len) ->
                if (off in 0L until fileLen &&
                    len in 1024L..MAX_PREVIEW_BYTES.toLong() &&
                    off + len <= fileLen &&
                    len.toInt() > bestLength &&
                    startsWithJpegSoi(raf, off)
                ) {
                    bestOffset = off
                    bestLength = len.toInt()
                }
            }
        }

        if (bestOffset < 0L || bestLength <= 0) return null
        val out = ByteArray(bestLength)
        raf.seek(bestOffset)
        raf.readFully(out)
        return out
    }

    private fun extractByJpegMarkerScan(raf: RandomAccessFile, fileLen: Long): ByteArray? {
        val scanLen = min(fileLen, MAX_FALLBACK_SCAN_BYTES.toLong()).toInt()
        if (scanLen < MIN_FALLBACK_JPEG_BYTES) return null
        val data = ByteArray(scanLen)
        raf.seek(0L)
        raf.readFully(data)

        var bestStart = -1
        var bestEnd = -1
        var pos = 0

        while (pos + 3 < scanLen) {
            if ((data[pos].toInt() and 0xFF) == 0xFF &&
                (data[pos + 1].toInt() and 0xFF) == 0xD8 &&
                (data[pos + 2].toInt() and 0xFF) == 0xFF
            ) {
                val end = findJpegEnd(data, pos, scanLen)
                if (end > pos) {
                    val len = end - pos
                    if (len >= MIN_FALLBACK_JPEG_BYTES && len <= MAX_PREVIEW_BYTES && len > (bestEnd - bestStart)) {
                        bestStart = pos
                        bestEnd = end
                    }
                    pos = end
                    continue
                }
            }
            pos++
        }

        return if (bestStart >= 0 && bestEnd > bestStart) {
            data.copyOfRange(bestStart, bestEnd)
        } else {
            null
        }
    }

    private fun findJpegEnd(data: ByteArray, start: Int, limit: Int): Int {
        var i = start + 2
        while (i + 1 < limit) {
            if ((data[i].toInt() and 0xFF) != 0xFF) {
                i++
                continue
            }
            while (i < limit && (data[i].toInt() and 0xFF) == 0xFF) i++
            if (i >= limit) return -1
            val marker = data[i].toInt() and 0xFF
            i++
            if (marker == 0x00 || marker in 0xD0..0xD7 || marker == 0xD8 || marker == 0x01) {
                continue
            }
            if (marker == 0xD9) {
                return i
            }
            if (marker == 0xDA) { // Start of Scan: walk entropy-coded bytes until non-stuffed FF D9
                while (i + 1 < limit) {
                    if ((data[i].toInt() and 0xFF) == 0xFF) {
                        val next = data[i + 1].toInt() and 0xFF
                        if (next == 0xD9) return i + 2
                        if (next != 0x00 && next !in 0xD0..0xD7 && next != 0xFF) {
                            // Another marker (unexpected) or continue
                            i++
                            continue
                        }
                        if (next == 0x00 || next in 0xD0..0xD7) {
                            i += 2
                            continue
                        }
                    }
                    i++
                }
                return -1
            }
            if (i + 2 > limit) return -1
            val segLen = ((data[i].toInt() and 0xFF) shl 8) or (data[i + 1].toInt() and 0xFF)
            if (segLen < 2 || i + segLen > limit) return -1
            i += segLen
        }
        return -1
    }

    private fun startsWithJpegSoi(raf: RandomAccessFile, offset: Long): Boolean {
        raf.seek(offset)
        val b0 = raf.read()
        val b1 = raf.read()
        val b2 = raf.read()
        return b0 == 0xFF && b1 == 0xD8 && b2 == 0xFF
    }

    private fun readTagIntValue(raf: RandomAccessFile, type: Int, valueOffsetPos: Long, littleEndian: Boolean): Long {
        raf.seek(valueOffsetPos)
        return when (type) {
            3 -> readU16(raf, littleEndian).toLong() // SHORT
            4 -> readU32(raf, littleEndian)          // LONG
            else -> readU32(raf, littleEndian)
        }
    }

    private fun readU32Array(raf: RandomAccessFile, count: Int, valueOffsetPos: Long, littleEndian: Boolean): List<Long> {
        if (count <= 0) return emptyList()
        raf.seek(valueOffsetPos)
        if (count == 1) return listOf(readU32(raf, littleEndian))
        val arrayOffset = readU32(raf, littleEndian)
        if (arrayOffset + count * 4L > raf.length()) return emptyList()
        raf.seek(arrayOffset)
        return List(count) { readU32(raf, littleEndian) }
    }

    private fun readU16(raf: RandomAccessFile, littleEndian: Boolean): Int {
        val a = raf.read()
        val b = raf.read()
        if (a < 0 || b < 0) return 0
        return if (littleEndian) (b shl 8) or a else (a shl 8) or b
    }

    private fun readU32(raf: RandomAccessFile, littleEndian: Boolean): Long {
        val a = raf.read().toLong()
        val b = raf.read().toLong()
        val c = raf.read().toLong()
        val d = raf.read().toLong()
        if (a < 0 || b < 0 || c < 0 || d < 0) return 0L
        return if (littleEndian) {
            ((d shl 24) or (c shl 16) or (b shl 8) or a)
        } else {
            ((a shl 24) or (b shl 16) or (c shl 8) or d)
        }
    }
}
