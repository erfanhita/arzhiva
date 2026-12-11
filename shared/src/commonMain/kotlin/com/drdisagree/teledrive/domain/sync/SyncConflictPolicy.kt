package com.drdisagree.teledrive.domain.sync

enum class SyncConflictPolicy {
    /** Keeps both versions by renaming the local/incoming file with a deterministic conflict suffix. */
    KEEP_BOTH,
    /** Keeps whichever side has the newer modification timestamp. */
    PREFER_NEWER,
    /** Keeps the remote copy and discards the conflicting local mutation. */
    PREFER_REMOTE,
    /** Keeps the local copy and overwrites the remote entry on next push. */
    PREFER_LOCAL
}
