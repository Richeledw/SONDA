package com.ytmrs.android.ui

import android.content.Context
import com.ytmrs.android.model.Card
import com.ytmrs.android.model.Chip
import com.ytmrs.android.model.HomePage
import com.ytmrs.android.model.Link
import com.ytmrs.android.model.Shelf
import com.ytmrs.android.model.ShelfKind
import com.ytmrs.android.model.Target
import com.ytmrs.android.model.Thumb
import com.ytmrs.android.model.Track
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * Persiste en disco la última instantánea del Inicio (para mostrar al instante) y
 * el historial de 7 días de ítems mostrados ("vistos recientemente").
 */
class HomeFeedCacheStore(context: Context) {
    private val cacheFile = File(context.filesDir, "home_feed_cache.json")
    private val seenFile = File(context.filesDir, "home_seen_ids.json")

    data class CachedHome(
        val cacheKey: String,
        val savedAtMs: Long,
        val page: HomePage,
    )

    fun loadPage(expectedKey: String): CachedHome? = runCatching {
        if (!cacheFile.exists()) return null
        val root = JSONObject(cacheFile.readText(Charsets.UTF_8))
        val key = root.optString("key")
        if (key != expectedKey) return null
        val savedAt = root.optLong("savedAtMs", 0L)
        val pageObj = root.optJSONObject("page") ?: return null
        CachedHome(key, savedAt, decodeHomePage(pageObj))
    }.getOrNull()

    fun savePage(cacheKey: String, savedAtMs: Long, page: HomePage) {
        runCatching {
            val root = JSONObject().apply {
                put("key", cacheKey)
                put("savedAtMs", savedAtMs)
                put("page", encodeHomePage(page))
            }
            val tmp = File(cacheFile.parentFile, "${cacheFile.name}.tmp")
            tmp.writeText(root.toString(), Charsets.UTF_8)
            if (!tmp.renameTo(cacheFile)) {
                tmp.copyTo(cacheFile, overwrite = true)
                tmp.delete()
            }
        }
    }

    fun loadSeen(nowMs: Long = System.currentTimeMillis()): Map<String, Long> = runCatching {
        if (!seenFile.exists()) return emptyMap()
        val root = JSONObject(seenFile.readText(Charsets.UTF_8))
        val raw = LinkedHashMap<String, Long>()
        val keys = root.keys()
        while (keys.hasNext()) {
            val k = keys.next()
            raw[k] = root.optLong(k, 0L)
        }
        HomeFeedComposer.pruneSeen(raw, nowMs)
    }.getOrDefault(emptyMap())

    fun recordSeen(newKeys: Set<String>, nowMs: Long = System.currentTimeMillis()): Map<String, Long> {
        val merged = LinkedHashMap(loadSeen(nowMs))
        for (k in newKeys) {
            merged[k] = nowMs
        }
        val pruned = HomeFeedComposer.pruneSeen(merged, nowMs)
        runCatching {
            val root = JSONObject()
            for ((k, ts) in pruned) {
                root.put(k, ts)
            }
            val tmp = File(seenFile.parentFile, "${seenFile.name}.tmp")
            tmp.writeText(root.toString(), Charsets.UTF_8)
            if (!tmp.renameTo(seenFile)) {
                tmp.copyTo(seenFile, overwrite = true)
                tmp.delete()
            }
        }
        return pruned
    }

    private fun encodeHomePage(page: HomePage): JSONObject = JSONObject().apply {
        put("chips", JSONArray().apply {
            page.chips.forEach { c ->
                put(JSONObject().apply {
                    put("title", c.title)
                    if (c.params != null) put("params", c.params)
                    put("selected", c.selected)
                })
            }
        })
        put("shelves", JSONArray().apply {
            page.shelves.forEach { s -> put(encodeShelf(s)) }
        })
        if (page.continuation != null) put("continuation", page.continuation)
    }

    private fun decodeHomePage(obj: JSONObject): HomePage {
        val chipsArr = obj.optJSONArray("chips") ?: JSONArray()
        val chips = (0 until chipsArr.length()).mapNotNull { i ->
            val o = chipsArr.optJSONObject(i) ?: return@mapNotNull null
            Chip(
                title = o.optString("title"),
                params = o.optString("params").takeIf { it.isNotEmpty() },
                selected = o.optBoolean("selected", false),
            )
        }
        val shelvesArr = obj.optJSONArray("shelves") ?: JSONArray()
        val shelves = (0 until shelvesArr.length()).mapNotNull { i ->
            shelvesArr.optJSONObject(i)?.let(::decodeShelf)
        }
        val cont = obj.optString("continuation").takeIf { it.isNotEmpty() }
        return HomePage(chips = chips, shelves = shelves, continuation = cont)
    }

    private fun encodeShelf(s: Shelf): JSONObject = JSONObject().apply {
        put("title", s.title)
        if (s.strapline != null) put("strapline", s.strapline)
        if (s.strapThumb != null) put("strapThumb", s.strapThumb)
        when (val k = s.kind) {
            is ShelfKind.Songs -> {
                put("kind", "songs")
                put("rows", k.rows)
                put("tracks", JSONArray().apply { k.tracks.forEach { put(encodeTrack(it)) } })
            }
            is ShelfKind.Cards -> {
                put("kind", "cards")
                put("items", JSONArray().apply { k.items.forEach { put(encodeCard(it)) } })
            }
        }
    }

