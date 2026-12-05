package com.ytmrs.android.playback

import com.ytmrs.android.model.Track

enum class RepeatMode {
    OFF,
    ALL,
    ONE,
}

/**
 * Cola de reproducción fiel a `src/ui/queue.rs`:
 * - Mantiene el orden original (`unshuffled`) al activar/desactivar Aleatorio.
 * - Soporta `RepeatMode.OFF`, `ALL`, `ONE`.
 * - Soporta `upcoming()`, `advance()`, `previous()`, `jumpTo()`, `removeAt()`, `clearExceptCurrent()`.
 */
class PlaybackQueue {
    var tracks: List<Track> = emptyList()
        private set
    var index: Int = 0
        private set
    var repeat: RepeatMode = RepeatMode.OFF
        private set
    var shuffled: Boolean = false
        private set

    private var unshuffled: List<Track>? = null

    fun current(): Track? = tracks.getOrNull(index)

    fun upcoming(): Track? {
        if (tracks.isEmpty()) return null
        return when {
            index + 1 < tracks.size -> tracks[index + 1]
            repeat == RepeatMode.ALL -> tracks.firstOrNull()
            else -> null
        }
    }

    fun replace(newTracks: List<Track>, startIndex: Int) {
        if (newTracks.isEmpty()) {
            tracks = emptyList()
            index = 0
            unshuffled = null
            return
        }
        val safeStart = startIndex.coerceIn(0, newTracks.lastIndex)
        if (shuffled) {
            unshuffled = newTracks.toList()
            val picked = newTracks[safeStart]
            val rest = newTracks.filterIndexed { i, _ -> i != safeStart }.shuffled()
            tracks = listOf(picked) + rest
            index = 0
        } else {
            unshuffled = null
            tracks = newTracks.toList()
            index = safeStart
        }
    }

    fun toggleShuffle(): Boolean {
        if (tracks.isEmpty()) {
            shuffled = !shuffled
            return shuffled
        }
        val cur = current()
        if (!shuffled) {
            unshuffled = tracks.toList()
            val rest = tracks.filterIndexed { i, _ -> i != index }.shuffled()
            tracks = if (cur != null) listOf(cur) + rest else rest
            index = 0
            shuffled = true
        } else {
            val orig = unshuffled
            if (orig != null) {
                tracks = orig
                index = cur?.let { c -> orig.indexOfFirst { it.id == c.id } }?.takeIf { it >= 0 } ?: 0
            }
            unshuffled = null
            shuffled = false
        }
        return shuffled
    }

    fun cycleRepeat(): RepeatMode {
        repeat = when (repeat) {
            RepeatMode.OFF -> RepeatMode.ALL
            RepeatMode.ALL -> RepeatMode.ONE
            RepeatMode.ONE -> RepeatMode.OFF
        }
        return repeat
    }

    fun advance(manual: Boolean): Boolean {
        if (tracks.isEmpty()) return false
        if (!manual && repeat == RepeatMode.ONE) {
            return true
        }
        return when {
            index + 1 < tracks.size -> {
                index++
                true
            }
            repeat == RepeatMode.ALL -> {
                index = 0
                true
            }
            else -> false
        }
    }

    fun stepBack(): Boolean {
        if (tracks.isEmpty()) return false
        return when {
            index > 0 -> {
                index--
                true
            }
            repeat == RepeatMode.ALL -> {
                index = tracks.lastIndex
                true
            }
            else -> false
        }
    }

    fun jumpTo(targetIndex: Int): Boolean {
        if (targetIndex !in tracks.indices) return false
        index = targetIndex
        return true
    }

    fun removeAt(targetIndex: Int): Boolean {
        if (targetIndex !in tracks.indices || tracks.size <= 1 || targetIndex == index) return false
        val list = tracks.toMutableList()
        val removed = list.removeAt(targetIndex)
        tracks = list
        if (targetIndex < index) {
            index--
        }
        unshuffled = unshuffled?.filterNot { it.id == removed.id }
        return true
    }

    fun clearExceptCurrent() {
        val cur = current() ?: return
        tracks = listOf(cur)
        index = 0
        unshuffled = if (shuffled) listOf(cur) else null
    }

    fun playNext(track: Track) {
        if (tracks.isEmpty()) {
            replace(listOf(track), 0)
            return
        }
        val list = tracks.toMutableList()
        list.add((index + 1).coerceAtMost(list.size), track)
        tracks = list
        unshuffled = unshuffled?.let { it + track }
    }

    fun enqueue(track: Track) {
        if (tracks.isEmpty()) {
            replace(listOf(track), 0)
            return
        }
        tracks = tracks + track
        unshuffled = unshuffled?.let { it + track }
    }

    fun restore(savedTracks: List<Track>, savedIndex: Int, savedShuffled: Boolean, savedRepeat: RepeatMode) {
        tracks = savedTracks.toList()
        index = if (savedTracks.isEmpty()) 0 else savedIndex.coerceIn(0, savedTracks.lastIndex)
        shuffled = savedShuffled
        repeat = savedRepeat
        unshuffled = if (savedShuffled) savedTracks.toList() else null
    }

    fun remainingAfterCurrent(): Int {
        if (tracks.isEmpty()) return 0
        return (tracks.size - 1 - index).coerceAtLeast(0)
    }

    fun appendRadio(newTracks: List<Track>): Int {
        if (newTracks.isEmpty()) return 0
        val existingIds = tracks.map { it.id }.toHashSet()
        val toAdd = newTracks.filter { existingIds.add(it.id) }
        if (toAdd.isEmpty()) return 0
        tracks = tracks + toAdd
        unshuffled = unshuffled?.let { it + toAdd }
        return toAdd.size
    }
}
