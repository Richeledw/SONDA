package com.ytmrs.android.playback

import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.util.LruCache
import android.view.KeyEvent
import androidx.annotation.OptIn
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.IconCompat
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.ForwardingPlayer
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.BitmapLoader
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.SeekParameters
import androidx.media3.exoplayer.hls.HlsMediaSource
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import androidx.media3.extractor.DefaultExtractorsFactory
import androidx.media3.session.CommandButton
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.MediaNotification
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionResult
import com.google.common.collect.ImmutableList
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.SettableFuture
import com.ytmrs.android.MainActivity
import com.ytmrs.android.R
import com.ytmrs.android.model.Thumb
import com.ytmrs.android.model.Track
import com.ytmrs.android.network.VisionOsClient
import com.ytmrs.android.downloads.DownloadManager
import com.ytmrs.android.network.YtmApi
import com.ytmrs.android.ui.SettingsStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Servicio en segundo plano de Media3 (`MediaSessionService`).
 * Dueño único de [ExoPlayer], [StreamBuffer], [PlaybackQueue] y persistencia en [PlaybackStateStore].
 */
@OptIn(UnstableApi::class)
class YtmPlaybackService : MediaSessionService() {
    companion object {
        private const val TAG = "YTM"
        const val CHANNEL_ID = "ytm_playback"
        const val CMD_PLAY_LIST = "com.ytmrs.android.CMD_PLAY_LIST"
        const val CMD_PLAY_SHUFFLED = "com.ytmrs.android.CMD_PLAY_SHUFFLED"
        const val CMD_TOGGLE_SHUFFLE = "com.ytmrs.android.CMD_TOGGLE_SHUFFLE"
        const val CMD_CYCLE_REPEAT = "com.ytmrs.android.CMD_CYCLE_REPEAT"
        const val CMD_JUMP_QUEUE = "com.ytmrs.android.CMD_JUMP_QUEUE"
        const val CMD_REMOVE_QUEUE = "com.ytmrs.android.CMD_REMOVE_QUEUE"
        const val CMD_CLEAR_QUEUE = "com.ytmrs.android.CMD_CLEAR_QUEUE"
        const val CMD_CLEAR_ERROR = "com.ytmrs.android.CMD_CLEAR_ERROR"
        const val CMD_NEXT = "com.ytmrs.android.CMD_NEXT"
        const val CMD_PREVIOUS = "com.ytmrs.android.CMD_PREVIOUS"
        const val CMD_PLAY_NEXT = "com.ytmrs.android.CMD_PLAY_NEXT"
        const val CMD_ADD_TO_QUEUE = "com.ytmrs.android.CMD_ADD_TO_QUEUE"
        const val CMD_RESTORE_QUEUE = "com.ytmrs.android.CMD_RESTORE_QUEUE"
        const val CMD_SET_SPEED = "com.ytmrs.android.CMD_SET_SPEED"
        const val ARG_INDEX = "index"
        const val ARG_SPEED = "speed"
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var exoPlayer: ExoPlayer
    private lateinit var stateStore: PlaybackStateStore
    private lateinit var settingsStore: SettingsStore
    private lateinit var downloadManager: DownloadManager
    private val ytmApi = YtmApi()
    private val visionOs = VisionOsClient()
    private val playbackQueue = PlaybackQueue()

    private val visionosHlsSession = AtomicBoolean(false)
    private var currentBuffer: StreamBuffer? = null
    private var prefetchedSlot: Pair<String, StreamBuffer>? = null
    private var playJob: Job? = null
    private var prefetchJob: Job? = null
    private var autoplayJob: Job? = null
    private var terminalAdvanceJob: Job? = null
    private var positionJob: Job? = null
    private var fadeInJob: Job? = null
    private var crossfadeSec = 3
    private var pendingFadeInOnReady = false
    private var crossfadeAdvancing = false
    private var seekInFlight = false
    private var lastUserSeekElapsedMs = 0L
    private var pendingPrePrepareSeekMs: Long? = null
    private var seekConfirmCounter = 0L
    private var autoplayEnabled = true
    private var filterUnreliableEnabled = true
    private var stopOnTaskRemoved = true
    private val recentTrackIds = LinkedHashSet<String>()
    private var lastSavedAtMs = 0L
    private var hasPreparedMedia = false
    private var lastRetriedTrackId: String? = null
    private var retryCountForTrack = 0
    private var pendingSeekTargetMs = 0L
    private var pendingSeekUntilMs = 0L
    private var wifiLock: android.net.wifi.WifiManager.WifiLock? = null
    private var cpuWakeLock: android.os.PowerManager.WakeLock? = null
    private var userPaused = false
    private var suppressionBlockedPlayback = false
    private var networkCallback: android.net.ConnectivityManager.NetworkCallback? = null

    private val exactExtractorsFactory: DefaultExtractorsFactory by lazy {
        DefaultExtractorsFactory()
            .setConstantBitrateSeekingEnabled(true)
            .setConstantBitrateSeekingAlwaysEnabled(true)
    }

    private fun realDurationMs(): Long {
        val exoDur = exoPlayer.duration
        return if (exoDur != C.TIME_UNSET && exoDur > 0L) {
            exoDur
        } else {
            PlaybackStateBus._state.value.durationMs
        }
    }

    private fun clampSeekTargetMs(targetMs: Long, durationMs: Long): Long =
        SeekMath.clampTargetMs(targetMs, durationMs)

    private var mediaSession: MediaSession? = null
    private lateinit var notificationProvider: DefaultMediaNotificationProvider
    private val mainHandler = Handler(Looper.getMainLooper())
    private var isForegroundService = false
    private var notificationUpdateSeq = 0

    private val notificationActionFactory = object : MediaNotification.ActionFactory {
        private var customActionReqCode = 100

        private fun toKeyCode(command: Long): Int = when (command.toInt()) {
            Player.COMMAND_PLAY_PAUSE -> KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE
            Player.COMMAND_STOP -> KeyEvent.KEYCODE_MEDIA_STOP
            Player.COMMAND_SEEK_TO_PREVIOUS,
            Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM -> KeyEvent.KEYCODE_MEDIA_PREVIOUS
            Player.COMMAND_SEEK_TO_NEXT,
            Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM -> KeyEvent.KEYCODE_MEDIA_NEXT
            Player.COMMAND_SEEK_BACK -> KeyEvent.KEYCODE_MEDIA_REWIND
            Player.COMMAND_SEEK_FORWARD -> KeyEvent.KEYCODE_MEDIA_FAST_FORWARD
            else -> KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE
        }

        override fun createMediaAction(
            mediaSession: MediaSession,
            icon: IconCompat,
            title: CharSequence,
            command: Int,
        ): NotificationCompat.Action {
            return NotificationCompat.Action(
                icon,
                title,
                createMediaActionPendingIntent(mediaSession, command.toLong()),
            )
        }

        override fun createCustomAction(
            mediaSession: MediaSession,
            icon: IconCompat,
            title: CharSequence,
            customAction: String,
            extras: Bundle,
        ): NotificationCompat.Action {
            val intent = Intent(customAction)
                .setComponent(ComponentName(this@YtmPlaybackService, YtmPlaybackService::class.java))
                .putExtras(extras)
            val pi = PendingIntent.getService(
                this@YtmPlaybackService,
                customActionReqCode++,
                intent,
                PendingIntent.FLAG_IMMUTABLE,
            )
            return NotificationCompat.Action(icon, title, pi)
        }

        override fun createCustomActionFromCustomCommandButton(
            mediaSession: MediaSession,
            customCommandButton: CommandButton,
        ): NotificationCompat.Action {
            val cmd = customCommandButton.sessionCommand
            val icon = IconCompat.createWithResource(this@YtmPlaybackService, customCommandButton.iconResId)
            return createCustomAction(
                mediaSession,
                icon,
                customCommandButton.displayName,
                cmd?.customAction ?: "",
                cmd?.customExtras ?: Bundle.EMPTY,
            )
        }

        override fun createMediaActionPendingIntent(
            mediaSession: MediaSession,
            command: Long,
        ): PendingIntent {
            val keyCode = toKeyCode(command)
            val intent = Intent(Intent.ACTION_MEDIA_BUTTON)
                .setComponent(ComponentName(this@YtmPlaybackService, YtmPlaybackService::class.java))
                .putExtra(Intent.EXTRA_KEY_EVENT, KeyEvent(KeyEvent.ACTION_DOWN, keyCode))
            return if (command == Player.COMMAND_PLAY_PAUSE.toLong() && !mediaSession.player.playWhenReady) {
                PendingIntent.getForegroundService(
                    this@YtmPlaybackService,
                    keyCode,
                    intent,
                    PendingIntent.FLAG_IMMUTABLE,
                )
            } else {
                PendingIntent.getService(
                    this@YtmPlaybackService,
                    keyCode,
                    intent,
                    PendingIntent.FLAG_IMMUTABLE,
                )
            }
        }
    }

    private fun computeShouldStayInForeground(
        session: MediaSession,
        startInForegroundRequired: Boolean,
    ): Boolean {
        val isTransitioning = playJob?.isActive == true ||
            terminalAdvanceJob?.isActive == true ||
            (autoplayJob?.isActive == true && PlaybackStateBus._state.value.isBuffering)
        val player = session.player
        return startInForegroundRequired ||
            isTransitioning ||
            (player.playWhenReady && (
                player.playbackState == Player.STATE_BUFFERING ||
                    player.playbackState == Player.STATE_READY ||
                    player.playbackState == Player.STATE_ENDED
                ))
    }

    @SuppressLint("MissingPermission")
    private fun applyMediaNotification(
        session: MediaSession,
        mediaNotification: MediaNotification,
        stayInForeground: Boolean,
    ) {
        mediaNotification.notification.extras.putParcelable("android.mediaSession", session.platformToken)
        val notificationManager = NotificationManagerCompat.from(this)
        if (stayInForeground) {
            if (!isForegroundService) {
                ContextCompat.startForegroundService(this, Intent(this, YtmPlaybackService::class.java))
                ServiceCompat.startForeground(
                    this,
                    mediaNotification.notificationId,
                    mediaNotification.notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK,
                )
                isForegroundService = true
            } else {
                notificationManager.notify(mediaNotification.notificationId, mediaNotification.notification)
            }
        } else {
            notificationManager.notify(mediaNotification.notificationId, mediaNotification.notification)
            if (isForegroundService) {
                ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_DETACH)
                isForegroundService = false
            }
        }
    }

