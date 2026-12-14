package com.drdisagree.teledrive.presentation.preview

import java.io.BufferedInputStream
import java.io.File
import java.io.InputStream
import net.lingala.zip4j.ZipFile
import org.apache.commons.compress.archivers.ArchiveEntry as ApacheArchiveEntry
import org.apache.commons.compress.archivers.ArchiveInputStream
import org.apache.commons.compress.archivers.ar.ArArchiveInputStream
import org.apache.commons.compress.archivers.cpio.CpioArchiveInputStream
import org.apache.commons.compress.archivers.sevenz.SevenZFile
import org.apache.commons.compress.archivers.tar.TarArchiveInputStream
import org.apache.commons.compress.compressors.bzip2.BZip2CompressorInputStream
import org.apache.commons.compress.compressors.gzip.GzipCompressorInputStream
import org.apache.commons.compress.compressors.xz.XZCompressorInputStream

/**
 * Inspects ZIP, 7Z, TAR, TAR.GZ/TGZ, TAR.BZ2/TBZ2, TAR.XZ/TXZ, GZ, BZ2, XZ, DEB/AR, and CPIO
 * archives using Apache Commons Compress + Zip4j + XZ for Java, and decodes small single-file
 * `.gz`/`.bz2`/`.xz` text logs directly when applicable.
 */
object ArchiveInspector {

    private const val MAX_ARCHIVE_ENTRIES = 2_500
    private const val MAX_COMPRESSED_TEXT_BYTES = 256 * 1024

    fun readArchive(file: File, fileName: String = file.name): Pair<String, List<ArchiveEntry>>? = runCatching {
        val lower = fileName.lowercase()
        when {
            lower.endsWith(".zip") ||
                lower.endsWith(".cbz") ||
                lower.endsWith(".jar") ||
                lower.endsWith(".war") ||
                lower.endsWith(".ear") ||
                lower.endsWith(".aar") ||
                lower.endsWith(".ipa") ||
                lower.endsWith(".apk") -> {
                val entries = ZipFile(file).fileHeaders.take(MAX_ARCHIVE_ENTRIES).map { header ->
                    ArchiveEntry(
                        name = header.fileName,
                        sizeBytes = header.uncompressedSize.coerceAtLeast(0L),
                        compressedBytes = header.compressedSize.coerceAtLeast(0L),
                        isDirectory = header.isDirectory
                    )
                }
                lower.substringAfterLast('.').uppercase() to entries
            }

            lower.endsWith(".7z") -> {
                val entries = mutableListOf<ArchiveEntry>()
                SevenZFile.builder().setFile(file).get().use { sevenZ ->
                    var entry = sevenZ.nextEntry
                    while (entry != null && entries.size < MAX_ARCHIVE_ENTRIES) {
                        entries += ArchiveEntry(
                            name = entry.name.orEmpty(),
                            sizeBytes = entry.size.coerceAtLeast(0L),
                            compressedBytes = entry.size.coerceAtLeast(0L),
                            isDirectory = entry.isDirectory
                        )
                        entry = sevenZ.nextEntry
                    }
                }
                "7Z" to entries
            }

            lower.endsWith(".tar.gz") || lower.endsWith(".tgz") ->
                readTarStream(GzipCompressorInputStream(BufferedInputStream(file.inputStream())), "TAR.GZ")

            lower.endsWith(".tar.bz2") || lower.endsWith(".tbz2") || lower.endsWith(".tbz") ->
                readTarStream(BZip2CompressorInputStream(BufferedInputStream(file.inputStream())), "TAR.BZ2")

            lower.endsWith(".tar.xz") || lower.endsWith(".txz") ->
                readTarStream(XZCompressorInputStream(BufferedInputStream(file.inputStream())), "TAR.XZ")

            lower.endsWith(".tar") ->
                readTarStream(BufferedInputStream(file.inputStream()), "TAR")

            lower.endsWith(".deb") || lower.endsWith(".ar") ->
                readArchiveStream(ArArchiveInputStream(BufferedInputStream(file.inputStream())), "DEB/AR")

            lower.endsWith(".cpio") ->
                readArchiveStream(CpioArchiveInputStream(BufferedInputStream(file.inputStream())), "CPIO")

            lower.endsWith(".gz") -> {
                // Single compressed file (might actually be tar.gz if named oddly; try tar probe not needed if handled cleanly)
                "GZIP" to listOf(
                    ArchiveEntry(
                        name = fileName.removeSuffix(".gz").ifBlank { "payload" },
                        sizeBytes = file.length(),
                        compressedBytes = file.length(),
                        isDirectory = false
                    )
                )
            }

            lower.endsWith(".bz2") -> "BZIP2" to listOf(
                ArchiveEntry(fileName.removeSuffix(".bz2"), file.length(), file.length(), false)
            )

            lower.endsWith(".xz") -> "XZ" to listOf(
                ArchiveEntry(fileName.removeSuffix(".xz"), file.length(), file.length(), false)
            )

            else -> null
        }
    }.getOrNull()

