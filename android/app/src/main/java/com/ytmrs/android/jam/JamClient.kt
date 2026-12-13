package com.ytmrs.android.jam

import android.content.Context
import android.util.Log
import com.ytmrs.android.R
import com.ytmrs.android.model.Link
import com.ytmrs.android.model.Thumb
import com.ytmrs.android.model.Track
import com.ytmrs.android.playback.PlayerController
import com.ytmrs.android.playback.PlayerUiState
import com.ytmrs.android.theme.localizedContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit
import kotlin.math.abs
import kotlin.random.Random

data class JamMember(
    val id: String,
    val name: String,
)

data class JamUiState(
    val active: Boolean = false,
    val connecting: Boolean = false,
    val reconnecting: Boolean = false,
    val code: String = "",
    val you: String = "",
    val hostId: String = "",
    val allowControl: Boolean = false,
    val allowQueue: Boolean = true,
    val guestWaitingLimit: Int? = 5,
    val members: List<JamMember> = emptyList(),
    val notice: String? = null,
    val error: String? = null,
) {
    val isHost: Boolean get() = you.isNotEmpty() && you == hostId
}

/**
 * Cliente WebSocket para "Escuchar juntos" fiel a `src/jam.rs`.
 */
class JamClient(
    private val appContext: Context,
    private val playerController: PlayerController,
) {
    companion object {
        private const val TAG = "YTM"
        private const val SERVER = "wss://ytm-rs-jam.grapedjuice.workers.dev"
        private const val ALPHABET = "ABCDEFGHJKMNPQRSTUVWXYZ23456789"
        private const val CODE_LEN = 6

        fun newCode(): String = buildString(CODE_LEN) {
            repeat(CODE_LEN) {
                append(ALPHABET[Random.nextInt(ALPHABET.length)])
            }
        }

        fun normalizeCode(raw: String): String? {
            val clean = raw.filter { !it.isWhitespace() && it != '-' }.uppercase()
            return clean.takeIf { it.length == CODE_LEN && it.all { ch -> ch in ALPHABET } }
        }

        fun shareLink(code: String): String = "https://richeledw.github.io/SONDA/jam/?c=$code"
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val http = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .build()

    private val _state = MutableStateFlow(JamUiState())
    val state: StateFlow<JamUiState> = _state.asStateFlow()

    private var ws: WebSocket? = null
    private var keepaliveJob: Job? = null
    private var hostSyncJob: Job? = null
    private var lastSyncedVid: String = ""
    private var lastSyncedPlaying: Boolean? = null
    private var lastSyncedQueueSize: Int = -1
    private var lastSyncedIndex: Int = -1
    private var applyingRemote = false
    private val guestAddedTracks = HashMap<String, MutableSet<String>>()

    fun startHost(displayName: String) {
        val code = newCode()
        connect(code = code, create = true, name = displayName.ifBlank { localizedContext(appContext).getString(R.string.jam_host_badge) })
    }

    fun joinRoom(rawCode: String, displayName: String) {
        val code = normalizeCode(rawCode)
        if (code == null) {
            _state.update { it.copy(error = localizedContext(appContext).getString(R.string.jam_code_length_error)) }
            return
        }
        connect(code = code, create = false, name = displayName.ifBlank { localizedContext(appContext).getString(R.string.jam_guest) })
    }

    fun setControl(allowControl: Boolean, allowQueue: Boolean) {
        if (!_state.value.isHost) return
        val json = JSONObject().apply {
            put("t", "control")
            put("on", allowControl)
            put("queue", allowQueue)
        }
        ws?.send(json.toString())
    }

    fun setGuestWaitingLimit(limit: Int?) {
        if (!_state.value.isHost) return
        _state.update { it.copy(guestWaitingLimit = limit) }
        sendHostState(playerController.state.value)
    }

    fun leaveOrEnd() {
        val current = _state.value
        if (current.active && current.isHost) {
            ws?.send(JSONObject().put("t", "end").toString())
        } else {
            ws?.send(JSONObject().put("t", "bye").toString())
        }
        cleanup()
    }

    fun clearError() {
        _state.update { it.copy(error = null, notice = null) }
    }

    private fun connect(code: String, create: Boolean, name: String) {
        cleanup()
        _state.value = JamUiState(active = true, connecting = true, code = code)

        val encodedName = URLEncoder.encode(name, "UTF-8")
        val url = "$SERVER/jam/$code?create=${if (create) "1" else "0"}&name=$encodedName&v=1"
        val req = Request.Builder().url(url).build()

        ws = http.newWebSocket(req, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                Log.d(TAG, "Jam conectado a sala $code")
                startKeepalive(webSocket)
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                if (text == "pong") return
                scope.launch { handleMessage(text) }
            }

            override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                webSocket.close(1000, null)
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                scope.launch {
                    if (_state.value.active) {
                        _state.value = JamUiState(notice = reason.ifBlank { null })
                        cleanupJobs()
                    }
                }
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                Log.w(TAG, "Jam error: ${t.message}")
                scope.launch {
                    _state.value = JamUiState(error = t.message ?: localizedContext(appContext).getString(R.string.jam_connection_error))
                    cleanupJobs()
                }
            }
        })
    }

    private fun startKeepalive(socket: WebSocket) {
        keepaliveJob?.cancel()
        keepaliveJob = scope.launch(Dispatchers.IO) {
            while (true) {
                delay(25_000L)
                socket.send("ping")
            }
        }
    }

    private fun startHostSync() {
        hostSyncJob?.cancel()
        hostSyncJob = scope.launch {
            var tickCounter = 0
            while (_state.value.active && _state.value.isHost) {
                val p = playerController.state.value
                val vid = p.currentTrack?.id?.takeIf(::isVideoId).orEmpty()
                val changed = vid.isNotEmpty() && (
                    vid != lastSyncedVid ||
                        p.isPlaying != lastSyncedPlaying ||
                        p.queue.size != lastSyncedQueueSize ||
                        p.queueIndex != lastSyncedIndex
                    )
                if (changed) {
                    sendHostState(p)
                    lastSyncedVid = vid
                    lastSyncedPlaying = p.isPlaying
                    lastSyncedQueueSize = p.queue.size
                    lastSyncedIndex = p.queueIndex
                    tickCounter = 0
                } else if (tickCounter >= 4 && vid.isNotEmpty()) {
                    sendHostTick(p)
                    tickCounter = 0
                }
                tickCounter++
                delay(500L)
            }
        }
    }

    private fun sendHostState(p: PlayerUiState) {
        val validAll = p.queue.filter { isVideoId(it.id) }
        val maxItems = 80
        val rawIdx = p.queueIndex.coerceAtLeast(0)
        val curId = p.currentTrack?.id?.takeIf { isVideoId(it) }
        val curInValid = curId?.let { id -> validAll.indexOfFirst { it.id == id } } ?: -1
        val anchor = if (curInValid >= 0) curInValid else rawIdx.coerceIn(0, (validAll.size - 1).coerceAtLeast(0))
        val windowStart = if (validAll.size > maxItems) (anchor - 10).coerceIn(0, validAll.size - maxItems) else 0
        val window = if (validAll.size > maxItems) validAll.subList(windowStart, windowStart + maxItems) else validAll
        val safeIdx = (anchor - windowStart).coerceIn(0, (window.size - 1).coerceAtLeast(0))
        val vid = window.getOrNull(safeIdx)?.id.orEmpty()

        if (window.isEmpty() || vid.isEmpty()) return

        val json = JSONObject().apply {
            put("t", "state")
            put("queue", JSONArray().apply { window.forEach { put(trackToJson(it)) } })
            put("index", safeIdx)
            put("by", JSONObject())
            put("owner", JSONObject())
            put("vid", vid)
            put("pos", p.positionMs.coerceAtLeast(0L))
            put("playing", p.isPlaying)
            put("guest_waiting", _state.value.guestWaitingLimit ?: JSONObject.NULL)
        }
        ws?.send(json.toString())
    }

    private fun sendHostTick(p: PlayerUiState) {
        val json = JSONObject().apply {
            put("t", "tick")
            put("vid", p.currentTrack?.id.orEmpty())
            put("pos", p.positionMs.coerceAtLeast(0L))
            put("playing", p.isPlaying)
            put("guest_waiting", _state.value.guestWaitingLimit ?: JSONObject.NULL)
        }
        ws?.send(json.toString())
    }

    private fun handleMessage(raw: String) {
        val obj = runCatching { JSONObject(raw) }.getOrNull() ?: return
        when (obj.optString("t")) {
            "welcome" -> {
                val you = obj.optString("you")
                val host = obj.optString("host")
                val control = obj.optBoolean("control", false)
                val queue = obj.optBoolean("queue", true)
                val members = parseMembers(obj.optJSONArray("members"))
                _state.update {
                    it.copy(
                        connecting = false,
                        reconnecting = false,
                        you = you,
                        hostId = host,
                        allowControl = control,
                        allowQueue = queue,
                        members = members,
                        error = null,
                    )
                }
                if (you == host) {
                    val p = playerController.state.value
                    val curVid = p.currentTrack?.id?.takeIf(::isVideoId).orEmpty()
                    if (curVid.isNotEmpty()) {
                        sendHostState(p)
                        lastSyncedVid = curVid
                        lastSyncedPlaying = p.isPlaying
                        lastSyncedQueueSize = p.queue.size
                        lastSyncedIndex = p.queueIndex
                    } else {
                        lastSyncedVid = ""
                        lastSyncedPlaying = null
                        lastSyncedQueueSize = -1
                        lastSyncedIndex = -1
                    }
                    startHostSync()
                } else {
                    obj.optJSONObject("state")?.let { applyRemoteState(it) }
                    obj.optJSONObject("tick")?.let { applyRemoteTick(it) }
                }
            }

            "members" -> {
                val host = obj.optString("host")
                val members = parseMembers(obj.optJSONArray("members"))
                val wasHost = _state.value.isHost
                _state.update { it.copy(hostId = host, members = members) }
                if (!wasHost && _state.value.isHost) {
                    sendHostState(playerController.state.value)
                    startHostSync()
                }
            }

            "control" -> {
                _state.update {
                    it.copy(
                        allowControl = obj.optBoolean("on", false),
                        allowQueue = obj.optBoolean("queue", true),
                    )
                }
            }

            "state" -> {
                if (!_state.value.isHost) {
                    applyRemoteState(obj)
                }
            }

            "tick" -> {
                if (!_state.value.isHost) {
                    applyRemoteTick(obj)
                }
            }

            "req" -> {
                if (_state.value.isHost) {
                    handleGuestRequest(obj.optString("from"), obj.optJSONObject("cmd"))
                }
            }

            "error" -> {
                val msg = obj.optString("msg").ifBlank { obj.optString("code") }
                _state.update { it.copy(connecting = false, error = msg) }
            }

            "ended" -> {
                cleanup()
                _state.update { it.copy(notice = localizedContext(appContext).getString(R.string.jam_host_ended)) }
            }
        }
    }

    private fun handleGuestRequest(fromId: String, cmd: JSONObject?) {
        if (cmd == null) return
        when (cmd.optString("k")) {
            "toggle" -> if (_state.value.allowControl) playerController.togglePlayPause()
            "skip" -> if (_state.value.allowControl) playerController.next()
            "prev" -> if (_state.value.allowControl) playerController.previous()
            "seek" -> if (_state.value.allowControl) playerController.seekTo(cmd.optLong("pos", 0L))
            "jump" -> if (_state.value.allowControl) playerController.jumpToQueue(cmd.optInt("index", 0))
            "add", "next" -> if (_state.value.allowQueue) {
                val track = cmd.optJSONObject("track")?.let(::jsonToTrack) ?: return
                val cur = playerController.state.value
                val limit = _state.value.guestWaitingLimit
                if (limit != null && fromId.isNotEmpty() && fromId != _state.value.hostId) {
                    val waitingIds = cur.queue.drop((cur.queueIndex + 1).coerceAtLeast(0)).mapTo(HashSet()) { it.id }
                    val tracked = guestAddedTracks.getOrPut(fromId) { mutableSetOf() }
                    tracked.retainAll(waitingIds)
                    if (tracked.size >= limit) return
                    tracked.add(track.id)
                }
                val nextQueue = cur.queue + track
                playerController.playList(nextQueue, cur.queueIndex.coerceAtLeast(0))
            }
        }
    }

    private fun applyRemoteState(obj: JSONObject) {
        val queueArr = obj.optJSONArray("queue") ?: return
        val tracks = buildList {
            for (i in 0 until queueArr.length()) {
                queueArr.optJSONObject(i)?.let(::jsonToTrack)?.let(::add)
            }
        }
        val idx = obj.optInt("index", 0).coerceIn(0, (tracks.size - 1).coerceAtLeast(0))
        val pos = obj.optLong("pos", 0L)
        val playing = obj.optBoolean("playing", false)
        val vid = obj.optString("vid")
        val guestLimit = if (obj.has("guest_waiting")) {
            if (obj.isNull("guest_waiting")) null else obj.optInt("guest_waiting", 5).coerceAtLeast(1)
        } else {
            5
        }
        _state.update { it.copy(guestWaitingLimit = guestLimit) }

        if (tracks.isEmpty() || vid.isEmpty()) return
        val cur = playerController.state.value
        if (cur.currentTrack?.id != vid || cur.queue.size != tracks.size) {
            applyingRemote = true
            playerController.playList(tracks, idx)
            if (pos > 1500L) {
                playerController.seekTo(pos)
            }
            if (!playing) {
                playerController.togglePlayPause()
            }
            applyingRemote = false
        } else {
            syncPlayAndPos(playing, pos)
        }
    }

    private fun applyRemoteTick(obj: JSONObject) {
        val vid = obj.optString("vid")
        if (vid.isEmpty()) return
        val cur = playerController.state.value
        if (cur.currentTrack?.id != vid) return
        val pos = obj.optLong("pos", 0L)
        val playing = obj.optBoolean("playing", false)
        syncPlayAndPos(playing, pos)
    }

    private fun syncPlayAndPos(playing: Boolean, pos: Long) {
        val cur = playerController.state.value
        if (cur.isPlaying != playing) {
            playerController.togglePlayPause()
        }
        if (abs(cur.positionMs - pos) > 2000L) {
            playerController.seekTo(pos)
        }
    }

    private fun parseMembers(arr: JSONArray?): List<JamMember> {
        if (arr == null) return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                val m = arr.optJSONObject(i) ?: continue
                add(JamMember(id = m.optString("id"), name = m.optString("name")))
            }
        }
    }

    private fun isVideoId(id: String): Boolean =
        id.length == 11 && id.all { it.isLetterOrDigit() || it == '-' || it == '_' }

    private fun isYoutubeImage(url: String): Boolean {
        if (!url.startsWith("https://")) return false
        val host = url.removePrefix("https://").substringBefore('/').substringBefore('?').substringBefore('#')
        return host == "ytimg.com" || host.endsWith(".ytimg.com") ||
            host == "googleusercontent.com" || host.endsWith(".googleusercontent.com") ||
            host == "ggpht.com" || host.endsWith(".ggpht.com")
    }

    private fun trackToJson(t: Track): JSONObject = JSONObject().apply {
        put("id", t.id)
        put("title", t.title)
        put("artists", JSONArray().apply {
            t.artists.forEach { a ->
                put(JSONObject().put("name", a.name).apply { a.id?.let { put("id", it) } })
            }
        })
        t.durationSec?.let { put("duration", it) }
        put("thumbs", JSONArray().apply {
            t.thumbs.filter { isYoutubeImage(it.url) }.forEach { th ->
                put(JSONObject().put("url", th.url).put("width", th.width).put("height", th.height))
            }
        })
    }

    private fun jsonToTrack(o: JSONObject): Track? {
        val id = o.optString("id").takeIf(::isVideoId) ?: return null
        val title = o.optString("title").ifBlank { return null }
        val artistsArr = o.optJSONArray("artists")
        val artists = buildList {
            if (artistsArr != null) {
                for (i in 0 until artistsArr.length()) {
                    val a = artistsArr.optJSONObject(i) ?: continue
                    add(Link(name = a.optString("name"), id = a.optString("id").takeIf { it.isNotEmpty() }))
                }
            }
        }
        val thumbsArr = o.optJSONArray("thumbs")
        val thumbs = buildList {
            if (thumbsArr != null) {
                for (i in 0 until thumbsArr.length()) {
                    val th = thumbsArr.optJSONObject(i) ?: continue
                    val u = th.optString("url")
                    if (isYoutubeImage(u)) {
                        add(Thumb(url = u, width = th.optInt("width", 0), height = th.optInt("height", 0)))
                    }
                }
            }
        }
        val dur = when {
            o.has("duration") && !o.isNull("duration") -> o.optInt("duration")
            o.has("duration_sec") && !o.isNull("duration_sec") -> o.optInt("duration_sec")
            else -> null
        }
        return Track(id = id, title = title, artists = artists, durationSec = dur, thumbs = thumbs)
    }

    private fun cleanupJobs() {
        keepaliveJob?.cancel()
        keepaliveJob = null
        hostSyncJob?.cancel()
        hostSyncJob = null
    }

    private fun cleanup() {
        cleanupJobs()
        ws?.close(1000, "bye")
        ws = null
        _state.value = JamUiState()
    }
}
