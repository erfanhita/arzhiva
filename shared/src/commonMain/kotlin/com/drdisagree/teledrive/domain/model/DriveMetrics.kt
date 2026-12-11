package com.drdisagree.teledrive.domain.model

data class DriveMetrics(
    val total: Int = 0,
    val remoteBytes: Long = 0L,
    val backedUp: Int = 0,
    val pending: Int = 0,
    val failed: Int = 0,
    val localOnly: Int = 0,
    val offlineBytes: Long = 0L
)

data class PendingPublishSummary(
    val pendingFiles: Int = 0,
    val hasPendingFolders: Boolean = false
)
