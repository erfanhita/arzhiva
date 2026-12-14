package com.arzhiva.domain.repository

import com.arzhiva.core.common.AppResult

data class LockedRemoteFile(
    val messageId: Long,
    val chatId: Long,
    val fileName: String,
    val sizeBytes: Long,
    val uploadedAtSeconds: Long
)

data class EncryptionStatus(
    val hasLocalKey: Boolean,
    val hasCloudBackup: Boolean,
    val backupHint: String?,
    val lockedFileCount: Int,
    val lockedTotalBytes: Long
)

interface KeyBackupRepository {

    suspend fun createBackup(passphrase: CharArray, hint: String?): AppResult<Unit>

    suspend fun restore(passphrase: CharArray): AppResult<Boolean>

    /** Stored in plaintext, so it can be read without the passphrase. */
    suspend fun backupHint(): AppResult<String?>

    suspend fun getEncryptionStatus(): AppResult<EncryptionStatus>

    suspend fun listLockedFiles(): AppResult<List<LockedRemoteFile>>

    suspend fun deleteLockedFiles(messageIds: List<Long>): AppResult<Int>

    suspend fun deleteAllLockedFiles(): AppResult<Int>

    suspend fun deleteKeyBackup(): AppResult<Boolean>

    suspend fun resetEncryptionKey(
        newPassphrase: CharArray? = null,
        hint: String? = null,
        deleteLockedFiles: Boolean = false
    ): AppResult<Unit>
}
