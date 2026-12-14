package com.drdisagree.teledrive.data.local

import androidx.room.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import com.drdisagree.teledrive.data.local.database.ALL_MIGRATIONS
import com.drdisagree.teledrive.data.local.database.TeleDriveDatabase
import com.drdisagree.teledrive.data.local.entity.ContentObjectEntity
import com.drdisagree.teledrive.data.local.entity.FileLocationEntity
import com.drdisagree.teledrive.data.local.entity.FileTagEntity
import com.drdisagree.teledrive.data.local.entity.FileVersionEntity
import com.drdisagree.teledrive.data.local.entity.TagEntity
import com.drdisagree.teledrive.data.local.entity.UnifiedSearchFtsEntity
import com.drdisagree.teledrive.domain.model.FileCategory
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class Migration19To20Test {

    @Test
    fun `v19 database migrates cleanly to v20 with seeded sources and new tables`() = runBlocking {
        val file = File.createTempFile("teledrive-v19", ".db")
        file.delete()
        createLegacyDatabase(
            file,
            version = 19,
            """INSERT INTO storage_channels (chatId, title, backupFolders, pausedBackupFolders,
                   photoPath, defaultsSeeded, remoteFileCount, addedAt, lastOpenedAt)
                   VALUES (42, 'Main Vault', '', '', NULL, 1, 1, 100, 200)""",
            """INSERT INTO folders (id, chatId, parentId, name, isHidden, isArchived, isFavorite,
                   isAvailableOffline, trashedAt, preTrashParentId, pendingPublish, createdAt,
                   modifiedAt, changedAt, extra)
                   VALUES ('f1', 42, NULL, 'Docs', 0, 0, 0, 0, NULL, NULL, 0, 100, 100, 100, NULL)""",
            """INSERT INTO files (id, folderId, name, sizeBytes, mimeType, category, localPath,
                   contentHash, chatId, messageId, remoteFileId, remoteUniqueId, backupState,
                   isHidden, isArchived, isFavorite, isAvailableOffline, isEncrypted, width, height,
                   durationMs, trashedAt, preTrashFolderId, pendingPublish, partCount, iconFileId,
                   createdAt, modifiedAt, addedAt, manifestExtra, remoteBase)
                   VALUES ('file1', 'f1', 'report.pdf', 1024, 'application/pdf', 'DOCUMENT',
                   NULL, 'deadbeef', 42, 99, 'rf1', 'ru1', 'BACKED_UP', 0, 0, 0, 0, 0, NULL, NULL,
                   NULL, NULL, NULL, 0, 0, NULL, 100, 100, 100, NULL, NULL)"""
        )

        val db = Room.databaseBuilder<TeleDriveDatabase>(name = file.absolutePath)
            .addMigrations(*ALL_MIGRATIONS)
            .setDriver(BundledSQLiteDriver())
            .setQueryCoroutineContext(Dispatchers.IO)
            .build()
        try {
            val migratedFile = db.fileDao().byId("file1")!!
            assertEquals("tg:42", migratedFile.sourceId)

            val seededSource = db.storageSourceDao().byLegacyChatId(42L)
            assertNotNull(seededSource)
            assertEquals("tg:42", seededSource!!.id)
            assertEquals("TELEGRAM", seededSource.type)
            assertEquals("Main Vault", seededSource.displayName)

            db.contentLocationDao().upsertContent(
                ContentObjectEntity(
                    contentId = "sha256:deadbeef",
                    sha256 = "deadbeef",
                    sizeBytes = 1024L,
                    mimeType = "application/pdf",
                    category = FileCategory.DOCUMENT,
                    updatedAt = 300L
                )
            )
            db.contentLocationDao().upsertLocation(
                FileLocationEntity(
                    locationId = "loc1",
                    contentId = "sha256:deadbeef",
                    sourceId = "tg:42",
                    containerId = "f1",
                    remoteObjectId = "ru1",
                    relativePath = "/Docs/report.pdf",
                    displayName = "report.pdf",
                    modifiedAt = 300L
                )
            )
            assertEquals(1, db.contentLocationDao().locationsForContent("sha256:deadbeef").size)

            db.tagDao().upsertTag(TagEntity(id = "t1", name = "Finance", colorHex = "#00B4D8", createdAt = 300L))
            db.tagDao().attachTag(FileTagEntity(fileId = "file1", tagId = "t1"))
            assertEquals(listOf("Finance"), db.tagDao().tagsForFile("file1").map { it.name })

            db.fileVersionDao().upsert(
                FileVersionEntity(
                    versionId = "v1",
                    fileId = "file1",
                    sourceId = "tg:42",
                    remoteObjectId = "ru1",
                    versionNumber = 1,
                    sizeBytes = 1024L,
                    sha256 = "deadbeef",
                    createdAt = 300L
                )
            )
            assertEquals(1, db.fileVersionDao().maxVersionNumber("file1"))

            db.unifiedSearchFtsDao().insert(
                UnifiedSearchFtsEntity(
                    entryId = "file1",
                    sourceId = "tg:42",
                    name = "report.pdf",
                    relativePath = "/Docs/report.pdf",
                    tagsText = "Finance",
                    noteText = "Quarterly summary"
                )
            )
            val hits = db.unifiedSearchFtsDao().searchEntryIds("Finance*")
            assertTrue("file1" in hits)
        } finally {
            db.close()
            file.delete()
        }
    }
}
