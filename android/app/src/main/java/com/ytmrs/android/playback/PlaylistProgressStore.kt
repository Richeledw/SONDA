package com.ytmrs.android.playback

import android.content.Context

/**
 * Recuerda la última pista reproducida dentro de cada playlist para ofrecer "Reanudar".
 */
object PlaylistProgressStore {
    private const val PREFS = "sonda_playlist_progress"

    fun save(context: Context, playlistId: String, trackId: String) {
        if (playlistId.isBlank() || trackId.isBlank()) return
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(playlistId, trackId)
            .apply()
    }

    fun lastTrackId(context: Context, playlistId: String): String? {
        if (playlistId.isBlank()) return null
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(playlistId, null)
    }
}
