package com.drdisagree.teledrive.domain.sync

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SyncSafetyGuardTest {

    @Test
    fun `rejects deletions when remote snapshot is incomplete`() {
        val decision = SyncSafetyGuard.evaluateDeletionPlan(
            syncedCount = 10,
            plannedDeleteCount = 1,
            remoteSnapshotComplete = false
        )
        assertFalse(decision.allowed)
    }

    @Test
    fun `rejects mass deletion above 50 percent of synced tree`() {
        val decision = SyncSafetyGuard.evaluateDeletionPlan(
            syncedCount = 10,
            plannedDeleteCount = 6,
            remoteSnapshotComplete = true
        )
        assertFalse(decision.allowed)
    }

    @Test
    fun `allows normal incremental cleanup below threshold`() {
        val decision = SyncSafetyGuard.evaluateDeletionPlan(
            syncedCount = 10,
            plannedDeleteCount = 3,
            remoteSnapshotComplete = true
        )
        assertTrue(decision.allowed)
    }
}
