package com.drdisagree.teledrive.core.media

import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.file.Files
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class RawPreviewExtractorTest {

    @Test
    fun `extracts largest embedded JPEG from little-endian TIFF CR2 IFDs`() {
        val smallJpeg = syntheticJpeg(size = 1_500, markerByte = 0x11)
        val largeJpeg = syntheticJpeg(size = 6_400, markerByte = 0x42)

        // Layout:
        // 0..8: TIFF header (II, 42, firstIfd=8)
        // 8..8+2+2*12+4 = 38: IFD0 (2 entries: StripOffsets, StripByteCounts) -> nextIfd=38
        // 38..68: IFD1 (2 entries: JPEGInterchangeFormat, JPEGInterchangeFormatLength) -> nextIfd=0
        // 68..68+smallJpeg.size: smallJpeg
        // ...: largeJpeg
        val ifd0Offset = 8
        val ifd0Size = 2 + 2 * 12 + 4
        val ifd1Offset = ifd0Offset + ifd0Size
        val ifd1Size = 2 + 2 * 12 + 4
        val smallOffset = ifd1Offset + ifd1Size
        val largeOffset = smallOffset + smallJpeg.size

        val buf = ByteBuffer.allocate(largeOffset + largeJpeg.size).order(ByteOrder.LITTLE_ENDIAN)
        buf.put('I'.code.toByte()).put('I'.code.toByte())
        buf.putShort(42)
        buf.putInt(ifd0Offset)

        // IFD0 -> points to smallJpeg via StripOffsets (0x0111) + StripByteCounts (0x0117)
        buf.position(ifd0Offset)
        buf.putShort(2)
        writeIfdEntry(buf, 0x0111, 4, 1, smallOffset)
        writeIfdEntry(buf, 0x0117, 4, 1, smallJpeg.size)
        buf.putInt(ifd1Offset)

        // IFD1 -> points to largeJpeg via JPEGInterchangeFormat (0x0201) + Length (0x0202)
        buf.position(ifd1Offset)
        buf.putShort(2)
        writeIfdEntry(buf, 0x0201, 4, 1, largeOffset)
        writeIfdEntry(buf, 0x0202, 4, 1, largeJpeg.size)
        buf.putInt(0)

        buf.position(smallOffset)
        buf.put(smallJpeg)
        buf.position(largeOffset)
        buf.put(largeJpeg)

        val temp = Files.createTempFile("arzhiva-test-", ".cr2").toFile().apply {
            writeBytes(buf.array())
            deleteOnExit()
        }

        val extracted = RawPreviewExtractor.extractPreviewJpeg(temp)
        assertNotNull(extracted)
        assertEquals(largeJpeg.size, extracted!!.size)
        assertArrayEquals(largeJpeg, extracted)
    }

    @Test
    fun `extracts largest embedded JPEG via marker scan for CR3 ISO boxes`() {
        val smallJpeg = syntheticJpeg(size = 2_000, markerByte = 0x21)
        val previewJpeg = syntheticJpeg(size = 8_200, markerByte = 0x7A)

        val out = ByteArrayOutputStream()
        out.write(byteArrayOf(0, 0, 0, 24, 'f'.code.toByte(), 't'.code.toByte(), 'y'.code.toByte(), 'p'.code.toByte()))
        out.write(ByteArray(32) { 0x01 })
        out.write(smallJpeg)
        out.write(ByteArray(64) { 0x02 })
        out.write(previewJpeg)
        out.write(ByteArray(32) { 0x03 })

        val temp = Files.createTempFile("arzhiva-test-", ".cr3").toFile().apply {
            writeBytes(out.toByteArray())
            deleteOnExit()
        }

        val extracted = RawPreviewExtractor.extractPreviewJpeg(temp)
        assertNotNull(extracted)
        assertArrayEquals(previewJpeg, extracted)
    }

    private fun writeIfdEntry(buf: ByteBuffer, tag: Int, type: Int, count: Int, value: Int) {
        buf.putShort(tag.toShort())
        buf.putShort(type.toShort())
        buf.putInt(count)
        buf.putInt(value)
    }

    private fun syntheticJpeg(size: Int, markerByte: Int): ByteArray {
        val out = ByteArrayOutputStream()
        // SOI
        out.write(byteArrayOf(0xFF.toByte(), 0xD8.toByte()))
        // APP0 marker segment (FF E0 + len)
        out.write(byteArrayOf(0xFF.toByte(), 0xE0.toByte(), 0x00, 0x08))
        out.write(byteArrayOf('J'.code.toByte(), 'F'.code.toByte(), 'I'.code.toByte(), 'F'.code.toByte(), 0x00, 0x01))
        // SOS marker (FF DA + len=4 + 2 dummy bytes)
        out.write(byteArrayOf(0xFF.toByte(), 0xDA.toByte(), 0x00, 0x04, 0x01, 0x02))
        // Entropy payload avoiding unstuffed 0xFF bytes
        val payloadLen = (size - out.size() - 2).coerceAtLeast(16)
        val safeByte = (markerByte and 0x7F).toByte()
        repeat(payloadLen) { out.write(safeByte.toInt()) }
        // EOI
        out.write(byteArrayOf(0xFF.toByte(), 0xD9.toByte()))
        return out.toByteArray()
    }
}
