package com.ytmrs.android.playback

import android.content.Context
import android.util.Log
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.ytmrs.android.model.Link
import com.ytmrs.android.model.Thumb
import com.ytmrs.android.model.Track
import kotlinx.coroutines.flow.first
import org.json.JSONArray
import org.json.JSONObject

private val Context.playbackDataStore by preferencesDataStore(name = "ytm_playback_state")

data class SavedPlaybackState(
    val queue: List<Track>,
    val index: Int,
    val positionMs: Long,
    val shuffled: Boolean,
    val repeatMode: RepeatMode,
)

/**
 * Persiste cola, índice actual, posición, aleatorio y repetir en DataStore
 * para restaurar la sesión tras muerte del proceso o reinicio del teléfono.
 */
class PlaybackStateStore(private val context: Context) {
    companion object {
        private const val TAG = "YTM"
        private val KEY_QUEUE = stringPreferencesKey("queue_json")
        private val KEY_INDEX = intPreferencesKey("queue_index")
        private val KEY_POSITION = longPreferencesKey("position_ms")
        private val KEY_SHUFFLED = booleanPreferencesKey("shuffled")
        private val KEY_REPEAT = stringPreferencesKey("repeat_mode")
    }

    suspend fun save(state: SavedPlaybackState) {
        runCatching {
            val json = encodeTracks(state.queue)
            context.playbackDataStore.edit { prefs ->
                prefs[KEY_QUEUE] = json
                prefs[KEY_INDEX] = state.index
                prefs[KEY_POSITION] = state.positionMs
                prefs[KEY_SHUFFLED] = state.shuffled
                prefs[KEY_REPEAT] = state.repeatMode.name
            }
        }.onFailure {
            Log.w(TAG, "Error guardando estado en DataStore: ${it.message}")
        }
    }

    suspend fun load(): SavedPlaybackState? {
        return runCatching {
            val prefs = context.playbackDataStore.data.first()
            val json = prefs[KEY_QUEUE] ?: return null
            val queue = decodeTracks(json)
            if (queue.isEmpty()) return null
            val idx = (prefs[KEY_INDEX] ?: 0).coerceIn(0, queue.lastIndex)
            val pos = (prefs[KEY_POSITION] ?: 0L).coerceAtLeast(0L)
            val shuffled = prefs[KEY_SHUFFLED] ?: false
            val repeat = prefs[KEY_REPEAT]?.let { runCatching { RepeatMode.valueOf(it) }.getOrNull() }
                ?: RepeatMode.OFF
            Log.d(TAG, "Estado restaurado de DataStore: tracks=${queue.size}, idx=$idx, pos=${pos}ms")
            SavedPlaybackState(queue, idx, pos, shuffled, repeat)
        }.onFailure {
            Log.w(TAG, "Error leyendo estado de DataStore: ${it.message}")
        }.getOrNull()
    }

    private fun encodeTracks(tracks: List<Track>): String {
        val arr = JSONArray()
        tracks.forEach { t ->
            arr.put(JSONObject().apply {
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
                if (t.album != null) {
                    put("album", JSONObject().apply {
                        put("name", t.album.name)
                        if (t.album.id != null) put("id", t.album.id)
                    })
                }
                if (t.durationSec != null) put("durationSec", t.durationSec)
                put("thumbs", JSONArray().apply {
                    t.thumbs.forEach { th ->
                        put(JSONObject().apply {
                            put("url", th.url)
                            put("width", th.width)
                            put("height", th.height)
                        })
                    }
                })
                put("musicVideo", t.musicVideo)
                put("video", t.video)
                put("explicit", t.explicit)
            })
        }
        return arr.toString()
    }

    private fun decodeTracks(raw: String): List<Track> {
        val arr = JSONArray(raw)
        return buildList {
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val id = o.optString("id").takeIf { it.isNotEmpty() } ?: continue
                val title = o.optString("title")
                val artistsArr = o.optJSONArray("artists")
                val artists = buildList {
                    if (artistsArr != null) {
                        for (j in 0 until artistsArr.length()) {
                            val a = artistsArr.optJSONObject(j) ?: continue
                            add(Link(a.optString("name"), a.optString("id").takeIf { it.isNotEmpty() }))
                        }
                    }
                }
                val albumObj = o.optJSONObject("album")
                val album = albumObj?.let {
                    Link(it.optString("name"), it.optString("id").takeIf { idStr -> idStr.isNotEmpty() })
                }
                val dur = if (o.has("durationSec")) o.optInt("durationSec") else null
                val thumbsArr = o.optJSONArray("thumbs")
                val thumbs = buildList {
                    if (thumbsArr != null) {
                        for (j in 0 until thumbsArr.length()) {
                            val th = thumbsArr.optJSONObject(j) ?: continue
                            add(Thumb(th.optString("url"), th.optInt("width"), th.optInt("height")))
                        }
                    }
                }
                add(
                    Track(
                        id = id,
                        title = title,
                        artists = artists,
                        album = album,
                        durationSec = dur,
                        thumbs = thumbs,
                        musicVideo = o.optBoolean("musicVideo", false),
                        video = o.optBoolean("video", false),
                        explicit = o.optBoolean("explicit", false),
                    )
                )
            }
        }
    }
}
