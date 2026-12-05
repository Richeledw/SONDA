package com.ytmrs.android.playback

import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference
import kotlin.math.min

/**
 * Buffer HTTP progresivo por bloques paralelo, fiel a `src/stream.rs`:
 * - Bloque inicial: 64 KiB (`FIRST`)
 * - Bloques siguientes: 256 KiB (`BLOCK`)
 * - 4 workers concurrentes (`WORKERS = 4`)
 * - 6 reintentos (`RETRIES = 6`)
 * - Stall timeout: 20 s (`STALL_MS`)
 * - Prefetch: `HEAD_BLOCKS = 2` hasta que un lector abre el buffer
 * - Refresco de URL en HTTP 403 hasta `MAX_REFRESHES = 2` veces
 * - Fallback a segundo host `googlevideo` (`mn` + `fvip`) si un host falla/stallea
 */
class StreamBuffer(
    val totalBytes: Long,
    val durationMs: Long,
    val opus: Boolean,
    initialUrl: String,
    private val userAgent: String,
    headOnly: Boolean = false,
    private val refreshUrl: (suspend () -> String)? = null,
    private val onRefused403: (() -> Unit)? = null,
) {
    companion object {
        private const val TAG = "YTM"
        const val FIRST: Long = 64L * 1024L
        const val BLOCK: Long = 256L * 1024L
        const val WORKERS = 4
        const val RETRIES = 6
        const val STALL_MS = 20_000L
        const val MAX_REFRESHES = 2
        const val HEAD_BLOCKS = 2
        const val WINDOWED_FROM: Long = 40L * 1024L * 1024L
        const val AHEAD = 40
        const val BEHIND = 8

        fun blockStart(idx: Int): Long =
            if (idx == 0) 0L else FIRST + (idx.toLong() - 1L) * BLOCK

        fun blockOf(pos: Long): Int =
            if (pos < FIRST) 0 else 1 + ((pos - FIRST) / BLOCK).toInt()

        fun blockCount(total: Long): Int =
            if (total <= 0L) 0 else blockOf(total - 1L) + 1

        fun secondHost(url: String): String? {
            val afterScheme = url.substringAfter("://", "")
            if (afterScheme.isEmpty()) return null
            val host = afterScheme.substringBefore('/').substringBefore(':').substringBefore('?')
            if (!host.endsWith(".googlevideo.com")) return null

            fun param(name: String): String? {
                val query = url.substringAfter('?', "")
                val qMatch = query.split('&')
                    .firstOrNull { it.startsWith("$name=") }
                    ?.removePrefix("$name=")
                if (qMatch != null) return qMatch
                val pathParts = url.substringBefore('?').split('/')
                val idx = pathParts.indexOf(name)
                return if (idx != -1 && idx + 1 < pathParts.size) pathParts[idx + 1] else null
            }

            val mn = param("mn")?.replace("%2C", ",")?.replace("%2c", ",") ?: return null
            val cluster = mn.split(',').getOrNull(1) ?: return null
            val server = param("fvip") ?: return null
            if (!cluster.startsWith("sn-") || server.any { !it.isDigit() }) return null
            val next = "rr$server---$cluster.googlevideo.com"
            return if (next != host) url.replaceFirst("//$host", "//$next") else null
        }
    }

    private val lock = Object()
    private val nBlocks = blockCount(totalBytes)
    private val blocks = arrayOfNulls<ByteArray>(nBlocks)
    private val inFlight = BooleanArray(nBlocks)
    private val ever = BooleanArray(nBlocks)
    private var fetchedCount = 0
    private var wantBlock = 0
    private var limitBlocks = if (headOnly) min(HEAD_BLOCKS, nBlocks) else nBlocks
    private var windowed = totalBytes > WINDOWED_FROM
    private var cancelled = false
    private var errorMsg: String? = null
    private val refusedFlag = AtomicBoolean(false)

    private val urlRef = AtomicReference(initialUrl)
    val createdAtMs: Long = System.currentTimeMillis()
    private val refreshCount = AtomicInteger(0)
    private val activeWorkersCount = AtomicInteger(0)
    @Volatile
    private var lastHttpCode: Int = 0
    @Volatile
    private var lastBlockReport: String = "-"
    private val urlMutex = Mutex()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var downloadJob: Job? = null

    private val http = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(STALL_MS, TimeUnit.MILLISECONDS)
        .build()

    fun start() {
        if (downloadJob?.isActive == true || nBlocks == 0) return
        Log.d(TAG, "StreamBuffer inicio: $nBlocks bloques ($totalBytes bytes, limit=$limitBlocks, ua=${userAgent.take(32)}...)")
        downloadJob = scope.launch {
            val workers = List(WORKERS) { workerIdx ->
                launch { workerLoop(workerIdx) }
            }
            workers.forEach { it.join() }
        }
    }

    fun liftLimit() {
        val needRestart: Boolean
        synchronized(lock) {
            if (limitBlocks < nBlocks) {
                limitBlocks = nBlocks
                Log.d(TAG, "StreamBuffer: prefetch promovido a descarga completa ($nBlocks bloques)")
                lock.notifyAll()
            }
            needRestart = !cancelled && errorMsg == null && downloadJob?.isActive != true && fetchedCount < nBlocks
        }
        if (needRestart) {
            start()
        }
    }

    fun cancel() {
        synchronized(lock) {
            cancelled = true
            lock.notifyAll()
        }
        downloadJob?.cancel()
    }

    fun isUsable(): Boolean = synchronized(lock) {
        !cancelled && errorMsg == null
    }

    fun isRefused(): Boolean = refusedFlag.get()

    /** Solo lectura para diagnóstico: bytes descargados totales, cabeza (bloques 0..1) y resto. */
    fun statsSnapshot(): Triple<Long, Long, Long> = synchronized(lock) {
        var head = 0L
        var rest = 0L
        for (i in 0 until nBlocks) {
            val sz = blocks[i]?.size?.toLong() ?: 0L
            if (i < HEAD_BLOCKS) head += sz else rest += sz
        }
        Triple(head + rest, head, rest)
    }

    fun detailedDiag(): String {
        val (total, head, rest) = statsSnapshot()
        val ageSec = (System.currentTimeMillis() - createdAtMs) / 1000L
        val kbps = if (durationMs > 0L) ((totalBytes * 8.0) / durationMs).toInt() else 0
        val jobActive = downloadJob?.isActive == true
        return "dl=${total}B(head=${head}B,rest=${rest}B) workers=${activeWorkersCount.get()} jobActive=$jobActive lastHttp=$lastHttpCode lastBlk=$lastBlockReport urlAge=${ageSec}s rate=${kbps}kbps opus=$opus"
    }

    fun readAt(pos: Long, out: ByteArray, offset: Int, length: Int): Int {
        if (pos >= totalBytes) return -1
        val bIdx = blockOf(pos)
        val inBlockOffset = (pos - blockStart(bIdx)).toInt()

        val data = waitForBlock(bIdx)
        val avail = data.size - inBlockOffset
        val toCopy = min(length, avail)
        System.arraycopy(data, inBlockOffset, out, offset, toCopy)
        return toCopy
    }

    private fun waitForBlock(idx: Int): ByteArray {
        synchronized(lock) {
            wantBlock = idx
            if (limitBlocks < nBlocks) {
                limitBlocks = nBlocks
            }
            lock.notifyAll()
            while (true) {
                if (cancelled) throw IOException("Stream cancelado")
                errorMsg?.let { throw IOException(it) }
                val b = blocks[idx]
                if (b != null) return b
                lock.wait(500)
            }
        }
    }

    private fun claimNextBlock(): Int? {
        synchronized(lock) {
            while (true) {
                if (cancelled || errorMsg != null) return null
                val start = wantBlock.coerceIn(0, (nBlocks - 1).coerceAtLeast(0))
                var missing = false
                for (offset in 0 until nBlocks) {
                    val i = (start + offset) % nBlocks
                    if (blocks[i] != null || inFlight[i]) continue
                    missing = true
                    if (i < limitBlocks && inWindow(i)) {
                        inFlight[i] = true
                        return i
                    }
                }
                if (!missing && !windowed) return null
                lock.wait(300)
            }
        }
    }

    private fun inWindow(idx: Int): Boolean {
        if (!windowed) return true
        return idx + BEHIND >= wantBlock && idx < wantBlock + AHEAD
    }

    private fun putBlock(idx: Int, data: ByteArray) {
        synchronized(lock) {
            blocks[idx] = data
            inFlight[idx] = false
            if (!ever[idx]) {
                ever[idx] = true
                fetchedCount++
            }
            if (windowed) {
                for (i in 0 until nBlocks) {
                    if (blocks[i] != null && !inWindow(i)) {
                        blocks[i] = null
                    }
                }
            }
            if (fetchedCount == nBlocks || idx == 0) {
                Log.d(TAG, "StreamBuffer bloque $idx/$nBlocks (${data.size} B, total=$fetchedCount/$nBlocks)")
            }
            lock.notifyAll()
        }
    }

    private fun releaseInFlight(idx: Int) {
        synchronized(lock) {
            inFlight[idx] = false
            lock.notifyAll()
        }
    }

    private fun fail(reason: String, refused: Boolean) {
        com.ytmrs.android.diag.SondaLogBuffer.e(TAG, "StreamBuffer fallo (refused=$refused): $reason")
        if (refused) {
            refusedFlag.set(true)
            onRefused403?.invoke()
        }
        synchronized(lock) {
            if (errorMsg == null) errorMsg = reason
            lock.notifyAll()
        }
    }

    private suspend fun workerLoop(workerId: Int) {
        activeWorkersCount.incrementAndGet()
        try {
            while (true) {
                val idx = claimNextBlock() ?: return
                val rangeStart = blockStart(idx)
                val rangeEnd = min(blockStart(idx + 1), totalBytes) - 1L
                var ok = false
                var lastErr = "Error descargando bloque $idx"

                for (attempt in 0..RETRIES) {
                    if (!isUsable()) {
                        releaseInFlight(idx)
                        return
                    }
                    val currentUrl = urlRef.get()
                    val rangedUrl = appendRange(currentUrl, rangeStart, rangeEnd)
                    try {
                        val bytes = fetchRange(rangedUrl)
                        lastBlockReport = "b$idx:${bytes.size}B"
                        putBlock(idx, bytes)
                        ok = true
                        break
                    } catch (e: Http403Exception) {
                        lastErr = "HTTP 403 en bloque $idx"
                        lastBlockReport = "b$idx:403"
                        com.ytmrs.android.diag.SondaLogBuffer.w(TAG, "Worker $workerId: HTTP 403 en bloque $idx (intento $attempt)")
                        val renewed = renewUrl(currentUrl)
                        if (!renewed) {
                            fail("HTTP 403 rechazado tras $MAX_REFRESHES refrescos", refused = true)
                            releaseInFlight(idx)
                            return
                        }
                    } catch (e: Exception) {
                        lastErr = e.message ?: "Error de red"
                        lastBlockReport = "b$idx:err"
                        Log.w(TAG, "Worker $workerId: fallo bloque $idx intento $attempt: $lastErr")
                        val fallback = secondHost(currentUrl)
                        if (fallback != null && urlRef.compareAndSet(currentUrl, fallback)) {
                            Log.w(TAG, "StreamBuffer: cambiando a segundo host googlevideo")
                        }
                        if (attempt < RETRIES) {
                            delay(400L * (attempt + 1))
                        }
                    }
                }

                if (!ok) {
                    releaseInFlight(idx)
                    fail(lastErr, refused = false)
                    return
                }
            }
        } finally {
            activeWorkersCount.decrementAndGet()
        }
    }

    private suspend fun renewUrl(seenUrl: String): Boolean = urlMutex.withLock {
        if (urlRef.get() != seenUrl) return@withLock true
        val refresher = refreshUrl ?: return@withLock false
        if (refreshCount.get() >= MAX_REFRESHES) return@withLock false
        return@withLock try {
            val fresh = refresher()
            urlRef.set(fresh)
            refreshCount.incrementAndGet()
            com.ytmrs.android.diag.SondaLogBuffer.i(TAG, "StreamBuffer: URL refrescada tras 403 (#${refreshCount.get()})")
            true
        } catch (e: Exception) {
            com.ytmrs.android.diag.SondaLogBuffer.w(TAG, "StreamBuffer: fallo refrescando URL: ${e.message}")
            false
        }
    }

    private fun appendRange(url: String, start: Long, end: Long): String {
        val sep = if ('?' in url) '&' else '?'
        return "$url${sep}range=$start-$end"
    }

    private fun fetchRange(url: String): ByteArray {
        val req = Request.Builder()
            .url(url)
            .get()
            .header("User-Agent", userAgent)
            .build()
        http.newCall(req).execute().use { resp ->
            lastHttpCode = resp.code
            if (resp.code == 403) throw Http403Exception()
            if (!resp.isSuccessful) throw IOException("HTTP ${resp.code}")
            return resp.body?.bytes() ?: throw IOException("Respuesta vacía")
        }
    }

    private class Http403Exception : IOException("HTTP 403")
}
