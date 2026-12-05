package com.ytmrs.android.playback

import com.ytmrs.android.model.Track
import java.text.Normalizer

/**
 * Filtros para radio y reproducción automática:
 * - Evita repetir canciones ya presentes en la cola o reproducidas recientemente.
 * - Descarta duplicados por (título normalizado, artista principal normalizado).
 * - Limita repeticiones del mismo título normalizado (p. ej. covers/clones).
 * - Prefiere pistas de audio oficiales (no UGC/video) cuando hay opciones.
 *
 * Límite conocido: no existe una señal fiable en InnerTube para detectar con certeza
 * música generada por IA, por lo que estos filtros se basan en metadatos (tipo de pista,
 * normalización de título/artista y límite de repeticiones).
 */
object RadioFilter {
    private val PAREN_BRACKET_RE = Regex("""\s*[\(\[][^\)\]]*[\)\]]""")
    private val SUFFIX_RE = Regex("""\s*[-–—]\s*(official|audio|video|lyric|lyrics|remaster|remastered|live|en vivo|cover|sped up|slowed|reverb|nightcore|ai cover).*$""", RegexOption.IGNORE_CASE)
    private val NON_ALNUM_RE = Regex("""[^\p{L}\p{N}\s]""")
    private val MULTI_SPACE_RE = Regex("""\s+""")

    fun normalizeTitle(raw: String): String {
        var s = Normalizer.normalize(raw, Normalizer.Form.NFD)
            .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
        s = PAREN_BRACKET_RE.replace(s, " ")
        s = SUFFIX_RE.replace(s, "")
        s = NON_ALNUM_RE.replace(s, " ")
        return MULTI_SPACE_RE.replace(s.trim().lowercase(), " ")
    }

    fun normalizeArtist(track: Track): String {
        val raw = track.artists.firstOrNull()?.name.orEmpty()
        val s = Normalizer.normalize(raw, Normalizer.Form.NFD)
            .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
        return MULTI_SPACE_RE.replace(NON_ALNUM_RE.replace(s.trim().lowercase(), " "), " ")
    }

    fun filter(
        candidates: List<Track>,
        existingQueue: List<Track>,
        recentIds: Set<String>,
        filterUnreliable: Boolean,
        seedTrack: Track? = null,
    ): List<Track> {
        val seenIds = HashSet<String>(existingQueue.size + recentIds.size + 4).apply {
            existingQueue.forEach { add(it.id) }
            addAll(recentIds)
            seedTrack?.id?.let { add(it) }
        }

        val seenTitleArtist = HashSet<String>()
        val titleCounts = HashMap<String, Int>()

        if (filterUnreliable) {
            for (t in existingQueue) {
                val nt = normalizeTitle(t.title)
                val na = normalizeArtist(t)
                if (nt.isNotBlank()) {
                    seenTitleArtist.add("$nt|$na")
                    titleCounts[nt] = (titleCounts[nt] ?: 0) + 1
                }
            }
            seedTrack?.let { t ->
                val nt = normalizeTitle(t.title)
                val na = normalizeArtist(t)
                if (nt.isNotBlank()) {
                    seenTitleArtist.add("$nt|$na")
                    titleCounts[nt] = (titleCounts[nt] ?: 0) + 1
                }
            }
        }

        val hasAudioCandidates = candidates.any { !it.video }
        val result = ArrayList<Track>(candidates.size)

        for (t in candidates) {
            if (!seenIds.add(t.id)) continue
            if (filterUnreliable) {
                if (hasAudioCandidates && t.video) continue
                val dur = t.durationSec
                if (dur != null && (dur < 30 || dur > 900)) continue
                val nt = normalizeTitle(t.title)
                val na = normalizeArtist(t)
                if (nt.isNotBlank()) {
                    if (!seenTitleArtist.add("$nt|$na")) continue
                    val count = titleCounts[nt] ?: 0
                    if (count >= 1) continue
                    titleCounts[nt] = count + 1
                }
            }
            result.add(t)
        }
        return result
    }
}
