package com.ytmrs.android.playback

import android.content.ComponentName
import android.content.Context
import android.os.Bundle
import android.util.Log
import androidx.core.content.ContextCompat
import androidx.media3.session.MediaController
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import com.ytmrs.android.model.Track
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Fachada estable para la UI que se conecta a [YtmPlaybackService] vía [MediaController]
 * sin invocar `startForegroundService` manualmente.
 */
class PlayerController private constructor(context: Context) {
    companion object {
        private const val TAG = "YTM"

        @Volatile
        private var instance: PlayerController? = null

        fun getInstance(context: Context): PlayerController {
            return instance ?: synchronized(this) {
                instance ?: PlayerController(context.applicationContext).also { instance = it }
            }
        }
    }

    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val stateStore = PlaybackStateStore(appContext)

    val state: StateFlow<PlayerUiState> = PlaybackStateBus.state

    private var mediaController: MediaController? = null
    private var controllerFuture: ListenableFuture<MediaController>? = null
    private val pendingActions = mutableListOf<(MediaController) -> Unit>()

    init {
        restoreSavedUiIfEmpty()
        connectController()
    }

    private fun restoreSavedUiIfEmpty() {
        if (PlaybackStateBus._state.value.queue.isNotEmpty()) return
        scope.launch {
            val saved = stateStore.load() ?: return@launch
            if (PlaybackStateBus._state.value.queue.isNotEmpty()) return@launch
            val cur = saved.queue.getOrNull(saved.index)
            PlaybackStateBus._state.update {
                it.copy(
                    currentTrack = cur,
                    queue = saved.queue,
                    queueIndex = saved.index,
                    shuffled = saved.shuffled,
                    repeatMode = saved.repeatMode,
                    isPlaying = false,
                    isBuffering = false,
                    positionMs = saved.positionMs,
                    durationMs = (cur?.durationSec ?: 0) * 1000L,
                )
            }
        }
    }

    private fun connectController() {
        val token = SessionToken(appContext, ComponentName(appContext, YtmPlaybackService::class.java))
        val future = MediaController.Builder(appContext, token).buildAsync()
        controllerFuture = future
        future.addListener(
            {
                runCatching { future.get() }
                    .onSuccess { controller ->
                        mediaController = controller
                        Log.d(TAG, "MediaController conectado a YtmPlaybackService")
                        val queued = pendingActions.toList()
                        pendingActions.clear()
                        queued.forEach { it(controller) }
                    }
                    .onFailure { err ->
                        Log.e(TAG, "Error conectando MediaController: ${err.message}", err)
                    }
            },
            ContextCompat.getMainExecutor(appContext),
        )
    }

    private fun withController(action: (MediaController) -> Unit) {
        val mc = mediaController
        if (mc != null && mc.isConnected) {
            action(mc)
        } else {
            pendingActions.add(action)
            if (controllerFuture == null || controllerFuture?.isDone == true) {
                connectController()
            }
        }
    }

    private fun sendCommand(action: String, args: Bundle = Bundle.EMPTY) {
        withController { mc ->
            mc.sendCustomCommand(SessionCommand(action, Bundle.EMPTY), args)
        }
    }

    fun playList(tracks: List<Track>, startIndex: Int = 0) {
        if (tracks.isEmpty()) return
        PlaybackStateBus.pendingPlayList = tracks to startIndex
        sendCommand(YtmPlaybackService.CMD_PLAY_LIST)
    }

    fun playShuffled(tracks: List<Track>) {
        if (tracks.isEmpty()) return
        PlaybackStateBus.pendingShuffleList = tracks
        sendCommand(YtmPlaybackService.CMD_PLAY_SHUFFLED)
    }

    fun playTrack(track: Track, nextToPrefetch: Track? = null) {
        val list = if (nextToPrefetch != null && nextToPrefetch.id != track.id) {
            listOf(track, nextToPrefetch)
        } else {
            listOf(track)
        }
        playList(list, 0)
    }

    fun next() {
        sendCommand(YtmPlaybackService.CMD_NEXT)
    }

    fun previous() {
        sendCommand(YtmPlaybackService.CMD_PREVIOUS)
    }

    fun togglePlayPause() {
        withController { mc ->
            if (mc.isPlaying) mc.pause() else mc.play()
        }
    }

    fun seekTo(positionMs: Long) {
        withController { it.seekTo(positionMs.coerceAtLeast(0L)) }
    }

    fun toggleShuffle() {
        sendCommand(YtmPlaybackService.CMD_TOGGLE_SHUFFLE)
    }

    fun cycleRepeat() {
        sendCommand(YtmPlaybackService.CMD_CYCLE_REPEAT)
    }

    fun jumpToQueue(index: Int) {
        val args = Bundle().apply { putInt(YtmPlaybackService.ARG_INDEX, index) }
        sendCommand(YtmPlaybackService.CMD_JUMP_QUEUE, args)
    }

    fun removeFromQueue(index: Int) {
        val args = Bundle().apply { putInt(YtmPlaybackService.ARG_INDEX, index) }
        sendCommand(YtmPlaybackService.CMD_REMOVE_QUEUE, args)
    }

    fun clearQueueExceptCurrent() {
        sendCommand(YtmPlaybackService.CMD_CLEAR_QUEUE)
    }

    fun clearError() {
        sendCommand(YtmPlaybackService.CMD_CLEAR_ERROR)
    }

    fun playNext(track: Track): PlaybackStateBus.QueueSnapshot {
        val cur = state.value
        val snapshot = PlaybackStateBus.QueueSnapshot(
            tracks = cur.queue,
            index = cur.queueIndex,
            shuffled = cur.shuffled,
            repeatMode = cur.repeatMode,
        )
        PlaybackStateBus.pendingTrackAction = track
        sendCommand(YtmPlaybackService.CMD_PLAY_NEXT)
        return snapshot
    }

    fun addToQueue(track: Track): PlaybackStateBus.QueueSnapshot {
        val cur = state.value
        val snapshot = PlaybackStateBus.QueueSnapshot(
            tracks = cur.queue,
            index = cur.queueIndex,
            shuffled = cur.shuffled,
            repeatMode = cur.repeatMode,
        )
        PlaybackStateBus.pendingTrackAction = track
        sendCommand(YtmPlaybackService.CMD_ADD_TO_QUEUE)
        return snapshot
    }

    fun restoreQueue(snapshot: PlaybackStateBus.QueueSnapshot) {
        PlaybackStateBus.pendingQueueRestore = snapshot
        sendCommand(YtmPlaybackService.CMD_RESTORE_QUEUE)
    }

    fun setPlaybackSpeed(speed: Float) {
        val clamped = speed.coerceIn(0.75f, 2.0f)
        PlaybackStateBus._state.update { it.copy(playbackSpeed = clamped) }
        val args = Bundle().apply { putFloat(YtmPlaybackService.ARG_SPEED, clamped) }
        sendCommand(YtmPlaybackService.CMD_SET_SPEED, args)
    }
}
