package com.ytmrs.android.cast

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.fragment.app.FragmentActivity
import androidx.mediarouter.app.MediaRouteChooserDialogFragment
import androidx.mediarouter.app.MediaRouteControllerDialogFragment
import androidx.mediarouter.media.MediaRouteSelector
import com.google.android.gms.cast.CastMediaControlIntent
import com.google.android.gms.cast.MediaInfo
import com.google.android.gms.cast.MediaLoadRequestData
import com.google.android.gms.cast.MediaMetadata
import com.google.android.gms.cast.MediaSeekOptions
import com.google.android.gms.cast.framework.CastContext
import com.google.android.gms.cast.framework.CastSession
import com.google.android.gms.cast.framework.SessionManagerListener
import com.google.android.gms.common.images.WebImage
import com.ytmrs.android.downloads.DownloadManager
import com.ytmrs.android.model.Thumb
import com.ytmrs.android.model.Track
import com.ytmrs.android.network.VisionOsClient
import com.ytmrs.android.network.YtmApi
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

data class CastUiState(
    val isAvailable: Boolean = false,
    val isConnected: Boolean = false,
    val isConnecting: Boolean = false,
    val deviceName: String? = null,
)

/**
 * Gestiona Google Cast (Default Media Receiver gratuito) para transmitir audio y metadatos
 * desde el reproductor de SONDA a cualquier Chromecast / Android TV / Google TV de la red.
 */
class SondaCastManager private constructor(private val appContext: Context) {

