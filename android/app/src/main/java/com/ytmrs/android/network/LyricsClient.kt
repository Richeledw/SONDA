package com.ytmrs.android.network

import android.util.Log
import android.util.Xml
import com.ytmrs.android.model.LyricLine
import com.ytmrs.android.model.LyricPart
import com.ytmrs.android.model.LyricsResult
import com.ytmrs.android.model.LyricsSource
import com.ytmrs.android.model.Track
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import org.xmlpull.v1.XmlPullParser
import java.io.StringReader
import java.text.Normalizer
import java.util.concurrent.TimeUnit
import kotlin.math.abs

/**
 * Cliente de letras para las 3 fuentes acordadas:
 * 1. Unison (`https://unison.betterlyrics.org/lyrics`) -> soporta `ttml`, `lrc`, `plain`
 * 2. LRCLib (`https://lrclib.net/api/search`) -> soporta `syncedLyrics` (LRC) y `plainLyrics`
 * 3. YouTube Music (`next` -> `browse` MPLY...) -> texto plano
 */
class LyricsClient(
    private val ytmApi: YtmApi,
) {
    companion object {
        private const val TAG = "YTM"
        private const val UNISON_API = "https://unison.betterlyrics.org/lyrics"
        private const val LRCLIB_SEARCH = "https://lrclib.net/api/search"
        private val LRC_TAG_REGEX = Regex("""\[(\d{1,2}):(\d{2})(?:[.:](\d{1,3}))?]""")
        private val WORD_TAG_REGEX = Regex("""<(\d{1,2}):(\d{2})(?:[.:](\d{1,3}))?>""")
    }

    private val client by lazy {
        SharedHttpClient.client.newBuilder()
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(10, TimeUnit.SECONDS)
            .build()
    }

    suspend fun fetchLyrics(track: Track, durationSec: Int?): LyricsResult = coroutineScope {
        val dur = durationSec ?: track.durationSec ?: 0
        val artist = track.artistLine()
        Log.i(TAG, "LyricsDiag START id=${track.id} title='${track.title}' artist='$artist' dur=${dur}s")

        val unisonDeferred = async(Dispatchers.IO) {
            runCatching { fetchUnison(track, artist, dur) }
                .onFailure { e -> Log.w(TAG, "LyricsDiag Unison ERROR id=${track.id}: ${e.javaClass.simpleName}: ${e.message}") }
                .getOrNull().orEmpty()
        }
        val lrclibDeferred = async(Dispatchers.IO) {
            runCatching { fetchLrclib(track, dur) }
                .onFailure { e -> Log.w(TAG, "LyricsDiag LRCLib ERROR id=${track.id}: ${e.javaClass.simpleName}: ${e.message}") }
                .getOrNull().orEmpty()
        }
        val ytDeferred = async(Dispatchers.IO) {
            runCatching { ytmApi.youtubeLyrics(track.id) }
                .onFailure { e -> Log.w(TAG, "LyricsDiag YTMusic ERROR id=${track.id}: ${e.javaClass.simpleName}: ${e.message}") }
                .getOrNull()
        }

        val sources = mutableListOf<LyricsSource>()
        sources.addAll(unisonDeferred.await())
        sources.addAll(lrclibDeferred.await())
        ytDeferred.await()?.let { plain ->
            val lines = parsePlain(plain)
            if (lines.isNotEmpty()) {
                sources.add(LyricsSource("YouTube Music", synced = false, lines = lines))
            }
        }

        Log.i(TAG, "fetchLyrics(${track.id}) -> ${sources.size} fuentes (${sources.joinToString { "${it.providerName}:${if (it.synced) "sync" else "plain"}" }})")
        sources.forEach { src ->
            val hasWord = src.lines.any { !it.instrumental && it.parts.isNotEmpty() }
            val granularity = when {
                !src.synced -> "SIN_TIEMPOS"
                hasWord -> "PALABRA"
                else -> "LINEA"
            }
            Log.i(TAG, "LyricsDiag: track=${track.id} title='${track.title}' provider=${src.providerName} granularity=$granularity lines=${src.lines.size}")
        }
        LyricsResult(videoId = track.id, sources = sources)
    }

    private fun normalizeTitleForSearch(raw: String): String {
        var s = raw
            .replace(Regex("""\s*\((?:feat\.|ft\.|con|with|official|video|audio|lyrics|lyric|live|en vivo|remaster(?:ed)?|version)[^)]*\)""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""\s*\[[^\]]*]"""), "")
            .replace(Regex("""\s*[-–—]\s*(?:official|audio|video|lyrics?|remaster(?:ed)?|live|en vivo).*$""", RegexOption.IGNORE_CASE), "")
            .trim()
        if (s.isEmpty()) s = raw.trim()
        return s
    }

    private fun stripAccents(s: String): String =
        Normalizer.normalize(s, Normalizer.Form.NFD)
            .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")

    private fun fetchUnison(track: Track, artist: String, durationSec: Int): List<LyricsSource> {
        val bareTitle = normalizeTitleForSearch(track.title)
        val candidates = listOfNotNull(
            track.title,
            bareTitle.takeIf { it != track.title },
            stripAccents(bareTitle).takeIf { it != bareTitle },
        ).distinct()

        for (titleCandidate in candidates) {
            val urlBuilder = UNISON_API.toHttpUrl().newBuilder()
                .addQueryParameter("v", track.id)
                .addQueryParameter("song", titleCandidate)
                .addQueryParameter("artist", artist)
                .addQueryParameter("duration", durationSec.toString())
            track.album?.name?.takeIf { it.isNotBlank() }?.let { urlBuilder.addQueryParameter("album", it) }

            val url = urlBuilder.build()
            Log.i(TAG, "LyricsDiag Unison REQ id=${track.id} song='$titleCandidate' artist='$artist' dur=${durationSec}s url=$url")
            val bodyStr = client.newCall(Request.Builder().url(url).get().build()).execute().use { resp ->
                Log.i(TAG, "LyricsDiag Unison HTTP=${resp.code} id=${track.id}")
                if (!resp.isSuccessful) null else resp.body?.string().orEmpty()
            } ?: continue
            val json = JSONObject(bodyStr)
            val data = json.optJSONObject("data")
            if (data == null) {
                Log.i(TAG, "LyricsDiag Unison EMPTY_DATA id=${track.id}")
                continue
            }
            val format = data.optNonNullString("format") ?: continue
            val text = data.optNonNullString("lyrics") ?: continue
            Log.i(TAG, "LyricsDiag Unison OK id=${track.id} format=$format len=${text.length}")

            val parsed = when (format) {
                "ttml" -> {
                    val lines = parseTtml(text, durationSec * 1000L)
                    if (lines.isNotEmpty()) listOf(LyricsSource("Unison", synced = true, lines = lines)) else emptyList()
                }
                "lrc" -> {
                    val lines = parseLrc(text)
                    if (lines.isNotEmpty()) listOf(LyricsSource("Unison", synced = true, lines = lines)) else emptyList()
                }
                "plain" -> {
                    val lines = parsePlain(text)
                    if (lines.isNotEmpty()) listOf(LyricsSource("Unison", synced = false, lines = lines)) else emptyList()
                }
                else -> emptyList()
            }
            if (parsed.isNotEmpty()) return parsed
        }
        return emptyList()
    }

    private fun fetchLrclib(track: Track, durationSec: Int): List<LyricsSource> {
        val mainArtist = track.artists.firstOrNull()?.name?.trim().orEmpty()
        val bareSong = normalizeTitleForSearch(track.title)
        if (bareSong.isEmpty() || mainArtist.isEmpty()) {
            Log.i(TAG, "LyricsDiag LRCLib SKIP id=${track.id} bare='$bareSong' artist='$mainArtist' dur=${durationSec}s")
            return emptyList()
        }

        val queries = listOf(
            LRCLIB_SEARCH.toHttpUrl().newBuilder()
                .addQueryParameter("track_name", bareSong)
                .addQueryParameter("artist_name", mainArtist)
                .build(),
            LRCLIB_SEARCH.toHttpUrl().newBuilder()
                .addQueryParameter("q", "$bareSong $mainArtist")
                .build(),
            LRCLIB_SEARCH.toHttpUrl().newBuilder()
                .addQueryParameter("q", stripAccents("$bareSong $mainArtist"))
                .build(),
        ).distinctBy { it.toString() }

        for (url in queries) {
            Log.i(TAG, "LyricsDiag LRCLib REQ id=${track.id} dur=${durationSec}s url=$url")
            val arr = client.newCall(Request.Builder().url(url).get().build()).execute().use { resp ->
                Log.i(TAG, "LyricsDiag LRCLib HTTP=${resp.code} id=${track.id}")
                if (!resp.isSuccessful) null else JSONArray(resp.body?.string().orEmpty())
            } ?: continue
            Log.i(TAG, "LyricsDiag LRCLib ITEMS=${arr.length()} id=${track.id}")
            if (arr.length() == 0) continue

            var bestSynced: Pair<Int, String>? = null
            var bestPlain: Pair<Int, String>? = null

            for (i in 0 until arr.length()) {
                val item = arr.optJSONObject(i) ?: continue
                val d = item.optDouble("duration", -1.0)
                val diff = if (durationSec > 0 && d > 0) {
                    abs(d - durationSec).toInt()
                } else {
                    0
                }
                if (durationSec > 0 && d > 0 && diff > 8) continue
                val synced = item.optNonNullString("syncedLyrics")
                val plain = item.optNonNullString("plainLyrics")
                if (synced != null && (bestSynced == null || diff < bestSynced.first)) {
                    bestSynced = diff to synced
                }
                if (plain != null && (bestPlain == null || diff < bestPlain.first)) {
                    bestPlain = diff to plain
                }
            }

            if (bestSynced != null) {
                val lines = parseLrc(bestSynced.second)
                if (lines.isNotEmpty()) return listOf(LyricsSource("LRCLib", synced = true, lines = lines))
            }
            if (bestPlain != null) {
                val lines = parsePlain(bestPlain.second)
                if (lines.isNotEmpty()) return listOf(LyricsSource("LRCLib", synced = false, lines = lines))
            }
        }
        return emptyList()
    }

    suspend fun searchLrclibManual(query: String): List<LyricsSource> = kotlinx.coroutines.withContext(Dispatchers.IO) {
        val clean = query.trim()
        if (clean.isEmpty()) return@withContext emptyList()
        val url = LRCLIB_SEARCH.toHttpUrl().newBuilder()
            .addQueryParameter("q", clean)
            .build()
        val arr = runCatching {
            client.newCall(Request.Builder().url(url).get().build()).execute().use { resp ->
                if (!resp.isSuccessful) null else JSONArray(resp.body?.string().orEmpty())
            }
        }.getOrNull() ?: return@withContext emptyList()

        buildList {
            for (i in 0 until arr.length()) {
                if (size >= 5) break
                val item = arr.optJSONObject(i) ?: continue
                val trackName = item.optNonNullString("trackName")
                val artistName = item.optNonNullString("artistName")
                val label = listOfNotNull(trackName, artistName).joinToString(" · ").ifBlank { "LRCLib" }
                val synced = item.optNonNullString("syncedLyrics")
                val plain = item.optNonNullString("plainLyrics")
                if (synced != null) {
                    val lines = parseLrc(synced)
                    if (lines.isNotEmpty()) {
                        add(LyricsSource("LRCLib: $label", synced = true, lines = lines))
                        continue
                    }
                }
                if (plain != null) {
                    val lines = parsePlain(plain)
                    if (lines.isNotEmpty()) {
                        add(LyricsSource("LRCLib: $label", synced = false, lines = lines))
                    }
                }
            }
        }
    }

    fun parseImportedLyrics(raw: String, sourceName: String): LyricsSource? {
        val lrcLines = parseLrc(raw)
        if (lrcLines.isNotEmpty()) {
            return LyricsSource(sourceName, synced = true, lines = lrcLines)
        }
        val plainLines = parsePlain(raw)
        return if (plainLines.isNotEmpty()) {
            LyricsSource(sourceName, synced = false, lines = plainLines)
        } else {
            null
        }
    }

    private fun parseTtml(raw: String, songMs: Long): List<LyricLine> {
        val out = mutableListOf<LyricLine>()
        runCatching {
            val parser = Xml.newPullParser()
            parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
            parser.setInput(StringReader(raw))

            var event = parser.eventType
            var inP = false
            var inSpan = false
            var pStartMs = 0L
            var pEndMs = -1L
            var sStartMs = 0L
            var sEndMs = -1L
            val pText = StringBuilder()
            val sText = StringBuilder()
            val parts = mutableListOf<LyricPart>()

            while (event != XmlPullParser.END_DOCUMENT) {
                when (event) {
                    XmlPullParser.START_TAG -> {
                        if (parser.name == "p") {
                            inP = true
                            pStartMs = parseTtmlTime(parser.getAttributeValue(null, "begin")) ?: 0L
                            pEndMs = parseTtmlTime(parser.getAttributeValue(null, "end")) ?: -1L
                            pText.clear()
                            parts.clear()
                        } else if (inP && parser.name == "span") {
                            inSpan = true
                            sStartMs = parseTtmlTime(parser.getAttributeValue(null, "begin")) ?: pStartMs
                            sEndMs = parseTtmlTime(parser.getAttributeValue(null, "end")) ?: -1L
                            sText.clear()
                        }
                    }
                    XmlPullParser.TEXT -> {
                        if (inSpan) {
                            sText.append(parser.text)
                        } else if (inP) {
                            pText.append(parser.text)
                        }
                    }
                    XmlPullParser.END_TAG -> {
                        if (parser.name == "span" && inSpan) {
                            inSpan = false
                            val word = sText.toString()
                            if (word.isNotEmpty()) {
                                pText.append(word)
                                val d = if (sEndMs > sStartMs) sEndMs - sStartMs else 250L
                                parts.add(LyricPart(startMs = sStartMs, durMs = d, text = word))
                            }
                        } else if (parser.name == "p" && inP) {
                            inP = false
                            val lineText = pText.toString().replace(Regex("""\s+"""), " ").trim()
                            if (lineText.isNotEmpty()) {
                                val dur = if (pEndMs > pStartMs) pEndMs - pStartMs else 4_000L
                                out.add(LyricLine(startMs = pStartMs, durMs = dur, text = lineText, parts = parts.toList()))
                            }
                        }
                    }
                }
                event = parser.next()
            }
        }.onFailure {
            Log.w(TAG, "Error parseando TTML: ${it.message}")
        }
        return insertInstrumentals(out.sortedBy { it.startMs }, songMs)
    }

    private fun insertInstrumentals(lines: List<LyricLine>, songMs: Long): List<LyricLine> {
        if (lines.isEmpty()) return emptyList()
        val gapThreshold = 5_000L // INSTRUMENTAL_GAP_MS en src/lyrics.rs
        val result = mutableListOf<LyricLine>()
        val first = lines.first()
        if (first.startMs > gapThreshold) {
            result.add(
                LyricLine(
                    startMs = 0L,
                    durMs = first.startMs,
                    text = "",
                    instrumental = true,
                )
            )
        }
        for (i in lines.indices) {
            val cur = lines[i]
            result.add(cur)
            val next = lines.getOrNull(i + 1)
            if (next != null) {
                val curEnd = cur.startMs + cur.durMs
                val gap = next.startMs - curEnd
                if (gap > gapThreshold) {
                    result.add(
                        LyricLine(
                            startMs = curEnd,
                            durMs = gap,
                            text = "",
                            instrumental = true,
                        )
                    )
                }
            } else if (songMs > 0L) {
                val curEnd = cur.startMs + cur.durMs
                if (songMs - curEnd > gapThreshold) {
                    result.add(
                        LyricLine(
                            startMs = curEnd,
                            durMs = songMs - curEnd,
                            text = "",
                            instrumental = true,
                        )
                    )
                }
            }
        }
        return result
    }

    private fun parseTtmlTime(value: String?): Long? {
        val s = value?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        if (s.endsWith("s")) {
            val sec = s.removeSuffix("s").toDoubleOrNull() ?: return null
            return (sec * 1000.0).toLong()
        }
        val parts = s.split(':')
        return when (parts.size) {
            2 -> {
                val m = parts[0].toLongOrNull() ?: return null
                val sec = parts[1].toDoubleOrNull() ?: return null
                m * 60_000L + (sec * 1000.0).toLong()
            }
            3 -> {
                val h = parts[0].toLongOrNull() ?: return null
                val m = parts[1].toLongOrNull() ?: return null
                val sec = parts[2].toDoubleOrNull() ?: return null
                h * 3_600_000L + m * 60_000L + (sec * 1000.0).toLong()
            }
            else -> s.toDoubleOrNull()?.let { (it * 1000.0).toLong() }
        }
    }

    private fun parseLrc(raw: String): List<LyricLine> {
        val entries = mutableListOf<Pair<Long, String>>()
        for (line in raw.lineSequence()) {
            val matches = LRC_TAG_REGEX.findAll(line).toList()
            if (matches.isEmpty()) continue
            val clean = WORD_TAG_REGEX.replace(LRC_TAG_REGEX.replace(line, ""), "").trim()
            for (m in matches) {
                val min = m.groupValues[1].toLongOrNull() ?: 0L
                val sec = m.groupValues[2].toLongOrNull() ?: 0L
                val fracStr = m.groupValues[3]
                val ms = when (fracStr.length) {
                    0 -> 0L
                    1 -> (fracStr.toLongOrNull() ?: 0L) * 100L
                    2 -> (fracStr.toLongOrNull() ?: 0L) * 10L
                    else -> fracStr.take(3).toLongOrNull() ?: 0L
                }
                val startMs = min * 60_000L + sec * 1_000L + ms
                entries.add(startMs to clean)
            }
        }
        val sorted = entries.sortedBy { it.first }
        val lines = sorted.mapIndexed { idx, (start, txt) ->
            val nextStart = sorted.getOrNull(idx + 1)?.first ?: (start + 4_000L)
            LyricLine(
                startMs = start,
                durMs = (nextStart - start).coerceAtLeast(400L),
                text = txt,
                instrumental = txt.isBlank(),
            )
        }
        return insertInstrumentals(lines, 0L)
    }

    private fun isPlaceholderText(text: String): Boolean {
        val t = text.trim()
        return t.isEmpty() ||
            t.equals("null", ignoreCase = true) ||
            t.equals("nulo", ignoreCase = true) ||
            t.equals("undefined", ignoreCase = true)
    }

    private fun JSONObject.optNonNullString(key: String): String? {
        if (isNull(key)) return null
        val v = optString(key, "").trim()
        return v.takeUnless { isPlaceholderText(it) }
    }

    private fun parsePlain(raw: String): List<LyricLine> {
        return raw.lines()
            .map { it.trim() }
            .filter { !isPlaceholderText(it) }
            .map { LyricLine(startMs = 0L, durMs = 0L, text = it) }
    }

    suspend fun translateLines(lines: List<String>, targetLang: String): List<String?> = kotlinx.coroutines.withContext(Dispatchers.IO) {
        if (lines.isEmpty()) return@withContext emptyList()
        val uniq = LinkedHashMap<String, Int>()
        val uniqueTexts = mutableListOf<String>()
        for (l in lines) {
            val t = l.trim()
            if (!isPlaceholderText(t) && t != "♪" && !uniq.containsKey(t)) {
                uniq[t] = uniqueTexts.size
                uniqueTexts.add(t)
            }
        }
        if (uniqueTexts.isEmpty()) return@withContext List(lines.size) { null }

        val translatedUnique = arrayOfNulls<String>(uniqueTexts.size)
        // Batch via Google Translate keyless gtx endpoint (igual que src/translate.rs)
        val chunks = uniqueTexts.chunked(25)
        var offset = 0
        for (chunk in chunks) {
            val joined = chunk.joinToString("\n\n;\n\n")
            val url = "https://translate.googleapis.com/translate_a/single".toHttpUrl().newBuilder()
                .addQueryParameter("client", "gtx")
                .addQueryParameter("sl", "auto")
                .addQueryParameter("tl", targetLang)
                .addQueryParameter("dt", "t")
                .addQueryParameter("q", joined)
                .build()
            val parsed = runCatching {
                client.newCall(Request.Builder().url(url).get().build()).execute().use { resp ->
                    if (!resp.isSuccessful) return@use null
                    val arr = JSONArray(resp.body?.string().orEmpty())
                    val sentences = arr.optJSONArray(0) ?: return@use null
                    val sb = StringBuilder()
                    for (i in 0 until sentences.length()) {
                        sb.append(sentences.optJSONArray(i)?.optString(0).orEmpty())
                    }
                    sb.toString().split(Regex("""\n*\s*;\s*\n*"""))
                }
            }.getOrNull()
            if (parsed != null) {
                for (i in chunk.indices) {
                    val tr = parsed.getOrNull(i)?.trim()
                    if (!tr.isNullOrEmpty() && !isPlaceholderText(tr) && !tr.equals(chunk[i], ignoreCase = true)) {
                        translatedUnique[offset + i] = tr
                    }
                }
            }
            offset += chunk.size
        }

        lines.map { line ->
            val t = line.trim()
            val idx = uniq[t] ?: return@map null
            translatedUnique[idx]
        }
    }
}
