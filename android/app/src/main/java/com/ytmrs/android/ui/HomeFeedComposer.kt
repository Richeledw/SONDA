package com.ytmrs.android.ui

import com.ytmrs.android.model.Card
import com.ytmrs.android.model.Shelf
import com.ytmrs.android.model.ShelfKind
import com.ytmrs.android.model.Target
import com.ytmrs.android.model.Track

/**
 * Compone el Inicio eliminando duplicados entre filas y bajando de prioridad los ítems
 * ya mostrados en los últimos 7 días, para que el Inicio se renueve en cada sesión.
 */
object HomeFeedComposer {
    const val STALE_AFTER_MS = 6L * 3600L * 1000L
    const val SEEN_TTL_MS = 7L * 24L * 3600L * 1000L
    const val MIN_FRESH_SHELVES = 4
    const val MIN_FRESH_ITEMS = 14

    fun isStale(savedAtMs: Long, nowMs: Long): Boolean {
        if (savedAtMs <= 0L) return true
        return (nowMs - savedAtMs) >= STALE_AFTER_MS
    }

    fun pruneSeen(seen: Map<String, Long>, nowMs: Long): Map<String, Long> {
        val cutoff = nowMs - SEEN_TTL_MS
        return seen.filterValues { ts -> ts >= cutoff && ts <= nowMs + 60_000L }
    }

    fun itemKey(track: Track): String = "t:${track.id}"

    fun itemKey(card: Card): String = when (val t = card.target) {
        is Target.Song -> "t:${t.track.id}"
        is Target.Album -> "a:${t.id}"
        is Target.Playlist -> "p:${t.id}"
        is Target.Artist -> "ar:${t.id}"
    }

    /**
     * Deduplica ítems a lo largo de todas las filas y ordena primero los ítems frescos
     * (no vistos en los últimos 7 días), relegando los vistos recientemente al final
     * (ordenados del visto más antiguo al más reciente).
     */
    fun compose(
        rawShelves: List<Shelf>,
        seenIds: Map<String, Long>,
        nowMs: Long,
    ): List<Shelf> {
        val activeSeen = pruneSeen(seenIds, nowMs)
        val emittedKeys = HashSet<String>()
        val scored = ArrayList<Pair<Double, Shelf>>(rawShelves.size)

        for (shelf in rawShelves) {
            when (val kind = shelf.kind) {
                is ShelfKind.Songs -> {
                    val unique = kind.tracks.filter { emittedKeys.add(itemKey(it)) }
                    if (unique.isEmpty()) continue
                    val (fresh, seen) = unique.partition { itemKey(it) !in activeSeen }
                    val ordered = fresh + seen.sortedBy { activeSeen[itemKey(it)] ?: 0L }
                    val freshRatio = fresh.size.toDouble() / ordered.size.toDouble()
                    scored.add(freshRatio to shelf.copy(kind = kind.copy(tracks = ordered)))
                }

                is ShelfKind.Cards -> {
                    val unique = kind.items.filter { emittedKeys.add(itemKey(it)) }
                    if (unique.isEmpty()) continue
                    val (fresh, seen) = unique.partition { itemKey(it) !in activeSeen }
                    val ordered = fresh + seen.sortedBy { activeSeen[itemKey(it)] ?: 0L }
                    val freshRatio = fresh.size.toDouble() / ordered.size.toDouble()
                    scored.add(freshRatio to shelf.copy(kind = kind.copy(items = ordered)))
                }
            }
        }

        // Priorizar filas con novedades frescas sin desordenar las que ya tienen mayoría fresca
        return scored
            .withIndex()
            .sortedWith(
                compareByDescending<IndexedValue<Pair<Double, Shelf>>> { it.value.first >= 0.40 }
                    .thenByDescending { if (it.value.first < 0.40) it.value.first else 1.0 }
                    .thenBy { it.index },
            )
            .map { it.value.second }
    }

    fun countFreshItems(shelves: List<Shelf>, seenIds: Map<String, Long>, nowMs: Long): Int {
        val activeSeen = pruneSeen(seenIds, nowMs)
        var count = 0
        for (shelf in shelves) {
            when (val kind = shelf.kind) {
                is ShelfKind.Songs -> count += kind.tracks.count { itemKey(it) !in activeSeen }
                is ShelfKind.Cards -> count += kind.items.count { itemKey(it) !in activeSeen }
            }
        }
        return count
    }

    fun extractAllKeys(shelves: List<Shelf>): Set<String> {
        val out = LinkedHashSet<String>()
        for (shelf in shelves) {
            when (val kind = shelf.kind) {
                is ShelfKind.Songs -> kind.tracks.forEach { out.add(itemKey(it)) }
                is ShelfKind.Cards -> kind.items.forEach { out.add(itemKey(it)) }
            }
        }
        return out
    }

    fun overlapPercent(previous: List<Shelf>, current: List<Shelf>): Double {
        val prevKeys = extractAllKeys(previous)
        val curKeys = extractAllKeys(current)
        if (curKeys.isEmpty()) return 0.0
        val shared = curKeys.count { it in prevKeys }
        return (shared * 100.0) / curKeys.size.toDouble()
    }
}
