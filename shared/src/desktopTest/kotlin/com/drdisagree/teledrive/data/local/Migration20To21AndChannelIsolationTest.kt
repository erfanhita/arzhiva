package com.drdisagree.teledrive.data.local

import com.drdisagree.teledrive.core.crypto.StreamCrypto
import com.drdisagree.teledrive.core.files.FileImporter
import com.drdisagree.teledrive.core.files.ImportedFile
import com.drdisagree.teledrive.core.media.MediaInfo
import com.drdisagree.teledrive.core.media.MediaMetadataExtractor
import com.drdisagree.teledrive.data.local.entity.FileEntity
import com.drdisagree.teledrive.data.local.entity.FolderEntity
import com.drdisagree.teledrive.data.local.entity.TransferEntity
import com.drdisagree.teledrive.data.repository.FileRepositoryImpl
import com.drdisagree.teledrive.data.repository.SyncHarness
import com.drdisagree.teledrive.data.repository.TEST_CHAT
import com.drdisagree.teledrive.data.sync.freeNameIn
import com.drdisagree.teledrive.domain.model.BackupState
import com.drdisagree.teledrive.domain.model.FileCategory
import com.drdisagree.teledrive.domain.model.TransferState
import com.drdisagree.teledrive.domain.model.TransferType
import com.drdisagree.teledrive.testing.unused
import java.io.File
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class Migration20To21AndChannelIsolationTest {

    private val harness = SyncHarness()
    private val database = harness.database

    @After
    fun tearDown() = harness.close()

    @Test
    fun `v20 database migrates cleanly to v21 preserving transfers with deleteAfterUpload false`() =
        runBlocking {
            val file = File.createTempFile("teledrive-v20", ".db")
            file.delete()
            try {
                createLegacyDatabase(
                    file,
                    version = 20,
                    """INSERT INTO transfers (id, type, fileId, displayName, localPath, chatId,
                           messageId, remoteFileId, telegramFileId, sizeBytes, transferredBytes,
                           state, priority, errorMessage, backupSessionId, speedBytesPerSecond,
                           stage, createdAt, updatedAt, completedAt)
                           VALUES ('tr-v20', 'UPLOAD', 'f1', 'photo.jpg', '/tmp/photo.jpg', 100,
                           NULL, NULL, NULL, 2048, 0, 'QUEUED', 0, NULL, NULL, 0, NULL,
                           1000, 1000, NULL)"""
                )

                val migrated = openMigrated(file)
                try {
                    val legacyRow = migrated.transferDao().byId("tr-v20")!!
                    assertFalse(legacyRow.deleteAfterUpload)

                    migrated.transferDao().upsert(
                        TransferEntity(
                            id = "tr-v21",
                            type = TransferType.UPLOAD,
                            fileId = "f2",
                            displayName = "move.jpg",
                            localPath = "/tmp/move.jpg",
                            chatId = 100L,
                            messageId = null,
                            remoteFileId = null,
                            sizeBytes = 4096L,
                            state = TransferState.QUEUED,
                            deleteAfterUpload = true,
                            createdAt = 2000L,
                            updatedAt = 2000L
                        )
                    )
                    assertTrue(migrated.transferDao().byId("tr-v21")!!.deleteAfterUpload)
                } finally {
                    migrated.close()
                }
            } finally {
                file.delete()
            }
        }

    @Test
    fun `observeAlbumsScoped never leaks cover images or albums across channels`() = runBlocking {
        val folders = database.folderDao()
        val files = database.fileDao()

        folders.upsert(
            FolderEntity(
                id = "alb-200",
                chatId = OTHER_CHAT,
                parentId = null,
                name = "Holiday 200",
                createdAt = 100L,
                modifiedAt = 100L,
                changedAt = 100L
            )
        )
        // Unsorted media in primary channel (older) and secondary channel (newer) must not share coverFileId.
        files.upsert(photo(id = "p-primary", folderId = null, chatId = TEST_CHAT, modifiedAt = 1_000L))
        files.upsert(photo(id = "p-other-unsorted", folderId = null, chatId = OTHER_CHAT, modifiedAt = 9_000L))
        files.upsert(photo(id = "p-other-album", folderId = "alb-200", chatId = OTHER_CHAT, modifiedAt = 5_000L))

        val primaryAlbums = files.observeAlbumsScoped(
            showHidden = false,
            showArchived = false,
            chatId = TEST_CHAT
        ).first()
        assertEquals(1, primaryAlbums.size)
        assertEquals(null, primaryAlbums.first().folderId)
        assertEquals(1, primaryAlbums.first().itemCount)
        assertEquals("p-primary", primaryAlbums.first().coverFileId)

        val secondaryAlbums = files.observeAlbumsScoped(
            showHidden = false,
            showArchived = false,
            chatId = OTHER_CHAT
        ).first()
        assertEquals(2, secondaryAlbums.size)
        val byFolder = secondaryAlbums.associateBy { it.folderId }
        assertEquals("p-other-unsorted", byFolder.getValue(null).coverFileId)
        assertEquals("p-other-album", byFolder.getValue("alb-200").coverFileId)
    }

    @Test
    fun `freeNameIn and importLocalFile isolate names and targetChatId across channels`() =
        runBlocking {
            val files = database.fileDao()
            files.upsert(photo(id = "f-ch1", folderId = null, chatId = TEST_CHAT, name = "vacation.jpg"))

            assertEquals("vacation.jpg", files.freeNameIn(null, "vacation.jpg", chatId = OTHER_CHAT))
            assertEquals("vacation (1).jpg", files.freeNameIn(null, "vacation.jpg", chatId = TEST_CHAT))

            val tempFile = File.createTempFile("channel-import", ".txt").apply {
                writeText("hello channel 200")
            }
            try {
                val importer = object : FileImporter by unused() {
                    override fun import(reference: String): ImportedFile =
                        ImportedFile(tempFile.absolutePath, "vacation.jpg", tempFile.length())
                }
                val repo = FileRepositoryImpl(
                    fileDao = database.fileDao(),
                    filePartDao = database.filePartDao(),
                    folderDao = database.folderDao(),
                    publishScheduler = harness.scheduler,
                    localCopyDeleter = unused(),
                    telegramClient = harness.telegram,
                    manifestCodec = harness.codec,
                    folderPathResolver = harness.folderPaths,
                    activeChannel = harness.activeChannel,
                    noteStore = harness.noteStore,
                    streamCrypto = StreamCrypto(),
                    wrappedKeyRepository = unused(),
                    settingsRepository = harness.settings,
                    fileImporter = importer,
                    mediaMetadataExtractor = object : MediaMetadataExtractor {
                        override fun extract(file: File, mimeType: String) =
                            MediaInfo(null, null, null, null)
                    }
                )

                val imported = repo.importLocalFile(
                    localPath = tempFile.absolutePath,
                    folderId = null,
                    displayName = "vacation.jpg",
                    targetChatId = OTHER_CHAT
                )
                val saved = (imported as com.drdisagree.teledrive.core.common.AppResult.Success).value
                assertEquals(OTHER_CHAT, saved.chatId)
                assertEquals("vacation.jpg", saved.name)
                assertEquals("tg:$OTHER_CHAT", database.fileDao().byId(saved.id)?.sourceId)
            } finally {
                tempFile.delete()
            }
        }

    private fun photo(
        id: String,
        folderId: String?,
        chatId: Long,
        name: String = "$id.jpg",
        modifiedAt: Long = 1_000L
    ) = FileEntity(
        id = id,
        folderId = folderId,
        name = name,
        sizeBytes = 128L,
        mimeType = "image/jpeg",
        category = FileCategory.IMAGE,
        localPath = null,
        contentHash = null,
        chatId = chatId,
        messageId = null,
        remoteFileId = null,
        remoteUniqueId = null,
        backupState = BackupState.BACKED_UP,
        createdAt = modifiedAt,
        modifiedAt = modifiedAt,
        addedAt = modifiedAt
    )

    private companion object {
        const val OTHER_CHAT = 200L
    }
}
