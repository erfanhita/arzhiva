package com.arzhiva.providers.googledrive

import com.arzhiva.core.common.AppError
import com.arzhiva.core.common.AppResult
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.content.TextContent
import io.ktor.http.isSuccess
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class GoogleOAuthTokenResponse(
    @SerialName("access_token") val accessToken: String,
    @SerialName("refresh_token") val refreshToken: String? = null,
    @SerialName("expires_in") val expiresInSec: Long = 3600L,
    val scope: String = "",
    @SerialName("token_type") val tokenType: String = "Bearer"
)

data class GoogleOAuthTokenResult(
    val accessToken: String,
    val refreshToken: String,
    val expiresAtEpochSec: Long,
    val scope: String
)

@Serializable
data class GoogleDriveAboutResponse(
    val user: GoogleDriveAboutUser? = null,
    val storageQuota: GoogleDriveStorageQuota? = null
)

@Serializable
data class GoogleDriveAboutUser(
    val emailAddress: String? = null,
    val displayName: String? = null
)

@Serializable
data class GoogleDriveStorageQuota(
    val limit: String? = null,
    val usage: String? = null
)

/**
 * Lightweight Apache-2.0-friendly Google OAuth 2.0 + PKCE (`S256`) helper built directly on the
 * project's existing Ktor OkHttp client (no heavy Google SDKs).
 */
