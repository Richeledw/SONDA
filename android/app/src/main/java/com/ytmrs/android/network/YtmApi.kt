package com.ytmrs.android.network

import android.util.Log
import com.ytmrs.android.auth.SessionStore
import com.ytmrs.android.model.ArtistPage
import com.ytmrs.android.model.Card
import com.ytmrs.android.model.Charts
import com.ytmrs.android.model.CollectionPage
import com.ytmrs.android.model.ExplorePage
import com.ytmrs.android.model.HomePage
import com.ytmrs.android.model.MoodGroup
import com.ytmrs.android.model.MoodPage
import com.ytmrs.android.model.SearchFilter
import com.ytmrs.android.model.SongRating
import com.ytmrs.android.model.Track
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit

/**
 * Cliente InnerTube `WEB_REMIX` fiel a `src/ytmapi.rs` y `src/ytm.rs`.
 */
class YtmApi {
    companion object {
        private const val TAG = "YTM"
        private const val ORIGIN = "https://music.youtube.com"
        private const val FALLBACK_VERSION = "1.20261006.10.00"
        private const val CONSENT_COOKIE = "SOCS=CAISAiAD"
        private const val UA =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/140.0.0.0 Safari/537.36"
        private const val REFRESH_MS = 24L * 3600L * 1000L
        private val JSON_MEDIA = "application/json; charset=utf-8".toMediaType()
        @Volatile
        var overrideHl: String? = null
        @Volatile
        var overrideGl: String? = null
    }

    private data class WebContext(
        val version: String,
        val visitorData: String,
        val fetchedAtMs: Long,
    )

    private val client get() = SharedHttpClient.client

    private val webMutex = Mutex()
    private var cachedWeb: WebContext? = null

    private suspend fun getWebContext(forceFresh: Boolean): WebContext = webMutex.withLock {
        val now = System.currentTimeMillis()
        val current = cachedWeb
        if (!forceFresh && current != null && (now - current.fetchedAtMs) < REFRESH_MS && current.visitorData.isNotEmpty()) {
            return@withLock current
        }

        val fetched = runCatching { readWebPage() }.getOrElse { err ->
            Log.w(TAG, "No se pudo leer $ORIGIN para version/visitorData: ${err.message}")
            current ?: WebContext(FALLBACK_VERSION, "", now)
        }
        cachedWeb = fetched
        fetched
    }

    private fun readWebPage(): WebContext {
        val session = SessionStore.current()?.currentSession
        val req = Request.Builder()
            .url(ORIGIN)
            .get()
            .header("User-Agent", UA)
            .header("Cookie", session?.cookie ?: CONSENT_COOKIE)
            .build()

        Log.d(TAG, "GET $ORIGIN")
        client.newCall(req).execute().use { resp ->
            val code = resp.code
            val cookies = resp.headers("Set-Cookie")
            val yec = cookies.firstNotNullOfOrNull { line ->
                line.removePrefix("__Secure-YEC=")
                    .takeIf { it != line }
                    ?.substringBefore(';')
                    ?.takeIf { it.isNotEmpty() }
            }
            val html = resp.body?.string().orEmpty()
            Log.d(TAG, "GET $ORIGIN -> HTTP $code (${html.length} bytes)")
            if (!resp.isSuccessful) {
                error("HTTP $code al leer $ORIGIN")
            }
            val visitorData = yec
                ?: between(html, "\"VISITOR_DATA\":\"", "\"")
                ?: error("Sin VISITOR_DATA en $ORIGIN")
            val version = between(html, "\"INNERTUBE_CLIENT_VERSION\":\"", "\"")
                ?: between(html, "\"INNERTUBE_CONTEXT_CLIENT_VERSION\":\"", "\"")
                ?: FALLBACK_VERSION
            Log.d(TAG, "music.youtube.com clientVersion=$version visitorData=${visitorData.take(16)}...")
            return WebContext(version, visitorData, System.currentTimeMillis())
        }
    }

