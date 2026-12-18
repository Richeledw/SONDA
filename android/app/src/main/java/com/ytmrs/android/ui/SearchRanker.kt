package com.ytmrs.android.ui

import com.ytmrs.android.model.Card
import com.ytmrs.android.model.Target
import com.ytmrs.android.model.Track
import java.text.Normalizer
import kotlin.math.abs
import kotlin.math.min

/**
 * Reordenación, filtrado local, deduplicación y detección de versiones no oficiales
 * para los resultados de búsqueda de YouTube Music.
 */
object SearchRanker {

    private val COMBINING_MARKS = Regex("\\p{InCombiningDiacriticalMarks}+")
    private val NON_ALNUM = Regex("[^\\p{L}\\p{Nd}\\s]+")
    private val MULTI_SPACE = Regex("\\s+")
    private val EDITION_PARENS = Regex(
        """\s*[\(\[][^\)\]]*(remaster|remasteriz|official|audio|version|edit|deluxe|bonus|feat\.?|con\s)[^\)\]]*[\)\]]""",
        RegexOption.IGNORE_CASE,
    )

    private val UNOFFICIAL_MARKERS = listOf(
        "karaoke",
        "slowed",
        "sped up",
        "speed up",
        "acelerada",
        "acelerado",
        "nightcore",
        "hardtekk",
        "8d",
        "reverb",
        "best part",
        "instrumental",
        "playback",
        "tribute",
        "lullaby",
        "ringtone",
        "cover",
        "philharmonic",
        "orchestra",
        "ukulele",
        "jazz para",
        "lofi",
        "lo-fi",
        "8-bit",
        "piano version",
    )

    private val LIVE_MARKERS = listOf("en vivo", "live", "en directo", "directo", "unplugged", "gira", "mtv")
    private val REMIX_MARKERS = listOf("remix")
    private val KARAOKE_MARKERS = listOf("karaoke", "instrumental", "playback")

    fun normalize(text: String): String {
        val nfd = Normalizer.normalize(text.lowercase(), Normalizer.Form.NFD)
        val stripped = COMBINING_MARKS.replace(nfd, "")
        return MULTI_SPACE.replace(NON_ALNUM.replace(stripped, " "), " ").trim()
    }

    fun coreTitle(title: String): String =
        normalize(EDITION_PARENS.replace(title, ""))

    fun tokenize(text: String): List<String> =
        normalize(text).split(' ').filter { it.isNotEmpty() }

    fun editDistance(a: String, b: String): Int {
        if (a == b) return 0
        if (a.isEmpty()) return b.length
        if (b.isEmpty()) return a.length
        if (abs(a.length - b.length) > 3) return abs(a.length - b.length)
        var prev = IntArray(b.length + 1) { it }
        var cur = IntArray(b.length + 1)
        for (i in 1..a.length) {
            cur[0] = i
            val ca = a[i - 1]
            for (j in 1..b.length) {
                val cost = if (ca == b[j - 1]) 0 else 1
                cur[j] = min(min(cur[j - 1] + 1, prev[j] + 1), prev[j - 1] + cost)
            }
            val tmp = prev
            prev = cur
            cur = tmp
        }
        return prev[b.length]
    }

    fun tokenMatches(qTok: String, candTok: String): Boolean {
        if (qTok == candTok) return true
        if (qTok.length >= 4 && (candTok.startsWith(qTok) || qTok.startsWith(candTok))) return true
        val maxDist = when {
            qTok.length >= 7 -> 2
            qTok.length >= 4 -> 1
            else -> 0
        }
        return maxDist > 0 && editDistance(qTok, candTok) <= maxDist
    }

    private fun tokenCoverage(queryTokens: List<String>, candidateTokens: List<String>): Double {
        if (queryTokens.isEmpty() || candidateTokens.isEmpty()) return 0.0
        var matched = 0
        for (qt in queryTokens) {
            if (candidateTokens.any { ct -> tokenMatches(qt, ct) }) {
                matched++
            }
        }
        return matched.toDouble() / queryTokens.size.toDouble()
    }

    private fun hasAnyMarker(normText: String, markers: List<String>): Boolean =
        markers.any { m -> normText.contains(m) }

    fun isUnofficialVersion(track: Track, normQuery: String): Boolean {
        val combined = normalize("${track.title} ${track.artistLine()}")
        val wantsKaraoke = hasAnyMarker(normQuery, KARAOKE_MARKERS)
        return UNOFFICIAL_MARKERS.any { marker ->
            if (wantsKaraoke && marker in KARAOKE_MARKERS) return@any false
            hasAnyMarker(combined, listOf(marker)) && !hasAnyMarker(normQuery, listOf(marker))
        }
    }