    private fun decodeShelf(obj: JSONObject): Shelf? {
        val title = obj.optString("title")
        val strapline = obj.optString("strapline").takeIf { it.isNotEmpty() }
        val strapThumb = obj.optString("strapThumb").takeIf { it.isNotEmpty() }
        val kind = when (obj.optString("kind")) {
            "songs" -> {
                val arr = obj.optJSONArray("tracks") ?: JSONArray()
                val tracks = (0 until arr.length()).mapNotNull { i -> arr.optJSONObject(i)?.let(::decodeTrack) }
                ShelfKind.Songs(tracks = tracks, rows = obj.optInt("rows", 4))
            }
            "cards" -> {
                val arr = obj.optJSONArray("items") ?: JSONArray()
                val cards = (0 until arr.length()).mapNotNull { i -> arr.optJSONObject(i)?.let(::decodeCard) }
                ShelfKind.Cards(items = cards)
            }
            else -> return null
        }
        return Shelf(title = title, strapline = strapline, strapThumb = strapThumb, kind = kind)
    }

    private fun encodeThumbs(thumbs: List<Thumb>): JSONArray = JSONArray().apply {
        thumbs.forEach { t ->
            put(JSONObject().apply {
                put("url", t.url)
                put("w", t.width)
                put("h", t.height)
            })
        }
    }

    private fun decodeThumbs(arr: JSONArray?): List<Thumb> {
        if (arr == null) return emptyList()
        return (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            Thumb(o.optString("url"), o.optInt("w"), o.optInt("h"))
        }
    }

    private fun encodeTrack(t: Track): JSONObject = JSONObject().apply {
        put("id", t.id)
        put("title", t.title)
        put("artists", JSONArray().apply {
            t.artists.forEach { a ->
                put(JSONObject().apply {
                    put("name", a.name)
                    if (a.id != null) put("id", a.id)
                })
            }
        })
        t.album?.let { al ->
            put("album", JSONObject().apply {
                put("name", al.name)
                if (al.id != null) put("id", al.id)
            })
        }
        t.durationSec?.let { put("durationSec", it) }
        put("thumbs", encodeThumbs(t.thumbs))
        if (t.musicVideo) put("musicVideo", true)
        if (t.video) put("video", true)
        if (t.explicit) put("explicit", true)
        if (t.isEpisode) put("isEpisode", true)
    }

    private fun decodeTrack(o: JSONObject): Track {
        val artistsArr = o.optJSONArray("artists") ?: JSONArray()
        val artists = (0 until artistsArr.length()).mapNotNull { i ->
            val ao = artistsArr.optJSONObject(i) ?: return@mapNotNull null
            Link(ao.optString("name"), ao.optString("id").takeIf { it.isNotEmpty() })
        }
        val albumObj = o.optJSONObject("album")
        val album = albumObj?.let { Link(it.optString("name"), it.optString("id").takeIf { id -> id.isNotEmpty() }) }
        val dur = if (o.has("durationSec")) o.optInt("durationSec") else null
        return Track(
            id = o.optString("id"),
            title = o.optString("title"),
            artists = artists,
            album = album,
            durationSec = dur,
            thumbs = decodeThumbs(o.optJSONArray("thumbs")),
            musicVideo = o.optBoolean("musicVideo", false),
            video = o.optBoolean("video", false),
            explicit = o.optBoolean("explicit", false),
            isEpisode = o.optBoolean("isEpisode", false),
        )
    }

    private fun encodeCard(c: Card): JSONObject = JSONObject().apply {
        put("title", c.title)
        put("subtitle", c.subtitle)
        put("thumbs", encodeThumbs(c.thumbs))
        put("round", c.round)
        when (val t = c.target) {
            is Target.Song -> {
                put("targetType", "song")
                put("track", encodeTrack(t.track))
            }
            is Target.Album -> {
                put("targetType", "album")
                put("targetId", t.id)
            }
            is Target.Playlist -> {
                put("targetType", "playlist")
                put("targetId", t.id)
            }
            is Target.Artist -> {
                put("targetType", "artist")
                put("targetId", t.id)
            }
        }
    }

    private fun decodeCard(o: JSONObject): Card? {
        val target = when (o.optString("targetType")) {
            "song" -> o.optJSONObject("track")?.let { Target.Song(decodeTrack(it)) } ?: return null
            "album" -> Target.Album(o.optString("targetId"))
            "playlist" -> Target.Playlist(o.optString("targetId"))
            "artist" -> Target.Artist(o.optString("targetId"))
            else -> return null
        }
        return Card(
            title = o.optString("title"),
            subtitle = o.optString("subtitle"),
            thumbs = decodeThumbs(o.optJSONArray("thumbs")),
            target = target,
            round = o.optBoolean("round", false),
        )
    }
}