    suspend fun home(
        params: String? = null,
        forceFreshVisitor: Boolean = false,
    ): HomePage = withContext(Dispatchers.IO) {
        if (forceFreshVisitor && SessionStore.current()?.currentSession == null) {
            getWebContext(forceFresh = true)
        }
        val body = JSONObject().apply {
            put("browseId", "FEmusic_home")
            if (!params.isNullOrEmpty()) {
                put("params", params)
            }
        }
        val json = callWithRetry("browse", body)
        val page = YtmParser.parseHome(json)
        val totalItems = page.shelves.sumOf { shelf ->
            when (val k = shelf.kind) {
                is com.ytmrs.android.model.ShelfKind.Cards -> k.items.size
                is com.ytmrs.android.model.ShelfKind.Songs -> k.tracks.size
            }
        }
        Log.d(TAG, "parseHome -> chips=${page.chips.size}, shelves=${page.shelves.size}, items=$totalItems, hasMore=${page.continuation != null}")
        page
    }

    suspend fun homeMore(continuation: String): HomePage = withContext(Dispatchers.IO) {
        val body = JSONObject().apply {
            put("continuation", continuation)
        }
        val json = callWithRetry("browse", body)
        val page = YtmParser.parseHomeMore(json)
        val totalItems = page.shelves.sumOf { shelf ->
            when (val k = shelf.kind) {
                is com.ytmrs.android.model.ShelfKind.Cards -> k.items.size
                is com.ytmrs.android.model.ShelfKind.Songs -> k.tracks.size
            }
        }
        Log.d(TAG, "parseHomeMore -> shelves=${page.shelves.size}, items=$totalItems, hasMore=${page.continuation != null}")
        page
    }

    suspend fun visitorData(forceFresh: Boolean = false): String = withContext(Dispatchers.IO) {
        getWebContext(forceFresh).visitorData
    }

    suspend fun searchTracks(query: String, filter: SearchFilter): List<Track> = withContext(Dispatchers.IO) {
        val body = JSONObject().apply {
            put("query", query)
            put("params", filter.params)
        }
        val json = callWithRetry("search", body)
        val tracks = YtmParser.parseSearchTracks(json)
        Log.d(TAG, "searchTracks('$query', ${filter.name}) -> ${tracks.size} items")
        tracks
    }

    suspend fun searchCards(query: String, filter: SearchFilter): List<Card> = withContext(Dispatchers.IO) {
        val body = JSONObject().apply {
            put("query", query)
            put("params", filter.params)
        }
        val json = callWithRetry("search", body)
        val cards = YtmParser.parseSearchCards(json)
        Log.d(TAG, "searchCards('$query', ${filter.name}) -> ${cards.size} items")
        cards
    }

    suspend fun searchEpisodes(query: String): List<Track> = withContext(Dispatchers.IO) {
        val body = JSONObject().apply {
            put("query", query)
            put("params", "EgWKAQJIAWoQEAMQBBAJEAoQBRAREBAQFQ%3D%3D")
        }
        val json = callWithRetry("search", body)
        val episodes = YtmParser.parseSearchEpisodes(json)
        Log.d(TAG, "searchEpisodes('$query') -> ${episodes.size} items")
        episodes
    }

    suspend fun searchSuggestions(input: String): List<String> = withContext(Dispatchers.IO) {
        val body = JSONObject().apply {
            put("input", input)
        }
        val json = callWithRetry("music/get_search_suggestions", body)
        val list = YtmParser.parseSuggestions(json)
        Log.d(TAG, "searchSuggestions('$input') -> ${list.size} items")
        list
    }

