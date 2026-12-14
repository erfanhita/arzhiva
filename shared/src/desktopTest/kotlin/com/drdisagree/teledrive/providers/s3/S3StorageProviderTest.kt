package com.drdisagree.teledrive.providers.s3

import com.drdisagree.teledrive.core.common.AppResult
import com.drdisagree.teledrive.domain.storage.S3CredentialsConfig
import com.drdisagree.teledrive.domain.storage.SourceCredentialResolver
import com.drdisagree.teledrive.domain.storage.StorageProviderType
import com.drdisagree.teledrive.domain.storage.StorageSource
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.server.cio.CIO
import io.ktor.server.engine.embeddedServer
import io.ktor.server.request.httpMethod
import io.ktor.server.request.path
import io.ktor.server.request.receiveChannel
import io.ktor.server.response.header
import io.ktor.server.response.respond
import io.ktor.server.response.respondBytes
import io.ktor.server.response.respondText
import io.ktor.server.routing.route
import io.ktor.server.routing.routing
import io.ktor.utils.io.toByteArray
import java.io.ByteArrayInputStream
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class S3StorageProviderTest {

    @Test
    fun `testConnection listEntries writeStream openReadStream range and delete with SigV4 header`() = runBlocking {
        val objects = ConcurrentHashMap<String, ByteArray>()
        objects["docs/hello.txt"] = "hello-s3".encodeToByteArray()
        objects["photos/nested/pic.jpg"] = byteArrayOf(1, 2, 3, 4)

        var lastAuthHeader: String? = null
        var lastRangeHeader: String? = null

        val server = embeddedServer(CIO, port = 0, host = "127.0.0.1") {
            routing {
                route("{...}") {
                    handle {
                        lastAuthHeader = call.request.headers[HttpHeaders.Authorization]
                        val reqPath = call.request.path().trimStart('/')
                        val key = reqPath.removePrefix("mybucket").trimStart('/')
                        when (call.request.httpMethod) {
                            HttpMethod.Get -> {
                                if (call.request.queryParameters["list-type"] == "2") {
                                    val prefix = call.request.queryParameters["prefix"].orEmpty()
                                    val matching = objects.keys.filter { it.startsWith(prefix) }
                                    val dirs = matching
                                        .map { it.removePrefix(prefix) }
                                        .filter { it.contains('/') }
                                        .map { "$prefix${it.substringBefore('/')}/" }
                                        .distinct()
                                    val files = matching.filter { !it.removePrefix(prefix).contains('/') }

                                    val xml = buildString {
                                        append("""<?xml version="1.0" encoding="UTF-8"?>""")
                                        append("""<ListBucketResult xmlns="http://s3.amazonaws.com/doc/2006-03-01/">""")
                                        append("<Name>mybucket</Name>")
                                        append("<Prefix>$prefix</Prefix>")
                                        files.forEach { k ->
                                            val size = objects[k]?.size ?: 0
                                            append("<Contents><Key>$k</Key><Size>$size</Size>")
                                            append("<LastModified>2026-12-01T10:00:00Z</LastModified></Contents>")
                                        }
                                        dirs.forEach { d ->
                                            append("<CommonPrefixes><Prefix>$d</Prefix></CommonPrefixes>")
                                        }
                                        append("</ListBucketResult>")
                                    }
                                    call.respondText(xml, ContentType.Application.Xml)
                                } else {
                                    val bytes = objects[key]
                                    if (bytes == null) {
                                        call.respond(HttpStatusCode.NotFound)
                                    } else {
                                        val range = call.request.headers[HttpHeaders.Range]
                                        lastRangeHeader = range
                                        val offset = range?.removePrefix("bytes=")?.substringBefore('-')?.toIntOrNull() ?: 0
                                        val slice = bytes.copyOfRange(offset.coerceAtMost(bytes.size), bytes.size)
                                        call.respondBytes(slice, ContentType.Application.OctetStream)
                                    }
                                }
                            }

                            HttpMethod.Put -> {
                                val bytes = call.receiveChannel().toByteArray()
                                objects[key] = bytes
                                call.response.header("ETag", "\"etag-1\"")
                                call.respond(HttpStatusCode.OK)
                            }

                            HttpMethod.Delete -> {
                                objects.remove(key)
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
            val cfg = S3CredentialsConfig(
                endpointUrl = "http://127.0.0.1:$port",
                region = "auto",
                bucket = "mybucket",
                accessKey = "AKIA_TEST",
                secretKey = "SECRET_TEST_KEY",
                pathStyle = true
            )
            val json = Json.encodeToString(S3CredentialsConfig.serializer(), cfg)
            val resolver = object : SourceCredentialResolver {
                override suspend fun getDecryptedSecret(source: StorageSource): String = json
            }
            val provider = S3StorageProvider(resolver)
            val source = StorageSource(
                id = "s3:test",
                type = StorageProviderType.S3,
                displayName = "Test S3"
            )

            assertTrue(provider.testConnection(source) is AppResult.Success)
            assertTrue(lastAuthHeader?.startsWith("AWS4-HMAC-SHA256 ") == true)

            val rootEntries = (provider.listEntries(source, "") as AppResult.Success).value
            assertEquals(listOf("docs", "photos"), rootEntries.filter { it.isDirectory }.map { it.name })

            val docsEntries = (provider.listEntries(source, "docs/") as AppResult.Success).value
            assertEquals(1, docsEntries.size)
            assertEquals("hello.txt", docsEntries[0].name)

            val payload = "0123456789ABCDEF".encodeToByteArray()
            val uploaded = (provider.writeStream(
                source = source,
                parentPath = "uploads",
                name = "blob.bin",
                mimeType = "application/octet-stream",
                sizeBytes = payload.size.toLong(),
                input = ByteArrayInputStream(payload)
            ) {} as AppResult.Success).value
            assertArrayEquals(payload, objects["uploads/blob.bin"])

            val fullRead = (provider.openReadStream(source, uploaded, 0L) as AppResult.Success).value.use {
                it.readBytes()
            }
            assertArrayEquals(payload, fullRead)

            val offsetRead = (provider.openReadStream(source, uploaded, 6L) as AppResult.Success).value.use {
                it.readBytes()
            }
            assertEquals("bytes=6-", lastRangeHeader)
            assertArrayEquals("6789ABCDEF".encodeToByteArray(), offsetRead)

            assertTrue(provider.deleteEntry(source, "uploads/blob.bin") is AppResult.Success)
            assertTrue(!objects.containsKey("uploads/blob.bin"))
        } finally {
            server.stop(100, 300)
        }
    }
}
