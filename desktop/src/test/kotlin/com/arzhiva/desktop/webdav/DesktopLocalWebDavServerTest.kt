package com.arzhiva.desktop.webdav

import com.arzhiva.core.crypto.CredentialCipher
import com.arzhiva.core.files.AppStoragePaths
import com.arzhiva.core.localsend.LanInterfaceAddress
import com.arzhiva.core.localsend.LocalLanNetworkBinding
import com.arzhiva.core.telegram.TelegramCredentials
import com.arzhiva.core.webdav.SharedLocalWebDavServer
import com.arzhiva.data.local.database.TeleDriveDatabase
import com.arzhiva.data.local.dao.FileDao
import com.arzhiva.data.local.dao.FolderDao
import com.arzhiva.data.local.entity.FileEntity
import com.arzhiva.data.local.entity.FolderEntity
import com.arzhiva.data.repository.EncryptedSourceCredentialStore
import com.arzhiva.data.repository.StorageSourceRepositoryImpl
import com.arzhiva.domain.model.BackupState
import com.arzhiva.domain.model.FileCategory
import com.arzhiva.domain.model.UserPreferences
import com.arzhiva.domain.repository.SettingsRepository
import com.arzhiva.domain.storage.StorageProviderRegistry
import com.arzhiva.providers.local.JvmLocalFileSystemBridge
import com.arzhiva.providers.local.LocalStorageProvider
import androidx.room.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import java.io.File
import java.lang.reflect.Proxy
import java.net.HttpURLConnection
import java.net.Socket
import java.net.URI
import java.nio.file.Files
import kotlin.io.path.createTempFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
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

        val server = SharedLocalWebDavServer(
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

    @Test
    fun `multi-source mode exposes connected local source and supports MKCOL PUT GET DELETE`() = runBlocking {
        val tempRoot = Files.createTempDirectory("arzhiva-dav-multi").toFile()
        val db = Room.databaseBuilder<TeleDriveDatabase>(name = File(tempRoot, "dav.db").absolutePath)
            .setDriver(BundledSQLiteDriver())
            .setQueryCoroutineContext(Dispatchers.IO)
            .build()
        val externalRoot = File(tempRoot, "external").apply { mkdirs() }
        val storagePaths = object : AppStoragePaths {
            override val filesDir = File(tempRoot, "files").apply { mkdirs() }
            override val cacheDir = File(tempRoot, "cache").apply { mkdirs() }
            override val externalCacheDir: File? = null
            override val externalStorageRoot = externalRoot
        }
        val cipher = object : CredentialCipher {
            override fun encrypt(plaintext: ByteArray) = plaintext
            override fun decrypt(ciphertext: ByteArray) = ciphertext
        }
        val registry = StorageProviderRegistry(listOf(LocalStorageProvider(JvmLocalFileSystemBridge(storagePaths))))
        val sourceRepo = StorageSourceRepositoryImpl(
            sourceDao = db.storageSourceDao(),
            contentLocationDao = db.contentLocationDao(),
            ftsDao = db.unifiedSearchFtsDao(),
            providerRegistry = registry,
            credentialStore = EncryptedSourceCredentialStore(cipher, storagePaths),
            storagePaths = storagePaths
        )
        sourceRepo.ensureLocalSource()

        val server = SharedLocalWebDavServer(
            fileDao = fakeFileDao(emptyList()),
            folderDao = fakeFolderDao(emptyList()),
            settingsRepository = FakeSettingsRepository(UserPreferences()),
            storageSourceRepository = sourceRepo,
            providerRegistry = registry
        )
        assertTrue(server.start(port = 18552))
        val baseUrl = server.state.value.endpointUrl!!
        val basePath = URI(baseUrl).rawPath

        try {
            val sourcesProp = Socket("127.0.0.1", 18552).use { sock ->
                val out = sock.getOutputStream()
                out.write("PROPFIND ${basePath}sources/ HTTP/1.1\r\nHost: 127.0.0.1:18552\r\nDepth: 1\r\nConnection: close\r\n\r\n".toByteArray())
                out.flush()
                sock.getInputStream().bufferedReader().readText()
            }
            assertTrue(sourcesProp.contains("207"))
            assertTrue(sourcesProp.contains("This Device"))

            val mkcol = Socket("127.0.0.1", 18552).use { sock ->
                val out = sock.getOutputStream()
                out.write("MKCOL ${basePath}sources/local%3Adevice/davfolder HTTP/1.1\r\nHost: 127.0.0.1:18552\r\nConnection: close\r\n\r\n".toByteArray())
                out.flush()
                sock.getInputStream().bufferedReader().readText()
            }
            assertTrue(mkcol.startsWith("HTTP/1.1 201"))
            assertTrue(File(externalRoot, "davfolder").isDirectory)

            val put = URI("${baseUrl}sources/local%3Adevice/davfolder/note.txt").toURL().openConnection() as HttpURLConnection
            put.requestMethod = "PUT"
            put.doOutput = true
            put.outputStream.use { it.write("webdav-rw-ok".toByteArray()) }
            assertEquals(201, put.responseCode)

            val get = URI("${baseUrl}sources/local%3Adevice/davfolder/note.txt").toURL().openConnection() as HttpURLConnection
            get.requestMethod = "GET"
            assertEquals(200, get.responseCode)
            assertEquals("webdav-rw-ok", get.inputStream.bufferedReader().readText())

            val del = URI("${baseUrl}sources/local%3Adevice/davfolder/note.txt").toURL().openConnection() as HttpURLConnection
            del.requestMethod = "DELETE"
            assertEquals(204, del.responseCode)
            assertFalse(File(externalRoot, "davfolder/note.txt").exists())
        } finally {
            server.stop()
            db.close()
            tempRoot.deleteRecursively()
        }
    }

    @Test
    fun `serves partial byte ranges, supports MOVE rename, and publishes tokenized LAN URLs`() = runBlocking {
        val tempRoot = Files.createTempDirectory("arzhiva-dav-lan").toFile()
        val db = Room.databaseBuilder<TeleDriveDatabase>(name = File(tempRoot, "dav-lan.db").absolutePath)
            .setDriver(BundledSQLiteDriver())
            .setQueryCoroutineContext(Dispatchers.IO)
            .build()
        val externalRoot = File(tempRoot, "external").apply { mkdirs() }
        val sampleFile = File(externalRoot, "video.bin").apply { writeText("0123456789abcdef") }
        val storagePaths = object : AppStoragePaths {
            override val filesDir = File(tempRoot, "files").apply { mkdirs() }
            override val cacheDir = File(tempRoot, "cache").apply { mkdirs() }
            override val externalCacheDir: File? = null
            override val externalStorageRoot = externalRoot
        }
        val cipher = object : CredentialCipher {
            override fun encrypt(plaintext: ByteArray) = plaintext
            override fun decrypt(ciphertext: ByteArray) = ciphertext
        }
        val registry = StorageProviderRegistry(listOf(LocalStorageProvider(JvmLocalFileSystemBridge(storagePaths))))
        val sourceRepo = StorageSourceRepositoryImpl(
            sourceDao = db.storageSourceDao(),
            contentLocationDao = db.contentLocationDao(),
            ftsDao = db.unifiedSearchFtsDao(),
            providerRegistry = registry,
            credentialStore = EncryptedSourceCredentialStore(cipher, storagePaths),
            storagePaths = storagePaths
        )
        sourceRepo.ensureLocalSource()

        val fakeLan = object : LocalLanNetworkBinding {
            override fun lanAddresses() = listOf(
                LanInterfaceAddress("wlan0", "192.168.50.10", "192.168.50.255", 24, "192.168.50.1")
            )
            override fun isVpnActive() = false
        }
        val server = SharedLocalWebDavServer(
            fileDao = fakeFileDao(emptyList()),
            folderDao = fakeFolderDao(emptyList()),
            settingsRepository = FakeSettingsRepository(UserPreferences()),
            storageSourceRepository = sourceRepo,
            providerRegistry = registry,
            lanBinding = fakeLan
        )
        assertTrue(server.start(port = 18553, allowLan = true))
        val baseUrl = server.state.value.endpointUrl!!
        val basePath = URI(baseUrl).rawPath
        try {
            assertTrue(server.state.value.lanAccessEnabled)
            assertEquals(listOf("http://192.168.50.10:18553$basePath"), server.state.value.lanUrls)

            val rangeConn = URI("${baseUrl}sources/local%3Adevice/video.bin").toURL().openConnection() as HttpURLConnection
            rangeConn.requestMethod = "GET"
            rangeConn.setRequestProperty("Range", "bytes=4-9")
            assertEquals(206, rangeConn.responseCode)
            assertEquals("456789", rangeConn.inputStream.bufferedReader().readText())

            val moveResp = Socket("127.0.0.1", 18553).use { sock ->
                val out = sock.getOutputStream()
                out.write(
                    ("MOVE ${basePath}sources/local%3Adevice/video.bin HTTP/1.1\r\n" +
                        "Host: 127.0.0.1:18553\r\n" +
                        "Destination: ${baseUrl}sources/local%3Adevice/clip.bin\r\n" +
                        "Connection: close\r\n\r\n").toByteArray()
                )
                out.flush()
                sock.getInputStream().bufferedReader().readText()
            }
            assertTrue("Expected 204 for MOVE, got:\n$moveResp", moveResp.startsWith("HTTP/1.1 204"))
            assertFalse(sampleFile.exists())
            assertTrue(File(externalRoot, "clip.bin").isFile)

            // Mobile/desktop browser GET on root, /sources/, and /sources/local:device/ renders 200 HTML explorer.
            val rootGet = URI(baseUrl).toURL().openConnection() as HttpURLConnection
            rootGet.requestMethod = "GET"
            assertEquals(200, rootGet.responseCode)
            val rootHtml = rootGet.inputStream.bufferedReader().readText()
            assertTrue(rootHtml.contains("ARZHIVA WEBDAV"))
            assertTrue(rootHtml.contains("Connected Drives &amp; This Device"))

            val srcRootGet = URI("${baseUrl}sources/").toURL().openConnection() as HttpURLConnection
            srcRootGet.requestMethod = "GET"
            assertEquals(200, srcRootGet.responseCode)
            assertTrue(srcRootGet.inputStream.bufferedReader().readText().contains("This Device"))

            val deviceDirGet = URI("${baseUrl}sources/local%3Adevice/").toURL().openConnection() as HttpURLConnection
            deviceDirGet.requestMethod = "GET"
            assertEquals(200, deviceDirGet.responseCode)
            assertTrue(deviceDirGet.inputStream.bufferedReader().readText().contains("clip.bin"))

            server.setLanAccessEnabled(false)
            assertFalse(server.state.value.lanAccessEnabled)
            assertTrue(server.state.value.lanUrls.isEmpty())
        } finally {
            server.stop()
            db.close()
            tempRoot.deleteRecursively()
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
