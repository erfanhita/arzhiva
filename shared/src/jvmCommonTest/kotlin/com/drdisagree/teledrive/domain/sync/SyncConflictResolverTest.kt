package com.drdisagree.teledrive.domain.sync

import org.junit.Assert.assertEquals
import org.junit.Test

class SyncConflictResolverTest {

    @Test
    fun `detects identical content by sha256 regardless of policy`() {
        val local = SyncConflictResolver.VersionSnapshot(100L, 512L, "abc123")
        val remote = SyncConflictResolver.VersionSnapshot(200L, 512L, "abc123")

        val resolution = SyncConflictResolver.resolve(
            originalName = "report.pdf",
            local = local,
            remote = remote,
            policy = SyncConflictPolicy.KEEP_BOTH,
            conflictTimestampLabel = "2026-12-06 15-00"
        )

        assertEquals(SyncConflictResolver.Resolution.Identical, resolution)
    }

    @Test
    fun `resolves diverged files deterministically for keep-both and prefer-newer`() {
        val older = SyncConflictResolver.VersionSnapshot(100L, 500L, "hash1")
        val newer = SyncConflictResolver.VersionSnapshot(250L, 600L, "hash2")

        val keepBoth = SyncConflictResolver.resolve(
            originalName = "archive.tar.gz",
            local = older,
            remote = newer,
            policy = SyncConflictPolicy.KEEP_BOTH,
            conflictTimestampLabel = "2026-12-06 15-00"
        )
        assertEquals(
            SyncConflictResolver.Resolution.KeepBoth("archive.tar (conflict 2026-12-06 15-00).gz"),
            keepBoth
        )

        val preferNewer = SyncConflictResolver.resolve(
            originalName = "archive.tar.gz",
            local = older,
            remote = newer,
            policy = SyncConflictPolicy.PREFER_NEWER,
            conflictTimestampLabel = "2026-12-06 15-00"
        )
        assertEquals(SyncConflictResolver.Resolution.UseRemote, preferNewer)
    }
}
