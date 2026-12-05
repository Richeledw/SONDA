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
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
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
    val owner: String = "",
    val trackCount: Int = 0,
    val artUrl: String? = null,
)

data class SpotifyAccountSummary(
    val displayName: String,
    val likedCount: Int?,
    val playlists: List<SpotifyPlaylistSummary>,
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
        customPlaylistName: String? = null,
    ) {
        val appCtx = context.applicationContext
        val lc = com.ytmrs.android.theme.localizedContext(appCtx)
        val sourceId = parsePlaylistId(rawSource)
        if (sourceId == null) {
            _state.value = SpotifyTransferState.Error(lc.getString(R.string.import_invalid_link))
            return
        }
        if (sourceId == "LIKED" && _spDc.value.isNullOrBlank()) {
            _state.value = SpotifyTransferState.Error(lc.getString(R.string.import_signin_liked))
            return
        }
        _state.value = SpotifyTransferState.Running(lc.getString(R.string.import_preparing), 0, 0, 0)
        val req = OneTimeWorkRequestBuilder<SpotifyImportWorker>()
            .setInputData(
                workDataOf(
                    SpotifyImportWorker.KEY_SOURCE_ID to sourceId,
                    SpotifyImportWorker.KEY_CUSTOM_NAME to customPlaylistName.orEmpty(),
                )
            )
            .build()
        WorkManager.getInstance(appCtx).enqueueUniqueWork(
            WORK_NAME,
            ExistingWorkPolicy.REPLACE,
            req,
        )
    }

    private const val HASH_CACHE_FILE = "spotify_queries.json"
    private val REQUIRED_OPS = listOf("fetchPlaylist", "fetchLibraryTracks", "libraryV3", "profileAttributes")

    private class PathfinderClient(
        val accessToken: String,
        val clientToken: String,
        val clientVersion: String,
        val hashes: Map<String, String>,
    ) {
        fun query(operation: String, variables: JSONObject): JSONObject {
            val hash = hashes[operation] ?: error("No se encontró la consulta $operation de Spotify")
            val ext = JSONObject().put("persistedQuery", JSONObject().put("version", 1).put("sha256Hash", hash))
            val url = okhttp3.HttpUrl.Builder()
                .scheme("https")
                .host("api-partner.spotify.com")
                .addPathSegments("pathfinder/v1/query")
                .addQueryParameter("operationName", operation)
                .addQueryParameter("variables", variables.toString())
                .addQueryParameter("extensions", ext.toString())
                .build()
            val req = Request.Builder()
                .url(url)
                .post(ByteArray(0).toRequestBody(null))
                .header("Authorization", "Bearer $accessToken")
                .header("Client-Token", clientToken)
                .header("Spotify-App-Version", clientVersion)
                .header("Accept-Language", "en")
                .header("User-Agent", UA)
                .build()
            SharedHttpClient.client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("Spotify $operation falló (HTTP ${resp.code})")
                return JSONObject(resp.body?.string() ?: "{}")
            }
        }
    }

    private fun connectPathfinder(context: Context, spDc: String?): PathfinderClient {
        val homeReq = Request.Builder()
            .url("https://open.spotify.com")
            .cacheControl(okhttp3.CacheControl.FORCE_NETWORK)
            .header("User-Agent", UA)
            .build()
        var deviceId = ""
        val html = SharedHttpClient.client.newCall(homeReq).execute().use { resp ->
            if (!resp.isSuccessful) error("No se pudo abrir Spotify (HTTP ${resp.code})")
            for (c in resp.headers("Set-Cookie")) {
                if (c.startsWith("sp_t=")) {
                    deviceId = c.removePrefix("sp_t=").substringBefore(';')
                    break
                }
            }
            resp.body?.string() ?: error("Respuesta vacía de open.spotify.com")
        }
        val configMarker = "<script id=\"appServerConfig\" type=\"text/plain\">"
        val cfgStart = html.indexOf(configMarker)
        if (cfgStart == -1) error("Falta appServerConfig en open.spotify.com")
        val cfgEnd = html.indexOf("</script>", cfgStart + configMarker.length)
        val cfgB64 = html.substring(cfgStart + configMarker.length, cfgEnd).trim()
        val cfgJson = JSONObject(String(android.util.Base64.decode(cfgB64, android.util.Base64.DEFAULT), Charsets.UTF_8))
        if (deviceId.isBlank()) {
            deviceId = cfgJson.optString("correlationId").ifBlank { java.util.UUID.randomUUID().toString() }
        }
        val clientVersion = cfgJson.optString("clientVersion").takeIf { it.isNotBlank() }
            ?: error("Falta clientVersion")

        val bundleUrl = Regex("""<script[^>]+src="([^"]*web-player/web-player[^"]*\.js)"""")
            .find(html)?.groupValues?.get(1)
            ?: error("No se encontró el bundle web-player de Spotify")

        val (accessToken, rawClientId) = fetchAccessTokenAndClientId(spDc, deviceId)
        val clientId = rawClientId.ifBlank { "d8a5ed958d274c2e8ee717e6a4b0971d" }
        val clientToken = fetchClientToken(clientVersion, clientId, deviceId)
        val hashes = loadOrFetchQueryHashes(context, bundleUrl)
        return PathfinderClient(accessToken, clientToken, clientVersion, hashes)
    }

    private fun fetchClientToken(clientVersion: String, clientId: String, deviceId: String): String {
        val payload = JSONObject().put(
            "client_data",
            JSONObject()
                .put("client_version", clientVersion)
                .put("client_id", clientId)
                .put(
                    "js_sdk_data",
                    JSONObject()
                        .put("device_brand", "unknown")
                        .put("device_model", "unknown")
                        .put("os", "windows")
                        .put("os_version", "NT 10.0")
                        .put("device_id", deviceId)
                        .put("device_type", "computer"),
                ),
        )
        val req = Request.Builder()
            .url("https://clienttoken.spotify.com/v1/clienttoken")
            .header("Accept", "application/json")
            .header("Content-Type", "application/json")
            .header("User-Agent", UA)
            .post(payload.toString().toByteArray(Charsets.UTF_8).toRequestBody(null))
            .build()
        SharedHttpClient.client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) error("Spotify rechazó clienttoken (HTTP ${resp.code})")
            val json = JSONObject(resp.body?.string() ?: "{}")
            return json.optJSONObject("granted_token")?.optString("token")?.takeIf { it.isNotBlank() }
                ?: error("No se obtuvo clientToken de Spotify")
        }
    }

    private fun loadOrFetchQueryHashes(context: Context, bundleUrl: String): Map<String, String> {
        val cacheFile = java.io.File(context.applicationContext.filesDir, HASH_CACHE_FILE)
        runCatching {
            if (cacheFile.exists()) {
                val cached = JSONObject(cacheFile.readText())
                if (cached.optString("bundle") == bundleUrl) {
                    val ops = cached.optJSONObject("ops")
                    if (ops != null && ops.has("fetchPlaylist") && ops.has("libraryV3")) {
                        val map = mutableMapOf<String, String>()
                        val keys = ops.keys()
                        while (keys.hasNext()) {
                            val k = keys.next()
                            map[k] = ops.getString(k)
                        }
                        return map
                    }
                }
            }
        }
        val js = SharedHttpClient.client.newCall(
            Request.Builder().url(bundleUrl).header("User-Agent", UA).build()
        ).execute().use { resp ->
            if (!resp.isSuccessful) error("No se pudo descargar bundle de Spotify (HTTP ${resp.code})")
            resp.body?.string().orEmpty()
        }
        val ops = mutableMapOf<String, String>()
        for (op in REQUIRED_OPS) {
            val marker = "\"$op\",\"query\",\""
            val idx = js.indexOf(marker)
            if (idx != -1) {
                val start = idx + marker.length
                val end = js.indexOf('"', start)
                if (end == start + 64) {
                    ops[op] = js.substring(start, end)
                }
            }
        }
        runCatching {
            val out = JSONObject().put("bundle", bundleUrl).put("ops", JSONObject(ops))
            cacheFile.writeText(out.toString())
        }
        return ops
    }

    private fun pickArtUrl(sources: org.json.JSONArray?): String? {
        if (sources == null || sources.length() == 0) return null
        var bestUrl: String? = null
        var bestW = Int.MAX_VALUE
        for (i in 0 until sources.length()) {
            val s = sources.optJSONObject(i) ?: continue
            val w = s.optInt("width", 0)
            val u = s.optString("url").takeIf { it.isNotBlank() } ?: continue
            if (w >= 60 && w < bestW) {
                bestW = w
                bestUrl = u
            }
        }
        return bestUrl ?: sources.optJSONObject(0)?.optString("url")?.takeIf { it.isNotBlank() }
    }

    suspend fun fetchAccountSummary(context: Context): SpotifyAccountSummary? =
        withContext(Dispatchers.IO) {
            if (_spDc.value == null) init(context)
            val spDc = _spDc.value?.takeIf { it.isNotBlank() } ?: return@withContext null
            val pf = connectPathfinder(context, spDc)
            val displayName = runCatching {
                val prof = pf.query("profileAttributes", JSONObject())
                prof.optJSONObject("data")?.optJSONObject("me")?.optJSONObject("profile")?.optString("name").orEmpty()
            }.getOrDefault("")

            var likedCount: Int? = null
            val playlists = mutableListOf<SpotifyPlaylistSummary>()
            var offset = 0
            var total = Int.MAX_VALUE
            while (offset < total && offset < 250) {
                val vars = JSONObject()
                    .put("filters", org.json.JSONArray().put("Playlists"))
                    .put("order", JSONObject.NULL)
                    .put("textFilter", JSONObject.NULL)
                    .put("features", org.json.JSONArray().put("LIKED_SONGS"))
                    .put("limit", 50)
                    .put("offset", offset)
                    .put("flatten", true)
                    .put("folderUri", JSONObject.NULL)
                    .put("includeFoldersWhenFlattening", true)
                val body = pf.query("libraryV3", vars)
                val lib = body.optJSONObject("data")?.optJSONObject("me")?.optJSONObject("libraryV3") ?: break
                total = lib.optInt("totalCount", 0)
                val items = lib.optJSONArray("items") ?: break
                if (items.length() == 0) break
                for (i in 0 until items.length()) {
                    val rawItem = items.optJSONObject(i)?.optJSONObject("item") ?: continue
                    val data = rawItem.optJSONObject("data") ?: rawItem
                    when (data.optString("__typename")) {
                        "PseudoPlaylist" -> {
                            val uri = data.optString("uri")
                            if (uri.endsWith(":collection") || data.optString("name") == "Liked Songs") {
                                val c = data.optInt("count", -1)
                                if (c >= 0) likedCount = c
                            }
                        }
                        "Playlist" -> {
                            val id = data.optString("uri").removePrefix("spotify:playlist:").takeIf { it.isNotBlank() } ?: continue
                            val name = data.optString("name").trim()
                            if (name.isEmpty()) continue
                            val owner = data.optJSONObject("ownerV2")?.optJSONObject("data")?.optString("name").orEmpty()
                            val sources = data.optJSONObject("images")?.optJSONArray("items")?.optJSONObject(0)?.optJSONArray("sources")
                            val artUrl = pickArtUrl(sources)
                            playlists.add(SpotifyPlaylistSummary(id = id, name = name, owner = owner, trackCount = 0, artUrl = artUrl))
                        }
                    }
                }
                offset += items.length()
            }
            if (likedCount == null) {
                likedCount = runCatching {
                    val b = pf.query("fetchLibraryTracks", JSONObject().put("offset", 0).put("limit", 1))
                    b.optJSONObject("data")?.optJSONObject("me")?.optJSONObject("library")?.optJSONObject("tracks")?.optInt("totalCount", -1)?.takeIf { it >= 0 }
                }.getOrNull()
            }
            SpotifyAccountSummary(
                displayName = displayName.ifBlank { "Spotify" },
                likedCount = likedCount,
                playlists = playlists,
            )
        }

    suspend fun fetchUserPlaylists(context: Context): List<SpotifyPlaylistSummary> =
        withContext(Dispatchers.IO) {
            if (_spDc.value == null) init(context)
            val spDc = _spDc.value?.takeIf { it.isNotBlank() } ?: return@withContext emptyList()
            val token = fetchAccessToken(spDc)
            fetchUserPlaylistsWithToken(token)
        }

    private fun fetchUserPlaylistsWithToken(token: String): List<SpotifyPlaylistSummary> {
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
                        val owner = obj.optJSONObject("owner")?.optString("display_name").orEmpty()
                        val total = obj.optJSONObject("tracks")?.optInt("total", 0) ?: 0
                        result.add(SpotifyPlaylistSummary(id = id, name = name, owner = owner, trackCount = total))
                    }
                }
                nextUrl = json.optString("next").takeIf { it.isNotBlank() && it != "null" }
            }
        }
        return result
    }

    internal suspend fun executeTransfer(
        context: Context,
        sourceId: String,
        customPlaylistName: String? = null,
        onProgress: suspend (title: String, text: String, processed: Int, total: Int) -> Unit,
    ): Boolean {
        val appCtx = context.applicationContext
        val lc = com.ytmrs.android.theme.localizedContext(appCtx)
        if (_spDc.value == null) init(appCtx)
        val ytmApi = YtmApi()
        return try {
            _state.value = SpotifyTransferState.Running(lc.getString(R.string.import_reading_list), 0, 0, 0)
            onProgress(lc.getString(R.string.import_importing_title), lc.getString(R.string.import_reading_list_short), 0, 0)

            val data = if (sourceId == "LIKED") {
                val cookie = _spDc.value?.takeIf { it.isNotBlank() }
                    ?: error(lc.getString(R.string.import_signin_liked))
                runCatching { fetchLikedPathfinder(appCtx, cookie) }
                    .getOrElse { fetchLikedWithCookie(cookie) }
            } else {
                val cookie = _spDc.value
                runCatching { fetchPlaylistPathfinder(appCtx, sourceId, cookie) }
                    .getOrElse {
                        if (!cookie.isNullOrBlank()) {
                            runCatching { fetchPlaylistWithCookie(sourceId, cookie) }
                                .getOrElse { fetchPublicEmbedPlaylist(sourceId) }
                        } else {
                            fetchPublicEmbedPlaylist(sourceId)
                        }
                    }
            }

            if (data.tracks.isEmpty()) {
                _state.value = SpotifyTransferState.Error(lc.getString(R.string.import_empty_list))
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
                    lc.getString(R.string.import_importing_fmt, data.name),
                    lc.getString(R.string.import_progress_fmt, idx + 1, total, matchedIds.size),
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
            val targetName = customPlaylistName?.trim()?.takeIf { it.isNotBlank() } ?: data.name
            if (matchedIds.isNotEmpty()) {
                createdPlaylistId = runCatching {
                    val firstId = matchedIds.first()
                    val plId = ytmApi.createPlaylist(targetName, firstId)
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
                playlistName = targetName,
                playlistId = createdPlaylistId,
                matched = matchedIds.size,
                total = total,
                unmatchedTitles = unmatched,
            )
            postSummaryNotification(
                appCtx,
                lc.getString(R.string.import_done_title, targetName),
                lc.getString(R.string.import_done_body, matchedIds.size, total) +
                    if (unmatched.isNotEmpty()) lc.getString(R.string.import_done_not_found_suffix, unmatched.size) else "",
            )
            true
        } catch (e: Exception) {
            Log.e(TAG, "Spotify import error: ${e.message}")
            _state.value = SpotifyTransferState.Error(e.message ?: lc.getString(R.string.import_failed_title))
            postSummaryNotification(
                appCtx,
                lc.getString(R.string.import_failed_title),
                e.message ?: lc.getString(R.string.action_retry),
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

    private val FALLBACK_SECRET_VER = 61
    private val FALLBACK_SECRET_BYTES = intArrayOf(
        44, 55, 47, 42, 70, 40, 34, 114, 76, 74, 50, 111, 120, 97, 75, 76, 94, 102, 43, 69, 49, 120, 118, 80, 64, 78,
    )
    private const val SECRETS_URL =
        "https://code.thetadev.de/ThetaDev/spotify-secrets/raw/branch/main/secrets/secretDict.json"

    private fun fetchTotpSecret(): Pair<Int, IntArray> {
        return runCatching {
            val req = Request.Builder().url(SECRETS_URL).header("User-Agent", UA).build()
            SharedHttpClient.client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("HTTP ${resp.code}")
                val json = JSONObject(resp.body?.string() ?: "{}")
                var bestVer = -1
                var bestArr: org.json.JSONArray? = null
                val keys = json.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    val v = k.toIntOrNull() ?: continue
                    val arr = json.optJSONArray(k) ?: continue
                    if (v > bestVer) {
                        bestVer = v
                        bestArr = arr
                    }
                }
                if (bestVer > 0 && bestArr != null && bestArr.length() > 0) {
                    val bytes = IntArray(bestArr.length()) { i -> bestArr.getInt(i) }
                    bestVer to bytes
                } else {
                    FALLBACK_SECRET_VER to FALLBACK_SECRET_BYTES
                }
            }
        }.getOrDefault(FALLBACK_SECRET_VER to FALLBACK_SECRET_BYTES)
    }

    private fun generateTotp(secretBytes: IntArray, unixSec: Long): String {
        val keyStr = buildString {
            for (i in secretBytes.indices) {
                append(secretBytes[i] xor ((i % 33) + 9))
            }
        }
        val mac = javax.crypto.Mac.getInstance("HmacSHA1")
        mac.init(javax.crypto.spec.SecretKeySpec(keyStr.toByteArray(Charsets.US_ASCII), "HmacSHA1"))
        val counter = unixSec / 30L
        val msg = java.nio.ByteBuffer.allocate(8).putLong(counter).array()
        val hash = mac.doFinal(msg)
        val offset = hash[19].toInt() and 0x0f
        val bin = ((hash[offset].toInt() and 0x7f) shl 24) or
            ((hash[offset + 1].toInt() and 0xff) shl 16) or
            ((hash[offset + 2].toInt() and 0xff) shl 8) or
            (hash[offset + 3].toInt() and 0xff)
        return "%06d".format(java.util.Locale.US, bin % 1_000_000)
    }

    private fun fetchSpotifyDeviceId(): String = runCatching {
        val req = Request.Builder().url("https://open.spotify.com").header("User-Agent", UA).build()
        SharedHttpClient.client.newCall(req).execute().use { resp ->
            val cookies = resp.headers("Set-Cookie")
            for (c in cookies) {
                if (c.startsWith("sp_t=")) {
                    return@use c.removePrefix("sp_t=").substringBefore(';')
                }
            }
            ""
        }
    }.getOrDefault("")

    private fun collectPathfinderTrackItems(arr: org.json.JSONArray?, out: MutableList<SpotifyTrackItem>) {
        if (arr == null) return
        for (i in 0 until arr.length()) {
            val item = arr.optJSONObject(i) ?: continue
            val trackWrapper = item.optJSONObject("itemV2")?.optJSONObject("data")
                ?: item.optJSONObject("track")?.optJSONObject("data")
                ?: continue
            if (trackWrapper.optString("__typename") !in listOf("Track", "")) continue
            val title = trackWrapper.optString("name").takeIf { it.isNotBlank() } ?: continue
            val artistItems = trackWrapper.optJSONObject("artists")?.optJSONArray("items")
            val artists = buildString {
                if (artistItems != null) {
                    for (j in 0 until artistItems.length()) {
                        val n = artistItems.optJSONObject(j)?.optJSONObject("profile")?.optString("name")
                            ?: artistItems.optJSONObject(j)?.optString("name")
                            ?: continue
                        if (isNotEmpty()) append(", ")
                        append(n)
                    }
                }
            }
            val durMs = trackWrapper.optJSONObject("duration")?.optLong("totalMilliseconds", 0L)
                ?: trackWrapper.optJSONObject("trackDuration")?.optLong("totalMilliseconds", 0L)
                ?: 0L
            val durSec = (durMs / 1000L).toInt().takeIf { it > 0 }
            out.add(SpotifyTrackItem(title = title, artist = artists, durationSec = durSec))
        }
    }

    private fun fetchLikedPathfinder(context: Context, spDc: String): SpotifyPlaylistData {
        val pf = connectPathfinder(context, spDc)
        val tracks = mutableListOf<SpotifyTrackItem>()
        var offset = 0
        var total = Int.MAX_VALUE
        while (offset < total && offset < 1000) {
            val body = pf.query("fetchLibraryTracks", JSONObject().put("offset", offset).put("limit", 50))
            val obj = body.optJSONObject("data")?.optJSONObject("me")?.optJSONObject("library")?.optJSONObject("tracks")
                ?: error(com.ytmrs.android.theme.localizedContext(context).getString(R.string.import_err_read_liked))
            total = obj.optInt("totalCount", 0)
            val arr = obj.optJSONArray("items") ?: break
            if (arr.length() == 0) break
            collectPathfinderTrackItems(arr, tracks)
            offset += arr.length()
        }
        return SpotifyPlaylistData(name = "Liked Songs", tracks = tracks)
    }

    private fun fetchPlaylistPathfinder(context: Context, playlistId: String, spDc: String?): SpotifyPlaylistData {
        val pf = connectPathfinder(context, spDc)
        val tracks = mutableListOf<SpotifyTrackItem>()
        var name = com.ytmrs.android.theme.localizedContext(context).getString(R.string.import_spotify_list)
        var offset = 0
        var total = Int.MAX_VALUE
        while (offset < total && offset < 2000) {
            val vars = JSONObject()
                .put("uri", "spotify:playlist:$playlistId")
                .put("offset", offset)
                .put("limit", 343)
                .put("enableWatchFeedEntrypoint", false)
            val body = pf.query("fetchPlaylist", vars)
            val pl = body.optJSONObject("data")?.optJSONObject("playlistV2")
                ?: error(com.ytmrs.android.theme.localizedContext(context).getString(R.string.import_err_list_not_found))
            if (offset == 0) {
                name = pl.optString("name").trim().ifBlank { name }
            }
            val content = pl.optJSONObject("content") ?: break
            total = content.optInt("totalCount", 0)
            val arr = content.optJSONArray("items") ?: break
            if (arr.length() == 0) break
            collectPathfinderTrackItems(arr, tracks)
            offset += arr.length()
        }
        return SpotifyPlaylistData(name = name, tracks = tracks)
    }

    private suspend fun fetchAccessToken(spDc: String): String = withContext(Dispatchers.IO) {
        fetchAccessTokenAndClientId(spDc, fetchSpotifyDeviceId()).first
    }

    private fun fetchAccessTokenAndClientId(spDc: String?, deviceId: String): Pair<String, String> {
        val (ver, secret) = fetchTotpSecret()
        val totp = generateTotp(secret, System.currentTimeMillis() / 1000L)
        val cookieHeader = buildString {
            if (deviceId.isNotBlank()) append("sp_t=$deviceId")
            if (!spDc.isNullOrBlank()) {
                if (isNotEmpty()) append("; ")
                append("sp_dc=$spDc")
            }
        }
        val url = "https://open.spotify.com/api/token?reason=init&productType=web-player" +
            "&totp=$totp&totpServer=$totp&totpVer=$ver"
        val reqBuilder = Request.Builder()
            .url(url)
            .header("User-Agent", UA)
        if (cookieHeader.isNotBlank()) {
            reqBuilder.header("Cookie", cookieHeader)
        }
        SharedHttpClient.client.newCall(reqBuilder.build()).execute().use { resp ->
            if (!resp.isSuccessful) error("Sesión de Spotify expirada (HTTP ${resp.code})")
            val body = resp.body?.string() ?: error("Token vacío")
            val json = JSONObject(body)
            if (!spDc.isNullOrBlank() && json.optBoolean("isAnonymous", true)) {
                error(com.ytmrs.android.ui.appString(R.string.import_err_session_expired).ifBlank { "Spotify session expired" })
            }
            val token = json.optString("accessToken").takeIf { it.isNotBlank() }
                ?: error("No se obtuvo token de Spotify")
            val clientId = json.optString("clientId")
            return token to clientId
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
            var name = com.ytmrs.android.ui.appString(R.string.import_spotify_list).ifBlank { "Spotify Playlist" }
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
            SpotifyPlaylistData(name = com.ytmrs.android.ui.appString(R.string.import_spotify_liked).ifBlank { "Spotify Liked Songs" }, tracks = tracks)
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
        com.ytmrs.android.theme.syncNotificationChannels(context)
    }

    private fun postSummaryNotification(context: Context, title: String, text: String) {
        ensureChannel(context)
        val lctx = com.ytmrs.android.theme.localizedContext(context)
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        val notif = NotificationCompat.Builder(lctx, CHANNEL_IMPORT)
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
        const val KEY_CUSTOM_NAME = "custom_name"
    }

    override suspend fun doWork(): Result {
        val sourceId = inputData.getString(KEY_SOURCE_ID)?.takeIf { it.isNotBlank() }
            ?: return Result.failure()
        val customName = inputData.getString(KEY_CUSTOM_NAME)?.takeIf { it.isNotBlank() }
        SpotifyImporter.ensureChannel(applicationContext)
        val lc = com.ytmrs.android.theme.localizedContext(applicationContext)
        setForeground(createForegroundInfo(lc.getString(R.string.import_importing_title), lc.getString(R.string.import_starting), 0, 0))
        val ok = SpotifyImporter.executeTransfer(applicationContext, sourceId, customName) { title, text, processed, total ->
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
