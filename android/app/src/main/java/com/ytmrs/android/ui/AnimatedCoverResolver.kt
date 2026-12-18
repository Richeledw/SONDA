package com.ytmrs.android.ui

import android.content.Context
import android.net.Uri
import android.util.Base64
import android.view.TextureView
import androidx.annotation.OptIn
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import com.ytmrs.android.model.Track
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.text.Normalizer
import java.util.concurrent.TimeUnit

/**
 * Resuelve portadas animadas (editorialVideo HLS/MP4 de Apple Music) igual que desktop/src/canvas.rs.
 * Nunca interfiere con el foco de audio ni con la reproducción de SONDA.
 */
object AnimatedCoverResolver {
    private const val UA =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/140.0.0.0 Safari/537.36"
    private const val DAY_SEC = 86_400L
    private const val MAX_ENTRIES = 1500
    private const val CACHE_FILE = "animated_covers_cache.json"

    private val http: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(12, TimeUnit.SECONDS)
            .build()
    }

    private val tokenMutex = Mutex()
    private var cachedJwt: String? = null
    private var tokenExpiresSec: Long = 0L
    private var tokenRetryAfterSec: Long = 0L

    private val cacheMutex = Mutex()
    private var cacheLoaded = false
    private val cacheMap = LinkedHashMap<String, CacheEntry>()

    private data class CacheEntry(
        val clip: String?,
        val atSec: Long,
    ) {
        fun isFresh(nowSec: Long): Boolean {
            val ttl = if (clip != null) 30L * DAY_SEC else 3L * DAY_SEC
            return (nowSec - atSec) < ttl
        }
    }

    suspend fun resolveClipUrl(context: Context, track: Track?): String? {
        if (track == null || track.id.isBlank()) return null
        val key = track.id
        val now = System.currentTimeMillis() / 1000L

        val cached = cacheMutex.withLock {
            ensureLoaded(context)
            cacheMap[key]?.takeIf { it.isFresh(now) }
        }
        if (cached != null) return cached.clip

        val clip = withContext(Dispatchers.IO) {
            runCatching { fetchFromApple(track) }.getOrNull()
        }

        cacheMutex.withLock {
            ensureLoaded(context)
            cacheMap[key] = CacheEntry(clip = clip, atSec = now)
            if (cacheMap.size > MAX_ENTRIES) {
                val it = cacheMap.entries.iterator()
                while (cacheMap.size > MAX_ENTRIES && it.hasNext()) {
                    it.next()
                    it.remove()
                }
            }
            saveCache(context)
        }
        return clip
    }

    private fun ensureLoaded(context: Context) {
        if (cacheLoaded) return
        cacheLoaded = true
        val file = File(context.filesDir, CACHE_FILE)
        if (!file.exists()) return
        runCatching {
            val root = JSONObject(file.readText())
            val keys = root.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                val obj = root.optJSONObject(k) ?: continue
                val clip = obj.optString("c", "").takeIf { it.isNotEmpty() }
                val at = obj.optLong("t", 0L)
                if (at > 0L) cacheMap[k] = CacheEntry(clip, at)
            }
        }
    }

    private fun saveCache(context: Context) {
        runCatching {
            val root = JSONObject()
            for ((k, v) in cacheMap) {
                val obj = JSONObject()
                if (v.clip != null) obj.put("c", v.clip)
                obj.put("t", v.atSec)
                root.put(k, obj)
            }
            File(context.filesDir, CACHE_FILE).writeText(root.toString())
        }
    }

    private suspend fun getAppleToken(): String? = tokenMutex.withLock {
        val now = System.currentTimeMillis() / 1000L
        val existing = cachedJwt
        if (existing != null && now + 60L < tokenExpiresSec) return existing
        if (now < tokenRetryAfterSec) return null

        val found = withContext(Dispatchers.IO) {
            runCatching {
                val browseReq = Request.Builder()
                    .url("https://music.apple.com/us/browse")
                    .header("User-Agent", UA)
                    .build()
                val html = http.newCall(browseReq).execute().use { resp ->
                    if (!resp.isSuccessful) return@runCatching null
                    resp.body?.string()
                } ?: return@runCatching null

                val scriptRegex = Regex("""(/assets/index[^"']+\.js)""")
                val scripts = scriptRegex.findAll(html).map { it.groupValues[1] }.distinct().toList()
                val jwtRegex = Regex("""eyJ[A-Za-z0-9_-]+\.[A-Za-z0-9_-]+\.[A-Za-z0-9_-]+""")

                for (path in scripts) {
                    val jsReq = Request.Builder()
                        .url("https://music.apple.com$path")
                        .header("User-Agent", UA)
                        .build()
                    val js = http.newCall(jsReq).execute().use { resp ->
                        if (!resp.isSuccessful) null else resp.body?.string()
                    } ?: continue

                    for (m in jwtRegex.findAll(js)) {
                        val jwt = m.value
                        val exp = parseJwtExpiry(jwt)
                        if (exp != null && exp > now) {
                            return@runCatching jwt to exp
                        }
                    }
                }
                null
            }.getOrNull()
        }

        if (found != null) {
            cachedJwt = found.first
            tokenExpiresSec = found.second
            tokenRetryAfterSec = 0L
            found.first
        } else {
            tokenRetryAfterSec = now + 30L * 60L
            null
        }
    }

    private fun parseJwtExpiry(jwt: String): Long? {
        val parts = jwt.split('.')
        if (parts.size != 3) return null
        return runCatching {
            val decoded = Base64.decode(parts[1], Base64.URL_SAFE or Base64.NO_PADDING or Base64.NO_WRAP)
            val json = JSONObject(String(decoded, Charsets.UTF_8))
            json.optLong("exp", 0L).takeIf { it > 0L }
        }.getOrNull()
    }

    private suspend fun fetchFromApple(track: Track): String? {
        val token = getAppleToken() ?: return null
        val title = cleanTitle(track.title)
        val artist = track.artists.firstOrNull()?.name?.takeIf { it.isNotBlank() } ?: return null
        val wanted = splitArtists(artist)
        val album = track.album?.name?.takeIf { it.isNotBlank() } ?: return null

        val parts = mutableListOf(artist, title)
        if (!title.lowercase().contains(album.lowercase())) {
            parts.add(album)
        }
        val term = parts.joinToString(" ")

        val searchUrl = "https://amp-api.music.apple.com/v1/catalog/us/search".toHttpUrlOrNull()
            ?.newBuilder()
            ?.addQueryParameter("term", term)
            ?.addQueryParameter("types", "songs")
            ?.addQueryParameter("limit", "10")
            ?.addQueryParameter("extend", "editorialVideo")
            ?.addQueryParameter("include", "albums")
            ?.build()
            ?.toString()
            ?: return null

        val found = appleGet(searchUrl, token) ?: return null
        val songs = found.optJSONObject("results")
            ?.optJSONObject("songs")
            ?.optJSONArray("data")
            ?: return null

        for (i in 0 until songs.length()) {
            val hit = songs.optJSONObject(i) ?: continue
            val a = hit.optJSONObject("attributes") ?: continue
            val hitAlbum = a.optString("albumName", "")
            val hitTitle = a.optString("name", "")
            val hitArtist = a.optString("artistName", "")
            if (isCompilation(hitAlbum) ||
                !ownAlbum(hitAlbum, hitTitle, album, track.title) ||
                !sameArtists(wanted, hitArtist) ||
                !sameTitle(hitTitle, title)
            ) {
                continue
            }
            extractMotion(a.optJSONObject("editorialVideo"))?.let { return it }

            val albumId = hit.optJSONObject("relationships")
                ?.optJSONObject("albums")
                ?.optJSONArray("data")
                ?.optJSONObject(0)
                ?.optString("id", "")
                ?.takeIf { it.isNotEmpty() }
                ?: extractAlbumId(a.optString("url", ""))
                ?: continue

            val albumJson = appleGet(
                "https://amp-api.music.apple.com/v1/catalog/us/albums/$albumId?extend=editorialVideo",
                token,
            ) ?: continue
            val albumAttrs = albumJson.optJSONArray("data")
                ?.optJSONObject(0)
                ?.optJSONObject("attributes")
                ?: continue
            extractMotion(albumAttrs.optJSONObject("editorialVideo"))?.let { return it }
        }
        return null
    }

    private fun appleGet(url: String, token: String): JSONObject? {
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", UA)
            .header("Authorization", "Bearer $token")
            .header("Origin", "https://music.apple.com")
            .header("Referer", "https://music.apple.com/")
            .build()
        return http.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return null
            val body = resp.body?.string() ?: return null
            runCatching { JSONObject(body) }.getOrNull()
        }
    }

    private fun extractMotion(video: JSONObject?): String? {
        if (video == null) return null
        val keys = arrayOf("motionDetailSquare", "motionSquareVideo1x1", "motionDetailTall", "motionTallVideo3x4")
        val fields = arrayOf("video", "videoUrl", "hlsUrl", "url")
        for (k in keys) {
            val obj = video.optJSONObject(k) ?: continue
            for (f in fields) {
                val u = obj.optString(f, "")
                if (u.isNotEmpty()) return u
            }
        }
        return null
    }

    private fun extractAlbumId(url: String): String? {
        val after = url.split("/album/").getOrNull(1)?.split('?')?.firstOrNull() ?: return null
        val id = after.substringAfterLast('/')
        return id.takeIf { it.isNotEmpty() && it.all(Char::isDigit) }
    }

    private fun normalize(s: String): String {
        val nfd = Normalizer.normalize(s, Normalizer.Form.NFD)
        val sb = StringBuilder(nfd.length)
        for (ch in nfd) {
            val type = Character.getType(ch)
            if (type == Character.NON_SPACING_MARK.toInt() ||
                type == Character.COMBINING_SPACING_MARK.toInt() ||
                type == Character.ENCLOSING_MARK.toInt()
            ) {
                continue
            }
            val lower = ch.lowercaseChar()
            sb.append(if (lower.isLetterOrDigit()) lower else ' ')
        }
        return sb.toString().trim().split(Regex("""\s+""")).filter { it.isNotEmpty() }.joinToString(" ")
    }

    private fun splitArtists(line: String): List<String> {
        var s = " ${line.lowercase()} "
        val seps = arrayOf(",", "&", " × ", " x ", " feat. ", " feat ", " ft. ", " ft ", " featuring ", " with ")
        for (sep in seps) {
            s = s.replace(sep, "\u0001")
        }
        return s.split('\u0001').map(::normalize).filter { it.isNotEmpty() }
    }

    private fun cleanTitle(title: String): String {
        val base = title.substringBefore(" - ")
        val sb = StringBuilder()
        var depth = 0
        for (c in base) {
            when (c) {
                '(', '[' -> depth++
                ')', ']' -> depth = (depth - 1).coerceAtLeast(0)
                else -> if (depth == 0) sb.append(c)
            }
        }
        return sb.toString().trim().ifEmpty { base }
    }

    private fun sameTitle(a: String, b: String): Boolean {
        val na = normalize(cleanTitle(a))
        val nb = normalize(cleanTitle(b))
        return na.isNotEmpty() && na == nb
    }

    private fun sameArtists(wanted: List<String>, credited: String): Boolean {
        if (wanted.isEmpty()) return false
        val cred = splitArtists(credited)
        return wanted.all { it in cred }
    }

    private val editionWords = setOf(
        "deluxe", "edition", "expanded", "remastered", "remaster", "version", "bonus",
        "track", "tracks", "special", "anniversary", "super", "explicit", "clean",
        "complete", "reissue", "box", "set", "single", "ep",
    )

    private fun cleanAlbum(album: String): String {
        val words = normalize(album).split(' ').toMutableList()
        fun isDated(w: String): Boolean {
            if (w.length == 4 && (w.startsWith("19") || w.startsWith("20")) && w.all(Char::isDigit)) return true
            for (suffix in arrayOf("st", "nd", "rd", "th")) {
                if (w.endsWith(suffix)) {
                    val prefix = w.removeSuffix(suffix)
                    if (prefix.isNotEmpty() && prefix.all(Char::isDigit)) return true
                }
            }
            return false
        }
        while (words.size > 1 && (words.last() in editionWords || isDated(words.last()))) {
            words.removeAt(words.lastIndex)
        }
        return words.joinToString(" ")
    }

    private fun ownAlbum(hitAlbum: String, hitTitle: String, album: String, title: String): Boolean {
        val a1 = cleanAlbum(hitAlbum)
        val a2 = cleanAlbum(album)
        if (a1.isNotEmpty() && a1 == a2) return true
        val nTitle = normalize(title)
        return normalize(album) == nTitle && nTitle.isNotEmpty() && normalize(hitTitle) == nTitle
    }

    private fun isCompilation(album: String): Boolean {
        val low = album.lowercase()
        return arrayOf("playlist", "essentials", "dj mix", "mixed", "apple music", "today's hits", "set list")
            .any { low.contains(it) }
    }
}

