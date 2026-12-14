package com.drdisagree.teledrive.data.repository

import androidx.room.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import com.drdisagree.teledrive.core.common.AppResult
import com.drdisagree.teledrive.data.local.database.TeleDriveDatabase
import java.io.File
import java.nio.file.Files
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TagRepositoryTest {

    @Test
    fun `creates attaches detaches and deletes file tags`() = runBlocking {
        val tempRoot = Files.createTempDirectory("arzhiva-tag-test").toFile()
        val db = Room.databaseBuilder<TeleDriveDatabase>(name = File(tempRoot, "tags.db").absolutePath)
            .setDriver(BundledSQLiteDriver())
            .setQueryCoroutineContext(Dispatchers.IO)
            .build()
        val repo = TagRepositoryImpl(db.tagDao())

        try {
            val tag = (repo.createTag("Receipts", "#F59E0B") as AppResult.Success).value
            // Case-insensitive duplicate returns existing tag
            val duplicate = (repo.createTag("receipts") as AppResult.Success).value
            assertEquals(tag.id, duplicate.id)

            assertTrue(repo.attachTag("file-1", tag.id) is AppResult.Success)
            val tagsForFile = repo.observeTagsForFile("file-1").first()
            assertEquals(listOf("Receipts"), tagsForFile.map { it.name })

            assertTrue(repo.detachTag("file-1", tag.id) is AppResult.Success)
            assertTrue(repo.observeTagsForFile("file-1").first().isEmpty())

            assertTrue(repo.deleteTag(tag.id) is AppResult.Success)
            assertTrue(repo.observeAllTags().first().isEmpty())
        } finally {
            db.close()
            tempRoot.deleteRecursively()
        }
    }
}
