package com.drdisagree.teledrive.domain.storage

/**
 * Resolves decrypted JSON credential payloads for configured [StorageSource] instances without
 * ever exposing secrets in UI/Domain state.
 */
interface SourceCredentialResolver {
    suspend fun getDecryptedSecret(source: StorageSource): String?
}