    suspend fun album(id: String, vrClient: AndroidVrClient = AndroidVrClient()): CollectionPage =
        withContext(Dispatchers.IO) {
            val json = callWithRetry("browse", JSONObject().put("browseId", id))
            val (parsed, videoIndices) = YtmParser.parseAlbum(json, id)
                ?: error("YouTube Music devolvió un álbum vacío")
            var page = parsed
            if (videoIndices.isNotEmpty() && page.saveId?.startsWith("OLAK") == true) {
                val vrSongs = runCatching { vrClient.albumSongs(page.saveId!!) }.getOrNull()
                if (vrSongs != null && vrSongs.size == page.tracks.size) {
                    val updated = page.tracks.toMutableList()
                    var swapped = 0
                    for (idx in videoIndices) {
                        val t = updated[idx]
                        val s = vrSongs[idx]
                        if (t.id != s.id) {
                            updated[idx] = t.copy(
                                id = s.id,
                                durationSec = s.durationSec ?: t.durationSec,
                                musicVideo = false,
                                video = false,
                            )
                            swapped++
                        }
                    }
                    Log.d(TAG, "album($id): $swapped de ${videoIndices.size} videos reemplazados via ANDROID_VR")
                    page = page.copy(tracks = updated)
                }
            }
            Log.d(TAG, "album($id) -> '${page.title}' (${page.tracks.size} pistas)")
            page
        }

    suspend fun playlist(id: String): CollectionPage = withContext(Dispatchers.IO) {
        val browseId = if (id.startsWith("VL") || id.startsWith("MPSP")) id else "VL$id"
        val json = callWithRetry("browse", JSONObject().put("browseId", browseId))
        val page = YtmParser.parsePlaylist(json, id)
            ?: error("YouTube Music devolvió una playlist vacía")
        Log.d(TAG, "playlist($id) -> '${page.title}' (${page.tracks.size} pistas, more=${page.continuation != null})")
        page
    }

    suspend fun playlistMore(token: String): Triple<List<Track>, List<String?>, String?> = withContext(Dispatchers.IO) {
        val json = callWithRetry("browse", JSONObject().put("continuation", token))
        val res = YtmParser.parsePlaylistContinuation(json)
        Log.d(TAG, "playlistMore -> ${res.first.size} pistas más")
        res
    }

    suspend fun artist(id: String): ArtistPage = withContext(Dispatchers.IO) {
        val json = callWithRetry("browse", JSONObject().put("browseId", id))
        val page = YtmParser.parseArtist(json, id)
            ?: error("YouTube Music devolvió un artista vacío")
        Log.d(TAG, "artist($id) -> '${page.name}' (top=${page.topSongs.size}, albums=${page.albums.size})")
        page
    }

    suspend fun youtubeLyrics(videoId: String): String? = withContext(Dispatchers.IO) {
        val watch = callWithRetry("next", JSONObject().put("videoId", videoId))
        val lyricsBrowseId = YtmParser.parseYoutubeLyricsBrowseId(watch) ?: return@withContext null
        val page = callWithRetry("browse", JSONObject().put("browseId", lyricsBrowseId))
        YtmParser.parseYoutubeLyricsText(page)
    }

    suspend fun moods(): List<MoodGroup> = withContext(Dispatchers.IO) {
        val json = callWithRetry("browse", JSONObject().put("browseId", "FEmusic_moods_and_genres"))
        val groups = YtmParser.parseMoods(json)
        Log.d(TAG, "moods -> ${groups.size} grupos")
        groups
    }

    suspend fun mood(params: String): MoodPage = withContext(Dispatchers.IO) {
        val body = JSONObject().apply {
            put("browseId", "FEmusic_moods_and_genres_category")
            put("params", params)
        }
        val json = callWithRetry("browse", body)
        val page = YtmParser.parseMood(json, params)
        Log.d(TAG, "mood($params) -> '${page.title}' (${page.shelves.size} estantes)")
        page
    }

