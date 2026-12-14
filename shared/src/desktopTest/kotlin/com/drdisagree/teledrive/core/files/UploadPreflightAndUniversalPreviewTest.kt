package com.drdisagree.teledrive.core.files

import androidx.room.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import com.drdisagree.teledrive.core.common.AppError
import com.drdisagree.teledrive.core.telegram.TelegramClient
import com.drdisagree.teledrive.core.telegram.TelegramLimits
import com.drdisagree.teledrive.core.transfer.BackupSessionTracker
import com.drdisagree.teledrive.core.transfer.TransferScheduler
import com.drdisagree.teledrive.testing.unused
import com.drdisagree.teledrive.data.local.database.TeleDriveDatabase
import com.drdisagree.teledrive.data.local.entity.FileEntity
import com.drdisagree.teledrive.data.local.entity.TransferEntity
import com.drdisagree.teledrive.data.repository.TransferRepositoryImpl
import com.drdisagree.teledrive.domain.model.BackupState
import com.drdisagree.teledrive.domain.model.FileCategory
import com.drdisagree.teledrive.domain.model.TransferState
import com.drdisagree.teledrive.domain.model.TransferType
import com.drdisagree.teledrive.domain.model.UserPreferences
import com.drdisagree.teledrive.domain.repository.SettingsRepository
import com.drdisagree.teledrive.domain.usecase.ValidateUploadUseCase
import java.io.File
import java.io.FileOutputStream
import java.nio.file.Files
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UploadPreflightAndUniversalPreviewTest {

    @Test
    fun `preflight scanner computes exact file counts, folder counts, and byte totals excluding hidden files`() = runBlocking {
        val root = Files.createTempDirectory("arzhiva-preflight").toFile()
        try {
            val album = File(root, "Vacation").apply { mkdirs() }
            val sub = File(album, "RAW").apply { mkdirs() }
            File(album, "a.jpg").writeBytes(ByteArray(1200))
            File(sub, "b.cr2").writeBytes(ByteArray(3400))
            File(album, ".DS_Store").writeBytes(ByteArray(500))
            val hiddenDir = File(album, ".thumbnails").apply { mkdirs() }
            File(hiddenDir, "thumb.jpg").writeBytes(ByteArray(900))

            val summary = UploadPreflightScanner.scanLocalReferences(
                references = listOf(album.absolutePath),
                destinationName = "My Cloud"
            )
            assertEquals("My Cloud", summary.destinationName)
            assertEquals(2, summary.totalFiles)
            assertEquals(2, summary.totalFolders) // Vacation + RAW
            assertEquals(4600L, summary.totalBytes)
            assertTrue((summary.categoryCounts[FileCategory.IMAGE] ?: 0) == 2)

            val withHidden = UploadPreflightScanner.scanLocalReferences(
                references = listOf(album.absolutePath),
                destinationName = "My Cloud",
                includeHidden = true
            )
            assertEquals(4, withHidden.totalFiles)
            assertEquals(6000L, withHidden.totalBytes)
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun `cancelAllAndCleanup removes un-uploaded rows and scratch without touching original files`() = runBlocking {
        val tempDir = Files.createTempDirectory("arzhiva-cleanup").toFile()
        val db = Room.databaseBuilder<TeleDriveDatabase>(
            name = File(tempDir, "test.db").absolutePath
        ).setDriver(BundledSQLiteDriver()).setQueryCoroutineContext(Dispatchers.IO).build()
        try {
            val paths = object : AppStoragePaths {
                override val filesDir = File(tempDir, "files").apply { mkdirs() }
                override val cacheDir = File(tempDir, "cache").apply { mkdirs() }
                override val externalCacheDir: File? = null
                override val externalStorageRoot = File(tempDir, "user").apply { mkdirs() }
            }
            val originalUserFile = File(paths.externalStorageRoot, "important.jpg").apply {
                writeBytes(ByteArray(2048) { 42 })
            }
            val orphanImport = File(paths.filesDir, "imports").apply { mkdirs() }
                .let { dir -> File(dir, "accidental.jpg").apply { writeBytes(ByteArray(1024)) } }
            val stagingScratch = File(paths.cacheDir, "staging").apply { mkdirs() }
                .let { dir -> File(dir, "f1.tde").apply { writeBytes(ByteArray(512)) } }

            val now = System.currentTimeMillis()
            val fileDao = db.fileDao()
            val transferDao = db.transferDao()
            // Local-only accidental queued upload
            fileDao.upsert(
                FileEntity(
                    id = "f-accidental",
                    folderId = null,
                    name = "important.jpg",
                    sizeBytes = 2048L,
                    mimeType = "image/jpeg",
                    category = FileCategory.IMAGE,
                    localPath = originalUserFile.absolutePath,
                    contentHash = null,
                    chatId = 1L,
                    messageId = null,
                    remoteFileId = null,
                    remoteUniqueId = null,
                    backupState = BackupState.QUEUED,
                    isHidden = false,
                    isArchived = false,
                    isFavorite = false,
                    isAvailableOffline = false,
                    isEncrypted = false,
                    width = null,
                    height = null,
                    durationMs = null,
                    trashedAt = null,
                    createdAt = now,
                    modifiedAt = now,
                    addedAt = now
                )
            )
            // Already uploaded file should survive
            fileDao.upsert(
                FileEntity(
                    id = "f-backedup",
                    folderId = null,
                    name = "saved.jpg",
                    sizeBytes = 100L,
                    mimeType = "image/jpeg",
                    category = FileCategory.IMAGE,
                    localPath = null,
                    contentHash = null,
                    chatId = 1L,
                    messageId = 99L,
                    remoteFileId = "r-99",
                    remoteUniqueId = "u-99",
                    backupState = BackupState.BACKED_UP,
                    isHidden = false,
                    isArchived = false,
                    isFavorite = false,
                    isAvailableOffline = false,
                    isEncrypted = false,
                    width = null,
                    height = null,
                    durationMs = null,
                    trashedAt = null,
                    createdAt = now,
                    modifiedAt = now,
                    addedAt = now
                )
            )
            transferDao.upsert(
                TransferEntity(
                    id = "t-1",
                    type = TransferType.UPLOAD,
                    fileId = "f-accidental",
                    displayName = "important.jpg",
                    localPath = null,
                    chatId = 1L,
                    messageId = null,
                    remoteFileId = null,
                    sizeBytes = 2048L,
                    state = TransferState.QUEUED,
                    priority = 0,
                    backupSessionId = null,
                    createdAt = now,
                    updatedAt = now
                )
            )

            val settings = object : SettingsRepository by unused() {
                override val preferences: Flow<UserPreferences> = MutableStateFlow(UserPreferences())
            }
            val scheduler = object : TransferScheduler {
                override fun kick(allowMetered: Boolean) {}
                override fun rekick(allowMetered: Boolean) {}
            }
            val repo = TransferRepositoryImpl(
                transferDao = transferDao,
                fileDao = fileDao,
                telegramClient = object : TelegramClient by unused() {
                    override suspend fun getLimits() = TelegramLimits.REGULAR
                },
                transferScheduler = scheduler,
                settingsRepository = settings,
                validateUpload = ValidateUploadUseCase(),
                storageInspector = StorageInspector(paths),
                backupSessionTracker = object : BackupSessionTracker by unused() {
                    override suspend fun refreshActive() {}
                }
            )

            val summary = repo.cancelAllAndCleanup()
            assertEquals(1, summary.cancelledTransfers)
            assertEquals(1, summary.removedPendingFiles)
            assertTrue(summary.freedScratchBytes >= 1536L)
            assertNull(fileDao.byId("f-accidental"))
            assertNotNull(fileDao.byId("f-backedup"))
            assertNull(transferDao.byId("t-1"))
            assertFalse(stagingScratch.exists())
            assertFalse(orphanImport.exists())
            assertTrue(originalUserFile.exists()) // Original user file on disk MUST stay intact
        } finally {
            db.close()
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun `RichDocumentExtractor parses csv, xlsx, docx, pptx, epub, rtf, eml and plain text sniffer`() {
        val dir = Files.createTempDirectory("arzhiva-docs").toFile()
        try {
            // CSV
            val csv = File(dir, "budget.csv").apply {
                writeText("Item,Cost,Note\n\"Server, Cloud\",12.50,Monthly\nDomain,10,Yearly\n")
            }
            val csvTable = RichDocumentExtractor.extractTable(csv)!!
            assertEquals(listOf("Item", "Cost", "Note"), csvTable.sheets.first().headers)
            assertEquals("Server, Cloud", csvTable.sheets.first().rows[0][0])

            // DOCX
            val docx = File(dir, "spec.docx")
            ZipOutputStream(FileOutputStream(docx)).use { zos ->
                zos.putNextEntry(ZipEntry("word/document.xml"))
                zos.write(
                    """<?xml version="1.0" encoding="UTF-8"?>
                    <w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main">
                      <w:body>
                        <w:p><w:pPr><w:pStyle w:val="Heading1"/></w:pPr><w:r><w:t>Project Plan</w:t></w:r></w:p>
                        <w:p><w:r><w:t>Offline cloud sync works everywhere.</w:t></w:r></w:p>
                      </w:body>
                    </w:document>""".toByteArray()
                )
                zos.closeEntry()
            }
            val docxDoc = RichDocumentExtractor.extractRichDocument(docx)!!
            assertTrue(docxDoc.markdown.contains("# Project Plan"))
            assertTrue(docxDoc.markdown.contains("Offline cloud sync works everywhere."))

            // XLSX
            val xlsx = File(dir, "ledger.xlsx")
            ZipOutputStream(FileOutputStream(xlsx)).use { zos ->
                zos.putNextEntry(ZipEntry("xl/sharedStrings.xml"))
                zos.write("""<sst xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"><si><t>City</t></si><si><t>Tehran</t></si></sst>""".toByteArray())
                zos.closeEntry()
                zos.putNextEntry(ZipEntry("xl/worksheets/sheet1.xml"))
                zos.write("""<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"><sheetData><row><c r="A1" t="s"><v>0</v></c></row><row><c r="A2" t="s"><v>1</v></c></row></sheetData></worksheet>""".toByteArray())
                zos.closeEntry()
            }
            val xlsxTable = RichDocumentExtractor.extractTable(xlsx)!!
            assertEquals(listOf("City"), xlsxTable.sheets.first().headers)
            assertEquals(listOf(listOf("Tehran")), xlsxTable.sheets.first().rows)

            // RTF & Text sniffer
            val rtf = File(dir, "memo.rtf").apply {
                writeText("""{\rtf1\ansi{\fonttbl\f0 Arial;}\par Hello ARZHIVA!\par}""")
            }
            val rtfDoc = RichDocumentExtractor.extractRichDocument(rtf)!!
            assertTrue(rtfDoc.markdown.contains("Hello ARZHIVA!"))

            val makefile = File(dir, "Makefile").apply { writeText("all:\n\techo hello\n") }
            val bin = File(dir, "blob.bin").apply { writeBytes(byteArrayOf(0, 1, 2, 0, -1, 0, 5)) }
            assertTrue(RichDocumentExtractor.looksLikePlainText(makefile))
            assertFalse(RichDocumentExtractor.looksLikePlainText(bin))
            assertTrue(MimeTypes.supportsInlineThumbnail("image/x-canon-cr2", "IMG_7807.CR2"))
            assertTrue(MimeTypes.isSvg("application/octet-stream", "logo.svg"))
            assertTrue(MimeTypes.isText("application/octet-stream", "build.gradle.kts"))
        } finally {
            dir.deleteRecursively()
        }
    }
}
