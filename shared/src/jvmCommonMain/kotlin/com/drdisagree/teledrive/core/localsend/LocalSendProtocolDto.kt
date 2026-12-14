package com.drdisagree.teledrive.core.localsend

import com.drdisagree.teledrive.domain.localsend.LocalSendDeviceType
import com.drdisagree.teledrive.domain.localsend.LocalSendFileSummary
import com.drdisagree.teledrive.domain.localsend.LocalSendPeer
import kotlinx.serialization.Serializable

/**
 * Wire DTOs for LocalSend Protocol v2 (`localsend/protocol`, Apache License 2.0).
 */
@Serializable
data class LocalSendDeviceInfoDto(
    val alias: String,
    val version: String = "2.0",
    val deviceModel: String? = null,
    val deviceType: String? = "desktop",
    val fingerprint: String,
    val port: Int = 53317,
    val protocol: String = "http",
    val download: Boolean = false,
    val announce: Boolean? = null
) {
    fun toPeer(ipAddress: String, nowMs: Long = System.currentTimeMillis()): LocalSendPeer =
        LocalSendPeer(
            alias = alias,
            deviceModel = deviceModel,
            deviceType = LocalSendDeviceType.fromWire(deviceType),
            fingerprint = fingerprint,
            ipAddress = ipAddress,
            port = port,
            protocol = protocol.ifBlank { "http" },
            version = version.ifBlank { "2.0" },
            lastSeenAtMs = nowMs
        )
}

@Serializable
data class LocalSendFileMetadataDto(
    val id: String,
    val fileName: String,
    val size: Long,
    val fileType: String = "application/octet-stream",
    val sha256: String? = null,
    val preview: String? = null
) {
    fun toSummary(): LocalSendFileSummary = LocalSendFileSummary(
        id = id,
        fileName = fileName,
        sizeBytes = size,
        mimeType = fileType,
        sha256 = sha256
    )
}

@Serializable
data class LocalSendPrepareUploadRequestDto(
    val info: LocalSendDeviceInfoDto,
    val files: Map<String, LocalSendFileMetadataDto>
)

@Serializable
data class LocalSendPrepareUploadResponseDto(
    val sessionId: String,
    val files: Map<String, String>
)
