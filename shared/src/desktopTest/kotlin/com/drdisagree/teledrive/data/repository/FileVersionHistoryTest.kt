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
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FileVersionHistoryTest {

    @Test
    fun `records incrementing versions verifies sha256 and prunes retention`() = runBlocking {
        val tempRoot = Files.createTempDirectory("arzhiva-ver-test").toFile()
        val db = Room.databaseBuilder<TeleDriveDatabase>(name = File(tempRoot, "versions.db").absolutePath)
            .setDriver(BundledSQLiteDriver())
            .setQueryCoroutineContext(Dispatchers.IO)
            .build()
        val repo = FileVersionRepositoryImpl(db.fileVersionDao())

        try {
            val v1 = (repo.recordVersion("file-a", "local:device", "/a.txt", 100L, "HASH1", "DAILY") as AppResult.Success).value
            val v2 = (repo.recordVersion("file-a", "local:device", "/a.txt", 200L, "HASH2", "DAILY") as AppResult.Success).value
            val v3 = (repo.recordVersion("file-a", "local:device", "/a.txt", 300L, "HASH3", "MANUAL") as AppResult.Success).value

            assertEquals(1, v1.versionNumber)
            assertEquals(2, v2.versionNumber)
            assertEquals(3, v3.versionNumber)

            assertTrue(repo.verifyVersionIntegrity(v2.versionId, "hash2"))
            assertFalse(repo.verifyVersionIntegrity(v2.versionId, "wrong"))

            val pruned = (repo.pruneRetention("file-a", keepCount = 2) as AppResult.Success).value
            assertEquals(1, pruned)

            val remaining = repo.observeVersions("file-a").first()
            assertEquals(listOf(3, 2), remaining.map { it.versionNumber })

            assertTrue(repo.deleteVersion(v2.versionId) is AppResult.Success)
            assertEquals(listOf(3), repo.getVersions("file-a").map { it.versionNumber })
        } finally {
            db.close()
            tempRoot.deleteRecursively()
        }
    }
}
