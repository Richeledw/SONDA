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
 * Cliente InnerTube `VISIONOS` fiel a `src/innertube.rs`.
 * Devuelve URLs de stream sin cifrado (`itag 251` Opus, `140`/`139` AAC, o HLS `234`).
 */
class VisionOsClient {
    companion object {
        private const val TAG = "YTM"
        const val UA =
            "Mozilla/5.0 (Macintosh; Intel Mac OS X 15_7_3) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/26.0 Safari/605.1.15"
        private const val PLAYER_URL = "https://www.youtube.com/youtubei/v1/player?prettyPrint=false"
        private const val CLIENT_VERSION = "1.02"
        private val JSON_MEDIA = "application/json; charset=utf-8".toMediaType()
    }

    data class StreamInfo(
        val url: String,
        val size: Long,
        val durationMs: Long,
        val loudnessDb: Float?,
        val opus: Boolean,
        val itag: Int,
        val userAgent: String = UA,
    )

    data class HlsInfo(
        val mediaPlaylistUrl: String,
        val segments: List<Pair<Double, String>>,
        val durationMs: Long,
        val loudnessDb: Float?,
        val userAgent: String = UA,
    )

    class RefusedException(val status: String, val reason: String) :
        Exception("$status: $reason")

    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .build()

    suspend fun audioStream(
        videoId: String,
        visitorData: String,
        opus: Boolean = true,
    ): StreamInfo = withContext(Dispatchers.IO) {
        val resp = player(videoId, visitorData)
        val formats = resp.optJSONObject("streamingData")?.optJSONArray("adaptiveFormats")
            ?: throw IllegalStateException("Sin adaptiveFormats en respuesta VISIONOS")

        val itags = if (opus) intArrayOf(251, 140, 139) else intArrayOf(140, 139)
        for (targetItag in itags) {
            for (i in 0 until formats.length()) {
                val f = formats.optJSONObject(i) ?: continue
                if (f.optInt("itag", -1) != targetItag) continue
                val url = f.optString("url").takeIf { it.isNotEmpty() } ?: continue
                val size = f.optString("contentLength").toLongOrNull() ?: continue
                val durationMs = f.optString("approxDurationMs").toLongOrNull() ?: 0L
                val kbps = (f.optLong("averageBitrate", 0L).takeIf { it > 0 } ?: f.optLong("bitrate", 0L)) / 1000L
                Log.d(TAG, "visionOS: $videoId itag $targetItag ($kbps kbps, $size bytes)")
                return@withContext StreamInfo(
                    url = url,
                    size = size,
                    durationMs = durationMs,
                    loudnessDb = loudness(resp, f),
                    opus = targetItag == 251,
                    itag = targetItag,
                )
            }
        }
        throw IllegalStateException("No audio stream in visionOS player response")
    }

    suspend fun hlsAudio(
        videoId: String,
        visitorData: String,
    ): HlsInfo = withContext(Dispatchers.IO) {
        val resp = player(videoId, visitorData)
        val masterUrl = resp.optJSONObject("streamingData")
            ?.optString("hlsManifestUrl")
            ?.takeIf { it.isNotEmpty() }
            ?: throw IllegalStateException("Sin hlsManifestUrl en respuesta VISIONOS")

        val master = getText(masterUrl)
        val mediaUrl = hlsAudioPlaylist(master, "234")
            ?: throw IllegalStateException("Sin audio AAC (234) en el manifiesto HLS")
        val mediaText = getText(mediaUrl)
        val (segments, listedSec) = hlsSegments(mediaText)
        if (segments.isEmpty()) throw IllegalStateException("Playlist HLS de audio vacía")

        val formats = resp.optJSONObject("streamingData")?.optJSONArray("adaptiveFormats")
        var aacFormat: JSONObject? = null
        if (formats != null) {
            for (i in 0 until formats.length()) {
                val f = formats.optJSONObject(i) ?: continue
                if (f.optInt("itag", -1) == 140) {
                    aacFormat = f
                    break
                }
            }
        }
        val durationMs = aacFormat?.optString("approxDurationMs")?.toLongOrNull()
            ?: (listedSec * 1000.0).toLong()
        Log.d(TAG, "visionOS: $videoId HLS itag 234 (${segments.size} segmentos)")
        HlsInfo(
            mediaPlaylistUrl = mediaUrl,
            segments = segments,
            durationMs = durationMs,
            loudnessDb = loudness(resp, aacFormat),
        )
    }