    override fun isPlaybackOngoing(): Boolean = isForegroundService

    @OptIn(UnstableApi::class)
    override fun onUpdateNotification(session: MediaSession, startInForegroundRequired: Boolean) {
        val seq = ++notificationUpdateSeq
        val stayInForeground = computeShouldStayInForeground(session, startInForegroundRequired)
        val mediaNotification = notificationProvider.createNotification(
            session,
            ImmutableList.of(),
            notificationActionFactory,
        ) { updatedNotification ->
            mainHandler.post {
                if (seq == notificationUpdateSeq) {
                    applyMediaNotification(
                        session,
                        updatedNotification,
                        computeShouldStayInForeground(session, startInForegroundRequired = false),
                    )
                }
            }
        }
        applyMediaNotification(session, mediaNotification, stayInForeground)
    }

    override fun onCreate() {
        super.onCreate()
        Log.d(TAG, "YtmPlaybackService onCreate")
        ensureNotificationChannel()
        notificationProvider = DefaultMediaNotificationProvider.Builder(this)
            .setChannelId(CHANNEL_ID)
            .build().apply {
                setSmallIcon(R.drawable.ic_stat_sonda)
            }
        setMediaNotificationProvider(notificationProvider)

        stateStore = PlaybackStateStore(applicationContext)
        settingsStore = SettingsStore(applicationContext)
        downloadManager = DownloadManager.getInstance(applicationContext)
        scope.launch {
            settingsStore.settings.collect { s ->
                val turnedOn = !autoplayEnabled && s.autoplay
                autoplayEnabled = s.autoplay
                filterUnreliableEnabled = s.filterUnreliable
                stopOnTaskRemoved = s.stopOnTaskRemoved
                crossfadeSec = s.crossfadeSec.coerceIn(0, 12)
                if (crossfadeSec == 0) {
                    fadeInJob?.cancel()
                    pendingFadeInOnReady = false
                    crossfadeAdvancing = false
                    if (::exoPlayer.isInitialized && exoPlayer.volume < 0.99f) {
                        exoPlayer.volume = 1f
                    }
                }
                EqualizerEngine.update(s.eqEnabled, s.eqNoClip, s.eqBands)
                CrossfeedEngine.update(s.crossfeedEnabled, s.crossfeedAmount)
                if (turnedOn) {
                    maybeTopUpAutoplay()
                }
            }
        }

        val renderersFactory = object : androidx.media3.exoplayer.DefaultRenderersFactory(applicationContext) {
            override fun buildAudioSink(
                context: android.content.Context,
                enableFloatOutput: Boolean,
                enableAudioTrackPlaybackParams: Boolean,
            ): androidx.media3.exoplayer.audio.AudioSink {
                return androidx.media3.exoplayer.audio.DefaultAudioSink.Builder(context)
                    .setEnableFloatOutput(enableFloatOutput)
                    .setEnableAudioTrackPlaybackParams(enableAudioTrackPlaybackParams)
                    .setAudioProcessors(arrayOf(EqualizerEngine.processor, CrossfeedEngine.processor))
                    .build()
            }
        }

        exoPlayer = ExoPlayer.Builder(applicationContext, renderersFactory)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                    .build(),
                /* handleAudioFocus = */ true,
            )
            .setWakeMode(C.WAKE_MODE_NETWORK)
            .setHandleAudioBecomingNoisy(true)
            .setSeekParameters(SeekParameters.EXACT)
            .build()

