package com.drdisagree.teledrive.providers

import com.drdisagree.teledrive.core.files.AppStoragePaths
import com.drdisagree.teledrive.domain.storage.S3CredentialsConfig
import com.drdisagree.teledrive.domain.storage.SftpCredentialsConfig
import com.drdisagree.teledrive.domain.storage.SmbCredentialsConfig
import com.drdisagree.teledrive.domain.storage.SourceCredentialResolver
import com.drdisagree.teledrive.domain.storage.StorageProviderRegistry
import com.drdisagree.teledrive.domain.storage.StorageProviderType
import com.drdisagree.teledrive.domain.storage.StorageSource
import com.drdisagree.teledrive.domain.storage.WebDavCredentialsConfig
import com.drdisagree.teledrive.providers.local.JvmLocalFileSystemBridge
import com.drdisagree.teledrive.providers.local.LocalStorageProvider
import com.drdisagree.teledrive.providers.s3.S3StorageProvider
import com.drdisagree.teledrive.providers.sftp.SftpStorageProvider
import com.drdisagree.teledrive.providers.smb.SmbStorageProvider
import com.drdisagree.teledrive.providers.webdav.WebDavStorageProvider
import java.io.File
import java.nio.file.Files
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class SmbSftpAndRegistryTest {

    @Test
    fun `credential configs roundtrip cleanly via kotlinx serialization`() {
        val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

        val s3 = S3CredentialsConfig(
            endpointUrl = "https://example.r2.cloudflarestorage.com",
            region = "auto",
            bucket = "arzhiva",
            accessKey = "ak",
            secretKey = "sk",
            pathStyle = true,
            basePrefix = "media/"
        )
        assertEquals(s3, json.decodeFromString<S3CredentialsConfig>(json.encodeToString(S3CredentialsConfig.serializer(), s3)))

        val dav = WebDavCredentialsConfig("https://dav.example.com", "user", "pass", "/docs")
        assertEquals(dav, json.decodeFromString<WebDavCredentialsConfig>(json.encodeToString(WebDavCredentialsConfig.serializer(), dav)))

        val smb = SmbCredentialsConfig("192.168.1.5", 445, "Media", "WORKGROUP", "u", "p", "Photos")
        assertEquals(smb, json.decodeFromString<SmbCredentialsConfig>(json.encodeToString(SmbCredentialsConfig.serializer(), smb)))

        val sftp = SftpCredentialsConfig("sftp.example.com", 2222, "root", "pass", "", "/srv/files")
        assertEquals(sftp, json.decodeFromString<SftpCredentialsConfig>(json.encodeToString(SftpCredentialsConfig.serializer(), sftp)))
    }

    @Test
    fun `path normalization and StorageProviderRegistry wire storage types`() {
        val tempDir = Files.createTempDirectory("arzhiva-reg-test").toFile()
        val paths = object : AppStoragePaths {
            override val filesDir = File(tempDir, "files")
            override val cacheDir = File(tempDir, "cache")
            override val externalCacheDir: File? = null
            override val externalStorageRoot = tempDir
        }
        val bridge = JvmLocalFileSystemBridge(paths)
        val resolver = object : SourceCredentialResolver {
            override suspend fun getDecryptedSecret(source: StorageSource): String? = null
        }

        val smb = SmbStorageProvider(resolver)
        val sftp = SftpStorageProvider(resolver)
        assertEquals("folder\\sub", smb.normalizeSmbPath("/folder/sub/"))
        assertEquals("/srv/data", sftp.normalizeRemotePath("srv/data"))
        assertEquals("/", sftp.normalizeRemotePath("   "))

        val registry = StorageProviderRegistry(
            listOf(
                LocalStorageProvider(bridge),
                S3StorageProvider(resolver),
                WebDavStorageProvider(resolver),
                smb,
                sftp
            )
        )
        assertNotNull(registry.providerOf(StorageProviderType.LOCAL))
        assertNotNull(registry.providerOf(StorageProviderType.S3))
        assertNotNull(registry.providerOf(StorageProviderType.WEBDAV))
        assertNotNull(registry.providerOf(StorageProviderType.SMB))
        assertNotNull(registry.providerOf(StorageProviderType.SFTP))
        assertEquals(StorageProviderType.LOCAL, registry.activeProvider().type)
        assertEquals(5, registry.registeredProviders().size)
    }
}
