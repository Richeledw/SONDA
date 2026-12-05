package com.ytmrs.android.ui

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONObject

data class EpisodeProgress(
    val positionMs: Long,
    val durationMs: Long,
    val played: Boolean,
)

/**
 * Persists resume position and played status for podcast episodes.
 */
object EpisodeProgressStore {
    private const val PREFS = "sonda_episode_progress"
    private const val KEY_MAP = "progress_json"
    private const val MAX_ENTRIES = 200

    private val _progress = MutableStateFlow<Map<String, EpisodeProgress>>(emptyMap())
    val progress: StateFlow<Map<String, EpisodeProgress>> = _progress.asStateFlow()

    @Volatile
    private var appContext: Context? = null

    fun init(context: Context) {
        if (appContext != null) return
        appContext = context.applicationContext
        val raw = appContext?.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            ?.getString(KEY_MAP, null) ?: return
        runCatching {
            val obj = JSONObject(raw)
            val loaded = LinkedHashMap<String, EpisodeProgress>(obj.length())
            val keys = obj.keys()
            while (keys.hasNext()) {
                val id = keys.next()
                val item = obj.optJSONObject(id) ?: continue
                loaded[id] = EpisodeProgress(
                    positionMs = item.optLong("pos", 0L),
                    durationMs = item.optLong("dur", 0L),
                    played = item.optBoolean("played", false),
                )
            }
            _progress.value = loaded
        }
    }

    fun get(episodeId: String): EpisodeProgress? = _progress.value[episodeId]

    fun update(episodeId: String, positionMs: Long, durationMs: Long) {
        if (episodeId.isBlank() || durationMs <= 0L) return
        val played = positionMs >= (durationMs - 15_000L).coerceAtLeast((durationMs * 0.92f).toLong())
        val next = LinkedHashMap(_progress.value)
        next[episodeId] = EpisodeProgress(
            positionMs = if (played) 0L else positionMs.coerceAtLeast(0L),
            durationMs = durationMs,
            played = played,
        )
        while (next.size > MAX_ENTRIES) {
            val oldest = next.keys.firstOrNull() ?: break
            next.remove(oldest)
        }
        _progress.value = next
        persist(next)
    }

    private fun persist(map: Map<String, EpisodeProgress>) {
        val ctx = appContext ?: return
        val root = JSONObject()
        for ((id, ep) in map) {
            root.put(
                id,
                JSONObject()
                    .put("pos", ep.positionMs)
                    .put("dur", ep.durationMs)
                    .put("played", ep.played),
            )
        }
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_MAP, root.toString())
            .apply()
    }
}
