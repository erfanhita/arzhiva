package com.drdisagree.teledrive.presentation.preview

import java.io.File
import java.io.FileOutputStream
import java.nio.file.Files
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import org.apache.commons.compress.archivers.tar.TarArchiveEntry
import org.apache.commons.compress.archivers.tar.TarArchiveOutputStream
import org.apache.commons.compress.compressors.gzip.GzipCompressorOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ArchiveInspectorTest {

    @Test
    fun `reads tar-gz archives and single gzip text logs`() {
        val dir = Files.createTempDirectory("arzhiva-arch-test").toFile()
        try {
            // .tar.gz archive
            val tarGz = File(dir, "backup.tar.gz")
            TarArchiveOutputStream(GzipCompressorOutputStream(FileOutputStream(tarGz))).use { tos ->
                val data = "hello tar".encodeToByteArray()
                val entry = TarArchiveEntry("docs/readme.txt").apply { size = data.size.toLong() }
                tos.putArchiveEntry(entry)
                tos.write(data)
                tos.closeArchiveEntry()
            }
            val parsed = ArchiveInspector.readArchive(tarGz)
            assertNotNull(parsed)
            assertEquals("TAR.GZ", parsed!!.first)
            assertEquals(1, parsed.second.size)
            assertEquals("docs/readme.txt", parsed.second.first().name)

            // single compressed .log.gz file
            val logGz = File(dir, "server.log.gz")
            GzipCompressorOutputStream(FileOutputStream(logGz)).use { gos ->
                gos.write("2026-12-13 INFO server ready\n".encodeToByteArray())
            }
            val text = ArchiveInspector.readCompressedTextIfSmall(logGz)
            assertNotNull(text)
            assertTrue(text!!.first.contains("server ready"))
            assertFalse(text.second)

            // .zip archive
            val zip = File(dir, "bundle.zip")
            ZipOutputStream(FileOutputStream(zip)).use { zos ->
                zos.putNextEntry(ZipEntry("src/Main.kt"))
                zos.write("fun main() {}".encodeToByteArray())
                zos.closeEntry()
            }
            val parsedZip = ArchiveInspector.readArchive(zip)!!
            assertEquals("ZIP", parsedZip.first)
            assertEquals("src/Main.kt", parsedZip.second.first().name)
        } finally {
            dir.deleteRecursively()
        }
    }
}