    private data class ScoredTrack(
        val track: Track,
        val originalIndex: Int,
        val textSim: Double,
        val titleSim: Double,
        val artistSim: Double,
        val unofficial: Boolean,
        val score: Double,
    )

    /**
     * Reordena, deduplica y filtra canciones/videos según parecido normalizado, tolerancia a erratas,
     * oficialidad y versiones solicitadas, preservando el resultado principal esperado.
     */
    fun rankAndFilterTracks(
        query: String,
        raw: List<Track>,
        allowVideos: Boolean = false,
    ): List<Track> {
        if (raw.isEmpty()) return emptyList()
        val normQuery = normalize(query)
        val qTokens = tokenize(query)
        if (qTokens.isEmpty()) return raw

        val wantsLive = hasAnyMarker(normQuery, LIVE_MARKERS)
        val wantsRemix = hasAnyMarker(normQuery, REMIX_MARKERS)
        val wantsKaraoke = hasAnyMarker(normQuery, KARAOKE_MARKERS)

        // 1. Deduplicación por id y por (título base normalizado, artista principal)
        val seenIds = HashSet<String>()
        val seenTitleArtist = HashSet<String>()
        val deduped = ArrayList<Pair<Int, Track>>(raw.size)
        for ((idx, t) in raw.withIndex()) {
            if (t.id.isNotEmpty() && !seenIds.add(t.id)) continue
            val key = "${coreTitle(t.title)}|${normalize(t.artists.firstOrNull()?.name.orEmpty())}"
            if (key != "|" && !seenTitleArtist.add(key)) continue
            deduped.add(idx to t)
        }

        // 2. Puntuación combinando similitud, autoridad de YouTube, oficialidad y versiones
        val scored = deduped.map { (origIdx, t) ->
            val normCore = coreTitle(t.title)
            val normTitle = normalize(t.title)
            val normArtists = normalize(t.artistLine())
            val normAlbum = normalize(t.album?.name.orEmpty())
            val titleTokens = tokenize(normCore)
            val artistTokens = tokenize(t.artistLine())
            val allTokens = (titleTokens + artistTokens + tokenize(normAlbum)).distinct()

            val titleSim = tokenCoverage(qTokens, titleTokens)
            val artistSim = tokenCoverage(qTokens, artistTokens)
            val textSim = tokenCoverage(qTokens, allTokens)
            val unofficial = isUnofficialVersion(t, normQuery)

            var score = textSim * 5.0 + titleSim * 1.5 + artistSim * 1.5

            if (normCore == normQuery || normArtists == normQuery) {
                score += 1.5
            } else if (normQuery.length >= 4 && (normCore.contains(normQuery) || normArtists.contains(normQuery))) {
                score += 1.0
            }

            // Prioridad de autoridad/popularidad de YouTube para no perder el éxito oficial #1
            score += 3.0 / (1.0 + origIdx * 0.45)

            // Preferencia por pista de audio oficial / artista oficial sobre subidas de usuarios
            if (!t.video) score += 1.2
            else if (t.musicVideo) score += 0.6
            if (t.artists.any { !it.id.isNullOrBlank() }) score += 0.5

            // Versiones explícitamente pedidas en la consulta
            val combined = "$normTitle $normArtists $normAlbum"
            if (wantsLive) {
                score += if (hasAnyMarker(combined, LIVE_MARKERS)) 4.0 else -1.5
            }
            if (wantsRemix) {
                score += if (hasAnyMarker(combined, REMIX_MARKERS)) 3.5 else -1.0
            }
            if (wantsKaraoke) {
                score += if (hasAnyMarker(combined, KARAOKE_MARKERS)) 3.5 else -1.0
            }

            // Penalización fuerte a versiones no oficiales no solicitadas
            if (unofficial) {
                score -= 6.0
            }

            ScoredTrack(
                track = t,
                originalIndex = origIdx,
                textSim = textSim,
                titleSim = titleSim,
                artistSim = artistSim,
                unofficial = unofficial,
                score = score,
            )
        }

        val rank0 = scored.firstOrNull { it.originalIndex == 0 }
        val isLikelyLyricQuery = qTokens.size >= 5 && (rank0 != null && rank0.textSim < 0.35)
        val hasCleanMatch = scored.any { !it.unofficial && (it.textSim >= 0.45 || it.originalIndex == 0) }
        val maxTextSim = scored.maxOfOrNull { it.textSim } ?: 0.0

        val rank0NormArtist = rank0?.let { normalize(it.track.artistLine()) }.orEmpty()
        val isMultiWordArtistQuery = qTokens.size >= 2 &&
            rank0 != null &&
            rank0NormArtist.contains(normQuery) &&
            rank0.titleSim < 0.35
        val isTitlePlusArtistQuery = rank0 != null &&
            rank0.titleSim >= 0.34 &&
            rank0.artistSim >= 0.34 &&
            qTokens.size >= 2

        // 3. Umbral mínimo de parecido para la sección de canciones
        val filtered = scored.filter { st ->
            when {
                // Siempre preservar el #1 oficial de YouTube si no es versión no oficial no pedida
                st.originalIndex == 0 && (!st.unofficial || !hasCleanMatch) -> true

                // En consultas de letra, conservar solo coincidencias con la canción #1 o alto parecido
                isLikelyLyricQuery -> {
                    val r0Title = rank0?.let { coreTitle(it.track.title) }.orEmpty()
                    val r0Artist = rank0?.let { normalize(it.track.artists.firstOrNull()?.name.orEmpty()) }.orEmpty()
                    val curTitle = coreTitle(st.track.title)
                    val curArtist = normalize(st.track.artistLine())
                    (!st.unofficial && r0Title.isNotEmpty() && curTitle.contains(r0Title) && curArtist.contains(r0Artist)) ||
                        st.textSim >= 0.65
                }

                // Ocultar versiones no oficiales (slowed, hardtekk, karaoke, covers) si hay resultados oficiales limpios
                st.unofficial && hasCleanMatch && !allowVideos -> false

                // Si es búsqueda de artista multi-palabra ("Damiano David"), descartar artista homónimo parcial ("Damiano")
                isMultiWordArtistQuery -> normalize(st.track.artistLine()).contains(normQuery)

                // Si es búsqueda título + artista ("Mocca Lalo Ebratt"), exigir coincidencia en ambos
                isTitlePlusArtistQuery -> st.textSim >= 0.75 && st.titleSim >= 0.30 && st.artistSim >= 0.30

                // Umbral mínimo de parecido cuando existe buena coincidencia en los resultados
                maxTextSim >= 0.50 -> {
                    val minThreshold = when {
                        qTokens.size == 1 -> 0.99
                        qTokens.size == 2 -> 0.95
                        else -> 0.75
                    }
                    st.textSim >= minThreshold
                }

                else -> st.textSim >= 0.40 || st.originalIndex < 2
            }
        }

        val finalPool = if (filtered.isNotEmpty()) filtered else scored.take(5)
        return finalPool
            .sortedWith(compareByDescending<ScoredTrack> { it.score }.thenBy { it.originalIndex })
            .map { it.track }
    }