        exoPlayer.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                val curPos = if (hasPreparedMedia) exoPlayer.currentPosition.coerceAtLeast(0L) else PlaybackStateBus._state.value.positionMs
                PlaybackStateBus._state.update {
                    it.copy(
                        isPlaying = isPlaying,
                        positionMs = curPos,
                        positionSampledAtMs = android.os.SystemClock.elapsedRealtime(),
                    )
                }
                val keepAwake = isPlaying ||
                    exoPlayer.playWhenReady ||
                    PlaybackStateBus._state.value.isBuffering
                updateWifiLock(keepAwake)
                logPlaybackDiag("onIsPlayingChanged(isPlaying=$isPlaying, suppression=${suppressionName(exoPlayer.playbackSuppressionReason)})")
                if (!isPlaying) {
                    persistStateAsync()
                }
            }

            override fun onPlaybackSuppressionReasonChanged(playbackSuppressionReason: Int) {
                val reason = suppressionName(playbackSuppressionReason)
                logPlaybackDiag("onPlaybackSuppressionReasonChanged($reason)")
                if (playbackSuppressionReason == Player.PLAYBACK_SUPPRESSION_REASON_NONE) {
                    if (suppressionBlockedPlayback && !userPaused && hasPreparedMedia) {
                        suppressionBlockedPlayback = false
                        exoPlayer.play()
                    }
                } else {
                    suppressionBlockedPlayback = true
                }
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                val buffering = playbackState == Player.STATE_BUFFERING
                val dur = realDurationMs()
                if (playbackState == Player.STATE_READY && seekInFlight) {
                    seekInFlight = false
                    pendingSeekUntilMs = 0L
                    seekConfirmCounter++
                    val settledPos = exoPlayer.currentPosition.coerceAtLeast(0L)
                    PlaybackStateBus._state.update {
                        it.copy(
                            isBuffering = false,
                            positionMs = settledPos,
                            positionSampledAtMs = android.os.SystemClock.elapsedRealtime(),
                            durationMs = dur,
                            seekConfirmSeq = seekConfirmCounter,
                        )
                    }
                } else {
                    PlaybackStateBus._state.update { it.copy(isBuffering = buffering, durationMs = dur) }
                }
                val stateName = when (playbackState) {
                    Player.STATE_IDLE -> "IDLE"
                    Player.STATE_BUFFERING -> "BUFFERING"
                    Player.STATE_READY -> "READY"
                    Player.STATE_ENDED -> "ENDED"
                    else -> "$playbackState"
                }
                logPlaybackDiag("onPlaybackStateChanged($stateName)")

                if (playbackState == Player.STATE_READY && pendingFadeInOnReady) {
                    pendingFadeInOnReady = false
                    crossfadeAdvancing = false
                    val fadeMs = (crossfadeSec * 500L).coerceIn(400L, 3500L)
                    fadeInJob?.cancel()
                    fadeInJob = scope.launch {
                        val steps = 16
                        val stepDelay = (fadeMs / steps).coerceAtLeast(16L)
                        for (i in 1..steps) {
                            if (!isActive) break
                            exoPlayer.volume = (0.08f + 0.92f * (i.toFloat() / steps)).coerceIn(0.08f, 1f)
                            delay(stepDelay)
                        }
                        exoPlayer.volume = 1f
                    }
                }

                if (playbackState == Player.STATE_ENDED) {
                    com.ytmrs.android.diag.SondaLogBuffer.i(TAG, "Pista finalizada; avanzando cola (repeat=${playbackQueue.repeat})")
                    if (playbackQueue.advance(manual = false)) {
                        updateWifiLock(true)
                        startCurrentTrack(resumeAtMs = 0L, autoPlay = true)
                    } else if (autoplayEnabled && playbackQueue.repeat != RepeatMode.ALL && playbackQueue.current() != null) {
                        Log.d(TAG, "Fin de cola con autoplay activo; esperando radio para continuar")
                        updateWifiLock(true)
                        PlaybackStateBus._state.update { it.copy(isPlaying = false, isBuffering = true) }
                        maybeTopUpAutoplay(advanceOnAppend = true)
                    } else {
                        updateWifiLock(false)
                        PlaybackStateBus._state.update { it.copy(isPlaying = false, isBuffering = false) }
                        persistStateAsync()
                    }
                }
            }

            override fun onPositionDiscontinuity(
                oldPosition: Player.PositionInfo,
                newPosition: Player.PositionInfo,
                reason: Int,
            ) {
                if (reason == Player.DISCONTINUITY_REASON_SEEK ||
                    reason == Player.DISCONTINUITY_REASON_SEEK_ADJUSTMENT
                ) {
                    val newPos = newPosition.positionMs.coerceAtLeast(0L)
                    val dur = realDurationMs()
                    seekInFlight = false
                    pendingSeekUntilMs = 0L
                    seekConfirmCounter++
                    fadeInJob?.cancel()
                    pendingFadeInOnReady = false
                    crossfadeAdvancing = false
                    exoPlayer.volume = 1f
                    PlaybackStateBus._state.update {
                        it.copy(
                            positionMs = newPos,
                            positionSampledAtMs = android.os.SystemClock.elapsedRealtime(),
                            durationMs = dur,
                            seekConfirmSeq = seekConfirmCounter,
                        )
                    }
                    com.ytmrs.android.diag.SondaLogBuffer.i(
                        TAG,
                        "onPositionDiscontinuity(reason=$reason old=${oldPosition.positionMs}ms new=${newPos}ms dur=${dur}ms)",
                    )
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                val track = PlaybackStateBus._state.value.currentTrack
                val curPos = exoPlayer.currentPosition.coerceAtLeast(0L)
                com.ytmrs.android.diag.SondaLogBuffer.e(TAG, "ExoPlayer error en ${track?.id} (code=${error.errorCodeName}) ${diagContext()}: ${error.message}")
                if (track != null && lastRetriedTrackId != track.id) {
                    lastRetriedTrackId = track.id
                    retryCountForTrack = 0
                }
                if (track != null && currentBuffer?.isRefused() == true && retryCountForTrack < 2) {
                    retryCountForTrack++
                    Log.w(TAG, "Reintentando ${track.id} con VISIONOS HLS 234 tras 403 (intento $retryCountForTrack)")
                    visionosHlsSession.set(true)
                    startCurrentTrack(resumeAtMs = curPos, autoPlay = true, isRetry = true)
                } else if (track != null && isUrlExpiredOrNetworkError(error) && retryCountForTrack < 2) {
                    retryCountForTrack++
                    Log.w(TAG, "Stream interrumpido/expirado en ${track.id}; re-resolviendo en ${curPos}ms (intento $retryCountForTrack)")
                    prefetchedSlot?.second?.cancel()
                    prefetchedSlot = null
                    startCurrentTrack(resumeAtMs = curPos, autoPlay = true, isRetry = true)
                } else {
                    PlaybackStateBus._state.update {
                        it.copy(
                            isBuffering = false,
                            isPlaying = false,
                            error = error.message ?: com.ytmrs.android.theme.localizedContext(this@YtmPlaybackService).getString(com.ytmrs.android.R.string.playback_error),
                        )
                    }
                    advanceAfterTerminalError(track?.id)
                }
            }
        })

        val cm = applicationContext.getSystemService(android.net.ConnectivityManager::class.java)
        networkCallback = object : android.net.ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: android.net.Network) {
                scope.launch {
                    delay(1_000L)
                    val track = playbackQueue.current() ?: return@launch
                    val state = PlaybackStateBus._state.value
                    val needsNetworkRetry = state.error != null || exoPlayer.playbackState == Player.STATE_BUFFERING
                    if (userPaused || exoPlayer.isPlaying || exoPlayer.playbackState == Player.STATE_READY || !needsNetworkRetry) return@launch
                    Log.i(TAG, "Red disponible; reintentando pista ${track.id}")
                    startCurrentTrack(resumeAtMs = exoPlayer.currentPosition.coerceAtLeast(0L), autoPlay = true, isRetry = true)
                }
            }
        }
        cm?.registerDefaultNetworkCallback(networkCallback!!)

        positionJob = scope.launch {
            while (isActive) {
                if (hasPreparedMedia) {
                    val dur = realDurationMs()
                    val now = System.currentTimeMillis()
                    val nowElapsed = android.os.SystemClock.elapsedRealtime()
                    val pos = exoPlayer.currentPosition.coerceAtLeast(0L)
                    val postSeekCooldown = SeekMath.isCrossfadeBlockedAfterSeek(nowElapsed, lastUserSeekElapsedMs)
                    if (exoPlayer.isPlaying) {
                        if (seekInFlight) {
                            PlaybackStateBus._state.update { it.copy(durationMs = dur) }
                        } else {
                            PlaybackStateBus._state.update {
                                it.copy(
                                    positionMs = pos,
                                    positionSampledAtMs = nowElapsed,
                                    durationMs = dur,
                                )
                            }
                        }
                        if (now - lastSavedAtMs >= 5_000L) {
                            lastSavedAtMs = now
                            persistStateAsync()
                        }
                        val cfMs = crossfadeSec * 1000L
                        val canCrossfade = cfMs > 0L &&
                            !seekInFlight &&
                            !postSeekCooldown &&
                            !crossfadeAdvancing &&
                            dur > cfMs + 2500L &&
                            playbackQueue.repeat != RepeatMode.ONE &&
                            playbackQueue.upcoming() != null
                        if (canCrossfade) {
                            val remaining = dur - pos
                            if (remaining in 1L..cfMs) {
                                fadeInJob?.cancel()
                                val linear = (remaining.toFloat() / cfMs.toFloat()).coerceIn(0f, 1f)
                                exoPlayer.volume = (0.02f + 0.98f * (linear * linear)).coerceIn(0.02f, 1f)
                                if (remaining <= 350L && !crossfadeAdvancing) {
                                    crossfadeAdvancing = true
                                    pendingFadeInOnReady = true
                                    if (playbackQueue.advance(manual = false)) {
                                        updateWifiLock(true)
                                        syncQueueState()
                                        startCurrentTrack(resumeAtMs = 0L, autoPlay = true)
                                    } else {
                                        crossfadeAdvancing = false
                                        pendingFadeInOnReady = false
                                    }
                                }
                            } else if (fadeInJob?.isActive != true && exoPlayer.volume < 0.99f) {
                                exoPlayer.volume = 1f
                            }
                        } else if (fadeInJob?.isActive != true && exoPlayer.volume < 0.99f) {
                            exoPlayer.volume = 1f
                        }
                    } else if (!seekInFlight) {
                        val curState = PlaybackStateBus._state.value
                        if (pos != curState.positionMs || dur != curState.durationMs) {
                            PlaybackStateBus._state.update {
                                it.copy(
                                    positionMs = pos,
                                    positionSampledAtMs = nowElapsed,
                                    durationMs = dur,
                                )
                            }
                        }
                    }
                }
                delay(if (exoPlayer.isPlaying) 120L else 1000L)
            }
        }

        val forwardingPlayer = object : ForwardingPlayer(exoPlayer) {
            override fun getAvailableCommands(): Player.Commands {
                return super.getAvailableCommands().buildUpon()
                    .add(Player.COMMAND_SEEK_TO_NEXT)
                    .add(Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM)
                    .add(Player.COMMAND_SEEK_TO_PREVIOUS)
                    .add(Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM)
                    .build()
            }

            override fun isCommandAvailable(command: Int): Boolean {
                return when (command) {
                    Player.COMMAND_SEEK_TO_NEXT,
                    Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM,
                    Player.COMMAND_SEEK_TO_PREVIOUS,
                    Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM -> true
                    else -> super.isCommandAvailable(command)
                }
            }

            override fun play() {
                userPaused = false
                suppressionBlockedPlayback = false
                if (!hasPreparedMedia || exoPlayer.playbackState == Player.STATE_IDLE) {
                    val pos = PlaybackStateBus._state.value.positionMs
                    Log.d(TAG, "Reanudando sesión restaurada/inactiva desde ${pos}ms")
                    startCurrentTrack(resumeAtMs = pos, autoPlay = true)
                } else {
                    super.play()
                }
            }

            override fun pause() {
                userPaused = true
                suppressionBlockedPlayback = false
                super.pause()
            }

            override fun seekTo(positionMs: Long) {
                fadeInJob?.cancel()
                pendingFadeInOnReady = false
                crossfadeAdvancing = false
                if (::exoPlayer.isInitialized && exoPlayer.volume < 0.99f) {
                    exoPlayer.volume = 1f
                }
                val dur = realDurationMs()
                val safe = clampSeekTargetMs(positionMs, dur)
                val nowElapsed = android.os.SystemClock.elapsedRealtime()
                lastUserSeekElapsedMs = nowElapsed
                pendingSeekTargetMs = safe
                pendingSeekUntilMs = 0L
                seekInFlight = true
                PlaybackStateBus._state.update {
                    it.copy(
                        positionMs = safe,
                        positionSampledAtMs = nowElapsed,
                        durationMs = dur,
                    )
                }
                com.ytmrs.android.diag.SondaLogBuffer.i(
                    TAG,
                    "seekTo: requested=${positionMs}ms clamped=${safe}ms dur=${dur}ms prepared=$hasPreparedMedia",
                )
                if (hasPreparedMedia) {
                    super.seekTo(safe)
                } else {
                    pendingPrePrepareSeekMs = safe
                }
                persistStateAsync(overridePositionMs = safe)
            }

            override fun seekToNext() {
                nextTrack()
            }

            override fun seekToNextMediaItem() {
                nextTrack()
            }

            override fun seekToPrevious() {
                previousTrack()
            }

            override fun seekToPreviousMediaItem() {
                previousTrack()
            }
        }

        val openAppIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra("from_media_session", true)
            },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

        val callback = object : MediaSession.Callback {
            override fun onConnect(
                session: MediaSession,
                controller: MediaSession.ControllerInfo,
            ): MediaSession.ConnectionResult {
                val sessionCommands = MediaSession.ConnectionResult.DEFAULT_SESSION_COMMANDS.buildUpon()
                    .add(SessionCommand(CMD_PLAY_LIST, Bundle.EMPTY))
                    .add(SessionCommand(CMD_PLAY_SHUFFLED, Bundle.EMPTY))
                    .add(SessionCommand(CMD_TOGGLE_SHUFFLE, Bundle.EMPTY))
                    .add(SessionCommand(CMD_CYCLE_REPEAT, Bundle.EMPTY))
                    .add(SessionCommand(CMD_JUMP_QUEUE, Bundle.EMPTY))
                    .add(SessionCommand(CMD_REMOVE_QUEUE, Bundle.EMPTY))
                    .add(SessionCommand(CMD_CLEAR_QUEUE, Bundle.EMPTY))
                    .add(SessionCommand(CMD_CLEAR_ERROR, Bundle.EMPTY))
                    .add(SessionCommand(CMD_NEXT, Bundle.EMPTY))
                    .add(SessionCommand(CMD_PREVIOUS, Bundle.EMPTY))
                    .add(SessionCommand(CMD_PLAY_NEXT, Bundle.EMPTY))
                    .add(SessionCommand(CMD_ADD_TO_QUEUE, Bundle.EMPTY))
                    .add(SessionCommand(CMD_RESTORE_QUEUE, Bundle.EMPTY))
                    .add(SessionCommand(CMD_SET_SPEED, Bundle.EMPTY))
                    .build()
                return MediaSession.ConnectionResult.AcceptedResultBuilder(session)
                    .setAvailableSessionCommands(sessionCommands)
                    .build()
            }

            override fun onCustomCommand(
                session: MediaSession,
                controller: MediaSession.ControllerInfo,
                customCommand: SessionCommand,
                args: Bundle,
            ): ListenableFuture<SessionResult> {
                when (customCommand.customAction) {
                    CMD_PLAY_LIST -> {
                        val pending = PlaybackStateBus.pendingPlayList
                        if (pending != null) {
                            PlaybackStateBus.pendingPlayList = null
                            playListInternal(pending.first, pending.second)
                        }
                    }
                    CMD_PLAY_SHUFFLED -> {
                        val pending = PlaybackStateBus.pendingShuffleList
                        if (pending != null) {
                            PlaybackStateBus.pendingShuffleList = null
                            playShuffledInternal(pending)
                        }
                    }
                    CMD_TOGGLE_SHUFFLE -> {
                        playbackQueue.toggleShuffle()
                        syncQueueState()
                        playbackQueue.upcoming()?.let(::prefetchNext)
                        persistStateAsync()
                    }
                    CMD_CYCLE_REPEAT -> {
                        playbackQueue.cycleRepeat()
                        syncQueueState()
                        playbackQueue.upcoming()?.let(::prefetchNext)
                        persistStateAsync()
                    }
                    CMD_JUMP_QUEUE -> {
                        val idx = args.getInt(ARG_INDEX, -1)
                        if (idx >= 0 && playbackQueue.jumpTo(idx)) {
                            syncQueueState()
                            startCurrentTrack(resumeAtMs = 0L, autoPlay = true)
                        }
                    }
                    CMD_REMOVE_QUEUE -> {
                        val idx = args.getInt(ARG_INDEX, -1)
                        if (idx >= 0 && playbackQueue.removeAt(idx)) {
                            syncQueueState()
                            playbackQueue.upcoming()?.let(::prefetchNext)
                            persistStateAsync()
                        }
                    }
                    CMD_CLEAR_QUEUE -> {
                        playbackQueue.clearExceptCurrent()
                        syncQueueState()
                        persistStateAsync()
                    }
                    CMD_CLEAR_ERROR -> {
                        PlaybackStateBus._state.update { it.copy(error = null) }
                    }
                    CMD_SET_SPEED -> {
                        val speed = args.getFloat(ARG_SPEED, 1.0f).coerceIn(0.75f, 2.0f)
                        exoPlayer.setPlaybackSpeed(speed)
                        PlaybackStateBus._state.update { it.copy(playbackSpeed = speed) }
                    }
                    CMD_NEXT -> {
                        nextTrack()
                    }
                    CMD_PREVIOUS -> {
                        previousTrack()
                    }
                    CMD_PLAY_NEXT -> {
                        val track = PlaybackStateBus.pendingTrackAction
                        PlaybackStateBus.pendingTrackAction = null
                        if (track != null) {
                            val wasEmpty = playbackQueue.tracks.isEmpty()
                            playbackQueue.playNext(track)
                            syncQueueState()
                            if (wasEmpty) {
                                startCurrentTrack(resumeAtMs = 0L, autoPlay = true)
                            } else {
                                playbackQueue.upcoming()?.let(::prefetchNext)
                                persistStateAsync()
                            }
                        }
                    }
                    CMD_ADD_TO_QUEUE -> {
                        val track = PlaybackStateBus.pendingTrackAction
                        PlaybackStateBus.pendingTrackAction = null
                        if (track != null) {
                            val wasEmpty = playbackQueue.tracks.isEmpty()
                            playbackQueue.enqueue(track)
                            syncQueueState()
                            if (wasEmpty) {
                                startCurrentTrack(resumeAtMs = 0L, autoPlay = true)
                            } else {
                                playbackQueue.upcoming()?.let(::prefetchNext)
                                persistStateAsync()
                            }
                        }
                    }
                    CMD_RESTORE_QUEUE -> {
                        val snap = PlaybackStateBus.pendingQueueRestore
                        PlaybackStateBus.pendingQueueRestore = null
                        if (snap != null) {
                            val prevId = playbackQueue.current()?.id
                            playbackQueue.restore(snap.tracks, snap.index, snap.shuffled, snap.repeatMode)
                            syncQueueState()
                            if (snap.tracks.isEmpty()) {
                                exoPlayer.stop()
                                exoPlayer.clearMediaItems()
                                hasPreparedMedia = false
                            } else if (playbackQueue.current()?.id != prevId) {
                                startCurrentTrack(resumeAtMs = 0L, autoPlay = false)
                            } else {
                                playbackQueue.upcoming()?.let(::prefetchNext)
                            }
                            persistStateAsync()
                        }
                    }
                }
                return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
            }

            override fun onPlaybackResumption(
                mediaSession: MediaSession,
                controller: MediaSession.ControllerInfo,
            ): ListenableFuture<MediaSession.MediaItemsWithStartPosition> {
                val future = SettableFuture.create<MediaSession.MediaItemsWithStartPosition>()
                scope.launch {
                    val saved = stateStore.load()
                    if (saved == null || saved.queue.isEmpty()) {
                        future.setException(IllegalStateException("Sin sesión previa para reanudar"))
                        return@launch
                    }
                    playbackQueue.restore(saved.queue, saved.index, saved.shuffled, saved.repeatMode)
                    syncQueueState()
                    val track = playbackQueue.current()!!
                    Log.d(TAG, "onPlaybackResumption: ${track.title} en ${saved.positionMs}ms")
                    startCurrentTrack(resumeAtMs = saved.positionMs, autoPlay = true)
                    val item = buildMediaItem(track, Uri.parse("ytm://stream/${track.id}"))
                    future.set(
                        MediaSession.MediaItemsWithStartPosition(
                            listOf(item),
                            0,
                            saved.positionMs,
                        )
                    )
                }
                return future
            }
        }

        mediaSession = MediaSession.Builder(this, forwardingPlayer)
            .setSessionActivity(openAppIntent)
            .setBitmapLoader(sondaBitmapLoader())
            .setCallback(callback)
            .build()

        // Restaurar última sesión en pausa al iniciar el servicio (sin reproducir solo)
        scope.launch {
            if (playbackQueue.tracks.isEmpty()) {
                val saved = stateStore.load()
                if (saved != null) {
                    playbackQueue.restore(saved.queue, saved.index, saved.shuffled, saved.repeatMode)
                    val cur = playbackQueue.current()
                    PlaybackStateBus._state.update {
                        it.copy(
                            currentTrack = cur,
                            queue = playbackQueue.tracks,
                            queueIndex = playbackQueue.index,
                            shuffled = playbackQueue.shuffled,
                            repeatMode = playbackQueue.repeat,
                            isPlaying = false,
                            isBuffering = false,
                            positionMs = saved.positionMs,
                            durationMs = (cur?.durationSec ?: 0) * 1000L,
                        )
                    }
                }
            }
        }
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? {
        return mediaSession
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        Log.d(TAG, "onTaskRemoved(stopOnTaskRemoved=$stopOnTaskRemoved)")
        persistStateSync()
        if (stopOnTaskRemoved) {
            userPaused = true
            playJob?.cancel()
            prefetchJob?.cancel()
            autoplayJob?.cancel()
            terminalAdvanceJob?.cancel()
            terminalAdvanceJob = null
            currentBuffer?.cancel()
            currentBuffer = null
            prefetchedSlot?.second?.cancel()
            prefetchedSlot = null
            hasPreparedMedia = false
            exoPlayer.pause()
            exoPlayer.stop()
            exoPlayer.clearMediaItems()
            PlaybackStateBus._state.update { it.copy(isPlaying = false, isBuffering = false) }
            stopForeground(STOP_FOREGROUND_REMOVE)
            isForegroundService = false
            pauseAllPlayersAndStopSelf()
        } else {
            val player = mediaSession?.player
            if (player == null || !player.playWhenReady || player.mediaItemCount == 0) {
                stopForeground(STOP_FOREGROUND_REMOVE)
                isForegroundService = false
                pauseAllPlayersAndStopSelf()
            }
        }
    }

    override fun onDestroy() {
        Log.d(TAG, "YtmPlaybackService onDestroy")
        persistStateSync()
        playJob?.cancel()
        prefetchJob?.cancel()
        autoplayJob?.cancel()
        terminalAdvanceJob?.cancel()
        terminalAdvanceJob = null
        positionJob?.cancel()
        networkCallback?.let {
            applicationContext.getSystemService(android.net.ConnectivityManager::class.java)?.unregisterNetworkCallback(it)
        }
        networkCallback = null
        currentBuffer?.cancel()
        currentBuffer = null
        prefetchedSlot?.second?.cancel()
        prefetchedSlot = null
        hasPreparedMedia = false
        updateWifiLock(false)
        stopForeground(STOP_FOREGROUND_REMOVE)
        isForegroundService = false
        mediaSession?.run {
            release()
            mediaSession = null
        }
        exoPlayer.release()
        scope.cancel()
        super.onDestroy()
    }

    private fun ensureNotificationChannel() {
        com.ytmrs.android.theme.syncNotificationChannels(this)
    }

    private fun playListInternal(tracks: List<Track>, startIndex: Int) {
        if (tracks.isEmpty()) return
        playbackQueue.replace(tracks, startIndex)
        syncQueueState()
        startCurrentTrack(resumeAtMs = 0L, autoPlay = true)
    }

    private fun playShuffledInternal(tracks: List<Track>) {
        if (tracks.isEmpty()) return
        if (!playbackQueue.shuffled) {
            playbackQueue.toggleShuffle()
        }
        playbackQueue.replace(tracks, tracks.indices.random())
        syncQueueState()
        startCurrentTrack(resumeAtMs = 0L, autoPlay = true)
    }

    private fun nextTrack() {
        fadeInJob?.cancel()
        pendingFadeInOnReady = false
        crossfadeAdvancing = false
        exoPlayer.volume = 1f
        val prevIdx = playbackQueue.index
        val ok = playbackQueue.advance(manual = true)
        Log.d(
            TAG,
            "nextTrack(): ok=$ok, idx=$prevIdx->${playbackQueue.index}, size=${playbackQueue.tracks.size}, " +
                "shuffled=${playbackQueue.shuffled}, repeat=${playbackQueue.repeat}, playerState=${exoPlayer.playbackState}",
        )
        if (ok) {
            syncQueueState()
            startCurrentTrack(resumeAtMs = 0L, autoPlay = true)
        }
    }

    private fun previousTrack() {
        fadeInJob?.cancel()
        pendingFadeInOnReady = false
        crossfadeAdvancing = false
        exoPlayer.volume = 1f
        val pos = if (hasPreparedMedia) exoPlayer.currentPosition else PlaybackStateBus._state.value.positionMs
        val prevIdx = playbackQueue.index
        if (pos > 3_000L) {
            Log.d(TAG, "previousTrack(): pos=${pos}ms > 3000ms -> seekTo(0), idx=$prevIdx")
            exoPlayer.seekTo(0L)
            PlaybackStateBus._state.update {
                it.copy(
                    positionMs = 0L,
                    positionSampledAtMs = android.os.SystemClock.elapsedRealtime(),
                )
            }
            return
        }
        val ok = playbackQueue.stepBack()
        Log.d(
            TAG,
            "previousTrack(): pos=${pos}ms <= 3000ms, stepBack=$ok, idx=$prevIdx->${playbackQueue.index}, " +
                "size=${playbackQueue.tracks.size}, shuffled=${playbackQueue.shuffled}, repeat=${playbackQueue.repeat}",
        )
        if (ok) {
            syncQueueState()
            startCurrentTrack(resumeAtMs = 0L, autoPlay = true)
        } else {
            exoPlayer.seekTo(0L)
            PlaybackStateBus._state.update {
                it.copy(
                    positionMs = 0L,
                    positionSampledAtMs = android.os.SystemClock.elapsedRealtime(),
                )
            }
        }
    }

    private fun syncQueueState() {
        PlaybackStateBus._state.update {
            it.copy(
                currentTrack = playbackQueue.current(),
                queue = playbackQueue.tracks,
                queueIndex = playbackQueue.index,
                shuffled = playbackQueue.shuffled,
                repeatMode = playbackQueue.repeat,
            )
        }
    }

    private fun startCurrentTrack(resumeAtMs: Long, autoPlay: Boolean, isRetry: Boolean = false) {
        fadeInJob?.cancel()
        fadeInJob = null
        crossfadeAdvancing = false
        seekInFlight = false
        pendingPrePrepareSeekMs = null
        lastUserSeekElapsedMs = 0L
        hasPreparedMedia = false
        if (::exoPlayer.isInitialized && exoPlayer.volume < 0.99f && !pendingFadeInOnReady) {
            exoPlayer.volume = 1f
        }
        terminalAdvanceJob?.cancel()
        terminalAdvanceJob = null
        val track = playbackQueue.current() ?: return
        if (!isRetry) {
            lastRetriedTrackId = track.id
            retryCountForTrack = 0
        }
        if (!track.isEpisode && PlaybackStateBus._state.value.playbackSpeed != 1.0f) {
            exoPlayer.setPlaybackSpeed(1.0f)
            PlaybackStateBus._state.update { it.copy(playbackSpeed = 1.0f) }
        }
        if (autoPlay) {
            updateWifiLock(true)
        }
        recordRecent(track.id)
        syncQueueState()
        maybeTopUpAutoplay()
        playJob?.cancel()
        PlaybackStateBus._state.update {
            it.copy(
                currentTrack = track,
                isBuffering = true,
                isPlaying = false,
                positionMs = resumeAtMs,
                positionSampledAtMs = android.os.SystemClock.elapsedRealtime(),
                durationMs = (track.durationSec ?: 0) * 1000L,
                error = null,
            )
        }
        persistStateAsync(overridePositionMs = resumeAtMs)

        playJob = scope.launch {
            try {
                val localUri = downloadManager.localAudioUri(track.id)
                if (localUri != null) {
                    startLocalUri(track, localUri, resumeAtMs, autoPlay)
                } else {
                    val visitorData = ytmApi.visitorData()
                    if (visionosHlsSession.get()) {
                        startHls(track, visitorData, resumeAtMs, autoPlay)
                    } else {
                        startProgressiveOrFallback(track, visitorData, resumeAtMs, autoPlay)
                    }
                }
                hasPreparedMedia = true
                val upcoming = playbackQueue.upcoming()
                if (upcoming != null && upcoming.id != track.id) {
                    prefetchNext(upcoming)
                }
            } catch (e: VisionOsClient.RefusedException) {
                val msg = "${e.status}: ${e.reason}"
                Log.e(TAG, "InnerTube rechazó ${track.id}: $msg")
                PlaybackStateBus._state.update { it.copy(isBuffering = false, isPlaying = false, error = msg) }
                advanceAfterTerminalError(track.id)
            } catch (e: Exception) {
                val msg = e.message ?: com.ytmrs.android.theme.localizedContext(this@YtmPlaybackService).getString(com.ytmrs.android.R.string.playback_error)
                Log.e(TAG, "Error reproduciendo ${track.id}: $msg", e)
                PlaybackStateBus._state.update { it.copy(isBuffering = false, isPlaying = false, error = msg) }
                advanceAfterTerminalError(track.id)
            }
        }
    }

    private fun advanceAfterTerminalError(failedTrackId: String?) {
        terminalAdvanceJob?.cancel()
        terminalAdvanceJob = scope.launch {
            delay(1_500L)
            if (failedTrackId == null || playbackQueue.current()?.id != failedTrackId) return@launch
            if (playbackQueue.repeat == RepeatMode.ONE) return@launch

            Log.w(TAG, "Error terminal en ${failedTrackId}; avanzando automáticamente")
            if (playbackQueue.advance(manual = false)) {
                startCurrentTrack(resumeAtMs = 0L, autoPlay = true)
            } else if (autoplayEnabled && playbackQueue.repeat != RepeatMode.ALL) {
                PlaybackStateBus._state.update { it.copy(isBuffering = true) }
                maybeTopUpAutoplay(advanceOnAppend = true)
            }
        }
    }

    private fun recordRecent(trackId: String) {
        recentTrackIds.remove(trackId)
        recentTrackIds.add(trackId)
        while (recentTrackIds.size > 60) {
            val first = recentTrackIds.firstOrNull() ?: break
            recentTrackIds.remove(first)
        }
    }

    private fun maybeTopUpAutoplay(advanceOnAppend: Boolean = false) {
        if (!autoplayEnabled || playbackQueue.repeat == RepeatMode.ALL) return
        if (playbackQueue.remainingAfterCurrent() > 2) return
        val seedTrack = playbackQueue.tracks.lastOrNull() ?: playbackQueue.current() ?: return
        if (autoplayJob?.isActive == true) return

        autoplayJob = scope.launch {
            val delays = longArrayOf(2_000L, 5_000L, 10_000L)
            var candidates: List<Track>? = null
            for (attempt in 0..delays.size) {
                try {
                    candidates = ytmApi.radio(seedTrack.id, limit = 25)
                    break
                } catch (e: Exception) {
                    if (attempt < delays.size) {
                        val waitMs = delays[attempt]
                        Log.w(TAG, "Autoplay radio(${seedTrack.id}) falló (${e.message}); reintentando en ${waitMs}ms")
                        kotlinx.coroutines.delay(waitMs)
                    } else {
                        Log.e(TAG, "Autoplay radio(${seedTrack.id}) falló definitivamente tras reintentos: ${e.message}")
                    }
                }
            }

            val raw = candidates ?: return@launch
            val filtered = RadioFilter.filter(
                candidates = raw,
                existingQueue = playbackQueue.tracks,
                recentIds = recentTrackIds,
                filterUnreliable = filterUnreliableEnabled,
                seedTrack = seedTrack,
            )
            if (filtered.isEmpty()) {
                Log.d(TAG, "Autoplay radio(${seedTrack.id}): sin pistas nuevas tras filtrar (${raw.size} candidatas)")
                if (advanceOnAppend) {
                    PlaybackStateBus._state.update { it.copy(isPlaying = false, isBuffering = false) }
                }
                return@launch
            }
            val addedCount = playbackQueue.appendRadio(filtered)
            Log.d(TAG, "Autoplay radio(${seedTrack.id}): agregadas $addedCount pistas al final de la cola")
            syncQueueState()
            if (advanceOnAppend && playbackQueue.advance(manual = false)) {
                startCurrentTrack(resumeAtMs = 0L, autoPlay = true)
            } else {
                playbackQueue.upcoming()?.let(::prefetchNext)
                persistStateAsync()
            }
        }
    }

    private val artworkCache = LruCache<String, ByteArray>(16)

    private fun artworkUrlFor(track: Track): String? =
        Thumb.pick(track.thumbs, 300)?.let { Thumb.sized(it, 600) }

    private fun fetchArtworkBytes(url: String): ByteArray? {
        artworkCache.get(url)?.let { return it }
        repeat(2) { attempt ->
            val bytes = runCatching {
                val req = okhttp3.Request.Builder().url(url).build()
                com.ytmrs.android.network.SharedHttpClient.client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@use null
                    resp.body?.bytes()?.takeIf { it.isNotEmpty() }
                }
            }.getOrNull()
            if (bytes != null) {
                artworkCache.put(url, bytes)
                return bytes
            }
            if (attempt == 0) Thread.sleep(250L)
        }
        return null
    }

    private fun sondaBitmapLoader(): BitmapLoader = object : BitmapLoader {
        override fun supportsMimeType(mimeType: String): Boolean =
            mimeType.startsWith("image/", ignoreCase = true)

        override fun decodeBitmap(data: ByteArray): ListenableFuture<Bitmap> {
            val future = SettableFuture.create<Bitmap>()
            scope.launch(Dispatchers.IO) {
                val bmp = runCatching { BitmapFactory.decodeByteArray(data, 0, data.size) }.getOrNull()
                if (bmp != null) future.set(bmp) else future.setException(IllegalArgumentException("Invalid image bytes"))
            }
            return future
        }

        override fun loadBitmap(uri: Uri): ListenableFuture<Bitmap> {
            val future = SettableFuture.create<Bitmap>()
            scope.launch(Dispatchers.IO) {
                val scheme = uri.scheme?.lowercase()
                val bytes = if (scheme == "http" || scheme == "https") {
                    fetchArtworkBytes(uri.toString())
                } else {
                    runCatching { contentResolver.openInputStream(uri)?.use { it.readBytes() } }.getOrNull()
                }
                val bmp = bytes?.let { runCatching { BitmapFactory.decodeByteArray(it, 0, it.size) }.getOrNull() }
                if (bmp != null) future.set(bmp) else future.setException(IllegalStateException("Could not load artwork: $uri"))
            }
            return future
        }
    }

    private fun buildMediaItem(track: Track, uri: Uri): MediaItem {
        val artUrl = artworkUrlFor(track)
        val artUri = artUrl?.let { Uri.parse(it) }
        val cachedBytes = artUrl?.let { artworkCache.get(it) }
        val metaBuilder = MediaMetadata.Builder()
            .setTitle(track.title)
            .setArtist(track.artistLine())
            .setAlbumTitle(track.album?.name)
            .setArtworkUri(artUri)
        if (cachedBytes != null) {
            metaBuilder.setArtworkData(cachedBytes, MediaMetadata.PICTURE_TYPE_FRONT_COVER)
        }
        return MediaItem.Builder()
            .setMediaId(track.id)
            .setUri(uri)
            .setMediaMetadata(metaBuilder.build())
            .build()
    }

    private fun startLocalUri(
        track: Track,
        uri: Uri,
        resumeAtMs: Long,
        autoPlay: Boolean,
    ) {
        Log.d(TAG, "Reproduciendo descarga local para ${track.id}: $uri")
        currentBuffer?.cancel()
        currentBuffer = null
        val effectiveResumeMs = pendingPrePrepareSeekMs?.also { pendingPrePrepareSeekMs = null } ?: resumeAtMs
        val mediaItem = buildMediaItem(track, uri)
        val dsFactory = androidx.media3.datasource.DefaultDataSource.Factory(applicationContext)
        val mediaSource = ProgressiveMediaSource.Factory(dsFactory, exactExtractorsFactory).createMediaSource(mediaItem)
        exoPlayer.setMediaSource(mediaSource, effectiveResumeMs)
        exoPlayer.prepare()
        exoPlayer.playWhenReady = autoPlay
    }

    private suspend fun startProgressiveOrFallback(
        track: Track,
        visitorData: String,
        resumeAtMs: Long,
        autoPlay: Boolean,
    ) {
        val pre = prefetchedSlot
        val preFresh = pre != null && pre.first == track.id && pre.second.isUsable() &&
            (System.currentTimeMillis() - pre.second.createdAtMs) < 180_000L
        val buffer = if (preFresh) {
            com.ytmrs.android.diag.SondaLogBuffer.i(TAG, "Transición ${track.id}: usando stream precargado (${pre!!.second.detailedDiag()})")
            prefetchedSlot = null
            pre!!.second.also { it.liftLimit() }
        } else {
            com.ytmrs.android.diag.SondaLogBuffer.i(TAG, "Transición ${track.id}: resolviendo stream nuevo (pre=${pre != null}, usable=${pre?.second?.isUsable()})")
            pre?.second?.cancel()
            prefetchedSlot = null
            val info = visionOs.audioStream(track.id, visitorData, opus = true)
            StreamBuffer(
                totalBytes = info.size,
                durationMs = info.durationMs,
                opus = info.opus,
                initialUrl = info.url,
                userAgent = info.userAgent,
                headOnly = false,
                refreshUrl = {
                    visionOs.audioStream(track.id, ytmApi.visitorData(forceFresh = true), opus = info.opus).url
                },
                onRefused403 = {
                    visionosHlsSession.set(true)
                    Log.w(TAG, "visionOS file stream rechazado con 403; activando HLS 234 para la sesión")
                },
            )
        }

        currentBuffer?.cancel()
        currentBuffer = buffer
        buffer.start()

        val durationMs = buffer.durationMs.takeIf { it > 0 } ?: PlaybackStateBus._state.value.durationMs
        PlaybackStateBus._state.update { it.copy(durationMs = durationMs) }

        val effectiveResumeMs = pendingPrePrepareSeekMs?.also { pendingPrePrepareSeekMs = null } ?: resumeAtMs
        val mediaItem = buildMediaItem(track, Uri.parse("ytm://stream/${track.id}"))
        val mediaSource = ProgressiveMediaSource.Factory(StreamBufferDataSource.Factory(buffer), exactExtractorsFactory)
            .createMediaSource(mediaItem)

        exoPlayer.setMediaSource(mediaSource, effectiveResumeMs)
        exoPlayer.prepare()
        exoPlayer.playWhenReady = autoPlay

        if (preFresh) {
            scope.launch {
                for (tick in 0..15) {
                    if (currentBuffer !== buffer) break
                    val pos = if (hasPreparedMedia) exoPlayer.currentPosition.coerceAtLeast(0L) else 0L
                    val buf = if (hasPreparedMedia) exoPlayer.bufferedPosition.coerceAtLeast(0L) else 0L
                    com.ytmrs.android.diag.SondaLogBuffer.i(
                        TAG,
                        "PrefetchMonitor t=${tick * 2}s track=${track.id} playing=${exoPlayer.isPlaying} pos=${pos}ms buf=${buf}ms ${buffer.detailedDiag()} ${diagContext()}",
                    )
                    delay(2_000L)
                }
            }
        }
    }

    private suspend fun startHls(
        track: Track,
        visitorData: String,
        resumeAtMs: Long,
        autoPlay: Boolean,
    ) {
        val hls = visionOs.hlsAudio(track.id, visitorData)
        currentBuffer?.cancel()
        currentBuffer = null

        val durationMs = hls.durationMs.takeIf { it > 0 } ?: PlaybackStateBus._state.value.durationMs
        PlaybackStateBus._state.update { it.copy(durationMs = durationMs) }

        val effectiveResumeMs = pendingPrePrepareSeekMs?.also { pendingPrePrepareSeekMs = null } ?: resumeAtMs
        val httpFactory = DefaultHttpDataSource.Factory()
            .setUserAgent(hls.userAgent)
            .setAllowCrossProtocolRedirects(true)
        val mediaItem = buildMediaItem(track, Uri.parse(hls.mediaPlaylistUrl))
        val hlsSource = HlsMediaSource.Factory(httpFactory).createMediaSource(mediaItem)

        exoPlayer.setMediaSource(hlsSource, effectiveResumeMs)
        exoPlayer.prepare()
        exoPlayer.playWhenReady = autoPlay
    }

    private fun prefetchNext(track: Track) {
        artworkUrlFor(track)?.let { artUrl ->
            if (artworkCache.get(artUrl) == null) {
                scope.launch(Dispatchers.IO) { fetchArtworkBytes(artUrl) }
            }
        }
        if (visionosHlsSession.get()) return
        if (prefetchedSlot?.first == track.id && prefetchedSlot?.second?.isUsable() == true) return

        prefetchJob?.cancel()
        prefetchJob = scope.launch {
            try {
                Log.d(TAG, "Prefetch iniciando para ${track.id} (HEAD_BLOCKS=${StreamBuffer.HEAD_BLOCKS})")
                val visitorData = ytmApi.visitorData()
                val info = visionOs.audioStream(track.id, visitorData, opus = true)
                val buf = StreamBuffer(
                    totalBytes = info.size,
                    durationMs = info.durationMs,
                    opus = info.opus,
                    initialUrl = info.url,
                    userAgent = info.userAgent,
                    headOnly = true,
                    refreshUrl = {
                        visionOs.audioStream(track.id, ytmApi.visitorData(forceFresh = true), opus = info.opus).url
                    },
                    onRefused403 = {
                        visionosHlsSession.set(true)
                        Log.w(TAG, "Prefetch visionOS 403; activando HLS 234 para la sesión")
                    },
                )
                prefetchedSlot?.second?.cancel()
                prefetchedSlot = track.id to buf
                buf.start()
                PlaybackStateBus._state.update { it.copy(prefetchedTrackId = track.id) }
            } catch (e: Exception) {
                Log.w(TAG, "Prefetch falló para ${track.id}: ${e.message}")
            }
        }
    }

    private fun updateWifiLock(acquire: Boolean) {
        try {
            if (acquire) {
                if (cpuWakeLock == null) {
                    val pm = applicationContext.getSystemService(android.os.PowerManager::class.java)
                    cpuWakeLock = pm?.newWakeLock(android.os.PowerManager.PARTIAL_WAKE_LOCK, "SONDA:PlaybackCpuWakeLock")?.apply {
                        setReferenceCounted(false)
                    }
                }
                cpuWakeLock?.acquire(30 * 60 * 1000L)
                if (wifiLock == null) {
                    val wm = applicationContext.getSystemService(android.net.wifi.WifiManager::class.java)
                    @Suppress("DEPRECATION")
                    val mode = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
                        android.net.wifi.WifiManager.WIFI_MODE_FULL_LOW_LATENCY
                    } else {
                        android.net.wifi.WifiManager.WIFI_MODE_FULL_HIGH_PERF
                    }
                    wifiLock = wm?.createWifiLock(mode, "SONDA:PlaybackWifiLock")?.apply {
                        setReferenceCounted(false)
                    }
                }
                if (wifiLock?.isHeld == false) wifiLock?.acquire()
            } else {
                if (wifiLock?.isHeld == true) wifiLock?.release()
                if (cpuWakeLock?.isHeld == true) cpuWakeLock?.release()
            }
        } catch (e: Exception) {
            Log.w(TAG, "Wake/WifiLock error: ${e.message}")
        }
    }

    private fun suppressionName(reason: Int): String = when (reason) {
        Player.PLAYBACK_SUPPRESSION_REASON_NONE -> "NONE"
        Player.PLAYBACK_SUPPRESSION_REASON_TRANSIENT_AUDIO_FOCUS_LOSS -> "TRANSIENT_AUDIO_FOCUS_LOSS"
        Player.PLAYBACK_SUPPRESSION_REASON_UNSUITABLE_AUDIO_OUTPUT -> "UNSUITABLE_AUDIO_OUTPUT"
        else -> "REASON_$reason"
    }

    private fun diagContext(): String {
        val cm = applicationContext.getSystemService(android.net.ConnectivityManager::class.java)
        val caps = cm?.getNetworkCapabilities(cm.activeNetwork)
        val net = when {
            caps == null -> "SinRed"
            caps.hasTransport(android.net.NetworkCapabilities.TRANSPORT_WIFI) -> "WiFi"
            caps.hasTransport(android.net.NetworkCapabilities.TRANSPORT_CELLULAR) -> "Móvil"
            else -> "OtraRed"
        }
        val pm = applicationContext.getSystemService(android.os.PowerManager::class.java)
        val screenOn = pm?.isInteractive ?: true
        val am = applicationContext.getSystemService(android.app.ActivityManager::class.java)
        val fg = am?.runningAppProcesses?.any {
            it.processName == packageName &&
                it.importance == android.app.ActivityManager.RunningAppProcessInfo.IMPORTANCE_FOREGROUND
        } ?: false
        return "net=$net screenOn=$screenOn fg=$fg"
    }

    private fun logPlaybackDiag(event: String) {
        val trackId = PlaybackStateBus._state.value.currentTrack?.id ?: "-"
        val pos = if (hasPreparedMedia) exoPlayer.currentPosition.coerceAtLeast(0L) else 0L
        val buf = if (hasPreparedMedia) exoPlayer.bufferedPosition.coerceAtLeast(0L) else 0L
        val stats = currentBuffer?.statsSnapshot()
        val bufInfo = if (stats != null) "dl=${stats.first}B(head=${stats.second},rest=${stats.third})" else "dl=local/hls"
        com.ytmrs.android.diag.SondaLogBuffer.i(TAG, "$event track=$trackId pos=${pos}ms buf=${buf}ms $bufInfo ${diagContext()}")
    }

    private fun isUrlExpiredOrNetworkError(error: PlaybackException): Boolean {
        return error.errorCode == PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS ||
            error.errorCode == PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED ||
            error.errorCode == PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT ||
            error.errorCode == PlaybackException.ERROR_CODE_TIMEOUT ||
            error.errorCode == PlaybackException.ERROR_CODE_IO_READ_POSITION_OUT_OF_RANGE ||
            error.errorCode == PlaybackException.ERROR_CODE_IO_UNSPECIFIED
    }

    private fun buildSavedState(overridePositionMs: Long? = null): SavedPlaybackState? {
        if (playbackQueue.tracks.isEmpty()) return null
        val pos = overridePositionMs
            ?: if (hasPreparedMedia) exoPlayer.currentPosition.coerceAtLeast(0L) else PlaybackStateBus._state.value.positionMs
        return SavedPlaybackState(
            queue = playbackQueue.tracks,
            index = playbackQueue.index,
            positionMs = pos,
            shuffled = playbackQueue.shuffled,
            repeatMode = playbackQueue.repeat,
        )
    }

    private fun persistStateAsync(overridePositionMs: Long? = null) {
        val snap = buildSavedState(overridePositionMs) ?: return
        scope.launch(Dispatchers.IO + NonCancellable) {
            stateStore.save(snap)
        }
    }

    private fun persistStateSync() {
        val snap = buildSavedState() ?: return
        runBlocking(Dispatchers.IO) {
            stateStore.save(snap)
        }
    }
}
