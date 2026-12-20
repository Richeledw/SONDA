package com.ytmrs.android.cast

import android.content.Context
import android.net.Uri
import android.util.Log
import com.ytmrs.android.network.SharedHttpClient
import okhttp3.Request
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.Inet4Address
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Proxy HTTP ligero en la red Wi-Fi local para servir el audio (.m4a AAC) al televisor
 * Chromecast / Android TV con soporte de Range (seek) y sin bloqueos 403/User-Agent.
 */
class SondaCastProxyServer(private val appContext: Context) {
    companion object {
        private const val TAG = "YTM"
    }

    data class StreamTarget(
        val token: String,
        val localUri: Uri?,
        val remoteUrl: String?,
        val userAgent: String,
        val mimeType: String,
        val totalBytes: Long,
    )

    private val running = AtomicBoolean(false)
    private var serverSocket: ServerSocket? = null
    private val acceptExecutor = Executors.newSingleThreadExecutor()
    private val clientExecutor = Executors.newCachedThreadPool()

    @Volatile
    private var activeTarget: StreamTarget? = null

    fun ensureStarted(): Int {
        serverSocket?.let { if (!it.isClosed) return it.localPort }
        val sock = ServerSocket(0)
        serverSocket = sock
        running.set(true)
        acceptExecutor.execute {
            while (running.get() && !sock.isClosed) {
                try {
                    val client = sock.accept()
                    clientExecutor.execute { handleClient(client) }
                } catch (_: Exception) {
                    if (!running.get()) break
                }
            }
        }
        return sock.localPort
    }

    fun registerStream(target: StreamTarget): String? {
        val port = runCatching { ensureStarted() }.getOrNull() ?: return null
        val ip = findLanIpv4() ?: return null
        activeTarget = target
        return "http://$ip:$port/stream/${target.token}"
    }

    fun stop() {
        running.set(false)
        activeTarget = null
        runCatching { serverSocket?.close() }
        serverSocket = null
    }

    private fun handleClient(socket: Socket) {
        socket.use { sock ->
            try {
                sock.soTimeout = 15_000
                val reader = BufferedReader(InputStreamReader(sock.getInputStream()))
                val requestLine = reader.readLine() ?: return
                var rangeHeader: String? = null
                while (true) {
                    val line = reader.readLine() ?: break
                    if (line.isEmpty()) break
                    if (line.startsWith("Range:", ignoreCase = true)) {
                        rangeHeader = line.substringAfter(':').trim()
                    }
                }
                val target = activeTarget
                val out = sock.getOutputStream()
                if (target == null || !requestLine.contains(target.token)) {
                    out.write("HTTP/1.1 404 Not Found\r\nContent-Length: 0\r\nConnection: close\r\n\r\n".toByteArray())
                    out.flush()
                    return
                }

                if (target.localUri != null) {
                    serveLocalUri(target, target.localUri, rangeHeader, out)
                } else if (target.remoteUrl != null) {
                    serveRemoteUrl(target, target.remoteUrl, rangeHeader, out)
                }
            } catch (e: Exception) {
                Log.d(TAG, "CastProxy client closed: ${e.message}")
            }
        }
    }

    private fun serveLocalUri(
        target: StreamTarget,
        uri: Uri,
        rangeHeader: String?,
        out: java.io.OutputStream,
    ) {
        val afd = appContext.contentResolver.openAssetFileDescriptor(uri, "r") ?: return
        afd.use { fd ->
            val total = fd.length.takeIf { it > 0L } ?: target.totalBytes
            val (start, end) = parseRange(rangeHeader, total)
            val contentLength = (end - start + 1L).coerceAtLeast(0L)
            val isPartial = rangeHeader != null && total > 0L

            val headers = buildString {
                append(if (isPartial) "HTTP/1.1 206 Partial Content\r\n" else "HTTP/1.1 200 OK\r\n")
                append("Content-Type: ${target.mimeType}\r\n")
                append("Accept-Ranges: bytes\r\n")
                append("Access-Control-Allow-Origin: *\r\n")
                if (total > 0L) {
                    append("Content-Length: $contentLength\r\n")
                    if (isPartial) {
                        append("Content-Range: bytes $start-$end/$total\r\n")
                    }
                }
                append("Connection: close\r\n\r\n")
            }
            out.write(headers.toByteArray())
            fd.createInputStream().use { input ->
                if (start > 0L) {
                    var toSkip = start
                    while (toSkip > 0L) {
                        val skipped = input.skip(toSkip)
                        if (skipped <= 0L) break
                        toSkip -= skipped
                    }
                }
                val buf = ByteArray(32 * 1024)
                var remaining = if (total > 0L) contentLength else Long.MAX_VALUE
                while (remaining > 0L) {
                    val n = input.read(buf, 0, minOf(buf.size.toLong(), remaining).toInt())
                    if (n <= 0) break
                    out.write(buf, 0, n)
                    remaining -= n
                }
                out.flush()
            }
        }
    }

    private fun serveRemoteUrl(
        target: StreamTarget,
        url: String,
        rangeHeader: String?,
        out: java.io.OutputStream,
    ) {
        val reqBuilder = Request.Builder()
            .url(url)
            .header("User-Agent", target.userAgent)
        if (!rangeHeader.isNullOrBlank()) {
            reqBuilder.header("Range", rangeHeader)
        }
        SharedHttpClient.client.newCall(reqBuilder.build()).execute().use { resp ->
            val statusLine = if (resp.code == 206) "HTTP/1.1 206 Partial Content" else "HTTP/1.1 ${resp.code} OK"
            val headers = buildString {
                append("$statusLine\r\n")
                append("Content-Type: ${target.mimeType}\r\n")
                append("Accept-Ranges: bytes\r\n")
                append("Access-Control-Allow-Origin: *\r\n")
                resp.header("Content-Length")?.let { append("Content-Length: $it\r\n") }
                resp.header("Content-Range")?.let { append("Content-Range: $it\r\n") }
                append("Connection: close\r\n\r\n")
            }
            out.write(headers.toByteArray())
            val body = resp.body?.byteStream() ?: return
            val buf = ByteArray(32 * 1024)
            while (true) {
                val n = body.read(buf)
                if (n <= 0) break
                out.write(buf, 0, n)
            }
            out.flush()
        }
    }

    private fun parseRange(header: String?, total: Long): Pair<Long, Long> {
        if (header.isNullOrBlank() || !header.startsWith("bytes=") || total <= 0L) {
            return 0L to (total - 1L).coerceAtLeast(0L)
        }
        val spec = header.removePrefix("bytes=").substringBefore(',').trim()
        val parts = spec.split('-')
        val start = parts.getOrNull(0)?.toLongOrNull()?.coerceIn(0L, (total - 1L).coerceAtLeast(0L)) ?: 0L
        val end = parts.getOrNull(1)?.toLongOrNull()?.coerceIn(start, (total - 1L).coerceAtLeast(start))
            ?: (total - 1L).coerceAtLeast(start)
        return start to end
    }

    private fun findLanIpv4(): String? {
        return runCatching {
            val ifaces = NetworkInterface.getNetworkInterfaces()?.toList().orEmpty()
            for (iface in ifaces) {
                if (!iface.isUp || iface.isLoopback) continue
                for (addr in iface.inetAddresses.toList()) {
                    if (addr is Inet4Address && !addr.isLoopbackAddress && addr.isSiteLocalAddress) {
                        return addr.hostAddress
                    }
                }
            }
            null
        }.getOrNull()
    }
}
