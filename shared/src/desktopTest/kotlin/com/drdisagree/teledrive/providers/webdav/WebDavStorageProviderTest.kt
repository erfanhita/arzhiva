package com.drdisagree.teledrive.providers.webdav

import com.drdisagree.teledrive.core.common.AppResult
import com.drdisagree.teledrive.domain.storage.SourceCredentialResolver
import com.drdisagree.teledrive.domain.storage.StorageProviderType
import com.drdisagree.teledrive.domain.storage.StorageSource
import com.drdisagree.teledrive.domain.storage.WebDavCredentialsConfig
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.server.cio.CIO
import io.ktor.server.engine.embeddedServer
import io.ktor.server.request.httpMethod
import io.ktor.server.request.path
import io.ktor.server.request.receiveChannel
import io.ktor.server.response.respond
import io.ktor.server.response.respondBytes
import io.ktor.server.response.respondText
import io.ktor.server.routing.route
import io.ktor.server.routing.routing
import io.ktor.utils.io.toByteArray
import java.io.ByteArrayInputStream
import java.net.URI
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WebDavStorageProviderTest {

    @Test
    fun `supports PROPFIND MKCOL PUT GET MOVE DELETE with Basic Auth`() = runBlocking {
        val dirs = ConcurrentHashMap.newKeySet<String>().apply { add("") }
        val files = ConcurrentHashMap<String, ByteArray>()
        var sawBasicAuth = false

        val server = embeddedServer(CIO, port = 0, host = "127.0.0.1") {
            routing {
                route("{...}") {
                    handle {
                        if (call.request.headers[HttpHeaders.Authorization]?.startsWith("Basic ") == true) {
                            sawBasicAuth = true
                        }
                        val rawPath = call.request.path().removePrefix("/dav").trim('/')
                        when (call.request.httpMethod.value.uppercase()) {
                            "PROPFIND" -> {
                                val childDirs = dirs.filter {
                                    it.isNotEmpty() && (if (rawPath.isEmpty()) !it.contains('/') else it.startsWith("$rawPath/") && !it.removePrefix("$rawPath/").contains('/'))
                                }
                                val childFiles = files.keys.filter {
                                    if (rawPath.isEmpty()) !it.contains('/') else it.startsWith("$rawPath/") && !it.removePrefix("$rawPath/").contains('/')
                                }
                                val xml = buildString {
                                    append("""<?xml version="1.0" encoding="utf-8"?>""")
                                    append("""<D:multistatus xmlns:D="DAV:">""")
                                    val selfHref = if (rawPath.isEmpty()) "/dav/" else "/dav/$rawPath/"
                                    append("<D:response><D:href>$selfHref</D:href><D:propstat><D:prop><D:resourcetype><D:collection/></D:resourcetype></D:prop><D:status>HTTP/1.1 200 OK</D:status></D:propstat></D:response>")
                                    childDirs.forEach { d ->
                                        append("<D:response><D:href>/dav/$d/</D:href><D:propstat><D:prop><D:resourcetype><D:collection/></D:resourcetype></D:prop><D:status>HTTP/1.1 200 OK</D:status></D:propstat></D:response>")
                                    }
                                    childFiles.forEach { f ->
                                        val size = files[f]?.size ?: 0
                                        append("<D:response><D:href>/dav/$f</D:href><D:propstat><D:prop><D:resourcetype/><D:getcontentlength>$size</D:getcontentlength><D:getcontenttype>text/plain</D:getcontenttype></D:prop><D:status>HTTP/1.1 200 OK</D:status></D:propstat></D:response>")
                                    }
                                    append("</D:multistatus>")
                                }
                                call.respondText(xml, ContentType.Application.Xml, HttpStatusCode.fromValue(207))
                            }

                            "MKCOL" -> {
                                dirs.add(rawPath)
                                call.respond(HttpStatusCode.Created)
                            }

                            "PUT" -> {
                                files[rawPath] = call.receiveChannel().toByteArray()
                                call.respond(HttpStatusCode.Created)
                            }

                            "GET" -> {
                                val data = files[rawPath]
                                if (data == null) call.respond(HttpStatusCode.NotFound)
                                else call.respondBytes(data, ContentType.Application.OctetStream)
                            }

                            "MOVE" -> {
                                val destHeader = call.request.headers["Destination"].orEmpty()
                                val destRel = URI(destHeader).path.removePrefix("/dav").trim('/')
                                val existing = files.remove(rawPath)
                                if (existing != null) {
                                    files[destRel] = existing
                                    call.respond(HttpStatusCode.Created)
                                } else {
                                    call.respond(HttpStatusCode.NotFound)
                                }
                            }

                            "DELETE" -> {
                                dirs.remove(rawPath)
                                files.remove(rawPath)
                                call.respond(HttpStatusCode.NoContent)
                            }

                            else -> call.respond(HttpStatusCode.MethodNotAllowed)
                        }
                    }
                }
            }
        }.start(wait = false)

        try {
            val port = server.engine.resolvedConnectors().first().port
            val cfg = WebDavCredentialsConfig(
                baseUrl = "http://127.0.0.1:$port/dav",
                username = "alice",
                password = "secret"
            )
            val json = Json.encodeToString(WebDavCredentialsConfig.serializer(), cfg)
            val resolver = object : SourceCredentialResolver {
                override suspend fun getDecryptedSecret(source: StorageSource): String = json
            }
            val provider = WebDavStorageProvider(resolver)
            val source = StorageSource(
                id = "webdav:test",
                type = StorageProviderType.WEBDAV,
                displayName = "Test WebDAV"
            )

            assertTrue(provider.testConnection(source) is AppResult.Success)
            assertTrue(sawBasicAuth)

            val folder = (provider.createFolder(source, "", "notes") as AppResult.Success).value
            assertEquals("notes", folder.name)
            assertTrue("notes" in dirs)

            val bytes = "hello-webdav-world".encodeToByteArray()
            val uploaded = (provider.writeStream(
                source = source,
                parentPath = "notes",
                name = "todo.txt",
                mimeType = "text/plain",
                sizeBytes = bytes.size.toLong(),
                input = ByteArrayInputStream(bytes)
            ) {} as AppResult.Success).value

            val listed = (provider.listEntries(source, "notes") as AppResult.Success).value
            assertEquals(1, listed.size)
            assertEquals("todo.txt", listed[0].name)

            val readBack = (provider.openReadStream(source, uploaded, 0L) as AppResult.Success).value.use {
                it.readBytes()
            }
            assertArrayEquals(bytes, readBack)

            val moved = (provider.renameEntry(source, "notes/todo.txt", "done.txt") as AppResult.Success).value
            assertEquals("done.txt", moved.name)
            assertTrue(files.containsKey("notes/done.txt"))
            assertTrue(!files.containsKey("notes/todo.txt"))

            assertTrue(provider.deleteEntry(source, "notes/done.txt") is AppResult.Success)
            assertTrue(!files.containsKey("notes/done.txt"))
        } finally {
            server.stop(100, 300)
        }
    }
}