    suspend fun charts(glOverride: String? = null): Charts = withContext(Dispatchers.IO) {
        val gl = glOverride?.takeIf { it.isNotBlank() } ?: Locale.getDefault().country.ifBlank { "US" }
        val body = JSONObject().apply {
            put("browseId", "FEmusic_charts")
            put("params", "sgYPRkVtdXNpY19leHBsb3Jl")
            put("formData", JSONObject().put("selectedValues", JSONArray().put(gl)))
        }
        val json = callWithRetry("browse", body)
        val parsed = YtmParser.parseCharts(json)
        Log.d(TAG, "charts($gl) -> top=${parsed.top.size}, playlists=${parsed.playlists.size}")
        parsed
    }

    suspend fun newAlbums(): List<Card> = withContext(Dispatchers.IO) {
        val json = callWithRetry("browse", JSONObject().put("browseId", "FEmusic_new_releases_albums"))
        val cards = YtmParser.parseGridCards(json)
        Log.d(TAG, "newAlbums -> ${cards.size} álbumes")
        cards
    }

    suspend fun explorePodcasts(): List<Card> = withContext(Dispatchers.IO) {
        val fromBrowse = runCatching {
            val json = callWithRetry("browse", JSONObject().put("browseId", "FEmusic_podcasts"))
            YtmParser.parseExplorePodcasts(json)
        }.getOrDefault(emptyList())
        if (fromBrowse.isNotEmpty()) {
            fromBrowse.take(20)
        } else {
            runCatching { searchCards("podcast", SearchFilter.PODCASTS) }.getOrDefault(emptyList()).take(20)
        }
    }

    suspend fun explore(glOverride: String? = null): ExplorePage = coroutineScope {
        val chartsDeferred = async { charts(glOverride) }
        val newDeferred = async { runCatching { newAlbums() }.getOrDefault(emptyList()) }
        val moodsDeferred = async { moods() }
        val podcastsDeferred = async { runCatching { explorePodcasts() }.getOrDefault(emptyList()) }

        val charts = chartsDeferred.await()
        val newAlbums = newDeferred.await()
        val moods = moodsDeferred.await()
        val podcasts = podcastsDeferred.await()

        ExplorePage(
            newAlbums = newAlbums.take(20),
            topSongs = charts.top,
            charts = charts.playlists,
            moods = moods,
            podcasts = podcasts,
        )
    }

    suspend fun accountInfo(): Pair<String?, String?> = withContext(Dispatchers.IO) {
        val json = callWithRetry("account/account_menu", JSONObject())
        YtmParser.parseAccountInfo(json)
    }

    suspend fun savedPlaylists(): List<Card> = withContext(Dispatchers.IO) {
        val first = callWithRetry(
            "browse",
            JSONObject().put("continuation", "4qmFsgIrEhdGRW11c2ljX2xpa2VkX3BsYXlsaXN0cxoQZ2dNR0tnUUlBQkFCb0FZQg%3D%3D"),
        )
        val (initial, firstToken) = YtmParser.parseSavedGridInitial(first)
        collectGridPages(initial, firstToken)
    }

    suspend fun savedAlbums(): List<Card> = withContext(Dispatchers.IO) {
        val first = callWithRetry(
            "browse",
            JSONObject().put("continuation", "4qmFsgIoEhRGRW11c2ljX2xpa2VkX2FsYnVtcxoQZ2dNR0tnUUlBQkFCb0FZQg%3D%3D"),
        )
        val (initial, firstToken) = YtmParser.parseSavedGridInitial(first)
        collectGridPages(initial, firstToken)
    }

    suspend fun savedPodcasts(): List<Card> = withContext(Dispatchers.IO) {
        val first = callWithRetry("browse", JSONObject().put("browseId", "FEmusic_library_non_music_audio_list"))
        val (initial, firstToken) = YtmParser.parsePodcastsGridInitial(first)
        collectGridPages(initial, firstToken)
    }

