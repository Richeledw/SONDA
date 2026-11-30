package com.ytmrs.android.transfer

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import com.ytmrs.android.R
import com.ytmrs.android.model.SearchFilter
import com.ytmrs.android.model.Track
import com.ytmrs.android.network.SharedHttpClient
import com.ytmrs.android.network.YtmApi
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.Request
import org.json.JSONObject

data class SpotifyTrackItem(
    val title: String,
    val artist: String,
    val durationSec: Int? = null,
)

data class SpotifyPlaylistData(
    val name: String,
    val tracks: List<SpotifyTrackItem>,
)

sealed interface SpotifyTransferState {
    data object Idle : SpotifyTransferState
    data class Running(
        val playlistName: String,
        val processed: Int,
        val total: Int,
        val matched: Int,
    ) : SpotifyTransferState

    data class Completed(
        val playlistName: String,
        val playlistId: String?,
        val matched: Int,
        val total: Int,
        val unmatchedTitles: List<String>,
    ) : SpotifyTransferState

    data class Error(val message: String) : SpotifyTransferState
}

/**
 * Importador de listas públicas (sin login vía embed JSON) y privadas/favoritas (con cookie `sp_dc`)
 * desde Spotify hacia SONDA, ejecutado en segundo plano con notificación de progreso.
 */
object SpotifyImporter {
    private const val TAG = "YTM"
    private const val PREFS = "sonda_spotify_prefs"
    private const val KEY_SP_DC = "sp_dc"
    private const val CHANNEL_IMPORT = "sonda_import"
    private const val NOTIF_ID = 902
    private const val UA =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/140.0.0.0 Safari/537.36"

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var transferJob: Job? = null

    private val _spDc = MutableStateFlow<String?>(null)
    val spDc: StateFlow<String?> = _spDc.asStateFlow()

    private val _state = MutableStateFlow<SpotifyTransferState>(SpotifyTransferState.Idle)
    val state: StateFlow<SpotifyTransferState> = _state.asStateFlow()

