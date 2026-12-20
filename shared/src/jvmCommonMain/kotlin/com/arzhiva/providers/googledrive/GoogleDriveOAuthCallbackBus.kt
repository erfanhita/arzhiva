package com.arzhiva.providers.googledrive

import java.net.URI
import java.net.URLDecoder
import java.nio.charset.StandardCharsets
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

/**
 * In-process bus delivering Android reverse-DNS OAuth redirect URIs (e.g.
 * `com.arzhiva.app:/oauth2redirect?code=...&state=...`) from `MainActivity` to the active OAuth
 * authorization coroutine without coupling platform Activities to UI dialogs.
 */
class GoogleDriveOAuthCallbackBus {
    private val _redirects = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val redirects: SharedFlow<String> = _redirects.asSharedFlow()
    private val pendingRedirect = AtomicReference<String?>(null)

    fun offerRedirectUri(rawUri: String) {
        pendingRedirect.set(rawUri)
        _redirects.tryEmit(rawUri)
    }

    fun consumePendingRedirectUri(): String? = pendingRedirect.getAndSet(null)

    fun clearPending() {
        pendingRedirect.set(null)
    }

    companion object {
        fun isGoogleOAuthRedirect(rawUri: String?): Boolean {
            val uri = rawUri?.let { runCatching { URI(it) }.getOrNull() } ?: return false
            val path = uri.path.orEmpty()
            val scheme = uri.scheme.orEmpty().lowercase()
            val host = uri.host.orEmpty().lowercase()
            return path == "/oauth2redirect" ||
                (scheme == "arzhiva" && host == "oauth" && path.startsWith("/google"))
        }

        fun parseQueryParams(rawUri: String): Map<String, String> {
            val query = runCatching { URI(rawUri).rawQuery }.getOrNull().orEmpty()
            if (query.isBlank()) return emptyMap()
            return query.split('&')
                .mapNotNull { pair ->
                    val idx = pair.indexOf('=')
                    if (idx <= 0) return@mapNotNull null
                    val key = URLDecoder.decode(pair.substring(0, idx), StandardCharsets.UTF_8.name())
                    val value = URLDecoder.decode(pair.substring(idx + 1), StandardCharsets.UTF_8.name())
                    key to value
                }
                .toMap()
        }
    }
}
