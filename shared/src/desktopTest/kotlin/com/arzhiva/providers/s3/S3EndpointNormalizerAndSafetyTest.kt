package com.arzhiva.providers.s3

import com.arzhiva.core.common.AppResult
import com.arzhiva.domain.storage.S3CredentialsConfig
import com.arzhiva.domain.storage.S3EndpointNormalizer
import com.arzhiva.domain.storage.SourceCredentialResolver
import com.arzhiva.domain.storage.StorageProviderType
import com.arzhiva.domain.storage.StorageSource
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class S3EndpointNormalizerAndSafetyTest {

    @Test
    fun addsHttpsSchemeAndDetectsArvanRegionWhenSchemeOmitted() {
        val normalized = S3EndpointNormalizer.normalize(
            rawEndpoint = "s3.ir-central1.arvanstorage.ir",
            rawBucket = "rabocafe",
            rawRegion = "",
            rawPrefix = ""
        )
        assertEquals("https://s3.ir-central1.arvanstorage.ir", normalized.endpointUrl)
        assertEquals("rabocafe", normalized.bucket)
        assertEquals("ir-central1", normalized.region)
        assertEquals("", normalized.basePrefix)
    }

    @Test
    fun extractsBucketAndRegionFromFullArvanVirtualHostedUrl() {
        val normalized = S3EndpointNormalizer.normalize(
            rawEndpoint = "https://rabocafe.s3.ir-central1.arvanstorage.ir/",
            rawBucket = "",
            rawRegion = "us-east-1",
            rawPrefix = "https://rabocafe.s3.ir-central1.arvanstorage.ir"
        )
        assertEquals("https://s3.ir-central1.arvanstorage.ir", normalized.endpointUrl)
        assertEquals("rabocafe", normalized.bucket)
        assertEquals("ir-central1", normalized.region)
        assertEquals("", normalized.basePrefix)
    }

    @Test
    fun extractsBucketFromPathStyleEndpointUrl() {
        val normalized = S3EndpointNormalizer.normalize(
            rawEndpoint = "s3.ir-thr-at1.arvanstorage.ir/my-media",
            rawBucket = "",
            rawRegion = "",
            rawPrefix = "/photos/2026/"
        )
        assertEquals("https://s3.ir-thr-at1.arvanstorage.ir", normalized.endpointUrl)
        assertEquals("my-media", normalized.bucket)
        assertEquals("ir-thr-at1", normalized.region)
        assertEquals("photos/2026", normalized.basePrefix)
    }

    @Test
    fun testConnectionReturnsFailureInsteadOfCrashingOnUnreachableHost() = runBlocking {
        val cfg = S3CredentialsConfig(
            endpointUrl = "nonexistent.invalid.arzhiva.test",
            region = "ir-central1",
            bucket = "rabocafe",
            accessKey = "AKIA_TEST",
            secretKey = "SECRET_TEST",
            pathStyle = true,
            basePrefix = "https://rabocafe.s3.ir-central1.arvanstorage.ir"
        )
        val encoded = Json.encodeToString(S3CredentialsConfig.serializer(), cfg)
        val provider = S3StorageProvider(
            credentialResolver = object : SourceCredentialResolver {
                override suspend fun getDecryptedSecret(source: StorageSource): String = encoded
            }
        )
        val source = StorageSource(
            id = "s3:test",
            type = StorageProviderType.S3,
            displayName = "ArvanCloud (rabocafe)",
            endpoint = cfg.endpointUrl,
            credentialsKey = "s3:test",
            createdAt = 1L
        )
        val result = provider.testConnection(source)
        assertTrue("Expected AppResult.Failure instead of uncaught exception", result is AppResult.Failure)
    }
}
