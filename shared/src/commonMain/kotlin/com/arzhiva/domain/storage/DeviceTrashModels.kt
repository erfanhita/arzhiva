package com.arzhiva.domain.storage

import com.arzhiva.core.files.DeleteConsentRequest

/**
 * Represents a file residing in Android's MediaStore Trash (API 30+), including its
 * canonical MediaStore content URI for restore and permanent-delete actions.
 */
data class DeviceTrashItem(
    val uri: String,
    val path: String,
    val name: String,
    val sizeBytes: Long,
    val trashedAtEpochSec: Long,
    val dateExpiresEpochSec: Long,
    val mimeType: String,
    val category: DeviceFileCategory
)

sealed interface DeviceTrashOperationResult {
    data class Completed(
        val count: Int,
        val affectedPaths: List<String> = emptyList()
    ) : DeviceTrashOperationResult

    data class NeedsConsent(
        val request: DeleteConsentRequest,
        val affectedPaths: List<String>
    ) : DeviceTrashOperationResult

    data object Unsupported : DeviceTrashOperationResult
}
