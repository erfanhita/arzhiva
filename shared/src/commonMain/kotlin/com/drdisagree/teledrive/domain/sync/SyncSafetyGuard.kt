package com.drdisagree.teledrive.domain.sync

/**
 * Safeguards remote-to-local reconciliation against wiping indexed files when the remote snapshot is
 * incomplete or suggests mass deletion (>50% of tracked items), adapted from
 * `caamer20/Telegram-Drive/SYNC_GUIDE.md`.
 */
object SyncSafetyGuard {

    data class GuardDecision(
        val allowed: Boolean,
        val reason: String? = null
    )

    fun evaluateDeletionPlan(
        syncedCount: Int,
        plannedDeleteCount: Int,
        remoteSnapshotComplete: Boolean,
        enforceMassDeletionCap: Boolean = true
    ): GuardDecision {
        if (plannedDeleteCount <= 0) return GuardDecision(allowed = true)
        if (!remoteSnapshotComplete) {
            return GuardDecision(
                allowed = false,
                reason = "Remote snapshot was incomplete; local index preserved"
            )
        }
        if (enforceMassDeletionCap &&
            syncedCount >= MIN_GUARDED_TREE_SIZE &&
            plannedDeleteCount * 2 > syncedCount
        ) {
            return GuardDecision(
                allowed = false,
                reason = "Deletion guard aborted removal of $plannedDeleteCount of $syncedCount tracked files (>50%)"
            )
        }
        return GuardDecision(allowed = true)
    }

    private const val MIN_GUARDED_TREE_SIZE = 4
}
