package com.ytmrs.android.network

import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/**
 * Cliente InnerTube `ANDROID_VR` fiel a `src/innertube.rs::album_queue` y `src/ytm.rs::album_songs`.
 * Devuelve las canciones reales de un álbum (`OLAK5uy_...`) en lugar de sus videos musicales.
 */
class AndroidVrClient {
    companion object {
        private const val TAG = "YTM"
        private const val NEXT_URL = "https://youtubei.googleapis.com/youtubei/v1/next?prettyPrint=false"
        private const val VERSION = "1.73.21"
        private const val UA =
            "com.google.android.apps.youtube.vr.pico/$VERSION (Linux; U; Android 10; A8110 Build/QKQ1) gzip"
        private val JSON_MEDIA = "application/json; charset=utf-8".toMediaType()
    }

    data class AlbumSong(
        val id: String,
        val title: String,
        val durationSec: Int?,
    )

    private val client = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .build()

    suspend fun albumSongs(playlistId: String): List<AlbumSong>? = withContext(Dispatchers.IO) {
        val body = JSONObject().apply {
            put("context", JSONObject().apply {
                put("client", JSONObject().apply {
                    put("clientName", "ANDROID_VR")
                    put("clientVersion", VERSION)
                    put("deviceMake", "Pico")
                    put("deviceModel", "A8110")
                    put("osName", "Android")
                    put("osVersion", "10")
                    put("androidSdkVersion", 29)
                    put("hl", "en")
                    put("gl", "US")
                })
            })
            put("playlistId", playlistId)
            put("contentCheckOk", true)
            put("racyCheckOk", true)
        }

        val req = Request.Builder()
            .url(NEXT_URL)
            .post(body.toString().toRequestBody(JSON_MEDIA))
            .header("User-Agent", UA)
            .header("X-YouTube-Client-Name", "28")
            .header("X-YouTube-Client-Version", VERSION)
            .build()

        Log.d(TAG, "POST $NEXT_URL (ANDROID_VR albumQueue=$playlistId)")
        client.newCall(req).execute().use { resp ->
            val code = resp.code
            val text = resp.body?.string().orEmpty()
            Log.d(TAG, "POST $NEXT_URL -> HTTP $code (${text.length} bytes)")
            if (!resp.isSuccessful) return@withContext null

            val json = JSONObject(text)
            val list = json.optJSONObject("contents")
                ?.optJSONObject("singleColumnWatchNextResults")
                ?.optJSONObject("playlist")
                ?.optJSONObject("playlist") ?: return@withContext null

            val title = list.optString("title")
            if (!title.startsWith("Album")) return@withContext null

            val contents = list.optJSONArray("contents") ?: return@withContext null
            val out = mutableListOf<AlbumSong>()
            for (i in 0 until contents.length()) {
                val r = contents.optJSONObject(i)?.optJSONObject("playlistPanelVideoRenderer")
                    ?: return@withContext null
                val id = r.optString("videoId").takeIf { it.isNotEmpty() } ?: return@withContext null
                val songTitle = extractText(r.optJSONObject("title")) ?: return@withContext null
                val dur = extractText(r.optJSONObject("lengthText"))?.let(::parseDuration)
                out.add(AlbumSong(id = id, title = songTitle, durationSec = dur))
            }
            Log.d(TAG, "ANDROID_VR albumSongs($playlistId) -> ${out.size} canciones")
            out
        }
    }

    private fun extractText(v: JSONObject?): String? {
        if (v == null) return null
        val simple = v.optString("simpleText").takeIf { it.isNotEmpty() }
        if (simple != null) return simple
        val runs = v.optJSONArray("runs") ?: return null
        val sb = StringBuilder()
        for (i in 0 until runs.length()) {
            sb.append(runs.optJSONObject(i)?.optString("text").orEmpty())
        }
        return sb.toString().takeIf { it.isNotEmpty() }
    }

    private fun parseDuration(s: String): Int? {
        val parts = s.trim().split(':')
        if (parts.size !in 2..3) return null
        val nums = parts.map { it.toIntOrNull() ?: return null }
        return if (nums.size == 2) nums[0] * 60 + nums[1] else nums[0] * 3600 + nums[1] * 60 + nums[2]
    }
}