    suspend fun subscribedArtists(): List<Card> = withContext(Dispatchers.IO) {
        val first = callWithRetry("browse", JSONObject().put("browseId", "FEmusic_library_corpus_artists"))
        val (initial, firstToken) = YtmParser.parseSubscribedArtistsInitial(first)
        val cards = initial.toMutableList()
        var token = firstToken
        for (i in 0 until 20) {
            val t = token ?: break
            val nextJson = runCatching {
                callWithRetry("browse", JSONObject().put("continuation", t))
            }.getOrNull() ?: break
            val (more, nextTok) = YtmParser.parseShelfContinuationCards(nextJson)
            if (more.isEmpty()) break
            cards.addAll(more)
            token = nextTok
        }
        cards
    }

    suspend fun likedSongs(): List<Track> = withContext(Dispatchers.IO) {
        val json = callWithRetry("browse", JSONObject().put("browseId", "FEmusic_liked_videos"))
        YtmParser.parsePlaylist(json, "LM")?.tracks.orEmpty()
    }

    suspend fun history(): List<Track> = withContext(Dispatchers.IO) {
        val body = JSONObject().apply {
            put("browseId", "FEmusic_history")
            put("params", "oggECgIIAQ%3D%3D")
        }
        val json = callWithRetry("browse", body)
        YtmParser.parseHistory(json)
    }

    suspend fun songRating(videoId: String): SongRating? = withContext(Dispatchers.IO) {
        if (SessionStore.current()?.isSignedIn != true) return@withContext null
        val body = JSONObject().apply {
            put("videoId", videoId)
            put("isAudioOnly", true)
        }
        val json = callWithRetry("next", body)
        YtmParser.parseSongRating(json, videoId)
    }

    suspend fun setLike(videoId: String, like: Boolean): Unit = withContext(Dispatchers.IO) {
        val endpoint = if (like) "like/like" else "like/removelike"
        callWithRetry(endpoint, JSONObject().put("target", JSONObject().put("videoId", videoId)))
    }

    suspend fun dislike(videoId: String): Unit = withContext(Dispatchers.IO) {
        callWithRetry("like/dislike", JSONObject().put("target", JSONObject().put("videoId", videoId)))
    }

    suspend fun saveCollection(saveId: String, save: Boolean): Unit = withContext(Dispatchers.IO) {
        val cleanId = saveId.removePrefix("VL")
        val endpoint = if (save) "like/like" else "like/removelike"
        callWithRetry(endpoint, JSONObject().put("target", JSONObject().put("playlistId", cleanId)))
        Log.d(TAG, "saveCollection($cleanId, save=$save) -> OK")
    }

    suspend fun createPlaylist(title: String, videoId: String? = null): String = withContext(Dispatchers.IO) {
        val safeTitle = title.replace("<", "").replace(">", "").trim()
        val body = JSONObject().apply {
            put("title", safeTitle)
            put("description", "")
            put("privacyStatus", "PRIVATE")
            if (!videoId.isNullOrBlank()) {
                put("videoIds", JSONArray().put(videoId))
            }
        }
        val json = callWithRetry("playlist/create", body)
        val playlistId = json.optString("playlistId").takeIf { it.isNotEmpty() }
            ?: error("YouTube Music no devolvió el id de la lista")
        Log.d(TAG, "createPlaylist('$safeTitle') -> $playlistId")
        playlistId
    }

    suspend fun addVideosToPlaylist(
        playlistId: String,
        videoIds: List<String>,
        skipDuplicates: Boolean = false,
    ): Boolean = withContext(Dispatchers.IO) {
        val cleanId = playlistId.removePrefix("VL")
        val dedupe = if (skipDuplicates) "DEDUPE_OPTION_SKIP" else "DEDUPE_OPTION_DROP_DUPLICATE"
        val actions = JSONArray().apply {
            for (vid in videoIds) {
                put(
                    JSONObject().apply {
                        put("action", "ACTION_ADD_VIDEO")
                        put("addedVideoId", vid)
                        put("dedupeOption", dedupe)
                    },
                )
            }
        }
        val body = JSONObject().apply {
            put("playlistId", cleanId)
            put("actions", actions)
        }
        val json = callWithRetry("browse/edit_playlist", body)
        val status = json.optString("status")
        if (status.isNotEmpty() && !status.contains("SUCCEEDED")) {
            error("YouTube Music rechazó el cambio ($status)")
        }
        Log.d(TAG, "addVideosToPlaylist($cleanId, count=${videoIds.size}) -> OK")
        true
    }