    fun init(context: Context) {
        val saved = context.applicationContext
            .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_SP_DC, null)
            ?.takeIf { it.isNotBlank() }
        _spDc.value = saved
    }

    fun saveSpDc(context: Context, cookieValue: String) {
        context.applicationContext
            .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_SP_DC, cookieValue)
            .apply()
        _spDc.value = cookieValue
    }

    fun signOut(context: Context) {
        context.applicationContext
            .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .remove(KEY_SP_DC)
            .apply()
        _spDc.value = null
    }

    fun resetState() {
        if (_state.value !is SpotifyTransferState.Running) {
            _state.value = SpotifyTransferState.Idle
        }
    }

    fun parsePlaylistId(raw: String): String? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null
        if (trimmed.equals("liked", ignoreCase = true) || trimmed.contains("/collection/tracks")) {
            return "LIKED"
        }
        trimmed.removePrefix("spotify:playlist:").takeIf { it != trimmed && it.isNotBlank() }?.let {
            return it.substringBefore('?')
        }
        val match = Regex("""open\.spotify\.com/(?:intl-[a-z-]+/)?playlist/([A-Za-z0-9]+)""")
            .find(trimmed)
        if (match != null) return match.groupValues[1]
        if (trimmed.matches(Regex("[A-Za-z0-9]{15,30}"))) return trimmed
        return null
    }

    fun startTransfer(
        context: Context,
        rawSource: String,
        ytmApi: YtmApi = YtmApi(),
    ) {
        val appCtx = context.applicationContext
        val sourceId = parsePlaylistId(rawSource)
        if (sourceId == null) {
            _state.value = SpotifyTransferState.Error("Enlace de lista de Spotify no válido.")
            return
        }
        if (sourceId == "LIKED" && _spDc.value.isNullOrBlank()) {
            _state.value = SpotifyTransferState.Error("Inicia sesión en Spotify para importar tus canciones favoritas.")
            return
        }

        transferJob?.cancel()
        transferJob = scope.launch {
            try {
                _state.value = SpotifyTransferState.Running("Leyendo lista de Spotify…", 0, 0, 0)
                val data = if (sourceId == "LIKED") {
                    fetchLikedWithCookie(_spDc.value!!)
                } else {
                    val cookie = _spDc.value
                    if (!cookie.isNullOrBlank()) {
                        runCatching { fetchPlaylistWithCookie(sourceId, cookie) }
                            .getOrElse { fetchPublicEmbedPlaylist(sourceId) }
                    } else {
                        fetchPublicEmbedPlaylist(sourceId)
                    }
                }

                if (data.tracks.isEmpty()) {
                    _state.value = SpotifyTransferState.Error("La lista no contiene canciones disponibles.")
                    return@launch
                }

                val total = data.tracks.size
                val matchedIds = ArrayList<String>(total)
                val unmatched = mutableListOf<String>()

                for ((idx, item) in data.tracks.withIndex()) {
                    _state.value = SpotifyTransferState.Running(
                        playlistName = data.name,
                        processed = idx,
                        total = total,
                        matched = matchedIds.size,
                    )
                    updateNotification(appCtx, "Importando ${data.name}", "${idx + 1}/$total · ${matchedIds.size} encontradas", idx + 1, total)
                    val query = "${item.title} ${item.artist}".trim()
                    val best = runCatching {
                        val candidates = ytmApi.searchTracks(query, SearchFilter.SONGS)
                        pickBestMatch(item, candidates)
                    }.getOrNull()
                    if (best != null) {
                        matchedIds.add(best.id)
                    } else {
                        unmatched.add("${item.title} — ${item.artist}")
                    }
                }

                var createdPlaylistId: String? = null
                if (matchedIds.isNotEmpty()) {
                    createdPlaylistId = runCatching {
                        val firstId = matchedIds.first()
                        val plId = ytmApi.createPlaylist(data.name, firstId)
                        if (matchedIds.size > 1) {
                            matchedIds.drop(1).chunked(40).forEach { chunk ->
                                ytmApi.addVideosToPlaylist(plId, chunk)
                            }
                        }
                        plId
                    }.onFailure { err ->
                        Log.w(TAG, "Error creando lista en cuenta: ${err.message}")
                    }.getOrNull()
                }

                _state.value = SpotifyTransferState.Completed(
                    playlistName = data.name,
                    playlistId = createdPlaylistId,
                    matched = matchedIds.size,
                    total = total,
                    unmatchedTitles = unmatched,
                )
                updateNotification(
                    appCtx,
                    "Importación completada: ${data.name}",
                    "${matchedIds.size} de $total canciones importadas",
                    total,
                    total,
                    ongoing = false,
                )
            } catch (e: Exception) {
                Log.e(TAG, "Spotify import error: ${e.message}", e)
                _state.value = SpotifyTransferState.Error(e.message ?: "Error al importar desde Spotify")
                updateNotification(appCtx, "Error al importar lista", e.message ?: "Inténtalo de nuevo", 0, 0, ongoing = false)
            }
        }
    }

    private fun pickBestMatch(item: SpotifyTrackItem, candidates: List<Track>): Track? {
        if (candidates.isEmpty()) return null
        val targetDur = item.durationSec ?: return candidates.first()
        return candidates.take(5).minByOrNull { cand ->
            val d = cand.durationSec ?: targetDur
            kotlin.math.abs(d - targetDur)
        } ?: candidates.first()
    }

    private suspend fun fetchPublicEmbedPlaylist(playlistId: String): SpotifyPlaylistData =
        withContext(Dispatchers.IO) {
            val url = "https://open.spotify.com/embed/playlist/$playlistId"
            val req = Request.Builder().url(url).header("User-Agent", UA).build()
            val html = SharedHttpClient.client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("No se pudo leer la lista pública (HTTP ${resp.code})")
                resp.body?.string() ?: error("Respuesta vacía de Spotify")
            }
            val startMarker = "<script id=\"__NEXT_DATA__\" type=\"application/json\">"
            val start = html.indexOf(startMarker)
            if (start == -1) error("No se encontraron datos de la lista (puede ser privada).")
            val jsonStart = start + startMarker.length
            val jsonEnd = html.indexOf("</script>", jsonStart)
            if (jsonEnd == -1) error("Formato inesperado de respuesta.")
            val root = JSONObject(html.substring(jsonStart, jsonEnd))
            val entity = root.optJSONObject("props")
                ?.optJSONObject("pageProps")
                ?.optJSONObject("state")
                ?.optJSONObject("data")
                ?.optJSONObject("entity")
                ?: error("No se pudo leer la lista.")
            val name = entity.optString("name").ifBlank { "Lista de Spotify" }
            val arr = entity.optJSONArray("trackList") ?: error("La lista está vacía.")
            val tracks = ArrayList<SpotifyTrackItem>(arr.length())
            for (i in 0 until arr.length()) {
                val t = arr.optJSONObject(i) ?: continue
                val title = t.optString("title").takeIf { it.isNotBlank() } ?: continue
                val artist = t.optString("subtitle").replace('\u00A0', ' ')
                val durSec = (t.optLong("duration", 0L) / 1000L).toInt().takeIf { it > 0 }
                tracks.add(SpotifyTrackItem(title = title, artist = artist, durationSec = durSec))
            }
            SpotifyPlaylistData(name = name, tracks = tracks)
        }

    private suspend fun fetchAccessToken(spDc: String): String = withContext(Dispatchers.IO) {
        val req = Request.Builder()
            .url("https://open.spotify.com/get_access_token?reason=transport&productType=web_player")
            .header("User-Agent", UA)
            .header("Cookie", "sp_dc=$spDc")
            .build()
        SharedHttpClient.client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) error("Sesión de Spotify expirada (HTTP ${resp.code})")
            val body = resp.body?.string() ?: error("Token vacío")
            val json = JSONObject(body)
            json.optString("accessToken").takeIf { it.isNotBlank() }
                ?: error("No se obtuvo token de Spotify")
        }
    }

    private suspend fun fetchPlaylistWithCookie(playlistId: String, spDc: String): SpotifyPlaylistData =
        withContext(Dispatchers.IO) {
            val token = fetchAccessToken(spDc)
            val metaReq = Request.Builder()
                .url("https://api.spotify.com/v1/playlists/$playlistId?fields=name,tracks.items(track(name,duration_ms,artists(name))),tracks.next")
                .header("Authorization", "Bearer $token")
                .header("User-Agent", UA)
                .build()
            val tracks = mutableListOf<SpotifyTrackItem>()
            var name = "Lista de Spotify"
            var nextUrl: String? = null
            SharedHttpClient.client.newCall(metaReq).execute().use { resp ->
                if (!resp.isSuccessful) error("HTTP ${resp.code}")
                val json = JSONObject(resp.body?.string() ?: "{}")
                name = json.optString("name").ifBlank { name }
                val tracksObj = json.optJSONObject("tracks")
                collectApiTrackItems(tracksObj?.optJSONArray("items"), tracks)
                nextUrl = tracksObj?.optString("next")?.takeIf { it.isNotBlank() && it != "null" }
            }
            while (nextUrl != null) {
                val req = Request.Builder()
                    .url(nextUrl!!)
                    .header("Authorization", "Bearer $token")
                    .header("User-Agent", UA)
                    .build()
                SharedHttpClient.client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) {
                        nextUrl = null
                        return@use
                    }
                    val json = JSONObject(resp.body?.string() ?: "{}")
                    collectApiTrackItems(json.optJSONArray("items"), tracks)
                    nextUrl = json.optString("next").takeIf { it.isNotBlank() && it != "null" }
                }
            }
            SpotifyPlaylistData(name = name, tracks = tracks)
        }

    private suspend fun fetchLikedWithCookie(spDc: String): SpotifyPlaylistData =
        withContext(Dispatchers.IO) {
            val token = fetchAccessToken(spDc)
            val tracks = mutableListOf<SpotifyTrackItem>()
            var nextUrl: String? = "https://api.spotify.com/v1/me/tracks?limit=50"
            var pages = 0
            while (nextUrl != null && pages < 20) {
                pages++
                val req = Request.Builder()
                    .url(nextUrl!!)
                    .header("Authorization", "Bearer $token")
                    .header("User-Agent", UA)
                    .build()
                SharedHttpClient.client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) error("No se pudieron leer tus favoritas (HTTP ${resp.code})")
                    val json = JSONObject(resp.body?.string() ?: "{}")
                    collectApiTrackItems(json.optJSONArray("items"), tracks)
                    nextUrl = json.optString("next").takeIf { it.isNotBlank() && it != "null" }
                }
            }
            SpotifyPlaylistData(name = "Favoritas de Spotify", tracks = tracks)
        }

    private fun collectApiTrackItems(arr: org.json.JSONArray?, out: MutableList<SpotifyTrackItem>) {
        if (arr == null) return
        for (i in 0 until arr.length()) {
            val track = arr.optJSONObject(i)?.optJSONObject("track") ?: continue
            val title = track.optString("name").takeIf { it.isNotBlank() } ?: continue
            val artistsArr = track.optJSONArray("artists")
            val artists = buildString {
                if (artistsArr != null) {
                    for (j in 0 until artistsArr.length()) {
                        val n = artistsArr.optJSONObject(j)?.optString("name") ?: continue
                        if (isNotEmpty()) append(", ")
                        append(n)
                    }
                }
            }
            val durSec = (track.optLong("duration_ms", 0L) / 1000L).toInt().takeIf { it > 0 }
            out.add(SpotifyTrackItem(title = title, artist = artists, durationSec = durSec))
        }
    }

    private fun updateNotification(
        context: Context,
        title: String,
        text: String,
        progress: Int,
        max: Int,
        ongoing: Boolean = true,
    ) {
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL_IMPORT, "Importación de listas", NotificationManager.IMPORTANCE_LOW)
            )
        }
        val builder = NotificationCompat.Builder(context, CHANNEL_IMPORT)
            .setSmallIcon(R.drawable.ic_stat_sonda)
            .setContentTitle(title)
            .setContentText(text)
            .setOngoing(ongoing)
            .setAutoCancel(!ongoing)
        if (max > 0 && ongoing) {
            builder.setProgress(max, progress, false)
        }
        runCatching { nm.notify(NOTIF_ID, builder.build()) }
    }
}
