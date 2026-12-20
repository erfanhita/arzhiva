package com.arzhiva.data.repository

import com.arzhiva.core.crypto.CredentialCipher
import com.arzhiva.core.files.AppStoragePaths
import com.arzhiva.domain.storage.SourceCredentialResolver
import com.arzhiva.domain.storage.StorageSource
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Stores and resolves encrypted per-source credential JSON payloads under [AppStoragePaths.filesDir].
 * Separated from [StorageSourceRepositoryImpl] so providers can depend on [SourceCredentialResolver]
 * without introducing a circular Koin dependency through [StorageProviderRegistry].
 */
class EncryptedSourceCredentialStore(
    private val credentialCipher: CredentialCipher,
    private val storagePaths: AppStoragePaths
) : SourceCredentialResolver {

    override suspend fun getDecryptedSecret(source: StorageSource): String? {
        val key = source.credentialsKey ?: return null
        return withContext(Dispatchers.IO) {
            val file = secretFile(key)
            if (!file.isFile) return@withContext null
            runCatching {
                credentialCipher.decrypt(file.readBytes()).decodeToString()
            }.getOrNull()
        }
    }

    override suspend fun saveDecryptedSecret(source: StorageSource, rawJson: String) {
        val key = source.credentialsKey?.takeIf { it.isNotBlank() } ?: return
        writeSecret(key, rawJson)
    }

    suspend fun writeSecret(key: String, rawJson: String) = withContext(Dispatchers.IO) {
        val target = secretFile(key)
        target.parentFile?.mkdirs()
        val encrypted = credentialCipher.encrypt(rawJson.encodeToByteArray())
        val tmp = File(target.parentFile, "${target.name}.tmp")
        tmp.writeBytes(encrypted)
        if (!tmp.renameTo(target)) {
            target.writeBytes(encrypted)
            tmp.delete()
        }
    }

    suspend fun deleteSecret(key: String) = withContext(Dispatchers.IO) {
        secretFile(key).delete()
    }

    private fun secretFile(key: String): File =
        File(File(storagePaths.filesDir, SECRETS_DIR), "$key.enc")

    private companion object {
        const val SECRETS_DIR = "source_secrets"
    }
}
