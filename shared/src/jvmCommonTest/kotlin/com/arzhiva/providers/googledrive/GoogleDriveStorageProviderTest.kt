package com.arzhiva.providers.googledrive

import com.arzhiva.core.common.AppResult
import com.arzhiva.domain.model.AppLanguage
import com.arzhiva.domain.model.DefaultAppLanguage
import com.arzhiva.domain.storage.GoogleDriveCredentialsConfig
import com.arzhiva.domain.storage.SourceCredentialResolver
import com.arzhiva.domain.storage.StorageProviderType
import com.arzhiva.domain.storage.StorageSource
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.server.cio.CIO
import io.ktor.server.engine.embeddedServer
import io.ktor.server.request.httpMethod
import io.ktor.server.request.receiveChannel
import io.ktor.server.request.receiveText
import io.ktor.server.response.header
import io.ktor.server.response.respondBytes
import io.ktor.server.response.respondText
import io.ktor.server.routing.delete
import io.ktor.server.routing.get
import io.ktor.server.routing.patch
import io.ktor.server.routing.post
import io.ktor.server.routing.put
import io.ktor.server.routing.routing
import io.ktor.utils.io.readRemaining
import java.io.ByteArrayInputStream
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.runBlocking
import kotlinx.io.readByteArray
import kotlinx.serialization.json.Json
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GoogleDriveStorageProviderTest {

    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    @Test
    fun `pkce generation and auth url enforce S256 and selected scope`() {
        val flow = GoogleDriveOAuthFlow()
        val verifier = flow.generateCodeVerifier()
        val challenge = flow.computeCodeChallenge(verifier)
        assertTrue(verifier.length >= 43)
        assertTrue(challenge.isNotBlank() && challenge != verifier)

        val driveFileUrl = flow.buildAuthorizationUrl(
            clientId = "cid-123.apps.googleusercontent.com",
            redirectUri = "com.arzhiva.app:/oauth2redirect",
            scope = GoogleDriveCredentialsConfig.DRIVE_FILE_SCOPE,
            codeChallenge = challenge,
            state = "st-1"
        )
        assertTrue(driveFileUrl.contains("code_challenge_method=S256"))
        assertTrue(driveFileUrl.contains("access_type=offline"))
        assertTrue(driveFileUrl.contains("drive.file"))

        val fullDriveUrl = flow.buildAuthorizationUrl(
            clientId = "cid-123.apps.googleusercontent.com",
            redirectUri = "http://127.0.0.1:12345/oauth/google/callback",
            scope = GoogleDriveCredentialsConfig.FULL_DRIVE_SCOPE,
            codeChallenge = challenge,
            state = "st-2"
        )
        assertTrue(fullDriveUrl.contains("auth%2Fdrive"))
        assertTrue(!fullDriveUrl.contains("drive.file"))
    }

    @Test
    fun `oauth redirect bus identifies android reverse dns and parses query params`() {
        assertTrue(GoogleDriveOAuthCallbackBus.isGoogleOAuthRedirect("com.arzhiva.app:/oauth2redirect?code=abc&state=s1"))
        assertTrue(GoogleDriveOAuthCallbackBus.isGoogleOAuthRedirect("arzhiva://oauth/google/callback?code=xyz"))
        val params = GoogleDriveOAuthCallbackBus.parseQueryParams("com.arzhiva.app:/oauth2redirect?code=abc%2B123&state=st-9")
        assertEquals("abc+123", params["code"])
        assertEquals("st-9", params["state"])
    }

    @Test
    fun `query escaping and range parsing work accurately`() {
        assertEquals("bob\\'s \\\\ folder", GoogleDriveStorageProvider.escapeDriveQuery("bob's \\ folder"))
        assertEquals(262143L, GoogleDriveStorageProvider.parseCommittedRangeEnd("bytes=0-262143"))
        assertEquals(null, GoogleDriveStorageProvider.parseCommittedRangeEnd(null))
        assertEquals(".docx", GoogleDriveStorageProvider.workspaceExportSpec("application/vnd.google-apps.document")?.extension)
        assertEquals(null, GoogleDriveStorageProvider.workspaceExportSpec("application/pdf"))
    }

    @Test
    fun `provider handles token refresh persistence, root folder creation, list, export, and resumable 308 upload`() =
        runBlocking {
            val tokenRefreshCount = AtomicInteger(0)
            val createdRoot = AtomicBoolean(false)
            val uploadedBytes = java.io.ByteArrayOutputStream()
            val committedPartialOnce = AtomicBoolean(false)
            val uploadedTotal = AtomicLong(0L)
            val chunkSize = 256 * 1024
            val testPayload = ByteArray(chunkSize + 40_000) { (it % 97).toByte() }
            var currentPort = 0

            val mockServer = embeddedServer(CIO, port = 0, host = "127.0.0.1") {
                routing {
                    post("/token") {
                        tokenRefreshCount.incrementAndGet()
                        call.respondText(
                            """{"access_token":"fresh-token","expires_in":3600,"scope":"https://www.googleapis.com/auth/drive.file"}""",
                            ContentType.Application.Json
                        )
                    }
                    get("/drive/v3/about") {
                        val auth = call.request.headers[HttpHeaders.Authorization]
                        if (auth != "Bearer fresh-token") {
                            call.respondText("""{"error":{"message":"invalid token"}}""", ContentType.Application.Json, HttpStatusCode.Unauthorized)
                            return@get
                        }
                        call.respondText(
                            """{"user":{"emailAddress":"user@example.com"},"storageQuota":{"limit":"16106127360","usage":"1073741824"}}""",
                            ContentType.Application.Json
                        )
                    }
                    get("/drive/v3/files") {
                        val q = call.request.queryParameters["q"].orEmpty()
                        if (q.contains("name = 'ARZHIVA'")) {
                            val listJson = if (createdRoot.get()) {
                                """{"files":[{"id":"root-arzhiva","name":"ARZHIVA","mimeType":"application/vnd.google-apps.folder"}]}"""
                            } else {
                                """{"files":[]}"""
                            }
                            call.respondText(listJson, ContentType.Application.Json)
                            return@get
                        }
                        if (q.contains("name = 'big.bin'")) {
                            call.respondText("""{"files":[]}""", ContentType.Application.Json)
                            return@get
                        }
                        if (q.contains("'root-arzhiva' in parents")) {
                            call.respondText(
                                """{"files":[
                                    {"id":"doc-1","name":"Notes","mimeType":"application/vnd.google-apps.document","modifiedTime":"2026-12-01T10:00:00Z"},
                                    {"id":"file-1","name":"photo.jpg","mimeType":"image/jpeg","size":"1234","sha256Checksum":"abc123","modifiedTime":"2026-12-01T10:00:00Z"},
                                    {"id":"skip-1","name":"My Form","mimeType":"application/vnd.google-apps.form"}
                                ]}""",
                                ContentType.Application.Json
                            )
                            return@get
                        }
                        call.respondText("""{"files":[]}""", ContentType.Application.Json)
                    }
                    post("/drive/v3/files") {
                        val body = call.receiveText()
                        if (body.contains("\"ARZHIVA\"")) {
                            createdRoot.set(true)
                            call.respondText(
                                """{"id":"root-arzhiva","name":"ARZHIVA","mimeType":"application/vnd.google-apps.folder"}""",
                                ContentType.Application.Json,
                                HttpStatusCode.OK
                            )
                        } else {
                            call.respondText(
                                """{"id":"new-folder","name":"Sub","mimeType":"application/vnd.google-apps.folder"}""",
                                ContentType.Application.Json
                            )
                        }
                    }
                    get("/drive/v3/files/doc-1/export") {
                        call.respondBytes("exported-docx-bytes".encodeToByteArray(), ContentType.Application.OctetStream)
                    }
                    post("/upload/drive/v3/files") {
                        call.response.header(HttpHeaders.Location, "http://127.0.0.1:$currentPort/upload-session/1")
                        call.respondText("", status = HttpStatusCode.OK)
                    }
                    put("/upload-session/1") {
                        val contentRange = call.request.headers[HttpHeaders.ContentRange].orEmpty()
                        val bytes = call.receiveChannel().readRemaining().readByteArray()
                        val totalPart = contentRange.substringAfterLast('/')
                        if (!committedPartialOnce.getAndSet(true)) {
                            // Simulate Google accepting only the first 256 KiB - 1024 bytes via 308 Range
                            val partial = 256 * 1024 - 1024
                            uploadedBytes.write(bytes, 0, partial)
                            uploadedTotal.set(partial.toLong())
                            call.response.header(HttpHeaders.Range, "bytes=0-${partial - 1}")
                            call.respondText("", status = HttpStatusCode.fromValue(308))
                            return@put
                        }
                        uploadedBytes.write(bytes)
                        uploadedTotal.addAndGet(bytes.size.toLong())
                        if (totalPart != "*" && uploadedTotal.get() >= totalPart.toLong()) {
                            call.respondText(
                                """{"id":"uploaded-1","name":"big.bin","mimeType":"application/octet-stream","size":"${uploadedTotal.get()}"}""",
                                ContentType.Application.Json,
                                HttpStatusCode.OK
                            )
                        } else {
                            call.response.header(HttpHeaders.Range, "bytes=0-${uploadedTotal.get() - 1}")
                            call.respondText("", status = HttpStatusCode.fromValue(308))
                        }
                    }
                    patch("/drive/v3/files/{id}") {
                        val id = call.parameters["id"].orEmpty()
                        call.respondText(
                            """{"id":"$id","name":"renamed.jpg","mimeType":"image/jpeg","size":"1234"}""",
                            ContentType.Application.Json
                        )
                    }
                    delete("/drive/v3/files/{id}") {
                        call.respondText("", status = HttpStatusCode.NoContent)
                    }
                }
            }.start(wait = false)

            try {
                currentPort = mockServer.engine.resolvedConnectors().first().port
                val base = "http://127.0.0.1:$currentPort"
                val store = InMemoryCredentialResolver()
                val source = StorageSource(
                    id = "google_drive:test1",
                    type = StorageProviderType.GOOGLE_DRIVE,
                    displayName = "Google Drive",
                    endpoint = "$base/drive/v3",
                    credentialsKey = "gd_test",
                    isEnabled = true,
                    createdAt = 1L
                )
                val initialCfg = GoogleDriveCredentialsConfig(
                    clientId = "cid",
                    accessToken = "expired-token",
                    refreshToken = "refresh-1",
                    expiresAtEpochSec = 100L
                )
                store.saveDecryptedSecret(source, json.encodeToString(GoogleDriveCredentialsConfig.serializer(), initialCfg))

                val oauthFlow = GoogleDriveOAuthFlow(
                    tokenEndpoint = "$base/token",
                    driveApiBaseUrl = "$base/drive/v3",
                    nowEpochSec = { 200L }
                )
                val provider = GoogleDriveStorageProvider(
                    credentialResolver = store,
                    oauthFlow = oauthFlow,
                    driveApiBaseUrl = "$base/drive/v3",
                    uploadApiBaseUrl = "$base/upload/drive/v3",
                    uploadChunkSizeBytes = chunkSize,
                    nowEpochSec = { 200L }
                )

                // 1. Test connection refreshes expired token, persists it, and creates ARZHIVA root folder
                val testRes = provider.testConnection(source)
                assertTrue("testConnection failed: $testRes", testRes is AppResult.Success)
                assertEquals(1, tokenRefreshCount.get())
                val persistedRaw = store.getDecryptedSecret(source)
                assertNotNull(persistedRaw)
                val persisted = json.decodeFromString(GoogleDriveCredentialsConfig.serializer(), persistedRaw!!)
                assertEquals("fresh-token", persisted.accessToken)
                assertEquals("refresh-1", persisted.refreshToken) // Preserved even when omitted by Google!
                assertEquals("root-arzhiva", persisted.rootFolderId)

                // 2. Storage quota works
                val space = provider.freeAndTotalBytes(source)
                assertEquals((16106127360L - 1073741824L) to 16106127360L, space)

                // 3. Listing maps Docs -> .docx, keeps regular file, skips unexportable Google Form
                val entriesRes = provider.listEntries(source, "")
                assertTrue(entriesRes is AppResult.Success)
                val entries = (entriesRes as AppResult.Success).value
                assertEquals(2, entries.size)
                val docEntry = entries.first { it.remoteObjectId == "doc-1" }
                assertEquals("Notes.docx", docEntry.name)

                // 4. Native Google Doc exports via /export endpoint
                val exportRes = provider.openReadStream(source, docEntry, 0L)
                assertTrue(exportRes is AppResult.Success)
                val exportedText = (exportRes as AppResult.Success).value.use { it.readBytes().decodeToString() }
                assertEquals("exported-docx-bytes", exportedText)

                // 5. Resumable upload handles 308 partial commit & completes byte-identically
                val progressValues = mutableListOf<Long>()
                val uploadRes = provider.writeStream(
                    source = source,
                    parentPath = "",
                    name = "big.bin",
                    mimeType = "application/octet-stream",
                    sizeBytes = testPayload.size.toLong(),
                    input = ByteArrayInputStream(testPayload),
                    onProgress = { progressValues += it }
                )
                assertTrue("upload failed: $uploadRes", uploadRes is AppResult.Success)
                assertArrayEquals(testPayload, uploadedBytes.toByteArray())
                assertEquals(testPayload.size.toLong(), progressValues.last())
            } finally {
                mockServer.stop(100L, 500L)
            }
        }

    @Test
    fun `default app language resolves correctly for store vs direct builds`() {
        assertEquals(AppLanguage.PERSIAN, DefaultAppLanguage(AppLanguage.PERSIAN).language)
        assertEquals(AppLanguage.ENGLISH, DefaultAppLanguage(AppLanguage.ENGLISH).language)
        assertTrue(AppLanguage.PERSIAN.isRtl)
        assertTrue(!AppLanguage.ENGLISH.isRtl)
        assertEquals(AppLanguage.PERSIAN, AppLanguage.fromCode("fa"))
    }

    private class InMemoryCredentialResolver : SourceCredentialResolver {
        private val map = ConcurrentHashMap<String, String>()
        override suspend fun getDecryptedSecret(source: StorageSource): String? =
            source.credentialsKey?.let { map[it] }

        override suspend fun saveDecryptedSecret(source: StorageSource, rawJson: String) {
            source.credentialsKey?.let { map[it] = rawJson }
        }
    }
}