/**
 * Reproduce un clip silencioso en bucle (carátula animada) sobre un TextureView sin pedir foco de audio.
 */
@OptIn(UnstableApi::class)
@Composable
fun AnimatedCoverVideo(
    clipUrl: String,
    isVisible: Boolean,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var isResumed by remember { mutableStateOf(true) }
    var firstFrameRendered by remember(clipUrl) { mutableStateOf(false) }

    DisposableEffect(lifecycleOwner) {
        val obs = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> isResumed = true
                Lifecycle.Event.ON_PAUSE -> isResumed = false
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(obs)
        onDispose { lifecycleOwner.lifecycle.removeObserver(obs) }
    }

    val player = remember(context) {
        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(1500, 4000, 500, 1000)
            .build()
        ExoPlayer.Builder(context)
            .setLoadControl(loadControl)
            .build()
            .apply {
                setAudioAttributes(AudioAttributes.DEFAULT, false)
                volume = 0f
                repeatMode = Player.REPEAT_MODE_ONE
                videoScalingMode = C.VIDEO_SCALING_MODE_SCALE_TO_FIT_WITH_CROPPING
            }
    }

    var videoAspect by remember(clipUrl) { mutableStateOf(1f) }
    var textureRef by remember { mutableStateOf<TextureView?>(null) }

    fun applyCenterCropTransform(tv: TextureView?, aspect: Float) {
        val view = tv ?: return
        val vw = view.width.toFloat()
        val vh = view.height.toFloat()
        if (vw <= 0f || vh <= 0f || aspect <= 0f) return
        val viewAspect = vw / vh
        val scaleX: Float
        val scaleY: Float
        if (aspect > viewAspect) {
            // El video es más ancho que el contenedor: escalar X para cubrir sin deformar
            scaleX = aspect / viewAspect
            scaleY = 1f
        } else {
            // El video es más alto que el contenedor: escalar Y para cubrir sin deformar
            scaleX = 1f
            scaleY = viewAspect / aspect
        }
        val matrix = android.graphics.Matrix()
        matrix.setScale(scaleX, scaleY, vw * 0.5f, vh * 0.5f)
        view.setTransform(matrix)
    }

    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onRenderedFirstFrame() {
                firstFrameRendered = true
                applyCenterCropTransform(textureRef, videoAspect)
            }

            override fun onVideoSizeChanged(videoSize: androidx.media3.common.VideoSize) {
                if (videoSize.width > 0 && videoSize.height > 0) {
                    val ratio = (videoSize.width * videoSize.pixelWidthHeightRatio) / videoSize.height.toFloat()
                    if (ratio.isFinite() && ratio > 0.1f) {
                        videoAspect = ratio
                        applyCenterCropTransform(textureRef, ratio)
                    }
                }
            }
        }
        player.addListener(listener)
        onDispose {
            player.removeListener(listener)
            player.release()
        }
    }

    LaunchedEffect(player, clipUrl) {
        firstFrameRendered = false
        player.setMediaItem(MediaItem.fromUri(Uri.parse(clipUrl)))
        player.prepare()
    }

    val shouldPlay = isVisible && isResumed
    LaunchedEffect(player, shouldPlay) {
        player.playWhenReady = shouldPlay
    }

    val videoAlpha by animateFloatAsState(
        targetValue = if (firstFrameRendered) 1f else 0f,
        animationSpec = tween(durationMillis = 350),
    )

    AndroidView(
        factory = { ctx ->
            TextureView(ctx).also { tv ->
                textureRef = tv
                tv.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ ->
                    applyCenterCropTransform(tv, videoAspect)
                }
                player.setVideoTextureView(tv)
                applyCenterCropTransform(tv, videoAspect)
            }
        },
        update = { tv ->
            textureRef = tv
            player.setVideoTextureView(tv)
            applyCenterCropTransform(tv, videoAspect)
        },
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer { alpha = videoAlpha },
    )
}
