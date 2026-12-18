package com.ytmrs.android.playback

import com.ytmrs.android.model.Track
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class PlayerUiState(
    val currentTrack: Track? = null,
    val queue: List<Track> = emptyList(),
    val queueIndex: Int = 0,
    val shuffled: Boolean = false,
    val repeatMode: RepeatMode = RepeatMode.OFF,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val positionMs: Long = 0L,
    val positionSampledAtMs: Long = 0L,
    val durationMs: Long = 0L,
    val seekConfirmSeq: Long = 0L,
    val error: String? = null,
    val prefetchedTrackId: String? = null,
    val playbackSpeed: Float = 1.0f,
)

/**
 * Bus reactivo compartido entre [YtmPlaybackService] (dueño de ExoPlayer) y [PlayerController] (UI).
 */
object PlaybackStateBus {
    val _state = MutableStateFlow(PlayerUiState())
    val state: StateFlow<PlayerUiState> = _state.asStateFlow()

    // Transferencia en memoria de listas grandes para evitar límites de tamaño de Bundle IPC
    @Volatile
    var pendingPlayList: Pair<List<Track>, Int>? = null

    @Volatile
    var pendingShuffleList: List<Track>? = null

    @Volatile
    var pendingTrackAction: Track? = null

    data class QueueSnapshot(
        val tracks: List<Track>,
        val index: Int,
        val shuffled: Boolean,
        val repeatMode: RepeatMode,
    )

    @Volatile
    var pendingQueueRestore: QueueSnapshot? = null
}
