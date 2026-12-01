package com.ytmrs.android.transfer

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.SharedPreferences
import android.content.pm.ServiceInfo
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.ForegroundInfo
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.ytmrs.android.R
import com.ytmrs.android.model.SearchFilter
import com.ytmrs.android.model.Track
import com.ytmrs.android.network.SharedHttpClient
import com.ytmrs.android.network.YtmApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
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

data class SpotifyPlaylistSummary(
    val id: String,
    val name: String,
    val trackCount: Int,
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
 * Importador de listas públicas (sin login vía embed JSON) y privadas/favoritas (con cookie `sp_dc` cifrada)
 * desde Spotify hacia SONDA, ejecutado en segundo plano mediante WorkManager.
 */
object SpotifyImporter {
    private const val TAG = "YTM"
    private const val PREFS = "sonda_spotify_prefs_enc"
    private const val LEGACY_PREFS = "sonda_spotify_prefs"
    private const val KEY_SP_DC = "sp_dc"
    internal const val CHANNEL_IMPORT = "sonda_import"
    internal const val NOTIF_ID = 902
    private const val WORK_NAME = "sonda_spotify_import"
    private const val UA =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/140.0.0.0 Safari/537.36"

    private val _spDc = MutableStateFlow<String?>(null)
    val spDc: StateFlow<String?> = _spDc.asStateFlow()

    private val _state = MutableStateFlow<SpotifyTransferState>(SpotifyTransferState.Idle)
    val state: StateFlow<SpotifyTransferState> = _state.asStateFlow()

    private fun encryptedPrefs(context: Context): SharedPreferences {
        val appCtx = context.applicationContext
        val masterKey = MasterKey.Builder(appCtx)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()
        return EncryptedSharedPreferences.create(
            appCtx,
            PREFS,
            masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
        )
    }

    fun init(context: Context) {
        val appCtx = context.applicationContext
        val enc = runCatching { encryptedPrefs(appCtx) }.getOrNull() ?: return
        // Migra cualquier cookie heredada sin cifrar y limpia las preferencias antiguas
        val legacy = appCtx.getSharedPreferences(LEGACY_PREFS, Context.MODE_PRIVATE)
        val legacyCookie = legacy.getString(KEY_SP_DC, null)?.takeIf { it.isNotBlank() }
        if (legacyCookie != null) {
            enc.edit().putString(KEY_SP_DC, legacyCookie).apply()
            legacy.edit().clear().apply()
        }
        _spDc.value = enc.getString(KEY_SP_DC, null)?.takeIf { it.isNotBlank() }
    }

    fun saveSpDc(context: Context, cookieValue: String) {
        runCatching {
            encryptedPrefs(context).edit().putString(KEY_SP_DC, cookieValue).apply()
        }
        _spDc.value = cookieValue
    }

    fun signOut(context: Context) {
        runCatching {
            encryptedPrefs(context).edit().remove(KEY_SP_DC).apply()
            context.applicationContext.getSharedPreferences(LEGACY_PREFS, Context.MODE_PRIVATE)
                .edit().clear().apply()
            clearSpotifyWebViewCookies()
        }
        _spDc.value = null
    }

    internal fun clearSpotifyWebViewCookies() {
        val cm = android.webkit.CookieManager.getInstance()
        val origins = listOf(
            "https://accounts.spotify.com",
            "https://open.spotify.com",
            "https://www.spotify.com",
            "https://spotify.com",
            "https://.spotify.com",
            "https://.accounts.spotify.com",
        )
        for (origin in origins) {
            val raw = cm.getCookie(origin) ?: continue
            for (part in raw.split(";")) {
                val name = part.substringBefore('=').trim()
                if (name.isNotEmpty()) {
                    cm.setCookie(origin, "$name=; Max-Age=0; Path=/; Secure")
                    cm.setCookie(origin, "$name=; Max-Age=0; Path=/; Domain=.spotify.com; Secure")
                    cm.setCookie(origin, "$name=; Max-Age=0; Path=/; Domain=accounts.spotify.com; Secure")
                }
            }
        }
        cm.flush()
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
        _state.value = SpotifyTransferState.Running("Preparando importación…", 0, 0, 0)
        val req = OneTimeWorkRequestBuilder<SpotifyImportWorker>()
            .setInputData(workDataOf(SpotifyImportWorker.KEY_SOURCE_ID to sourceId))
            .build()
        WorkManager.getInstance(appCtx).enqueueUniqueWork(
            WORK_NAME,
            ExistingWorkPolicy.REPLACE,
            req,
        )
    }

    suspend fun fetchUserPlaylists(context: Context): List<SpotifyPlaylistSummary> =
        withContext(Dispatchers.IO) {
            if (_spDc.value == null) init(context)
            val spDc = _spDc.value?.takeIf { it.isNotBlank() } ?: return@withContext emptyList()
            val token = fetchAccessToken(spDc)
            val result = mutableListOf<SpotifyPlaylistSummary>()
            var nextUrl: String? = "https://api.spotify.com/v1/me/playlists?limit=50"
            var pages = 0
            while (nextUrl != null && pages < 5) {
                pages++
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
                    val items = json.optJSONArray("items")
                    if (items != null) {
                        for (i in 0 until items.length()) {
                            val obj = items.optJSONObject(i) ?: continue
                            val id = obj.optString("id").takeIf { it.isNotBlank() } ?: continue
                            val name = obj.optString("name").ifBlank { "Lista sin nombre" }
                            val total = obj.optJSONObject("tracks")?.optInt("total", 0) ?: 0
                            result.add(SpotifyPlaylistSummary(id = id, name = name, trackCount = total))
                        }
                    }
                    nextUrl = json.optString("next").takeIf { it.isNotBlank() && it != "null" }
                }
            }
            result
        }

    internal suspend fun executeTransfer(
        context: Context,
        sourceId: String,
        onProgress: suspend (title: String, text: String, processed: Int, total: Int) -> Unit,
    ): Boolean {
        val appCtx = context.applicationContext
        if (_spDc.value == null) init(appCtx)
        val ytmApi = YtmApi()
        return try {
            _state.value = SpotifyTransferState.Running("Leyendo lista de Spotify…", 0, 0, 0)
            onProgress("Importando de Spotify", "Leyendo lista…", 0, 0)

            val data = if (sourceId == "LIKED") {
                val cookie = _spDc.value?.takeIf { it.isNotBlank() }
                    ?: error("Inicia sesión en Spotify para importar tus canciones favoritas.")
                fetchLikedWithCookie(cookie)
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
                return false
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
                onProgress(
                    "Importando ${data.name}",
                    "${idx + 1}/$total · ${matchedIds.size} encontradas",
                    idx + 1,
                    total,
                )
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
            postSummaryNotification(
                appCtx,
                "Importación completada: ${data.name}",
                "${matchedIds.size} de $total canciones importadas" +
                    if (unmatched.isNotEmpty()) " · ${unmatched.size} sin coincidencia" else "",
            )
            true
        } catch (e: Exception) {
            Log.e(TAG, "Spotify import error: ${e.message}")
            _state.value = SpotifyTransferState.Error(e.message ?: "Error al importar desde Spotify")
            postSummaryNotification(
                appCtx,
                "Error al importar desde Spotify",
                e.message ?: "Inténtalo de nuevo",
            )
            false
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

    internal fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = context.getSystemService(NotificationManager::class.java) ?: return
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL_IMPORT, "Importación de listas", NotificationManager.IMPORTANCE_LOW)
            )
        }
    }

    private fun postSummaryNotification(context: Context, title: String, text: String) {
        ensureChannel(context)
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        val notif = NotificationCompat.Builder(context, CHANNEL_IMPORT)
            .setSmallIcon(R.drawable.ic_stat_sonda)
            .setContentTitle(title)
            .setContentText(text)
            .setOngoing(false)
            .setAutoCancel(true)
            .build()
        runCatching { nm.notify(NOTIF_ID + 1, notif) }
    }
}

class SpotifyImportWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    companion object {
        const val KEY_SOURCE_ID = "source_id"
    }

    override suspend fun doWork(): Result {
        val sourceId = inputData.getString(KEY_SOURCE_ID)?.takeIf { it.isNotBlank() }
            ?: return Result.failure()
        SpotifyImporter.ensureChannel(applicationContext)
        setForeground(createForegroundInfo("Importando de Spotify", "Iniciando…", 0, 0))
        val ok = SpotifyImporter.executeTransfer(applicationContext, sourceId) { title, text, processed, total ->
            setForeground(createForegroundInfo(title, text, processed, total))
        }
        return if (ok) Result.success() else Result.failure()
    }

    private fun createForegroundInfo(title: String, text: String, progress: Int, max: Int): ForegroundInfo {
        val builder = NotificationCompat.Builder(applicationContext, SpotifyImporter.CHANNEL_IMPORT)
            .setSmallIcon(R.drawable.ic_stat_sonda)
            .setContentTitle(title)
            .setContentText(text)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
        if (max > 0) {
            builder.setProgress(max, progress, false)
        } else {
            builder.setProgress(0, 0, true)
        }
        val notif = builder.build()
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ForegroundInfo(SpotifyImporter.NOTIF_ID, notif, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else {
            ForegroundInfo(SpotifyImporter.NOTIF_ID, notif)
        }
    }
}
