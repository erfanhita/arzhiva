package com.drdisagree.teledrive.core.localsend

import com.drdisagree.teledrive.core.common.AppError
import com.drdisagree.teledrive.core.common.AppResult
import com.drdisagree.teledrive.domain.localsend.LocalSendPeer
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.HttpTimeoutConfig
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.OutgoingContent
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import io.ktor.serialization.kotlinx.json.json
import io.ktor.utils.io.ByteWriteChannel
import io.ktor.utils.io.writeFully
import java.io.InputStream
import java.net.InetAddress
import java.net.Socket
import java.security.SecureRandom
import java.security.cert.X509Certificate
import javax.net.SocketFactory
import javax.net.ssl.SSLContext
import javax.net.ssl.X509TrustManager
import kotlinx.serialization.json.Json

/**
 * Ktor OkHttp client for LocalSend Protocol v2 (`info`, `register`, `prepare-upload`, `upload`, `cancel`).
 * Automatically routes private LAN traffic through [LocalLanNetworkBinding.directLanSocketFactory] on
 * Android when available so local file transfers bypass active VPN tunnels cleanly, falling back to
 * the default system socket factory for custom/mesh VPN IPs (e.g. Tailscale/WireGuard).
 */
class LocalSendClient(
    private val lanBinding: LocalLanNetworkBinding = LocalLanNetworkBinding.Default
) {

    sealed interface SubnetProbeResult {
        data class Found(val peer: LocalSendPeer) : SubnetProbeResult
        data object BlockedByPolicyOrRoute : SubnetProbeResult
        data object Unreachable : SubnetProbeResult
    }

    private val sslParts by lazy {
        val trustManager = object : X509TrustManager {
            override fun checkClientTrusted(chain: Array<out X509Certificate>?, authType: String?) = Unit
            override fun checkServerTrusted(chain: Array<out X509Certificate>?, authType: String?) = Unit
            override fun getAcceptedIssuers(): Array<X509Certificate> = emptyArray()
        }
        val sslContext = SSLContext.getInstance("TLS").apply {
            init(null, arrayOf(trustManager), SecureRandom())
        }
        sslContext to trustManager
    }

    private val defaultClient: HttpClient by lazy {
        buildClient(connectMs = 6_000L, socketMs = 60_000L, useDirectLanSocket = false)
    }

    private val lanBypassClient: HttpClient by lazy {
        buildClient(connectMs = 6_000L, socketMs = 60_000L, useDirectLanSocket = true)
    }

    private val fastProbeClient: HttpClient by lazy {
        buildClient(connectMs = 450L, socketMs = 900L, useDirectLanSocket = true)
    }

    private fun buildClient(
        connectMs: Long,
        socketMs: Long,
        useDirectLanSocket: Boolean
    ): HttpClient {
        val (sslContext, trustManager) = sslParts
        return HttpClient(OkHttp) {
            install(ContentNegotiation) {
                json(Json { ignoreUnknownKeys = true; encodeDefaults = true })
            }
            install(HttpTimeout) {
                connectTimeoutMillis = connectMs
                requestTimeoutMillis = if (connectMs <= 1_000L) 1_500L else HttpTimeoutConfig.INFINITE_TIMEOUT_MS
                socketTimeoutMillis = socketMs
            }
            engine {
                config {
                    sslSocketFactory(sslContext.socketFactory, trustManager)
                    hostnameVerifier { _, _ -> true }
                    if (useDirectLanSocket) {
                        socketFactory(DelegatingLanSocketFactory(lanBinding))
                    }
                }
            }
        }
    }

    suspend fun fetchInfo(ipAddress: String, port: Int, protocol: String = "http"): AppResult<LocalSendPeer> =
        executeWithLanFallback(
            targetIp = ipAddress,
            failureMapper = { err ->
                if (lanBinding.isVpnActive() && isSocketBlockedError(err)) {
                    AppResult.Failure(
                        AppError.PermissionDenied("VPN is blocking local Wi-Fi. Enable Allow LAN in your VPN app.")
                    )
                } else {
                    AppResult.Failure(AppError.NetworkUnavailable)
                }
            }
        ) { client ->
            val response = client.get("$protocol://$ipAddress:$port/api/localsend/v2/info")
            if (!response.status.isSuccess()) {
                return@executeWithLanFallback AppResult.Failure(AppError.NetworkUnavailable)
            }
            val dto = response.body<LocalSendDeviceInfoDto>()
            AppResult.Success(dto.toPeer(ipAddress))
        }

    /** Fast non-blocking probe for active `/24` LAN fallback scanning. */
    suspend fun probeFastSubnetHost(ipAddress: String, port: Int): SubnetProbeResult {
        return try {
            val response = fastProbeClient.get("http://$ipAddress:$port/api/localsend/v2/info")
            if (!response.status.isSuccess()) return SubnetProbeResult.Unreachable
            val dto = response.body<LocalSendDeviceInfoDto>()
            SubnetProbeResult.Found(dto.toPeer(ipAddress))
        } catch (t: Throwable) {
            if (isSocketBlockedError(t)) SubnetProbeResult.BlockedByPolicyOrRoute
            else SubnetProbeResult.Unreachable
        }
    }

    suspend fun register(
        peerIp: String,
        peerPort: Int,
        protocol: String,
        selfInfo: LocalSendDeviceInfoDto
    ): AppResult<LocalSendPeer> = executeWithLanFallback(peerIp) { client ->
        val response = client.post("$protocol://$peerIp:$peerPort/api/localsend/v2/register") {
            contentType(ContentType.Application.Json)
            setBody(selfInfo)
        }
        if (!response.status.isSuccess()) {
            return@executeWithLanFallback AppResult.Failure(AppError.NetworkUnavailable)
        }
        AppResult.Success(response.body<LocalSendDeviceInfoDto>().toPeer(peerIp))
    }

    suspend fun prepareUpload(
        peer: LocalSendPeer,
        selfInfo: LocalSendDeviceInfoDto,
        files: Map<String, LocalSendFileMetadataDto>,
        pin: String?
    ): AppResult<LocalSendPrepareUploadResponseDto> = executeWithLanFallback(
        targetIp = peer.ipAddress,
        failureMapper = { t ->
            if (lanBinding.isVpnActive() && isSocketBlockedError(t)) {
                AppResult.Failure(
                    AppError.PermissionDenied("VPN is blocking local Wi-Fi. Enable Allow LAN in your VPN settings.")
                )
            } else {
                AppResult.Failure(AppError.TransferFailed(t.message ?: "Could not reach ${peer.alias}"))
            }
        }
    ) { client ->
        val baseUrl = "${peer.protocol}://${peer.ipAddress}:${peer.port}/api/localsend/v2/prepare-upload"
        val url = if (!pin.isNullOrBlank()) "$baseUrl?pin=$pin" else baseUrl
        val response = client.post(url) {
            contentType(ContentType.Application.Json)
            setBody(LocalSendPrepareUploadRequestDto(info = selfInfo, files = files))
        }
        when (response.status) {
            HttpStatusCode.OK -> AppResult.Success(response.body<LocalSendPrepareUploadResponseDto>())
            HttpStatusCode.Unauthorized -> AppResult.Failure(AppError.AuthenticationRequired)
            HttpStatusCode.Forbidden -> AppResult.Failure(AppError.PermissionDenied("Transfer rejected by receiver"))
            else -> AppResult.Failure(AppError.TransferFailed("Prepare upload failed (${response.status.value})"))
        }
    }

    suspend fun uploadFile(
        peer: LocalSendPeer,
        sessionId: String,
        fileId: String,
        token: String,
        contentLength: Long,
        streamProvider: () -> InputStream,
        onBytesSent: (Long) -> Unit
    ): AppResult<Unit> = runCatching {
        val chosenClient = if (shouldPreferDirectLan(peer.ipAddress)) lanBypassClient else defaultClient
        val url = "${peer.protocol}://${peer.ipAddress}:${peer.port}/api/localsend/v2/upload" +
            "?sessionId=$sessionId&fileId=$fileId&token=$token"
        val response = chosenClient.post(url) {
            setBody(object : OutgoingContent.WriteChannelContent() {
                override val contentType: ContentType = ContentType.Application.OctetStream
                override val contentLength: Long = contentLength

                override suspend fun writeTo(channel: ByteWriteChannel) {
                    val buf = ByteArray(256 * 1024)
                    var sent = 0L
                    streamProvider().use { input ->
                        while (true) {
                            val n = input.read(buf)
                            if (n <= 0) break
                            channel.writeFully(buf, 0, n)
                            sent += n
                            onBytesSent(sent)
                        }
                    }
                }
            })
        }
        if (response.status.isSuccess()) {
            AppResult.Success(Unit)
        } else {
            AppResult.Failure(AppError.TransferFailed("Upload rejected (${response.status.value})"))
        }
    }.getOrElse {
        AppResult.Failure(AppError.TransferFailed(it.message ?: "Upload failed"))
    }

    suspend fun cancel(peer: LocalSendPeer, sessionId: String) {
        runCatching {
            val chosenClient = if (shouldPreferDirectLan(peer.ipAddress)) lanBypassClient else defaultClient
            chosenClient.post("${peer.protocol}://${peer.ipAddress}:${peer.port}/api/localsend/v2/cancel?sessionId=$sessionId")
        }
    }

    private suspend fun <T> executeWithLanFallback(
        targetIp: String,
        failureMapper: (Throwable) -> AppResult<T> = { AppResult.Failure(AppError.NetworkUnavailable) },
        block: suspend (HttpClient) -> AppResult<T>
    ): AppResult<T> {
        val preferLan = shouldPreferDirectLan(targetIp)
        var lanError: Throwable? = null
        if (preferLan) {
            try {
                return block(lanBypassClient)
            } catch (t: Throwable) {
                if (isSocketBlockedError(t)) {
                    return failureMapper(t)
                }
                lanError = t
            }
        }
        return try {
            block(defaultClient)
        } catch (t: Throwable) {
            val chosenError = if (lanError != null && isSocketBlockedError(lanError)) lanError else t
            failureMapper(chosenError)
        }
    }

    private fun shouldPreferDirectLan(ipAddress: String): Boolean =
        lanBinding.directLanSocketFactory() != null &&
            LocalLanNetworkBinding.isPrivateOrLinkLocalLanIp(ipAddress)

    private fun isSocketBlockedError(t: Throwable): Boolean {
        val msg = t.message.orEmpty().lowercase()
        return t is SecurityException ||
            msg.contains("eperm") ||
            msg.contains("operation not permitted") ||
            msg.contains("permission denied") ||
            msg.contains("network is unreachable")
    }

    /**
     * Dynamically delegates `SocketFactory` calls to the active physical LAN `Network` (Android Wi-Fi /
     * Ethernet) at socket creation time so network changes don't leave stale sockets cached.
     */
    private class DelegatingLanSocketFactory(
        private val lanBinding: LocalLanNetworkBinding
    ) : SocketFactory() {

        private fun delegate(): SocketFactory =
            lanBinding.directLanSocketFactory() ?: getDefault()

        override fun createSocket(): Socket = delegate().createSocket()

        override fun createSocket(host: String?, port: Int): Socket =
            delegate().createSocket(host, port)

        override fun createSocket(host: String?, port: Int, localHost: InetAddress?, localPort: Int): Socket =
            delegate().createSocket(host, port, localHost, localPort)

        override fun createSocket(host: InetAddress?, port: Int): Socket =
            delegate().createSocket(host, port)

        override fun createSocket(
            address: InetAddress?,
            port: Int,
            localAddress: InetAddress?,
            localPort: Int
        ): Socket = delegate().createSocket(address, port, localAddress, localPort)
    }
}
