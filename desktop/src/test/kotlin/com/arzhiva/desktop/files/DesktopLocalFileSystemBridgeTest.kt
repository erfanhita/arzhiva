package com.arzhiva.desktop.files

import com.arzhiva.core.files.AppStoragePaths
import com.arzhiva.domain.storage.DeviceFileCategory
import java.io.File
import java.nio.file.Files
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DesktopLocalFileSystemBridgeTest {

    @Test
    fun `scanByCategory with default user home finds Downloads PDFs and deep archive PDFs while skipping toolchains`() =
        runBlocking {
            val origHome = System.getProperty("user.home")
            val tempRoot = Files.createTempDirectory("arzhiva-desktop-home").toFile()
            val fakeHome = File(tempRoot, "home").apply { mkdirs() }
            try {
                System.setProperty("user.home", fakeHome.absolutePath)
                val storagePaths = object : AppStoragePaths {
                    override val filesDir = File(tempRoot, "files").apply { mkdirs() }
                    override val cacheDir = File(tempRoot, "cache").apply { mkdirs() }
                    override val externalCacheDir: File? = null
                    override val externalStorageRoot: File? = null
                }

                val downloads = File(fakeHome, "Downloads").apply { mkdirs() }
                val invoice = File(downloads, "invoice-2026.pdf").apply {
                    writeText("%PDF-1.7")
                    setLastModified(1_700_000_500_000L)
                }
                val deepArchive = File(
                    fakeHome,
                    "projects/01-projects/08-archive/04-original/01-verified/UK_TNA/Case42"
                ).apply { mkdirs() }
                val deepPdf = File(deepArchive, "original.pdf").apply {
                    writeText("%PDF-1.4")
                    setLastModified(1_700_000_100_000L)
                }
                val sdkNoise = File(fakeHome, "projects/00-toolchains/android-sdk/ndk/doc").apply { mkdirs() }
                val sdkPdf = File(sdkNoise, "simpleperf.pdf").apply { writeText("%PDF") }

                val bridge = DesktopLocalFileSystemBridge(storagePaths)
                val matched = bridge.scanByCategory(
                    customRootPath = fakeHome.absolutePath,
                    category = DeviceFileCategory.PDFS,
                    includeHidden = false,
                    limit = 50
                )

                val matchedCanonical = matched.map { runCatching { File(it.path).canonicalPath }.getOrDefault(it.path) }.toSet()
                assertTrue(invoice.canonicalPath in matchedCanonical)
                assertTrue(deepPdf.canonicalPath in matchedCanonical)
                assertTrue(sdkPdf.canonicalPath !in matchedCanonical)
            } finally {
                if (origHome != null) {
                    System.setProperty("user.home", origHome)
                } else {
                    System.clearProperty("user.home")
                }
                tempRoot.deleteRecursively()
            }
        }
}
