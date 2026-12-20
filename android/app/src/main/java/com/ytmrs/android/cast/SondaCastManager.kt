package com.ytmrs.android.cast

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.mediarouter.media.MediaRouteSelector
import androidx.mediarouter.media.MediaRouter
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

data class CastDeviceItem(
    val id: String,
    val name: String,
    val description: String?,
    val isSelected: Boolean,
)

data class CastUiState(
    val isAvailable: Boolean = false,
    val isConnected: Boolean = false,
    val isConnecting: Boolean = false,
    val isScanning: Boolean = false,
    val deviceName: String? = null,
    val devices: List<CastDeviceItem> = emptyList(),
)

/**
 * Gestiona Google Cast (Default Media Receiver gratuito) y descubrimiento activo
 * vía MediaRouter para transmitir desde el menú de SONDA a cualquier TV / Chromecast.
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
    private var mediaRouter: MediaRouter? = null
    private var currentSession: CastSession? = null
    private var pendingTrackOnConnect: Pair<Track, Long>? = null
    private var onSessionStartedCallback: (() -> Unit)? = null
    private var callbackRegistered = false

    private val routeSelector: MediaRouteSelector by lazy {
        MediaRouteSelector.Builder()
            .addControlCategory(
                CastMediaControlIntent.categoryForCast(
                    CastMediaControlIntent.DEFAULT_MEDIA_RECEIVER_APPLICATION_ID,
                ),
            )
            .build()
    }

    private val routerCallback = object : MediaRouter.Callback() {
        override fun onRouteAdded(router: MediaRouter, route: MediaRouter.RouteInfo) = refreshRoutes()
        override fun onRouteRemoved(router: MediaRouter, route: MediaRouter.RouteInfo) = refreshRoutes()
        override fun onRouteChanged(router: MediaRouter, route: MediaRouter.RouteInfo) = refreshRoutes()
        override fun onRouteSelected(router: MediaRouter, route: MediaRouter.RouteInfo, reason: Int) = refreshRoutes()
        override fun onRouteUnselected(router: MediaRouter, route: MediaRouter.RouteInfo, reason: Int) = refreshRoutes()
    }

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
            refreshRoutes()
            onSessionStartedCallback?.invoke()
            pendingTrackOnConnect?.let { (track, posMs) ->
                pendingTrackOnConnect = null
                castTrack(track, posMs)
            }
        }

        override fun onSessionStartFailed(session: CastSession, error: Int) {
            currentSession = null
            _state.update { it.copy(isConnected = false, isConnecting = false, deviceName = null) }
            refreshRoutes()
        }

        override fun onSessionEnding(session: CastSession) = Unit

        override fun onSessionEnded(session: CastSession, error: Int) {
            currentSession = null
            proxyServer.stop()
            _state.update { it.copy(isConnected = false, isConnecting = false, deviceName = null) }
            refreshRoutes()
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
            refreshRoutes()
        }

        override fun onSessionResumeFailed(session: CastSession, error: Int) {
            currentSession = null
            _state.update { it.copy(isConnected = false, isConnecting = false, deviceName = null) }
            refreshRoutes()
        }

        override fun onSessionSuspended(session: CastSession, reason: Int) = Unit
    }

    fun init(onSessionStarted: (() -> Unit)? = null) {
        if (onSessionStarted != null) {
            onSessionStartedCallback = onSessionStarted
        }
        if (mediaRouter == null) {
            mediaRouter = MediaRouter.getInstance(appContext)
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
            Log.w(TAG, "Google Cast no disponible: ${err.message}")
            _state.update { it.copy(isAvailable = false) }
        }
        refreshRoutes()
    }

    fun startDiscovery() {
        init()
        val router = mediaRouter ?: return
        if (!callbackRegistered) {
            router.addCallback(
                routeSelector,
                routerCallback,
                MediaRouter.CALLBACK_FLAG_PERFORM_ACTIVE_SCAN or MediaRouter.CALLBACK_FLAG_REQUEST_DISCOVERY,
            )
            callbackRegistered = true
        }
        _state.update { it.copy(isScanning = true) }
        refreshRoutes()
    }

    fun stopDiscovery() {
        val router = mediaRouter ?: return
        if (callbackRegistered) {
            router.removeCallback(routerCallback)
            callbackRegistered = false
        }
        _state.update { it.copy(isScanning = false) }
    }

    private fun refreshRoutes() {
        val router = mediaRouter ?: return
        val matching = router.routes
            .filter { route ->
                !route.isDefault &&
                    route.isEnabled &&
                    route.matchesSelector(routeSelector)
            }
            .map { route ->
                CastDeviceItem(
                    id = route.id,
                    name = route.name,
                    description = route.description?.takeIf { it.isNotBlank() },
                    isSelected = route.isSelected,
                )
            }
        _state.update { it.copy(devices = matching) }
    }

    fun selectDevice(routeId: String, track: Track?, positionMs: Long) {
        init()
        if (track != null) {
            pendingTrackOnConnect = track to positionMs
        }
        val router = mediaRouter ?: return
        val target = router.routes.firstOrNull { it.id == routeId } ?: return
        _state.update { it.copy(isConnecting = true) }
        router.selectRoute(target)
    }

    fun disconnect() {
        runCatching {
            castContext?.sessionManager?.endCurrentSession(true)
        }
        runCatching {
            mediaRouter?.unselect(MediaRouter.UNSELECT_REASON_STOPPED)
        }
        currentSession = null
        proxyServer.stop()
        _state.update { it.copy(isConnected = false, isConnecting = false, deviceName = null) }
        refreshRoutes()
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