    suspend fun removeVideoFromPlaylist(
        playlistId: String,
        videoId: String,
        setVideoId: String,
    ): Unit = withContext(Dispatchers.IO) {
        val cleanId = playlistId.removePrefix("VL")
        val actions = JSONArray().put(
            JSONObject().apply {
                put("action", "ACTION_REMOVE_VIDEO")
                put("removedVideoId", videoId)
                put("setVideoId", setVideoId)
            },
        )
        val body = JSONObject().apply {
            put("playlistId", cleanId)
            put("actions", actions)
        }
        val json = callWithRetry("browse/edit_playlist", body)
        val status = json.optString("status")
        if (status.isNotEmpty() && !status.contains("SUCCEEDED")) {
            error("YouTube Music rechazó quitar la canción ($status)")
        }
        Log.d(TAG, "removeVideoFromPlaylist($cleanId, $videoId) -> OK")
    }

    suspend fun radio(videoId: String, limit: Int = 25): List<Track> = withContext(Dispatchers.IO) {
        val body = JSONObject().apply {
            put("playlistId", "RDAMVM$videoId")
            put("params", "wAEB8gECeAE%3D")
            put("enablePersistentPlaylistPanel", true)
            put("isAudioOnly", true)
            put("tunerSettingValue", "AUTOMIX_SETTING_NORMAL")
        }
        val first = callWithRetry("next", body)
        val (initial, firstToken) = YtmParser.parseRadioPanel(first, isContinuation = false)
        val items = initial.toMutableList()
        var token = firstToken

        fun filterRadio(list: List<Pair<Track, Boolean>>): List<Track> {
            val hasSongs = list.any { !it.second }
            return list.filter { !hasSongs || !it.second }.map { it.first }
        }

        while (filterRadio(items).size < limit) {
            val t = token ?: break
            token = null
            val contBody = JSONObject().apply {
                put("continuation", t)
                put("enablePersistentPlaylistPanel", true)
                put("isAudioOnly", true)
            }
            val nextJson = runCatching { callWithRetry("next", contBody) }.getOrNull() ?: break
            val (more, nextTok) = YtmParser.parseRadioPanel(nextJson, isContinuation = true)
            if (more.isEmpty()) break
            items.addAll(more)
            token = nextTok
        }

        val result = filterRadio(items)
        Log.d(TAG, "radio($videoId) -> ${result.size} pistas")
        result
    }

    private suspend fun collectGridPages(initial: List<Card>, firstToken: String?): List<Card> {
        val cards = initial.toMutableList()
        var token = firstToken
        for (i in 0 until 20) {
            val t = token ?: break
            val nextJson = runCatching {
                callWithRetry("browse", JSONObject().put("continuation", t))
            }.getOrNull() ?: break
            val (more, nextTok) = YtmParser.parseGridContinuation(nextJson)
            if (more.isEmpty()) break
            cards.addAll(more)
            token = nextTok
        }
        return cards
    }

    private suspend fun callWithRetry(endpoint: String, body: JSONObject): JSONObject {
        val waits = longArrayOf(500L, 1500L, 3000L)
        var lastError: Throwable? = null
        for (attempt in 0..waits.size) {
            val fresh = attempt == waits.size
            try {
                return callOnce(endpoint, body, forceFresh = fresh)
            } catch (e: HttpStatusException) {
                lastError = e
                val retryable = e.status == 400 || e.status == 403 || e.status >= 500
                if (!retryable || attempt == waits.size) throw e
                Log.w(TAG, "Retry $endpoint tras HTTP ${e.status} (intento ${attempt + 1})")
                kotlinx.coroutines.delay(waits[attempt])
            }
        }
        throw lastError ?: IllegalStateException("Error desconocido en $endpoint")
    }

