package com.arzhiva.providers.googledrive

import com.arzhiva.core.common.AppError
import com.arzhiva.core.common.AppResult
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.server.cio.CIO
import io.ktor.server.engine.EmbeddedServer
import io.ktor.server.engine.embeddedServer
import io.ktor.server.response.respondText
import io.ktor.server.routing.get
import io.ktor.server.routing.routing
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Ephemeral loopback OAuth 2.0 listener on `127.0.0.1:<random-port>` powered by the project's
 * existing Ktor CIO server. Works cleanly on Desktop (and optionally Android loopback clients).
 */
class GoogleDriveLoopbackAuthServer : AutoCloseable {

    private val callbackDeferred = CompletableDeferred<AppResult<String>>()
    private var server: EmbeddedServer<*, *>? = null
    private var expectedState: String = ""

    @Volatile
    var redirectUri: String = ""
        private set

    suspend fun start(state: String): String = withContext(Dispatchers.IO) {
        expectedState = state
        val engine = embeddedServer(CIO, port = 0, host = LOOPBACK_HOST) {
            routing {
                get(CALLBACK_PATH) {
                    val code = call.request.queryParameters["code"]
                    val returnedState = call.request.queryParameters["state"]
                    val error = call.request.queryParameters["error"]
                    when {
                        !error.isNullOrBlank() -> {
                            callbackDeferred.complete(
                                AppResult.Failure(AppError.AuthenticationFailed("Google sign-in denied: $error"))
                            )
                            call.respondText(
                                text = callbackHtml(
                                    title = "Google Sign-In Canceled",
                                    messageEn = "You canceled authorization ($error). You may close this tab.",
                                    messageFa = "اتصال لغو شد. می‌توانید این تب را ببندید."
                                ),
                                contentType = ContentType.Text.Html,
                                status = HttpStatusCode.BadRequest
                            )
                        }
                        code.isNullOrBlank() -> {
                            callbackDeferred.complete(
                                AppResult.Failure(AppError.AuthenticationFailed("Missing authorization code"))
                            )
                            call.respondText(
                                text = callbackHtml(
                                    title = "Authorization Failed",
                                    messageEn = "Missing authorization code. Return to ARZHIVA and retry.",
                                    messageFa = "کد تایید دریافت نشد. به آرژیوا برگردید و دوباره تلاش کنید."
                                ),
                                contentType = ContentType.Text.Html,
                                status = HttpStatusCode.BadRequest
                            )
                        }
                        returnedState != expectedState -> {
                            callbackDeferred.complete(
                                AppResult.Failure(AppError.AuthenticationFailed("OAuth state mismatch"))
                            )
                            call.respondText(
                                text = callbackHtml(
                                    title = "Security Verification Failed",
                                    messageEn = "OAuth state mismatch. Return to ARZHIVA and retry.",
                                    messageFa = "خطای امنیتی OAuth. به آرژیوا برگردید و دوباره تلاش کنید."
                                ),
                                contentType = ContentType.Text.Html,
                                status = HttpStatusCode.BadRequest
                            )
                        }
                        else -> {
                            callbackDeferred.complete(AppResult.Success(code))
                            call.respondText(
                                text = callbackHtml(
                                    title = "Connected to ARZHIVA",
                                    messageEn = "Google Drive connected. You can close this tab and return to ARZHIVA.",
                                    messageFa = "گوگل درایو متصل شد. می‌توانید این تب را ببندید و به آرژیوا برگردید."
                                ),
                                contentType = ContentType.Text.Html,
                                status = HttpStatusCode.OK
                            )
                        }
                    }
                }
            }
        }.start(wait = false)
        server = engine
        val actualPort = engine.engine.resolvedConnectors().first().port
        redirectUri = "http://$LOOPBACK_HOST:$actualPort$CALLBACK_PATH"
        redirectUri
    }

    suspend fun awaitAuthorizationCode(timeoutMs: Long = DEFAULT_TIMEOUT_MS): AppResult<String> =
        try {
            withTimeoutOrNull(timeoutMs) { callbackDeferred.await() }
                ?: AppResult.Failure(AppError.Timeout("Google Drive sign-in"))
        } finally {
            close()
        }

    override fun close() {
        runCatching { server?.stop(gracePeriodMillis = 100L, timeoutMillis = 500L) }
        server = null
    }

    private fun callbackHtml(title: String, messageEn: String, messageFa: String): String = """
        <!DOCTYPE html>
        <html lang="en">
        <head>
          <meta charset="utf-8" />
          <meta name="viewport" content="width=device-width,initial-scale=1" />
          <title>$title</title>
          <style>
            body{font-family:system-ui,-apple-system,sans-serif;background:#0b111c;color:#f1f5f9;
              display:flex;align-items:center;justify-content:center;min-height:100vh;margin:0;padding:24px;}
            .card{max-width:440px;background:#131c2b;border:1px solid rgba(45,212,191,.28);
              border-radius:18px;padding:28px;text-align:center;}
            h1{font-size:20px;margin:0 0 12px;color:#2dd4bf;}
            p{font-size:14px;line-height:1.7;margin:8px 0;color:#cbd5e1;}
            .fa{direction:rtl;margin-top:14px;padding-top:14px;border-top:1px solid rgba(255,255,255,.08);}
          </style>
        </head>
        <body>
          <div class="card">
            <h1>$title</h1>
            <p>$messageEn</p>
            <p class="fa">$messageFa</p>
          </div>
        </body>
        </html>
    """.trimIndent()

    companion object {
        const val LOOPBACK_HOST = "127.0.0.1"
        const val CALLBACK_PATH = "/oauth/google/callback"
        const val DEFAULT_TIMEOUT_MS = 180_000L
    }
}
