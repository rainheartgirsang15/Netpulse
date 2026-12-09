package com.example.network

import com.example.data.model.CheckMethod
import com.example.data.model.ServerTargetEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.ConnectException
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import java.net.SocketTimeoutException
import java.net.URI
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit
import javax.net.ssl.SSLException

data class ProbeResult(
    val isUp: Boolean,
    val latencyMs: Long?,
    val httpCode: Int? = null,
    val errorMessage: String? = null
)

class NetworkMonitorEngine {

    private val baseClient: OkHttpClient = OkHttpClient.Builder()
        .followRedirects(true)
        .followSslRedirects(true)
        .retryOnConnectionFailure(false)
        .build()

    suspend fun probe(server: ServerTargetEntity): ProbeResult = withContext(Dispatchers.IO) {
        when (server.checkMethod) {
            CheckMethod.HTTP_GET -> probeHttp(server.address, server.timeoutMs)
            CheckMethod.TCP_PORT -> probeTcp(server.address, server.port, server.timeoutMs)
            CheckMethod.ICMP_PING -> probePing(server.address, server.timeoutMs)
        }
    }

    private fun probeHttp(rawAddress: String, timeoutMs: Int): ProbeResult {
        val url = normalizeHttpUrl(rawAddress)
        val client = baseClient.newBuilder()
            .connectTimeout(timeoutMs.toLong(), TimeUnit.MILLISECONDS)
            .readTimeout(timeoutMs.toLong(), TimeUnit.MILLISECONDS)
            .callTimeout((timeoutMs + 1000).toLong(), TimeUnit.MILLISECONDS)
            .build()

        val request = Request.Builder()
            .url(url)
            .header("User-Agent", "NetPulse-Monitor/1.0")
            .get()
            .build()

        val startNanos = System.nanoTime()
        return try {
            client.newCall(request).execute().use { response ->
                val elapsedMs = ((System.nanoTime() - startNanos) / 1_000_000L).coerceAtLeast(1L)
                val code = response.code
                if (code in 200..399) {
                    ProbeResult(isUp = true, latencyMs = elapsedMs, httpCode = code)
                } else {
                    ProbeResult(
                        isUp = false,
                        latencyMs = elapsedMs,
                        httpCode = code,
                        errorMessage = "HTTP $code ${response.message}".trim()
                    )
                }
            }
        } catch (e: Exception) {
            ProbeResult(
                isUp = false,
                latencyMs = null,
                errorMessage = humanizeNetworkError(e)
            )
        }
    }

    private fun probeTcp(rawAddress: String, port: Int, timeoutMs: Int): ProbeResult {
        val host = extractHost(rawAddress)
        val safePort = port.coerceIn(1, 65535)
        val startNanos = System.nanoTime()
        return try {
            Socket().use { socket ->
                socket.connect(InetSocketAddress(host, safePort), timeoutMs)
            }
            val elapsedMs = ((System.nanoTime() - startNanos) / 1_000_000L).coerceAtLeast(1L)
            ProbeResult(isUp = true, latencyMs = elapsedMs)
        } catch (e: Exception) {
            ProbeResult(
                isUp = false,
                latencyMs = null,
                errorMessage = "${humanizeNetworkError(e)} (Port $safePort)"
            )
        }
    }

    private fun probePing(rawAddress: String, timeoutMs: Int): ProbeResult {
        val host = extractHost(rawAddress)
        val startNanos = System.nanoTime()
        return try {
            val inet = InetAddress.getByName(host)
            val reachable = inet.isReachable(timeoutMs)
            val elapsedMs = ((System.nanoTime() - startNanos) / 1_000_000L).coerceAtLeast(1L)
            if (reachable) {
                ProbeResult(isUp = true, latencyMs = elapsedMs)
            } else {
                // Fallback TCP probe on 443 / 80 if ICMP is blocked by carrier/firewall
                val tcpFallback = tryTcpAny(host, timeoutMs)
                if (tcpFallback != null) {
                    tcpFallback
                } else {
                    ProbeResult(
                        isUp = false,
                        latencyMs = null,
                        errorMessage = "Host tidak merespons (Timeout ${timeoutMs}ms)"
                    )
                }
            }
        } catch (e: Exception) {
            ProbeResult(
                isUp = false,
                latencyMs = null,
                errorMessage = humanizeNetworkError(e)
            )
        }
    }

    private fun tryTcpAny(host: String, timeoutMs: Int): ProbeResult? {
        for (fallbackPort in listOf(443, 80)) {
            val startNanos = System.nanoTime()
            try {
                Socket().use { socket ->
                    socket.connect(InetSocketAddress(host, fallbackPort), timeoutMs / 2)
                }
                val elapsedMs = ((System.nanoTime() - startNanos) / 1_000_000L).coerceAtLeast(1L)
                return ProbeResult(isUp = true, latencyMs = elapsedMs)
            } catch (_: Exception) {
                // Try next port
            }
        }
        return null
    }

    private fun humanizeNetworkError(error: Exception): String {
        return when (error) {
            is UnknownHostException -> "DNS gagal: Host tidak ditemukan"
            is SocketTimeoutException -> "Koneksi timeout"
            is ConnectException -> "Koneksi ditolak oleh server"
            is SSLException -> "Error SSL/TLS sertifikat"
            else -> error.localizedMessage?.take(120) ?: "Server tidak dapat dijangkau"
        }
    }

    companion object {
        fun normalizeHttpUrl(raw: String): String {
            val trimmed = raw.trim()
            return if (trimmed.startsWith("http://", ignoreCase = true) ||
                trimmed.startsWith("https://", ignoreCase = true)
            ) {
                trimmed
            } else {
                "https://$trimmed"
            }
        }

        fun extractHost(raw: String): String {
            val trimmed = raw.trim()
            if (trimmed.contains("://")) {
                return try {
                    URI(trimmed).host ?: trimmed.substringAfter("://").substringBefore("/").substringBefore(":")
                } catch (_: Exception) {
                    trimmed.substringAfter("://").substringBefore("/").substringBefore(":")
                }
            }
            return trimmed.substringBefore("/").substringBefore(":")
        }
    }
}