    companion object {
        private const val TAG = "YTM"

        @Volatile
        private var instance: SondaCastManager? = null

        fun getInstance(context: Context): SondaCastManager {
            return instance ?: synchronized(this) {
                instance ?: SondaCastManager(context.applicationContext).also { instance = it }
            }
        }
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val proxyServer = SondaCastProxyServer(appContext)
    private val ytmApi = YtmApi()
    private val visionOs = VisionOsClient()

    private val _state = MutableStateFlow(CastUiState())
    val state: StateFlow<CastUiState> = _state.asStateFlow()

    private var castContext: CastContext? = null
    private var currentSession: CastSession? = null
    private var pendingTrackOnConnect: Pair<Track, Long>? = null
    private var onSessionStartedCallback: (() -> Unit)? = null

    private val sessionListener = object : SessionManagerListener<CastSession> {
        override fun onSessionStarting(session: CastSession) {
            _state.update { it.copy(isConnecting = true) }
        }

        override fun onSessionStarted(session: CastSession, sessionId: String) {
            currentSession = session
            _state.update {
                it.copy(
                    isConnected = true,
                    isConnecting = false,
                    deviceName = session.castDevice?.friendlyName,
                )
            }
            onSessionStartedCallback?.invoke()
            pendingTrackOnConnect?.let { (track, posMs) ->
                pendingTrackOnConnect = null
                castTrack(track, posMs)
            }
        }

        override fun onSessionStartFailed(session: CastSession, error: Int) {
            currentSession = null
            _state.update { it.copy(isConnected = false, isConnecting = false, deviceName = null) }
        }

        override fun onSessionEnding(session: CastSession) = Unit

        override fun onSessionEnded(session: CastSession, error: Int) {
            currentSession = null
            proxyServer.stop()
            _state.update { it.copy(isConnected = false, isConnecting = false, deviceName = null) }
        }

        override fun onSessionResuming(session: CastSession, sessionId: String) {
            _state.update { it.copy(isConnecting = true) }
        }

        override fun onSessionResumed(session: CastSession, wasSuspended: Boolean) {
            currentSession = session
            _state.update {
                it.copy(
                    isConnected = true,
                    isConnecting = false,
                    deviceName = session.castDevice?.friendlyName,
                )
            }
        }

        override fun onSessionResumeFailed(session: CastSession, error: Int) {
            currentSession = null
            _state.update { it.copy(isConnected = false, isConnecting = false, deviceName = null) }
        }

        override fun onSessionSuspended(session: CastSession, reason: Int) = Unit
    }

    fun init(onSessionStarted: (() -> Unit)? = null) {
        if (onSessionStarted != null) {
            onSessionStartedCallback = onSessionStarted
        }
        if (castContext != null) return
        runCatching {
            val ctx = CastContext.getSharedInstance(appContext)
            castContext = ctx
            ctx.sessionManager.addSessionManagerListener(sessionListener, CastSession::class.java)
            val existing = ctx.sessionManager.currentCastSession
            currentSession = existing
            _state.update {
                it.copy(
                    isAvailable = true,
                    isConnected = existing?.isConnected == true,
                    deviceName = existing?.castDevice?.friendlyName,
                )
            }
        }.onFailure { err ->
            Log.w(TAG, "Google Cast no disponible en este dispositivo: ${err.message}")
            _state.update { it.copy(isAvailable = false) }
        }
    }

    /**
     * Abre el selector nativo de dispositivos Cast (Chromecast / Android TV / Google TV).
     * Si ya está conectado, abre el controlador de sesión (volumen y desconectar).
     */
    fun openDevicePicker(
        activity: FragmentActivity,
        currentTrack: Track?,
        currentPositionMs: Long,
    ) {
        init()
        if (currentTrack != null) {
            pendingTrackOnConnect = currentTrack to currentPositionMs
        }
        val fm = activity.supportFragmentManager
        if (currentSession?.isConnected == true) {
            if (fm.findFragmentByTag("sonda_cast_controller") == null) {
                MediaRouteControllerDialogFragment().show(fm, "sonda_cast_controller")
            }
            return
        }
        val selector = MediaRouteSelector.Builder()
            .addControlCategory(
                CastMediaControlIntent.categoryForCast(
                    CastMediaControlIntent.DEFAULT_MEDIA_RECEIVER_APPLICATION_ID,
                ),
            )
            .build()
        if (fm.findFragmentByTag("sonda_cast_chooser") == null) {
            MediaRouteChooserDialogFragment().apply {
                routeSelector = selector
            }.show(fm, "sonda_cast_chooser")
        }
    }

    fun castTrack(track: Track, positionMs: Long = 0L) {
        val session = currentSession ?: return
        if (!session.isConnected) return
        val remoteClient = session.remoteMediaClient ?: return

        scope.launch {
            try {
                val proxyUrl = withContext(Dispatchers.IO) {
                    val localUri = DownloadManager.getInstance(appContext).localAudioUri(track.id)
                    val token = "${track.id}_${UUID.randomUUID().toString().take(8)}"
                    if (localUri != null) {
                        proxyServer.registerStream(
                            SondaCastProxyServer.StreamTarget(
                                token = token,
                                localUri = localUri,
                                remoteUrl = null,
                                userAgent = "SONDA-Cast",
                                mimeType = "audio/mp4",
                                totalBytes = -1L,
                            ),
                        )
                    } else {
                        val visitorData = ytmApi.visitorData()
                        val stream = visionOs.audioStream(track.id, visitorData, opus = false)
                        proxyServer.registerStream(
                            SondaCastProxyServer.StreamTarget(
                                token = token,
                                localUri = null,
                                remoteUrl = stream.url,
                                userAgent = stream.userAgent,
                                mimeType = if (stream.opus) "audio/webm" else "audio/mp4",
                                totalBytes = stream.size,
                            ),
                        )
                    }
                } ?: return@launch

                val metadata = MediaMetadata(MediaMetadata.MEDIA_TYPE_MUSIC_TRACK).apply {
                    putString(MediaMetadata.KEY_TITLE, track.title)
                    putString(MediaMetadata.KEY_ARTIST, track.artistLine())
                    track.album?.name?.let { putString(MediaMetadata.KEY_ALBUM_TITLE, it) }
                    Thumb.pick(track.thumbs, 300)?.let { url ->
                        addImage(WebImage(Uri.parse(Thumb.sized(url, 600))))
                    }
                }

                val mediaInfo = MediaInfo.Builder(proxyUrl)
                    .setStreamType(MediaInfo.STREAM_TYPE_BUFFERED)
                    .setContentType("audio/mp4")
                    .setMetadata(metadata)
                    .build()

                val loadRequest = MediaLoadRequestData.Builder()
                    .setMediaInfo(mediaInfo)
                    .setAutoplay(true)
                    .setCurrentTime(positionMs.coerceAtLeast(0L))
                    .build()

                remoteClient.load(loadRequest)
                Log.i(TAG, "Cast: enviando '${track.title}' a ${session.castDevice?.friendlyName}")
            } catch (e: Exception) {
                Log.e(TAG, "Error transmitiendo pista ${track.id}: ${e.message}", e)
            }
        }
    }

    fun togglePlayPause() {
        val rc = currentSession?.remoteMediaClient ?: return
        if (rc.isPlaying) rc.pause() else rc.play()
    }

    fun seekTo(positionMs: Long) {
        val rc = currentSession?.remoteMediaClient ?: return
        rc.seek(MediaSeekOptions.Builder().setPosition(positionMs.coerceAtLeast(0L)).build())
    }
}
