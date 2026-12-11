package com.drdisagree.teledrive.domain.sync

/**
 * Deterministic sync conflict resolver (inspired by Syncthing/Restic patterns). Evaluates whether
 * local and remote snapshots diverge and resolves the winning side or generates a collision-free
 * conflict filename.
 */
object SyncConflictResolver {

    data class VersionSnapshot(
        val modifiedAtMs: Long,
        val sizeBytes: Long,
        val sha256: String?
    )

    sealed interface Resolution {
        data object Identical : Resolution
        data object UseLocal : Resolution
        data object UseRemote : Resolution
        data class KeepBoth(val renamedLocalFileName: String) : Resolution
    }

    fun resolve(
        originalName: String,
        local: VersionSnapshot,
        remote: VersionSnapshot,
        policy: SyncConflictPolicy,
        conflictTimestampLabel: String
    ): Resolution {
        if (local.sha256 != null && remote.sha256 != null && local.sha256 == remote.sha256) {
            return Resolution.Identical
        }
        if (local.sha256 == null &&
            remote.sha256 == null &&
            local.sizeBytes == remote.sizeBytes &&
            local.modifiedAtMs == remote.modifiedAtMs
        ) {
            return Resolution.Identical
        }

        return when (policy) {
            SyncConflictPolicy.KEEP_BOTH ->
                Resolution.KeepBoth(conflictName(originalName, conflictTimestampLabel))

            SyncConflictPolicy.PREFER_LOCAL -> Resolution.UseLocal
            SyncConflictPolicy.PREFER_REMOTE -> Resolution.UseRemote
            SyncConflictPolicy.PREFER_NEWER -> when {
                local.modifiedAtMs > remote.modifiedAtMs -> Resolution.UseLocal
                remote.modifiedAtMs > local.modifiedAtMs -> Resolution.UseRemote
                else -> Resolution.KeepBoth(conflictName(originalName, conflictTimestampLabel))
            }
        }
    }

    fun conflictName(originalName: String, timestampLabel: String): String {
        val dot = originalName.lastIndexOf('.')
        return if (dot > 0 && dot < originalName.length - 1) {
            val base = originalName.substring(0, dot)
            val ext = originalName.substring(dot)
            "$base (conflict $timestampLabel)$ext"
        } else {
            "$originalName (conflict $timestampLabel)"
        }
    }
}