    private suspend fun callOnce(endpoint: String, body: JSONObject, forceFresh: Boolean): JSONObject {
        val web = getWebContext(forceFresh)
        val tz = TimeZone.getDefault()
        val utcOffsetMin = tz.getOffset(System.currentTimeMillis()) / 60_000
        val locale = Locale.getDefault()
        val hl = overrideHl?.takeIf { it.isNotBlank() } ?: locale.language.ifBlank { "en" }
        val gl = overrideGl?.takeIf { it.isNotBlank() } ?: locale.country.ifBlank { "US" }

        val payload = JSONObject(body.toString()).apply {
            put("context", JSONObject().apply {
                put("client", JSONObject().apply {
                    put("clientName", "WEB_REMIX")
                    put("clientVersion", web.version)
                    put("platform", "DESKTOP")
                    put("originalUrl", ORIGIN)
                    put("visitorData", web.visitorData)
                    put("hl", hl)
                    put("gl", gl)
                    put("timeZone", tz.id)
                    put("utcOffsetMinutes", utcOffsetMin)
                })
                put("request", JSONObject().put("useSsl", true))
                put("user", JSONObject().put("lockedSafetyMode", false))
            })
        }

        val sessionStore = SessionStore.current()
        val session = sessionStore?.currentSession
        val url = "$ORIGIN/youtubei/v1/$endpoint?prettyPrint=false"
        val reqBuilder = Request.Builder()
            .url(url)
            .post(payload.toString().toRequestBody(JSON_MEDIA))
            .header("User-Agent", UA)
            .header("Origin", ORIGIN)
            .header("X-Origin", ORIGIN)
            .header("Referer", ORIGIN)
            .header("X-YouTube-Client-Name", "67")
            .header("X-YouTube-Client-Version", web.version)

        if (session != null) {
            reqBuilder.header("Cookie", session.cookie)
            reqBuilder.header("X-Goog-AuthUser", "0")
            session.pageId?.let { reqBuilder.header("X-Goog-PageId", it) }
            sessionStore.authorizationHeader(ORIGIN, session.cookie)?.let {
                reqBuilder.header("Authorization", it)
            }
        } else {
            reqBuilder.header("Cookie", CONSENT_COOKIE)
        }

        if (web.visitorData.isNotEmpty()) {
            reqBuilder.header("X-Goog-Visitor-Id", web.visitorData)
        }

        Log.d(TAG, "POST $url (hl=$hl, gl=$gl, auth=${session != null})")
        client.newCall(reqBuilder.build()).execute().use { resp ->
            val code = resp.code
            if (session != null) {
                sessionStore.rotateCookies(resp.headers("Set-Cookie"))
            }
            val text = resp.body?.string().orEmpty()
            Log.d(TAG, "POST $url -> HTTP $code (${text.length} bytes)")
            if (!resp.isSuccessful) {
                if (code == 401 || code == 403) {
                    throw YtmAuthException(code, text.take(200))
                }
                throw HttpStatusException(code, text.take(200))
            }
            return JSONObject(text)
        }
    }

    private fun between(text: String, start: String, end: String): String? {
        val i = text.indexOf(start)
        if (i == -1) return null
        val from = i + start.length
        val j = text.indexOf(end, from)
        if (j == -1) return null
        return text.substring(from, j).takeIf { it.isNotEmpty() }
    }

    class YtmAuthException(val status: Int, bodySnippet: String) :
        Exception("Sesión vencida o sin permisos (HTTP $status)${if (bodySnippet.isNotBlank()) ": $bodySnippet" else ""}")

    private class HttpStatusException(val status: Int, bodySnippet: String) :
        Exception("HTTP $status${if (bodySnippet.isNotBlank()) ": $bodySnippet" else ""}")
}
