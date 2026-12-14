package com.drdisagree.teledrive.data.repository

import com.drdisagree.teledrive.domain.insights.CrossSourceLocationRecord
import com.drdisagree.teledrive.domain.insights.StorageInsightsAnalyzer
import com.drdisagree.teledrive.domain.storage.StorageProviderType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CrossSourceDedupeInsightsTest {

    @Test
    fun `detects verified local plus cloud mirrors separately from local-only files`() {
        val shaShared = "aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa"
        val shaLocalOnly = "bbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbb"

        val mirrors = StorageInsightsAnalyzer.analyzeCrossSourceMirrors(
            listOf(
                CrossSourceLocationRecord(
                    sha256 = shaShared,
                    displayName = "holiday.mp4",
                    sizeBytes = 50_000_000L,
                    sourceId = "local:device",
                    sourceType = StorageProviderType.LOCAL,
                    sourceName = "This Device",
                    locationId = "local:device::/tmp/holiday.mp4",
                    localPath = "/tmp/holiday.mp4"
                ),
                CrossSourceLocationRecord(
                    sha256 = shaShared,
                    displayName = "holiday.mp4",
                    sizeBytes = 50_000_000L,
                    sourceId = "s3:r2",
                    sourceType = StorageProviderType.S3,
                    sourceName = "R2 Vault",
                    locationId = "s3:r2::holiday.mp4",
                    localPath = null
                ),
                CrossSourceLocationRecord(
                    sha256 = shaLocalOnly,
                    displayName = "draft.txt",
                    sizeBytes = 1024L,
                    sourceId = "local:device",
                    sourceType = StorageProviderType.LOCAL,
                    sourceName = "This Device",
                    locationId = "local:device::/tmp/draft.txt",
                    localPath = "/tmp/draft.txt"
                )
            )
        )

        assertEquals(1, mirrors.size)
        assertEquals("holiday.mp4", mirrors[0].displayName)
        assertEquals(listOf("/tmp/holiday.mp4"), mirrors[0].localPaths)
        assertEquals(listOf("R2 Vault"), mirrors[0].cloudSourceNames)
        assertEquals(50_000_000L, mirrors[0].reclaimableLocalBytes)
        assertTrue(mirrors.none { it.sha256 == shaLocalOnly })
    }
}
