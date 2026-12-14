package com.arzhiva.domain.localsend

enum class LocalSendDeviceType(val wireName: String) {
    MOBILE("mobile"),
    DESKTOP("desktop"),
    WEB("web"),
    HEADLESS("headless"),
    SERVER("server");

    companion object {
        fun fromWire(value: String?): LocalSendDeviceType =
            entries.firstOrNull { it.wireName.equals(value, ignoreCase = true) } ?: DESKTOP
    }
}

data class LocalSendPeer(
    val alias: String,
    val deviceModel: String?,
    val deviceType: LocalSendDeviceType,
    val fingerprint: String,
    val ipAddress: String,
    val port: Int,
    val protocol: String = "http",
    val version: String = "2.0",
    val lastSeenAtMs: Long = 0L
) {
    val id: String get() = "$fingerprint@$ipAddress:$port"
}

data class LocalSendFileSummary(
    val id: String,
    val fileName: String,
    val sizeBytes: Long,
    val mimeType: String,
    val sha256: String? = null
)

data class LocalSendIncomingRequest(
    val sessionId: String,
    val sender: LocalSendPeer,
    val files: List<LocalSendFileSummary>,
    val totalBytes: Long,
    val destinationLabel: String? = null
)

enum class LocalSendTransferStatus {
    PREPARING,
    AWAITING_APPROVAL,
    TRANSFERRING,
    COMPLETED,
    DECLINED,
    FAILED,
    CANCELLED
}

data class LocalSendTransferItem(
    val sessionId: String,
    val peerAlias: String,
    val isIncoming: Boolean,
    val fileNames: List<String>,
    val totalBytes: Long,
    val transferredBytes: Long,
    val status: LocalSendTransferStatus,
    val errorMessage: String? = null,
    val savedPaths: List<String> = emptyList(),
    val destinationLabel: String? = null
)

sealed interface LocalSendDestination {
    data class LocalFolder(val path: String, val label: String = path) : LocalSendDestination
    data class StorageSourceTarget(
        val sourceId: String,
        val parentPath: String = "",
        val label: String
    ) : LocalSendDestination
}

data class LocalSendState(
    val receivingEnabled: Boolean = false,
    val quickSave: Boolean = false,
    val deviceAlias: String = "ARZHIVA",
    val port: Int = 53317,
    val localAddresses: List<String> = emptyList(),
    val fingerprint: String = "",
    val pinCode: String? = null,
    val destination: LocalSendDestination = LocalSendDestination.LocalFolder("", "Downloads"),
    val resolvedDestinationPath: String = "",
    val peers: List<LocalSendPeer> = emptyList(),
    val incomingRequests: List<LocalSendIncomingRequest> = emptyList(),
    val transfers: List<LocalSendTransferItem> = emptyList(),
    val scanning: Boolean = false,
    val lastError: String? = null,
    val vpnActive: Boolean = false,
    val vpnBlockingLan: Boolean = false
)
