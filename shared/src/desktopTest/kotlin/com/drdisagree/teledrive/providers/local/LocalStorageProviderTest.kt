package com.drdisagree.teledrive.providers.local

import com.drdisagree.teledrive.core.common.AppResult
import com.drdisagree.teledrive.core.files.AppStoragePaths
import com.drdisagree.teledrive.core.files.Hashing
import com.drdisagree.teledrive.domain.storage.DeviceFileCategory
import com.drdisagree.teledrive.domain.storage.StorageProviderType
import com.drdisagree.teledrive.domain.storage.StorageSource
import java.io.ByteArrayInputStream
import java.io.File
import java.nio.file.Files
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LocalStorageProviderTest {

    @Test
    fun `supports directory browse, mkdir, writeStream, openReadStream, rename, move, delete, and sha256 verify`() = runBlocking {
        val tempRoot = Files.createTempDirectory("arzhiva-local-provider").toFile()
        try {
            val storagePaths = object : AppStoragePaths {
                override val filesDir = File(tempRoot, "files").apply { mkdirs() }
                override val cacheDir = File(tempRoot, "cache").apply { mkdirs() }
                override val externalCacheDir: File? = null
                override val externalStorageRoot = File(tempRoot, "storage").apply { mkdirs() }
            }
            val provider = LocalStorageProvider(JvmLocalFileSystemBridge(storagePaths))
            val source = StorageSource(
                id = "local:test",
                type = StorageProviderType.LOCAL,
                displayName = "Test Local",
                rootPath = storagePaths.externalStorageRoot!!.absolutePath
            )

            assertTrue(provider.testConnection(source) is AppResult.Success)

            val folderRes = provider.createFolder(source, "", "Projects")
            assertTrue(folderRes is AppResult.Success)
            val projectsDir = (folderRes as AppResult.Success).value
            assertTrue(projectsDir.isDirectory)

            val payload = "Local provider roundtrip bytes 0123456789".encodeToByteArray()
            val writtenRes = provider.writeStream(
                source = source,
                parentPath = projectsDir.path,
                name = "notes.txt",
                mimeType = "text/plain",
                sizeBytes = payload.size.toLong(),
                input = ByteArrayInputStream(payload)
            )
            assertTrue(writtenRes is AppResult.Success)
            val fileEntry = (writtenRes as AppResult.Success).value

            val listed = (provider.listEntries(source, projectsDir.path) as AppResult.Success).value
            assertEquals(1, listed.size)
            assertEquals("notes.txt", listed.first().name)

            val stream = (provider.openReadStream(source, fileEntry, 0L) as AppResult.Success).value
            assertArrayEquals(payload, stream.use { it.readBytes() })

            val expectedSha = Hashing.sha256(File(fileEntry.path))!!
            assertTrue((provider.verifyIntegrity("", fileEntry.path, expectedSha) as AppResult.Success).value)

            val renamed = (provider.renameEntry(source, fileEntry.path, "renamed.txt") as AppResult.Success).value
            assertEquals("renamed.txt", renamed.name)

            val destDir = (provider.createFolder(source, "", "Archive") as AppResult.Success).value
            val moved = (provider.moveEntry(source, renamed.path, destDir.path) as AppResult.Success).value
            assertFalse(File(renamed.path).exists())
            assertTrue(File(moved.path).isFile)

            assertTrue(provider.deleteEntry(source, moved.path) is AppResult.Success)
            assertFalse(File(moved.path).exists())
        } finally {
            tempRoot.deleteRecursively()
        }
    }

    @Test
    fun `hides hidden files and dot folders by default unless includeHidden is true`() = runBlocking {
        val tempRoot = Files.createTempDirectory("arzhiva-local-hidden").toFile()
        try {
            val storagePaths = object : AppStoragePaths {
                override val filesDir = File(tempRoot, "files").apply { mkdirs() }
                override val cacheDir = File(tempRoot, "cache").apply { mkdirs() }
                override val externalCacheDir: File? = null
                override val externalStorageRoot = File(tempRoot, "storage").apply { mkdirs() }
            }
            val root = storagePaths.externalStorageRoot!!
            File(root, "Photos").mkdirs()
            File(root, "readme.txt").writeText("visible")
            File(root, ".config").mkdirs()
            File(root, ".thumbnails").mkdirs()
            File(root, ".env").writeText("secret")

            val provider = LocalStorageProvider(JvmLocalFileSystemBridge(storagePaths))
            val source = StorageSource(
                id = "local:hidden-test",
                type = StorageProviderType.LOCAL,
                displayName = "Test Local",
                rootPath = root.absolutePath
            )

            val defaultEntries = (provider.listEntries(source, "", includeHidden = false) as AppResult.Success).value
            val defaultNames = defaultEntries.map { it.name }.toSet()
            assertEquals(setOf("Photos", "readme.txt"), defaultNames)

            val allEntries = (provider.listEntries(source, "", includeHidden = true) as AppResult.Success).value
            val allNames = allEntries.map { it.name }.toSet()
            assertTrue(allNames.containsAll(setOf("Photos", "readme.txt", ".config", ".thumbnails", ".env")))
        } finally {
            tempRoot.deleteRecursively()
        }
    }

    @Test
    fun `scans local categories accurately and skips hidden and build directories`() = runBlocking {
        val tempRoot = Files.createTempDirectory("arzhiva-local-category-scan").toFile()
        try {
            val storagePaths = object : AppStoragePaths {
                override val filesDir = File(tempRoot, "files").apply { mkdirs() }
                override val cacheDir = File(tempRoot, "cache").apply { mkdirs() }
                override val externalCacheDir: File? = null
                override val externalStorageRoot = File(tempRoot, "storage").apply { mkdirs() }
            }
            val root = storagePaths.externalStorageRoot!!
            val cameraDir = File(root, "DCIM/Camera").apply { mkdirs() }
            val docsDir = File(root, "Documents").apply { mkdirs() }
            val dlDir = File(root, "Downloads").apply { mkdirs() }
            val hiddenThumbs = File(root, ".thumbnails").apply { mkdirs() }
            val nodeModules = File(root, "project/node_modules/pkg").apply { mkdirs() }

            val photoOld = File(cameraDir, "old.jpg").apply {
                writeText("img1")
                setLastModified(1_700_000_000_000L)
            }
            val photoNew = File(cameraDir, "shot.CR2").apply {
                writeText("raw")
                setLastModified(1_700_000_200_000L)
            }
            val svgLogo = File(dlDir, "logo.svg").apply {
                writeText("<svg/>")
                setLastModified(1_700_000_100_000L)
            }
            File(hiddenThumbs, "thumb.jpg").writeText("hidden")
            File(nodeModules, "asset.png").writeText("dev")
            File(cameraDir, "clip.mp4").writeText("vid")
            File(docsDir, "tax_2026.pdf").writeText("%PDF")
            File(docsDir, "notes.docx").writeText("doc")
            File(dlDir, "budget.xlsx").writeText("xls")
            File(dlDir, "song.mp3").writeText("aud")
            File(dlDir, "backup.zip").writeText("zip")
            File(dlDir, "app.apk").writeText("apk")

            val provider = LocalStorageProvider(JvmLocalFileSystemBridge(storagePaths))
            val source = StorageSource(
                id = "local:categories",
                type = StorageProviderType.LOCAL,
                displayName = "Test Device",
                rootPath = root.absolutePath
            )

            val photos = (provider.scanByCategory(source, DeviceFileCategory.PHOTOS) as AppResult.Success).value
            assertEquals(listOf(photoNew.name, svgLogo.name, photoOld.name), photos.map { it.name })

            val videos = (provider.scanByCategory(source, DeviceFileCategory.VIDEOS) as AppResult.Success).value
            assertEquals(listOf("clip.mp4"), videos.map { it.name })

            val pdfs = (provider.scanByCategory(source, DeviceFileCategory.PDFS) as AppResult.Success).value
            assertEquals(listOf("tax_2026.pdf"), pdfs.map { it.name })

            val docs = (provider.scanByCategory(source, DeviceFileCategory.DOCUMENTS) as AppResult.Success).value
            assertEquals(setOf("notes.docx", "budget.xlsx"), docs.map { it.name }.toSet())

            val audio = (provider.scanByCategory(source, DeviceFileCategory.AUDIO) as AppResult.Success).value
            assertEquals(listOf("song.mp3"), audio.map { it.name })

            val archives = (provider.scanByCategory(source, DeviceFileCategory.ARCHIVES) as AppResult.Success).value
            assertEquals(setOf("backup.zip", "app.apk"), archives.map { it.name }.toSet())

            val limited = (provider.scanByCategory(source, DeviceFileCategory.PHOTOS, limit = 2) as AppResult.Success).value
            assertEquals(listOf(photoNew.name, svgLogo.name), limited.map { it.name })
        } finally {
            tempRoot.deleteRecursively()
        }
    }

    @Test
    fun `scans nested PDFs beyond depth 7 and skips toolchains and dev caches`() = runBlocking {
        val tempRoot = Files.createTempDirectory("arzhiva-deep-pdfs").toFile()
        try {
            val storagePaths = object : AppStoragePaths {
                override val filesDir = File(tempRoot, "files").apply { mkdirs() }
                override val cacheDir = File(tempRoot, "cache").apply { mkdirs() }
                override val externalCacheDir: File? = null
                override val externalStorageRoot = File(tempRoot, "storage").apply { mkdirs() }
            }
            val root = storagePaths.externalStorageRoot!!
            // Depth 9 nested archive document (reproduces real deep document archives)
            val deepDir = File(root, "projects/01-projects/archive/04-docs/01-verified/org/case-01/sub").apply {
                mkdirs()
            }
            val deepPdf = File(deepDir, "declassified-record.pdf").apply { writeText("%PDF-1.4") }

            // Excluded toolchains and Flutter/Rust/JS caches must be pruned during category scans
            val sdkDir = File(root, "projects/00-toolchains/ndk/simpleperf/doc").apply { mkdirs() }
            File(sdkDir, "introduction.pdf").writeText("%PDF")
            val dartCache = File(root, "projects/app/.dart_tool/flutter").apply { mkdirs() }
            File(dartCache, "cache.pdf").writeText("%PDF")

            val provider = LocalStorageProvider(JvmLocalFileSystemBridge(storagePaths))
            val source = StorageSource(
                id = "local:deep",
                type = StorageProviderType.LOCAL,
                displayName = "Test Device",
                rootPath = root.absolutePath
            )

            val pdfs = (provider.scanByCategory(source, DeviceFileCategory.PDFS) as AppResult.Success).value
            assertEquals(listOf(deepPdf.name), pdfs.map { it.name })
        } finally {
            tempRoot.deleteRecursively()
        }
    }
}