    fun readCompressedTextIfSmall(file: File, fileName: String = file.name): Pair<String, Boolean>? = runCatching {
        val lower = fileName.lowercase()
        if (lower.endsWith(".tar.gz") || lower.endsWith(".tar.bz2") || lower.endsWith(".tar.xz")) {
            return null
        }
        val innerExt = when {
            lower.endsWith(".gz") -> lower.removeSuffix(".gz")
            lower.endsWith(".bz2") -> lower.removeSuffix(".bz2")
            lower.endsWith(".xz") -> lower.removeSuffix(".xz")
            else -> return null
        }
        if (innerExt.endsWith(".tar")) return null
        val stream: InputStream = when {
            lower.endsWith(".gz") -> GzipCompressorInputStream(BufferedInputStream(file.inputStream()))
            lower.endsWith(".bz2") -> BZip2CompressorInputStream(BufferedInputStream(file.inputStream()))
            else -> XZCompressorInputStream(BufferedInputStream(file.inputStream()))
        }
        stream.use { input ->
            val buf = ByteArray(MAX_COMPRESSED_TEXT_BYTES + 1)
            var total = 0
            while (total < buf.size) {
                val n = input.read(buf, total, buf.size - total)
                if (n <= 0) break
                total += n
            }
            if (total == 0) return null
            val slice = buf.copyOf(minOf(total, MAX_COMPRESSED_TEXT_BYTES))
            if (!looksLikeUtf8Text(slice)) return null
            String(slice, Charsets.UTF_8) to (total > MAX_COMPRESSED_TEXT_BYTES)
        }
    }.getOrNull()

    private fun readTarStream(rawInput: InputStream, format: String): Pair<String, List<ArchiveEntry>> =
        readArchiveStream(TarArchiveInputStream(rawInput), format)

    private fun <E : ApacheArchiveEntry> readArchiveStream(
        archiveStream: ArchiveInputStream<E>,
        format: String
    ): Pair<String, List<ArchiveEntry>> {
        val list = mutableListOf<ArchiveEntry>()
        archiveStream.use { ais ->
            var entry: E? = ais.nextEntry
            while (entry != null && list.size < MAX_ARCHIVE_ENTRIES) {
                val size = entry.size.coerceAtLeast(0L)
                list += ArchiveEntry(
                    name = entry.name.orEmpty(),
                    sizeBytes = size,
                    compressedBytes = size,
                    isDirectory = entry.isDirectory
                )
                entry = ais.nextEntry
            }
        }
        return format to list
    }

    private fun looksLikeUtf8Text(bytes: ByteArray): Boolean {
        var printable = 0
        for (byte in bytes) {
            val b = byte.toInt() and 0xFF
            if (b == 0) return false
            if (b in 0x20..0x7E || b == 0x09 || b == 0x0A || b == 0x0D || b >= 0x80) {
                printable++
            }
        }
        return printable.toDouble() / bytes.size >= 0.88
    }
}