class GoogleDriveOAuthFlow(
    private val httpClient: HttpClient = defaultHttpClient(),
    private val authEndpoint: String = DEFAULT_AUTH_ENDPOINT,
    private val tokenEndpoint: String = DEFAULT_TOKEN_ENDPOINT,
    private val driveApiBaseUrl: String = DEFAULT_DRIVE_API_BASE_URL,
    private val nowEpochSec: () -> Long = { System.currentTimeMillis() / 1000L }
) {
    private val json = Json { ignoreUnknownKeys = true }
    private val random = SecureRandom()

    fun generateCodeVerifier(): String {
        val bytes = ByteArray(32)
        random.nextBytes(bytes)
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)
    }

    fun computeCodeChallenge(verifier: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(verifier.toByteArray(StandardCharsets.US_ASCII))
        return Base64.getUrlEncoder().withoutPadding().encodeToString(digest)
    }

    fun generateState(): String {
        val bytes = ByteArray(16)
        random.nextBytes(bytes)
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)
    }

    fun buildAuthorizationUrl(
        clientId: String,
        redirectUri: String,
        scope: String,
        codeChallenge: String,
        state: String
    ): String {
        val params = listOf(
            "client_id" to clientId.trim(),
            "redirect_uri" to redirectUri,
            "response_type" to "code",
            "scope" to scope.trim(),
            "access_type" to "offline",
            "prompt" to "consent",
            "code_challenge" to codeChallenge,
            "code_challenge_method" to "S256",
            "state" to state
        )
        val query = params.joinToString("&") { (k, v) -> "${encode(k)}=${encode(v)}" }
        return "$authEndpoint?$query"
    }

    suspend fun exchangeCodeForTokens(
        clientId: String,
        clientSecret: String,
        code: String,
        codeVerifier: String,
        redirectUri: String
    ): AppResult<GoogleOAuthTokenResult> = withContext(Dispatchers.IO) {
        val fields = buildList {
            add("grant_type" to "authorization_code")
            add("client_id" to clientId.trim())
            if (clientSecret.isNotBlank()) add("client_secret" to clientSecret.trim())
            add("code" to code.trim())
            add("code_verifier" to codeVerifier)
            add("redirect_uri" to redirectUri)
        }
        postTokenRequest(fields, fallbackRefreshToken = "")
    }

    suspend fun refreshAccessToken(
        clientId: String,
        clientSecret: String,
        refreshToken: String
    ): AppResult<GoogleOAuthTokenResult> = withContext(Dispatchers.IO) {
        if (refreshToken.isBlank()) {
            return@withContext AppResult.Failure(
                AppError.AuthenticationFailed("Google Drive session expired. Please sign in again.")
            )
        }
        val fields = buildList {
            add("grant_type" to "refresh_token")
            add("client_id" to clientId.trim())
            if (clientSecret.isNotBlank()) add("client_secret" to clientSecret.trim())
            add("refresh_token" to refreshToken)
        }
        postTokenRequest(fields, fallbackRefreshToken = refreshToken)
    }

    suspend fun fetchDriveAbout(accessToken: String): AppResult<GoogleDriveAboutResponse> =
        withContext(Dispatchers.IO) {
            runCatching {
                val res = httpClient.get("$driveApiBaseUrl/about?fields=user(emailAddress,displayName),storageQuota(limit,usage)") {
                    header(HttpHeaders.Authorization, "Bearer $accessToken")
                }
                val body = res.bodyAsText()
                when {
                    res.status.isSuccess() -> {
                        AppResult.Success(json.decodeFromString(GoogleDriveAboutResponse.serializer(), body))
                    }
                    res.status.value == 401 -> AppResult.Failure(
                        AppError.AuthenticationFailed("Google Drive authorization expired (401)")
                    )
                    res.status.value == 403 -> AppResult.Failure(
                        AppError.AuthenticationFailed("Google Drive access denied (403)")
                    )
                    else -> AppResult.Failure(
                        AppError.TransferFailed("Google Drive about failed (${res.status.value})")
                    )
                }
            }.getOrElse { err ->
                AppResult.Failure(AppError.TransferFailed(err.message ?: "Google Drive request failed"))
            }
        }

    private suspend fun postTokenRequest(
        fields: List<Pair<String, String>>,
        fallbackRefreshToken: String
    ): AppResult<GoogleOAuthTokenResult> {
        val formBody = fields.joinToString("&") { (k, v) -> "${encode(k)}=${encode(v)}" }
        return runCatching {
            val res = httpClient.post(tokenEndpoint) {
                setBody(TextContent(formBody, ContentType.Application.FormUrlEncoded))
            }
            val body = res.bodyAsText()
            if (!res.status.isSuccess()) {
                val msg = extractOAuthError(body) ?: "Google OAuth token request failed (${res.status.value})"
                return@runCatching AppResult.Failure(AppError.AuthenticationFailed(msg))
            }
            val parsed = json.decodeFromString(GoogleOAuthTokenResponse.serializer(), body)
            val expiresAt = nowEpochSec() + parsed.expiresInSec.coerceAtLeast(60L)
            AppResult.Success(
                GoogleOAuthTokenResult(
                    accessToken = parsed.accessToken,
                    refreshToken = parsed.refreshToken?.takeIf { it.isNotBlank() } ?: fallbackRefreshToken,
                    expiresAtEpochSec = expiresAt,
                    scope = parsed.scope
                )
            )
        }.getOrElse { err ->
            AppResult.Failure(AppError.TransferFailed(err.message ?: "Google OAuth token exchange failed"))
        }
    }

    private fun extractOAuthError(body: String): String? =
        runCatching {
            val obj = json.decodeFromString<kotlinx.serialization.json.JsonObject>(body)
            val err = obj["error"]?.toString()?.trim('"')
            val desc = obj["error_description"]?.toString()?.trim('"')
            listOfNotNull(err?.takeIf { it.isNotBlank() }, desc?.takeIf { it.isNotBlank() })
                .joinToString(": ")
                .ifBlank { null }
        }.getOrNull()

    private fun encode(value: String): String =
        URLEncoder.encode(value, StandardCharsets.UTF_8.name())

    companion object {
        const val DEFAULT_AUTH_ENDPOINT = "https://accounts.google.com/o/oauth2/v2/auth"
        const val DEFAULT_TOKEN_ENDPOINT = "https://oauth2.googleapis.com/token"
        const val DEFAULT_DRIVE_API_BASE_URL = "https://www.googleapis.com/drive/v3"
        const val DEFAULT_UPLOAD_API_BASE_URL = "https://www.googleapis.com/upload/drive/v3"

        internal fun defaultHttpClient(): HttpClient = HttpClient(OkHttp) {
            expectSuccess = false
            install(HttpTimeout) {
                connectTimeoutMillis = 15_000L
                socketTimeoutMillis = 60_000L
                requestTimeoutMillis = 120_000L
            }
        }
    }
}
