package com.arzhiva.domain.storage

/**
 * Resolves decrypted JSON credential payloads for configured [StorageSource] instances without
 * ever exposing secrets in UI/Domain state.
 */
interface SourceCredentialResolver {
    suspend fun getDecryptedSecret(source: StorageSource): String?

    /**
     * Persists an updated decrypted secret JSON payload (e.g. refreshed OAuth tokens) for [source].
     * Defaults to no-op so read-only test fakes remain source-compatible.
     */
    suspend fun saveDecryptedSecret(source: StorageSource, rawJson: String) {}
}