    private fun player(videoId: String, visitorData: String): JSONObject {
        val body = JSONObject().apply {
            put("context", JSONObject().apply {
                put("client", JSONObject().apply {
                    put("clientName", "VISIONOS")
                    put("clientVersion", CLIENT_VERSION)
                    put("deviceMake", "Apple")
                    put("deviceModel", "RealityDevice17,1")
                    put("userAgent", UA)
                    put("osName", "visionOS")
                    put("osVersion", "26.5.23O471")
                    put("hl", "en")
                    put("gl", "US")
                    if (visitorData.isNotEmpty()) put("visitorData", visitorData)
                })
            })
            put("videoId", videoId)
            put("contentCheckOk", true)
            put("racyCheckOk", true)
        }

        val reqBuilder = Request.Builder()
            .url(PLAYER_URL)
            .post(body.toString().toRequestBody(JSON_MEDIA))
            .header("User-Agent", UA)
            .header("X-YouTube-Client-Name", "101")
            .header("X-YouTube-Client-Version", CLIENT_VERSION)
            .header("Origin", "https://www.youtube.com")

        if (visitorData.isNotEmpty()) {
            reqBuilder.header("X-Goog-Visitor-Id", visitorData)
        }

        Log.d(TAG, "POST $PLAYER_URL (videoId=$videoId, client=VISIONOS)")
        client.newCall(reqBuilder.build()).execute().use { resp ->
            val code = resp.code
            val text = resp.body?.string().orEmpty()
            Log.d(TAG, "POST $PLAYER_URL -> HTTP $code (${text.length} bytes)")
            if (!resp.isSuccessful) {
                throw IllegalStateException("HTTP $code en VISIONOS player")
            }
            val json = JSONObject(text)
            val statusObj = json.optJSONObject("playabilityStatus")
            val status = statusObj?.optString("status").orEmpty()
            if (status != "OK") {
                val reason = statusObj?.optString("reason").orEmpty().ifEmpty { "no reason given" }
                Log.w(TAG, "visionOS rechazó $videoId: $status - $reason")
                throw RefusedException(status.ifEmpty { "UNPLAYABLE" }, reason)
            }
            return json
        }
    }

    private fun getText(url: String): String {
        val req = Request.Builder()
            .url(url)
            .get()
            .header("User-Agent", UA)
            .build()
        Log.d(TAG, "GET HLS $url")
        client.newCall(req).execute().use { resp ->
            Log.d(TAG, "GET HLS -> HTTP ${resp.code}")
            if (!resp.isSuccessful) throw IllegalStateException("HTTP ${resp.code} al leer HLS")
            return resp.body?.string().orEmpty()
        }
    }

    private fun hlsAudioPlaylist(master: String, group: String): String? {
        val target = "GROUP-ID=\"$group\""
        for (line in master.lineSequence()) {
            if (line.startsWith("#EXT-X-MEDIA:") && line.contains("TYPE=AUDIO") && line.contains(target)) {
                val start = line.indexOf("URI=\"")
                if (start != -1) {
                    val from = start + 5
                    val end = line.indexOf('"', from)
                    if (end != -1) return line.substring(from, end)
                }
            }
        }
        return null
    }

    private fun hlsSegments(media: String): Pair<List<Pair<Double, String>>, Double> {
        val out = mutableListOf<Pair<Double, String>>()
        var at = 0.0
        var dur = 0.0
        for (raw in media.lineSequence()) {
            val line = raw.trim()
            if (line.startsWith("#EXTINF:")) {
                dur = line.removePrefix("#EXTINF:").substringBefore(',').trim().toDoubleOrNull() ?: 0.0
            } else if (line.isNotEmpty() && !line.startsWith("#")) {
                out.add(at to line)
                at += dur
                dur = 0.0
            }
        }
        return out to at
    }

    private fun loudness(resp: JSONObject, format: JSONObject?): Float? {
        if (format != null && format.has("loudnessDb")) {
            return format.optDouble("loudnessDb").toFloat()
        }
        val audioCfg = resp.optJSONObject("playerConfig")?.optJSONObject("audioConfig") ?: return null
        val track = when {
            audioCfg.has("trackAbsoluteLoudnessLkfs") -> audioCfg.optDouble("trackAbsoluteLoudnessLkfs")
            audioCfg.has("perceptualLoudnessDb") -> audioCfg.optDouble("perceptualLoudnessDb")
            else -> return null
        }
        val target = audioCfg.optDouble("loudnessTargetLkfs", -14.0)
        return (track - target).toFloat()
    }
}
