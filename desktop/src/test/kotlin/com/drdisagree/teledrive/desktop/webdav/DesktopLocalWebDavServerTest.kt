package com.drdisagree.teledrive.desktop.webdav

import com.drdisagree.teledrive.core.telegram.TelegramCredentials
import com.drdisagree.teledrive.data.local.dao.FileDao
import com.drdisagree.teledrive.data.local.dao.FolderDao
import com.drdisagree.teledrive.data.local.entity.FileEntity
import com.drdisagree.teledrive.data.local.entity.FolderEntity
import com.drdisagree.teledrive.domain.model.BackupState
import com.drdisagree.teledrive.domain.model.FileCategory
import com.drdisagree.teledrive.domain.model.UserPreferences
import com.drdisagree.teledrive.domain.repository.SettingsRepository
import java.lang.reflect.Proxy
import java.net.HttpURLConnection
import java.net.Socket
import java.net.URI
import kotlin.io.path.createTempFile
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DesktopLocalWebDavServerTest {

    @Test
    fun `binds strictly on localhost, enforces token, serves PROPFIND and GET, rejects PUT`() {
        val temp = createTempFile("arzhiva-dav", ".txt").toFile().apply {
            writeText("hello arzhiva vault")
            deleteOnExit()
        }
        val folder = FolderEntity(
            id = "f1",
            chatId = 100L,
            parentId = null,
            name = "Docs",
            createdAt = 1000L,
            modifiedAt = 2000L
        )
        val file = FileEntity(
            id = "file-1",
            folderId = null,
            name = "readme.txt",
            sizeBytes = temp.length(),
            mimeType = "text/plain",
            category = FileCategory.DOCUMENT,
            localPath = temp.absolutePath,
            contentHash = "abc",
            chatId = 100L,
            messageId = 1L,
            remoteFileId = "r1",
            remoteUniqueId = "u1",
            backupState = BackupState.BACKED_UP,
            createdAt = 1000L,
            modifiedAt = 2000L,
            addedAt = 1000L
        )

        val server = DesktopLocalWebDavServer(
            fileDao = fakeFileDao(listOf(file)),
            folderDao = fakeFolderDao(listOf(folder)),
            settingsRepository = FakeSettingsRepository(UserPreferences(storageChatId = 100L))
        )

        val started = server.start(port = 18551)
        assertTrue(started)
        val url = server.state.value.endpointUrl
        assertNotNull(url)
        val nonNullUrl = url!!
        assertTrue(nonNullUrl.startsWith("http://127.0.0.1:18551/dav/"))

        try {
            val unauth = URI("http://127.0.0.1:18551/dav/wrong-token/").toURL().openConnection() as HttpURLConnection
            unauth.requestMethod = "GET"
            assertEquals(401, unauth.responseCode)

            val opts = URI(nonNullUrl).toURL().openConnection() as HttpURLConnection
            opts.requestMethod = "OPTIONS"
            assertEquals(200, opts.responseCode)
            assertEquals("1", opts.getHeaderField("DAV"))

            val path = URI(nonNullUrl).rawPath
            val propResponse = Socket("127.0.0.1", 18551).use { sock ->
                val out = sock.getOutputStream()
                out.write(
                    "PROPFIND $path HTTP/1.1\r\nHost: 127.0.0.1:18551\r\nDepth: 1\r\nConnection: close\r\n\r\n"
                        .toByteArray()
                )
                out.flush()
                sock.getInputStream().bufferedReader().readText()
            }
            assertTrue("Expected 207 status, got:\n$propResponse", propResponse.startsWith("HTTP/1.1 207"))
            assertTrue(propResponse.contains("<D:displayname>Docs</D:displayname>"))
            assertTrue(propResponse.contains("<D:displayname>readme.txt</D:displayname>"))

            val fileGet = URI("${nonNullUrl}readme.txt").toURL().openConnection() as HttpURLConnection
            fileGet.requestMethod = "GET"
            assertEquals(200, fileGet.responseCode)
            assertEquals("hello arzhiva vault", fileGet.inputStream.bufferedReader().readText())

            val put = URI("${nonNullUrl}readme.txt").toURL().openConnection() as HttpURLConnection
            put.requestMethod = "PUT"
            assertEquals(405, put.responseCode)
        } finally {
            server.stop()
            assertFalse(server.state.value.running)
        }
    }

    private fun fakeFileDao(files: List<FileEntity>): FileDao =
        Proxy.newProxyInstance(
            FileDao::class.java.classLoader,
            arrayOf(FileDao::class.java)
        ) { _, method, args ->
            when (method.name) {
                "activeFilesInFolder" -> {
                    val folderId = args?.getOrNull(0) as? String
                    val chatId = args?.getOrNull(1) as? Long
                    files.filter { it.folderId == folderId && it.chatId == chatId && it.trashedAt == null }
                }
                else -> emptyList<Any>()
            }
        } as FileDao

    private fun fakeFolderDao(folders: List<FolderEntity>): FolderDao =
        Proxy.newProxyInstance(
            FolderDao::class.java.classLoader,
            arrayOf(FolderDao::class.java)
        ) { _, method, args ->
            when (method.name) {
                "childrenOf" -> {
                    val parentId = args?.getOrNull(0) as? String
                    val chatId = args?.getOrNull(1) as? Long
                    folders.filter { it.parentId == parentId && it.chatId == chatId }
                }
                else -> emptyList<Any>()
            }
        } as FolderDao

    private class FakeSettingsRepository(prefs: UserPreferences) : SettingsRepository {
        override val preferences: Flow<UserPreferences> = MutableStateFlow(prefs)
        override suspend fun update(transform: (UserPreferences) -> UserPreferences) = Unit
        override suspend fun getTelegramCredentials(): TelegramCredentials? = null
        override suspend fun setTelegramCredentials(credentials: TelegramCredentials) = Unit
        override suspend fun hasStoredTelegramCredentials(): Boolean = false
        override suspend fun clearTelegramCredentials() = Unit
    }
}