    fun rankCards(query: String, raw: List<Card>): List<Card> {
        if (raw.isEmpty()) return emptyList()
        val normQ = normalize(query)
        val qTokens = tokenize(query)
        val seen = HashSet<String>()
        val deduped = raw.filter { c ->
            val key = when (val t = c.target) {
                is Target.Song -> "s:${t.track.id}"
                is Target.Album -> "a:${t.id}"
                is Target.Playlist -> "p:${t.id}"
                is Target.Artist -> "ar:${t.id}"
            }
            seen.add(key)
        }
        if (qTokens.isEmpty()) return deduped
        return deduped
            .withIndex()
            .sortedByDescending { (idx, c) ->
                val normTitle = normalize(c.title)
                val allTokens = tokenize("${c.title} ${c.subtitle}")
                val cov = tokenCoverage(qTokens, allTokens)
                var sc = cov * 4.0 + 1.5 / (1.0 + idx * 0.4)
                if (normTitle == normQ) sc += 4.0
                else if (normQ.length >= 3 && normTitle.contains(normQ)) sc += 1.5
                sc
            }
            .map { it.value }
    }

    fun pickTopResult(
        query: String,
        tracks: List<Track>,
        artists: List<Card>,
        albums: List<Card>,
    ): Card? {
        val normQ = normalize(query)
        val exactArtist = artists.firstOrNull { a ->
            val na = normalize(a.title)
            na == normQ || (normQ.length >= 4 && editDistance(na, normQ) <= 1)
        }
        if (exactArtist != null) return exactArtist

        val topTrack = tracks.firstOrNull()
        if (topTrack != null) {
            return Card(
                title = topTrack.title,
                subtitle = topTrack.artistLine(),
                thumbs = topTrack.thumbs,
                target = Target.Song(topTrack),
                round = false,
            )
        }
        return artists.firstOrNull() ?: albums.firstOrNull()
    }
}
