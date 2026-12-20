package com.ytmrs.android.ui

import android.content.Intent
import android.content.res.Configuration
import android.os.SystemClock
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.ytmrs.android.model.SongRating
import com.ytmrs.android.model.Thumb
import com.ytmrs.android.model.Track
import com.ytmrs.android.playback.PlayerUiState
import com.ytmrs.android.playback.RepeatMode
import com.ytmrs.android.theme.Lucide
import com.ytmrs.android.theme.LucideIcon
import com.ytmrs.android.theme.PlayPauseVectorIcon
import com.ytmrs.android.theme.ShareVectorIcon
import com.ytmrs.android.theme.StringsEs
import com.ytmrs.android.theme.YtmColors
import com.ytmrs.android.theme.YtmFonts
import com.ytmrs.android.theme.YtmRadii
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

enum class NowPlayingTab {
    ART,
    UP_NEXT,
    LYRICS,
}

internal data class PortraitPlayerMetrics(
    val artSizeDp: Float,
    val fullBleedSquare: Boolean,
    val metadataOverlapDp: Float,
    val headerTopPadDp: Float,
    val titleToLyricsGapDp: Float,
    val lyricsToSeekGapDp: Float,
    val seekToControlsGapDp: Float,
    val controlsToDockGapDp: Float,
    val bottomCushionDp: Float,
    val playButtonSizeDp: Float,
)

/**
 * Calcula una distribución vertical equilibrada para cualquier altura y proporción de pantalla
 * manteniendo siempre una carátula 1:1 sin deformación y elevando el bloque de metadatos
 * y controles para evitar espacios vacíos en la parte superior e inferior.
 */
internal fun computePortraitPlayerMetrics(
    maxWidthDp: Float,
    maxHeightDp: Float,
): PortraitPlayerMetrics {
    val w = maxWidthDp.coerceAtLeast(240f)
    val h = maxHeightDp.coerceAtLeast(380f)
    val isTabletLike = w >= 540f || w > h * 0.56f
    val minDeckHeight = if (h < 600f) 278f else 296f
    val canFitFullWidthSquare = !isTabletLike && (h - w) >= (minDeckHeight - 20f)

    val artSizeDp: Float
    val metadataOverlapDp: Float
    val headerReserveDp: Float
    if (canFitFullWidthSquare) {
        artSizeDp = w
        metadataOverlapDp = 22f
        headerReserveDp = 0f
    } else if (isTabletLike) {
        headerReserveDp = 48f
        artSizeDp = minOf(w * 0.68f, h * 0.44f, (h - minDeckHeight - headerReserveDp).coerceAtLeast(156f))
        metadataOverlapDp = 0f
    } else {
        headerReserveDp = 46f
        artSizeDp = minOf(w - 36f, (h - minDeckHeight - headerReserveDp - 14f).coerceAtLeast(136f))
        metadataOverlapDp = 0f
    }

    val usedBase = headerReserveDp + artSizeDp - metadataOverlapDp + 276f
    val slack = (h - usedBase).coerceAtLeast(28f)
    val compact = h < 620f

    val titleToLyricsGapDp = (slack * 0.085f).coerceIn(if (compact) 6f else 8f, 15f)
    val lyricsToSeekGapDp = (slack * 0.12f).coerceIn(if (compact) 8f else 12f, 20f)
    val seekToControlsGapDp = (slack * 0.24f).coerceIn(if (compact) 10f else 14f, 38f)
    val controlsToDockGapDp = (slack * 0.24f).coerceIn(if (compact) 10f else 14f, 38f)
    val bottomCushionDp = (slack * 0.12f).coerceIn(8f, 18f)

    return PortraitPlayerMetrics(
        artSizeDp = artSizeDp,
        fullBleedSquare = canFitFullWidthSquare,
        metadataOverlapDp = metadataOverlapDp,
        headerTopPadDp = if (compact) 2f else 6f,
        titleToLyricsGapDp = titleToLyricsGapDp,
        lyricsToSeekGapDp = lyricsToSeekGapDp,
        seekToControlsGapDp = seekToControlsGapDp,
        controlsToDockGapDp = controlsToDockGapDp,
        bottomCushionDp = bottomCushionDp,
        playButtonSizeDp = if (compact) 68f else 76f,
    )
}

@Composable
private fun rememberSyncedLyricClock(
    trackId: String,
    state: PlayerUiState,
): State<Long> {
    val speed = state.playbackSpeed.coerceIn(0.25f, 3.0f)
    val sampledAtState = remember(trackId) { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    val basePosState = remember(trackId) { mutableLongStateOf(state.positionMs) }
    val framePosState = remember(trackId) { mutableLongStateOf(state.positionMs) }

    LaunchedEffect(trackId, state.positionMs, state.positionSampledAtMs) {
        val nowElapsed = SystemClock.elapsedRealtime()
        val effectiveSampledAt = if (state.positionSampledAtMs > 0L) state.positionSampledAtMs else nowElapsed
        sampledAtState.longValue = effectiveSampledAt
        basePosState.longValue = state.positionMs
        val ageMs = if (state.isPlaying && !state.isBuffering) {
            ((nowElapsed - effectiveSampledAt).coerceIn(0L, 320L) * speed).toLong()
        } else {
            0L
        }
        val livePos = state.positionMs + ageMs
        if (kotlin.math.abs(livePos - framePosState.longValue) > 250L || !state.isPlaying) {
            framePosState.longValue = livePos
        }
    }

    LaunchedEffect(trackId, state.isPlaying, state.isBuffering, speed) {
        if (!state.isPlaying || state.isBuffering) {
            val nowElapsed = SystemClock.elapsedRealtime()
            val ageMs = ((nowElapsed - sampledAtState.longValue).coerceIn(0L, 320L) * speed).toLong()
            framePosState.longValue = basePosState.longValue + if (state.isPlaying) ageMs else 0L
            return@LaunchedEffect
        }
        var lastNanos = -1L
        while (true) {
            withFrameNanos { now ->
                if (lastNanos < 0L) {
                    lastNanos = now
                } else {
                    val dtSec = ((now - lastNanos) / 1_000_000_000.0).toFloat().coerceIn(0f, 0.1f)
                    lastNanos = now
                    val elapsedMs = (SystemClock.elapsedRealtime() - sampledAtState.longValue).coerceIn(0L, 320L)
                    val targetPos = basePosState.longValue.toDouble() + elapsedMs.toDouble() * speed
                    val predicted = framePosState.longValue.toDouble() + dtSec * 1000.0 * speed
                    val err = targetPos - predicted
                    framePosState.longValue = if (kotlin.math.abs(err) > 250.0) {
                        targetPos.toLong()
                    } else {
                        val factor = (dtSec * 6.0f).coerceAtMost(1.0f)
                        (predicted + err * factor).toLong().coerceAtLeast(framePosState.longValue)
                    }
                }
            }
        }
    }

    return framePosState
}

@Composable
private fun NowPlayingTab.localizedLabel(): String = when (this) {
    NowPlayingTab.ART -> androidx.compose.ui.res.stringResource(com.ytmrs.android.R.string.player_tab_art)
    NowPlayingTab.UP_NEXT -> androidx.compose.ui.res.stringResource(com.ytmrs.android.R.string.player_up_next)
    NowPlayingTab.LYRICS -> androidx.compose.ui.res.stringResource(com.ytmrs.android.R.string.settings_lyrics)
}

@Composable
fun NowPlayingScreen(
    state: PlayerUiState,
    lyricsState: LyricsUiState,
    accent: Color,
    lyricsScale: Float = 1.0f,
    lyricsOffsetMs: Int = 0,
    showTranslation: Boolean = true,
    translationScale: Float = 0.85f,
    animatedBg: Boolean = true,
    animatedCovers: Boolean = true,
    bgSpeed: Float = 1.0f,
    bgBrightness: Float = 1.0f,
    flatBg: Boolean = false,
    rating: SongRating? = null,
    initialTab: NowPlayingTab = NowPlayingTab.ART,
    autoplayEnabled: Boolean = true,
    isOfflineAudio: Boolean = false,
    isTrackMenuOpen: Boolean = false,
    settings: AppSettings? = null,
    onUpdateSettings: (((AppSettings) -> AppSettings) -> Unit)? = null,
    onToggleAutoplay: () -> Unit = {},
    onArtistClick: ((String) -> Unit)? = null,
    onClose: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onJumpToQueue: (Int) -> Unit,
    onRemoveFromQueue: (Int) -> Unit,
    onClearQueue: () -> Unit,
    onSelectLyricsSource: (Int) -> Unit,
    onSearchLyrics: (String, String) -> Unit = { _, _ -> },
    onImportLyrics: (String, String, String) -> Unit = { _, _, _ -> },
    onLikeClick: () -> Unit = {},
    onDislikeClick: () -> Unit = {},
    onTrackMenu: ((Track) -> Unit)? = null,
) {
    val track = state.currentTrack ?: return
    var activeTab by remember(initialTab) { mutableStateOf(initialTab) }
    var showAudioConsole by remember { mutableStateOf(false) }
    var showRemainingTime by remember { mutableStateOf(true) }
    val isLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    val coverCtx = androidx.compose.ui.platform.LocalContext.current
    var animatedCoverUrl by remember(track.id) { mutableStateOf<String?>(null) }
    LaunchedEffect(track.id, animatedCovers) {
        animatedCoverUrl = if (animatedCovers) {
            AnimatedCoverResolver.resolveClipUrl(coverCtx, track)
        } else {
            null
        }
    }

    val syncedFramePosMs = rememberSyncedLyricClock(trackId = track.id, state = state)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(YtmColors.Bg),
    ) {
        AnimatedArtworkBackdrop(
            artworkUrl = Thumb.pick(track.thumbs, 200)?.let { Thumb.sized(it, 240) },
            accent = accent,
            animatedBg = animatedBg,
            bgSpeed = bgSpeed,
            bgBrightness = bgBrightness,
            flatBg = flatBg,
        )

        // Degradado ambiental continuo hacia arriba: integra el fondo Kawarp y la carátula con el deck de controles sin franjas vacías
        if (!flatBg && !isLandscape) {
            val deepTint = lerp(YtmColors.Bg, accent, 0.24f)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0.00f to Color.Transparent,
                            0.24f to Color.Transparent,
                            0.42f to deepTint.copy(alpha = 0.24f),
                            0.58f to deepTint.copy(alpha = 0.56f),
                            0.80f to YtmColors.Bg.copy(alpha = 0.78f),
                            1.00f to YtmColors.Bg.copy(alpha = 0.88f),
                        ),
                    ),
            )
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (isLandscape) {
                        Modifier
                    } else {
                        Modifier.navigationBarsPadding()
                    },
                ),
        ) {
            if (isLandscape) {
                LandscapeNowPlayingBody(
                    track = track,
                    animatedCoverUrl = animatedCoverUrl,
                    state = state,
                    lyricsState = lyricsState,
                    syncedFramePosMs = syncedFramePosMs,
                    accent = accent,
                    lyricsScale = lyricsScale,
                    lyricsOffsetMs = lyricsOffsetMs,
                    showTranslation = showTranslation,
                    translationScale = translationScale,
                    rating = rating,
                    activeTab = activeTab,
                    onSelectTab = { activeTab = it },
                    onClose = onClose,
                    onPlayPause = onPlayPause,
                    onNext = onNext,
                    onPrevious = onPrevious,
                    onSeekTo = onSeekTo,
                    onToggleShuffle = onToggleShuffle,
                    onCycleRepeat = onCycleRepeat,
                    onJumpToQueue = onJumpToQueue,
                    onRemoveFromQueue = onRemoveFromQueue,
                    onClearQueue = onClearQueue,
                    onSelectLyricsSource = onSelectLyricsSource,
                    onLikeClick = onLikeClick,
                    onDislikeClick = onDislikeClick,
                    onTrackMenu = onTrackMenu,
                )
            } else {
                val artUrl = remember(track.thumbs) {
                    Thumb.pick(track.thumbs, 500)?.let { Thumb.sized(it, 1080) }
                }
                val seekController = rememberSeekBarController(
                    trackId = track.id,
                    positionMs = state.positionMs,
                    durationMs = state.durationMs,
                    seekConfirmSeq = state.seekConfirmSeq,
                    onSeekTo = onSeekTo,
                )

                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    val portraitMetrics = remember(maxWidth, maxHeight) {
                        computePortraitPlayerMetrics(
                            maxWidthDp = maxWidth.value,
                            maxHeightDp = maxHeight.value,
                        )
                    }
                    val onArtTab = activeTab == NowPlayingTab.ART
                    val seekToControlsGap = if (onArtTab) portraitMetrics.seekToControlsGapDp.dp else 16.dp
                    val controlsToDockGap = if (onArtTab) portraitMetrics.controlsToDockGapDp.dp else 16.dp
                    val bottomCushion = if (onArtTab) portraitMetrics.bottomCushionDp.dp else 12.dp
                    val playSize = if (onArtTab) portraitMetrics.playButtonSizeDp.dp else 72.dp

                    Column(modifier = Modifier.fillMaxSize()) {
                        // Cabecera compacta solo en LYRICS / QUEUE (en ART es inmersiva arriba)
                        if (activeTab != NowPlayingTab.ART) {
                            VoxCompactHeader(
                                track = track,
                                artUrl = artUrl,
                                rating = rating,
                                accent = accent,
                                canOpenAudioConsole = settings != null && onUpdateSettings != null,
                                isAudioConsoleOpen = showAudioConsole,
                                isTrackMenuOpen = isTrackMenuOpen,
                                onBackToArt = { activeTab = NowPlayingTab.ART },
                                onOpenAudioConsole = { showAudioConsole = true },
                                onLikeClick = onLikeClick,
                                onTrackMenu = onTrackMenu?.let { cb -> { cb(track) } },
                            )
                        }

                        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                            when (activeTab) {
                                NowPlayingTab.ART -> VoxArtworkStage(
                                    track = track,
                                    artUrl = artUrl,
                                    animatedCoverUrl = animatedCoverUrl,
                                    isTabVisible = activeTab == NowPlayingTab.ART,
                                    metrics = portraitMetrics,
                                    state = state,
                                    lyricsState = lyricsState,
                                    syncedFramePosMs = syncedFramePosMs,
                                    lyricsOffsetMs = lyricsOffsetMs,
                                    accent = accent,
                                    rating = rating,
                                    canOpenAudioConsole = settings != null && onUpdateSettings != null,
                                    isAudioConsoleOpen = showAudioConsole,
                                    isTrackMenuOpen = isTrackMenuOpen,
                                    onClose = onClose,
                                    onNext = onNext,
                                    onPrevious = onPrevious,
                                    onArtistClick = onArtistClick,
                                    onOpenAudioConsole = { showAudioConsole = true },
                                    onLikeClick = onLikeClick,
                                    onTrackMenu = onTrackMenu?.let { cb -> { cb(track) } },
                                    onOpenLyrics = { activeTab = NowPlayingTab.LYRICS },
                                )

                                NowPlayingTab.UP_NEXT -> QueueBody(
                                    state = state,
                                    accent = accent,
                                    onJumpTo = onJumpToQueue,
                                    onRemoveAt = onRemoveFromQueue,
                                    onClearQueue = onClearQueue,
                                    onTrackMenu = onTrackMenu,
                                )

                                NowPlayingTab.LYRICS -> {
                                    val ctx = androidx.compose.ui.platform.LocalContext.current
                                    val localSourceLabel = androidx.compose.ui.res.stringResource(com.ytmrs.android.R.string.lyrics_local_source)
                                    var showLyricsSearchDialog by remember { mutableStateOf(false) }
                                    var lyricsQuery by remember(track.id) { mutableStateOf("${track.title} ${track.artistLine()}".trim()) }
                                    val lrcPicker = androidx.activity.compose.rememberLauncherForActivityResult(
                                        contract = androidx.activity.result.contract.ActivityResultContracts.OpenDocument(),
                                    ) { uri ->
                                        if (uri != null) {
                                            val text = runCatching {
                                                ctx.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                                            }.getOrNull()
                                            if (!text.isNullOrBlank()) {
                                                onImportLyrics(track.id, text, localSourceLabel)
                                            }
                                        }
                                    }
                                    if (showLyricsSearchDialog) {
                                        androidx.compose.material3.AlertDialog(
                                            onDismissRequest = { showLyricsSearchDialog = false },
                                            containerColor = YtmColors.Menu,
                                            title = {
                                                Text(
                                                    text = androidx.compose.ui.res.stringResource(com.ytmrs.android.R.string.lyrics_search_manual),
                                                    fontFamily = YtmFonts.Inter,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = YtmColors.Text,
                                                )
                                            },
                                            text = {
                                                androidx.compose.material3.OutlinedTextField(
                                                    value = lyricsQuery,
                                                    onValueChange = { lyricsQuery = it },
                                                    singleLine = true,
                                                    placeholder = {
                                                        Text(
                                                            text = androidx.compose.ui.res.stringResource(com.ytmrs.android.R.string.lyrics_search_query_hint),
                                                            color = YtmColors.TextDim,
                                                        )
                                                    },
                                                    modifier = Modifier.fillMaxWidth(),
                                                )
                                            },
                                            confirmButton = {
                                                androidx.compose.material3.TextButton(
                                                    onClick = {
                                                        showLyricsSearchDialog = false
                                                        onSearchLyrics(track.id, lyricsQuery)
                                                    },
                                                ) {
                                                    Text(
                                                        text = androidx.compose.ui.res.stringResource(com.ytmrs.android.R.string.lyrics_search_manual),
                                                        color = accent,
                                                    )
                                                }
                                            },
                                            dismissButton = {
                                                androidx.compose.material3.TextButton(onClick = { showLyricsSearchDialog = false }) {
                                                    Text(
                                                        text = androidx.compose.ui.res.stringResource(com.ytmrs.android.R.string.action_cancel),
                                                        color = YtmColors.TextDim,
                                                    )
                                                }
                                            },
                                        )
                                    }
                                    LyricsBody(
                                        lyricsState = lyricsState,
                                        syncedFramePosMs = syncedFramePosMs,
                                        accent = accent,
                                        lyricsScale = lyricsScale,
                                        lyricsOffsetMs = lyricsOffsetMs,
                                        showTranslation = showTranslation,
                                        translationScale = translationScale,
                                        onSelectSource = onSelectLyricsSource,
                                        onSeekTo = onSeekTo,
                                        onOpenSearch = { showLyricsSearchDialog = true },
                                        onImportLrc = { lrcPicker.launch(arrayOf("*/*")) },
                                    )
                                }
                            }
                        }

                        // Sección inferior compartida: Progreso + 3 Controles + Dock contextual (SIN VOLUMEN ni etiqueta de calidad)
                        VoxPlayerControlsDock(
                            track = track,
                            state = state,
                            seekController = seekController,
                            accent = accent,
                            activeTab = activeTab,
                            autoplayEnabled = autoplayEnabled,
                            showRemainingTime = showRemainingTime,
                            seekToControlsGap = seekToControlsGap,
                            controlsToDockGap = controlsToDockGap,
                            bottomCushion = bottomCushion,
                            playButtonSize = playSize,
                            onToggleRemainingTime = { showRemainingTime = !showRemainingTime },
                            onPlayPause = onPlayPause,
                            onNext = onNext,
                            onPrevious = onPrevious,
                            onSeekTo = onSeekTo,
                            onToggleShuffle = onToggleShuffle,
                            onCycleRepeat = onCycleRepeat,
                            onToggleAutoplay = onToggleAutoplay,
                            onSelectTab = { activeTab = it },
                        )
                    }
                }
            }
        }

        if (showAudioConsole && settings != null && onUpdateSettings != null) {
            AnimatedAudioConsoleSheet(
                settings = settings,
                accent = accent,
                onUpdateSettings = onUpdateSettings,
                onDismiss = { showAudioConsole = false },
            )
        }
    }
}

private val AudioConsoleEnterEasing = CubicBezierEasing(0.22f, 1.0f, 0.36f, 1.0f)
private val AudioConsoleExitEasing = CubicBezierEasing(0.4f, 0.0f, 1.0f, 1.0f)

@Composable
private fun AnimatedAudioConsoleSheet(
    settings: AppSettings,
    accent: Color,
    onUpdateSettings: ((AppSettings) -> AppSettings) -> Unit,
    onDismiss: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val initialFallbackPx = with(density) { 540.dp.toPx() }
    var sheetHeightPx by remember { mutableFloatStateOf(initialFallbackPx) }
    val openProgress = remember { Animatable(0f) }
    val dragOffsetPx = remember { Animatable(0f) }
    var closing by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        openProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 270, easing = AudioConsoleEnterEasing),
        )
    }

    fun requestClose(velocityPxPerSec: Float = 0f) {
        if (closing) return
        closing = true
        scope.launch {
            if (velocityPxPerSec > 300f && sheetHeightPx > 1f) {
                launch {
                    openProgress.animateTo(
                        targetValue = 0f,
                        animationSpec = tween(durationMillis = 175, easing = AudioConsoleExitEasing),
                    )
                }
                dragOffsetPx.animateTo(
                    targetValue = sheetHeightPx,
                    initialVelocity = velocityPxPerSec,
                    animationSpec = spring(dampingRatio = 1.0f, stiffness = 520f),
                )
            } else {
                openProgress.animateTo(
                    targetValue = 0f,
                    animationSpec = tween(durationMillis = 205, easing = AudioConsoleExitEasing),
                )
            }
            onDismiss()
        }
    }

    BackHandler(enabled = !closing) {
        requestClose()
    }

    val dragFraction = (dragOffsetPx.value / sheetHeightPx.coerceAtLeast(1f)).coerceIn(0f, 1f)
    val effectiveVisibility = (openProgress.value * (1f - dragFraction * 0.85f)).coerceIn(0f, 1f)
    val sheetTranslationY = (1f - openProgress.value) * sheetHeightPx + dragOffsetPx.value
    val sheetScale = 0.965f + 0.035f * openProgress.value

    Box(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.66f * effectiveVisibility))
                .pointerInput(closing) {
                    detectTapGestures { if (!closing) requestClose() }
                },
        )

        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .onSizeChanged { sheetHeightPx = it.height.toFloat().coerceAtLeast(1f) }
                .offset { IntOffset(0, (sheetTranslationY + dragOffsetPx.value * 0f).roundToInt()) }
                .graphicsLayer {
                    scaleX = sheetScale
                    scaleY = sheetScale
                    transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 1f)
                }
                .clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
                .background(GlassNavDefaults.GlassSurfaceColor.copy(alpha = 0.975f))
                .border(
                    width = 0.75.dp,
                    color = Color.White.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
                )
                .draggable(
                    orientation = Orientation.Vertical,
                    enabled = !closing,
                    state = rememberDraggableState { delta ->
                        scope.launch {
                            val next = (dragOffsetPx.value + delta).coerceAtLeast(0f)
                            dragOffsetPx.snapTo(next)
                        }
                    },
                    onDragStopped = { velocity ->
                        if (dragOffsetPx.value > sheetHeightPx * 0.28f || velocity > 1100f) {
                            requestClose(velocity)
                        } else {
                            scope.launch {
                                dragOffsetPx.animateTo(
                                    targetValue = 0f,
                                    initialVelocity = velocity,
                                    animationSpec = spring(dampingRatio = 0.85f, stiffness = 500f),
                                )
                            }
                        }
                    },
                )
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 10.dp),
        ) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .padding(bottom = 10.dp)
                    .width(36.dp)
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(Color.White.copy(alpha = 0.28f))
                    .clickable(enabled = !closing) { requestClose() },
            )
            Text(
                text = androidx.compose.ui.res.stringResource(com.ytmrs.android.R.string.player_audio_console),
                fontFamily = YtmFonts.Inter,
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp,
                color = YtmColors.Text,
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp),
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 520.dp)
                    .verticalScroll(rememberScrollState()),
            ) {
                EqualizerSettingsContent(
                    settings = settings,
                    accent = accent,
                    onUpdateSettings = onUpdateSettings,
                )
                Spacer(Modifier.height(12.dp))
            }
        }
    }
}

@Composable
internal fun NowPlayingTabSelector(
    activeTab: NowPlayingTab,
    onSelectTab: (NowPlayingTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val cappedDensity = Density(density.density, fontScale = density.fontScale.coerceAtMost(1.15f))
    CompositionLocalProvider(LocalDensity provides cappedDensity) {
        BoxWithConstraints(modifier = modifier) {
            val tabHPad = if (maxWidth < 260.dp) 8.dp else 11.dp
            Row(
                modifier = Modifier
                    .height(36.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(Color.White.copy(alpha = 0.08f))
                    .horizontalScroll(rememberScrollState())
                    .padding(2.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                NowPlayingTab.entries.forEach { tab ->
                    val selected = tab == activeTab
                    Box(
                        modifier = Modifier
                            .height(32.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(if (selected) YtmColors.Text else Color.Transparent)
                            .clickable { onSelectTab(tab) }
                            .padding(horizontal = tabHPad),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = tab.localizedLabel(),
                            fontFamily = YtmFonts.Inter,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.sp,
                            color = if (selected) YtmColors.OnText else YtmColors.TextDim,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                            style = androidx.compose.ui.text.TextStyle(
                                platformStyle = androidx.compose.ui.text.PlatformTextStyle(includeFontPadding = false),
                                lineHeightStyle = androidx.compose.ui.text.style.LineHeightStyle(
                                    alignment = androidx.compose.ui.text.style.LineHeightStyle.Alignment.Center,
                                    trim = androidx.compose.ui.text.style.LineHeightStyle.Trim.Both,
                                ),
                            ),
                        )
                    }
                }
            }
        }
    }
}

private fun isPlaceholderLyricText(text: String?): Boolean {
    val t = text?.trim().orEmpty()
    return t.isEmpty() ||
        t.equals("null", ignoreCase = true) ||
        t.equals("nulo", ignoreCase = true) ||
        t.equals("undefined", ignoreCase = true)
}

private fun formatMsLocal(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val m = totalSec / 60L
    val s = totalSec % 60L
    return "$m:${s.toString().padStart(2, '0')}"
}

@Composable
private fun LandscapeNowPlayingBody(
    track: Track,
    animatedCoverUrl: String?,
    state: PlayerUiState,
    lyricsState: LyricsUiState,
    syncedFramePosMs: State<Long>,
    accent: Color,
    lyricsScale: Float,
    lyricsOffsetMs: Int,
    showTranslation: Boolean,
    translationScale: Float,
    rating: SongRating?,
    activeTab: NowPlayingTab,
    onSelectTab: (NowPlayingTab) -> Unit,
    onClose: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onJumpToQueue: (Int) -> Unit,
    onRemoveFromQueue: (Int) -> Unit,
    onClearQueue: () -> Unit,
    onSelectLyricsSource: (Int) -> Unit,
    onLikeClick: () -> Unit,
    onDislikeClick: () -> Unit,
    onTrackMenu: ((Track) -> Unit)?,
) {
    val artUrl = remember(track.thumbs) {
        Thumb.pick(track.thumbs, 500)?.let { Thumb.sized(it, 1080) }
    }
    val letterboxed4x3 = remember(track.thumbs, artUrl) {
        Thumb.isLetterboxed4x3(track.thumbs, artUrl)
    }
    val seekController = rememberSeekBarController(
        trackId = track.id,
        positionMs = state.positionMs,
        durationMs = state.durationMs,
        seekConfirmSeq = state.seekConfirmSeq,
        onSeekTo = onSeekTo,
    )
    val duration = state.durationMs.coerceAtLeast(1L)
    val rightTab = if (activeTab == NowPlayingTab.UP_NEXT) NowPlayingTab.UP_NEXT else NowPlayingTab.LYRICS

    val sources = lyricsState.result?.sources.orEmpty()
    var showLandscapeMenu by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color.Black.copy(alpha = 0.18f),
                        Color.Black.copy(alpha = 0.50f),
                    ),
                ),
            )
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(start = 28.dp, end = 28.dp, top = 8.dp, bottom = 16.dp),
    ) {
        // Barra superior compartida y compacta con margen seguro respecto a la cámara
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(36.dp)
                .padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onClose),
                contentAlignment = Alignment.Center,
            ) {
                LucideIcon(glyph = Lucide.CHEVRON_DOWN, size = 20.sp, tint = Color.White)
            }
            Box {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .clickable(enabled = onTrackMenu != null || (rightTab == NowPlayingTab.LYRICS && sources.isNotEmpty())) {
                            if (rightTab == NowPlayingTab.LYRICS && sources.isNotEmpty()) {
                                showLandscapeMenu = true
                            } else {
                                onTrackMenu?.invoke(track)
                            }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    LucideIcon(glyph = Lucide.ELLIPSIS_VERTICAL, size = 19.sp, tint = Color.White)
                }
                DropdownMenu(
                    expanded = showLandscapeMenu,
                    onDismissRequest = { showLandscapeMenu = false },
                    containerColor = YtmColors.Menu,
                ) {
                    sources.forEachIndexed { idx, src ->
                        val selected = idx == lyricsState.selectedSourceIndex
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = if (selected) {
                                        androidx.compose.ui.res.stringResource(com.ytmrs.android.R.string.player_lyrics_source_selected, src.providerName)
                                    } else {
                                        androidx.compose.ui.res.stringResource(com.ytmrs.android.R.string.player_lyrics_source_item, src.providerName)
                                    },
                                    fontFamily = YtmFonts.Inter,
                                    fontSize = 13.5.sp,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                    color = if (selected) accent else Color.White,
                                )
                            },
                            onClick = {
                                showLandscapeMenu = false
                                onSelectLyricsSource(idx)
                            },
                        )
                    }
                    if (onTrackMenu != null) {
                        HorizontalDivider(color = Color.White.copy(alpha = 0.12f))
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = androidx.compose.ui.res.stringResource(com.ytmrs.android.R.string.player_song_options),
                                    fontFamily = YtmFonts.Inter,
                                    fontSize = 13.5.sp,
                                    color = Color.White,
                                )
                            },
                            onClick = {
                                showLandscapeMenu = false
                                onTrackMenu.invoke(track)
                            },
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(4.dp))

        Row(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(24.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Panel izquierdo (45%): carátula cuadrada sin recorte, título y artista
            Column(
                modifier = Modifier
                    .weight(0.45f)
                    .fillMaxHeight(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .aspectRatio(1f, matchHeightConstraintsFirst = true)
                            .swipeTrackGesture(
                                trackKey = track.id,
                                canNext = state.canSwipeNext(),
                                canPrevious = state.canSwipePrevious(),
                                distanceThreshold = 72.dp,
                                rotationDivisor = 48.dp,
                                translationFactor = 0.55f,
                                onNext = onNext,
                                onPrevious = onPrevious,
                            )
                            .shadow(20.dp, RoundedCornerShape(YtmRadii.Cover), clip = false)
                            .clip(RoundedCornerShape(YtmRadii.Cover))
                            .background(YtmColors.Surface),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (artUrl != null) {
                            AsyncImage(
                                model = artUrl,
                                contentDescription = track.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .then(
                                        if (letterboxed4x3) {
                                            Modifier.graphicsLayer {
                                                scaleX = 1.334f
                                                scaleY = 1.334f
                                            }
                                        } else {
                                            Modifier
                                        },
                                    ),
                            )
                        } else {
                            LucideIcon(glyph = Lucide.MUSIC, size = 40.sp, tint = YtmColors.TextFaint)
                        }
                        if (animatedCoverUrl != null) {
                            AnimatedCoverVideo(
                                clipUrl = animatedCoverUrl,
                                isVisible = true,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                    }
                }

                Spacer(Modifier.height(8.dp))
                Text(
                    text = track.title,
                    fontFamily = YtmFonts.Inter,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                )
                val artist = track.artistLine()
                if (artist.isNotBlank()) {
                    Text(
                        text = artist,
                        fontFamily = YtmFonts.Inter,
                        fontSize = 13.sp,
                        color = Color.White.copy(alpha = 0.80f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                    )
                }
                Spacer(Modifier.height(2.dp))
            }

            // Panel derecho (55%): letras o cola alineadas arriba con la carátula
            Box(
                modifier = Modifier
                    .weight(0.55f)
                    .fillMaxHeight(),
            ) {
                if (rightTab == NowPlayingTab.UP_NEXT) {
                    QueueBody(
                        state = state,
                        accent = accent,
                        onJumpTo = onJumpToQueue,
                        onRemoveAt = onRemoveFromQueue,
                        onClearQueue = onClearQueue,
                        onTrackMenu = onTrackMenu,
                    )
                } else {
                    LyricsBody(
                        lyricsState = lyricsState,
                        syncedFramePosMs = syncedFramePosMs,
                        accent = accent,
                        lyricsScale = lyricsScale * 1.04f,
                        lyricsOffsetMs = lyricsOffsetMs,
                        showTranslation = showTranslation,
                        translationScale = translationScale,
                        onSelectSource = onSelectLyricsSource,
                        onSeekTo = onSeekTo,
                        isLandscape = true,
                    )
                }
            }
        }

        Spacer(Modifier.height(4.dp))

        // Franja inferior compacta con margen seguro horizontal
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp),
        ) {
            YtmSeekBar(
                fraction = seekController.displayFraction,
                accent = accent,
                onSeekFraction = seekController.onDragFraction,
                onSeekFinished = seekController.onDragFinished,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = formatMsLocal(seekController.displayPositionMs),
                    fontFamily = YtmFonts.Inter,
                    fontSize = 11.5.sp,
                    color = Color.White.copy(alpha = 0.85f),
                )
                Text(
                    text = formatMsLocal(duration),
                    fontFamily = YtmFonts.Inter,
                    fontSize = 11.5.sp,
                    color = Color.White.copy(alpha = 0.85f),
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(46.dp),
            ) {
                // Izquierda: Me gusta / No me gusta
                Row(
                    modifier = Modifier.align(Alignment.CenterStart),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .clickable(onClick = onLikeClick),
                        contentAlignment = Alignment.Center,
                    ) {
                        LucideIcon(
                            glyph = Lucide.HEART,
                            size = 20.sp,
                            tint = if (rating == SongRating.LIKE) accent else Color.White.copy(alpha = 0.85f),
                            filled = rating == SongRating.LIKE,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .clickable(onClick = onDislikeClick),
                        contentAlignment = Alignment.Center,
                    ) {
                        LucideIcon(
                            glyph = Lucide.THUMBS_DOWN,
                            size = 20.sp,
                            tint = if (rating == SongRating.DISLIKE) accent else Color.White.copy(alpha = 0.85f),
                            filled = rating == SongRating.DISLIKE,
                        )
                    }
                }

                // Centro: 5 controles principales compactos
                Row(
                    modifier = Modifier.align(Alignment.Center),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val isEpisode = state.currentTrack?.isEpisode == true
                    if (isEpisode) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(CircleShape)
                                .clickable {
                                    onSeekTo((state.positionMs - 15_000L).coerceAtLeast(0L))
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "-15s",
                                fontFamily = YtmFonts.Inter,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 12.sp,
                                color = Color.White,
                            )
                        }
                    } else {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(CircleShape)
                                .clickable(onClick = onToggleShuffle),
                            contentAlignment = Alignment.Center,
                        ) {
                            LucideIcon(
                                glyph = Lucide.SHUFFLE,
                                size = 20.sp,
                                tint = if (state.shuffled) accent else Color.White.copy(alpha = 0.85f),
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .clickable(onClick = onPrevious),
                        contentAlignment = Alignment.Center,
                    ) {
                        LucideIcon(glyph = Lucide.SKIP_BACK, size = 20.sp, tint = Color.White)
                    }
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .clickable(onClick = onPlayPause),
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(CircleShape)
                                .background(Color.White),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (state.isBuffering) {
                                CircularProgressIndicator(
                                    color = YtmColors.OnText,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(20.dp),
                                )
                            } else {
                                PlayPauseVectorIcon(
                                    isPlaying = state.isPlaying,
                                    size = 20.dp,
                                    tint = YtmColors.OnText,
                                )
                            }
                        }
                    }
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .clickable(onClick = onNext),
                        contentAlignment = Alignment.Center,
                    ) {
                        LucideIcon(glyph = Lucide.SKIP_FORWARD, size = 20.sp, tint = Color.White)
                    }
                    if (isEpisode) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(CircleShape)
                                .clickable {
                                    val target = if (state.durationMs > 0L) {
                                        (state.positionMs + 30_000L).coerceAtMost(state.durationMs)
                                    } else {
                                        state.positionMs + 30_000L
                                    }
                                    onSeekTo(target)
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "+30s",
                                fontFamily = YtmFonts.Inter,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 12.sp,
                                color = Color.White,
                            )
                        }
                    } else {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(CircleShape)
                                .clickable(onClick = onCycleRepeat),
                            contentAlignment = Alignment.Center,
                        ) {
                            val repeatColor = if (state.repeatMode == RepeatMode.OFF) Color.White.copy(alpha = 0.85f) else accent
                            LucideIcon(
                                glyph = if (state.repeatMode == RepeatMode.ONE) Lucide.REPEAT_1 else Lucide.REPEAT,
                                size = 17.sp,
                                tint = repeatColor,
                            )
                        }
                    }
                }

                // Derecha: Letras / Cola
                Row(
                    modifier = Modifier.align(Alignment.CenterEnd),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .clickable { onSelectTab(NowPlayingTab.LYRICS) },
                        contentAlignment = Alignment.Center,
                    ) {
                        LucideIcon(
                            glyph = Lucide.MIC_VOCAL,
                            size = 17.sp,
                            tint = if (rightTab == NowPlayingTab.LYRICS) accent else Color.White.copy(alpha = 0.85f),
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .clickable { onSelectTab(NowPlayingTab.UP_NEXT) },
                        contentAlignment = Alignment.Center,
                    ) {
                        LucideIcon(
                            glyph = Lucide.LIST_MUSIC,
                            size = 17.sp,
                            tint = if (rightTab == NowPlayingTab.UP_NEXT) accent else Color.White.copy(alpha = 0.85f),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun VoxQuickActionCircle(
    glyph: String,
    tint: Color,
    filled: Boolean = false,
    enabled: Boolean = true,
    active: Boolean = false,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.88f else 1f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 540f),
    )
    val bgAlpha by animateFloatAsState(
        targetValue = when {
            !enabled -> 0.06f
            active -> 0.28f
            pressed -> 0.22f
            else -> 0.14f
        },
        animationSpec = tween(durationMillis = 160, easing = FastOutSlowInEasing),
    )
    val borderColor by animateColorAsState(
        targetValue = Color.White.copy(alpha = if (active || pressed) 0.28f else 0.12f),
        animationSpec = tween(durationMillis = 160, easing = FastOutSlowInEasing),
    )

    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .clickable(
                interactionSource = interaction,
                indication = null,
                enabled = enabled,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                }
                .clip(CircleShape)
                .background(Color.White.copy(alpha = bgAlpha))
                .border(0.75.dp, borderColor, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            LucideIcon(
                glyph = glyph,
                size = 18.sp,
                tint = tint,
                filled = filled,
            )
        }
    }
}

@Composable
private fun VoxCompactHeader(
    track: Track,
    artUrl: String?,
    rating: SongRating?,
    accent: Color,
    canOpenAudioConsole: Boolean,
    isAudioConsoleOpen: Boolean,
    isTrackMenuOpen: Boolean,
    onBackToArt: () -> Unit,
    onOpenAudioConsole: () -> Unit,
    onLikeClick: () -> Unit,
    onTrackMenu: (() -> Unit)?,
) {
    val liked = rating == SongRating.LIKE
    val letterboxed4x3 = remember(track.thumbs, artUrl) {
        Thumb.isLetterboxed4x3(track.thumbs, artUrl)
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
            .padding(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .padding(bottom = 8.dp)
                .width(36.dp)
                .height(4.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(Color.White.copy(alpha = 0.34f))
                .clickable(onClick = onBackToArt),
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(onClick = onBackToArt)
                    .padding(end = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(YtmColors.Surface),
                    contentAlignment = Alignment.Center,
                ) {
                    if (artUrl != null) {
                        AsyncImage(
                            model = artUrl,
                            contentDescription = track.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxSize()
                                .then(
                                    if (letterboxed4x3) {
                                        Modifier.graphicsLayer {
                                            scaleX = 1.334f
                                            scaleY = 1.334f
                                        }
                                    } else {
                                        Modifier
                                    },
                                ),
                        )
                    } else {
                        LucideIcon(glyph = Lucide.MUSIC, size = 18.sp, tint = YtmColors.TextFaint)
                    }
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = track.title,
                        fontFamily = YtmFonts.Inter,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.5.sp,
                        color = YtmColors.Text,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    val artist = track.artistLine()
                    if (artist.isNotBlank()) {
                        Text(
                            text = artist,
                            fontFamily = YtmFonts.Inter,
                            fontSize = 13.sp,
                            color = YtmColors.TextDim,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
            if (canOpenAudioConsole) {
                VoxQuickActionCircle(
                    glyph = Lucide.EQUALIZER,
                    tint = if (isAudioConsoleOpen) accent else YtmColors.Text,
                    active = isAudioConsoleOpen,
                    onClick = onOpenAudioConsole,
                )
            }
            VoxQuickActionCircle(
                glyph = Lucide.HEART,
                tint = if (liked) accent else YtmColors.Text,
                filled = liked,
                onClick = onLikeClick,
            )
            if (onTrackMenu != null) {
                VoxQuickActionCircle(
                    glyph = Lucide.ELLIPSIS_VERTICAL,
                    tint = YtmColors.Text,
                    active = isTrackMenuOpen,
                    onClick = onTrackMenu,
                )
            }
        }
    }
}

@Composable
private fun VoxArtworkStage(
    track: Track,
    artUrl: String?,
    animatedCoverUrl: String?,
    isTabVisible: Boolean,
    metrics: PortraitPlayerMetrics,
    state: PlayerUiState,
    lyricsState: LyricsUiState,
    syncedFramePosMs: State<Long>,
    lyricsOffsetMs: Int,
    accent: Color,
    rating: SongRating?,
    canOpenAudioConsole: Boolean,
    isAudioConsoleOpen: Boolean,
    isTrackMenuOpen: Boolean,
    onClose: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onArtistClick: ((String) -> Unit)?,
    onOpenAudioConsole: () -> Unit,
    onLikeClick: () -> Unit,
    onTrackMenu: (() -> Unit)?,
    onOpenLyrics: () -> Unit,
) {
    val sources = lyricsState.result?.sources.orEmpty()
    val currentSource = sources.getOrNull(lyricsState.selectedSourceIndex) ?: sources.firstOrNull()
    val letterboxed4x3 = remember(track.thumbs, artUrl) {
        Thumb.isLetterboxed4x3(track.thumbs, artUrl)
    }
    val liked = rating == SongRating.LIKE
    val primaryArtistId = track.artists.firstOrNull { !it.id.isNullOrBlank() }?.id
    val sourceOrigin = track.album?.name?.takeIf { it.isNotBlank() }
        ?: androidx.compose.ui.res.stringResource(com.ytmrs.android.R.string.app_name)

    @Composable
    fun BoxScope.ArtVisualContent(fillWidth: Boolean) {
        if (artUrl != null) {
            AsyncImage(
                model = artUrl,
                contentDescription = track.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .then(
                        if (letterboxed4x3) {
                            Modifier.graphicsLayer {
                                scaleX = 1.334f
                                scaleY = 1.334f
                            }
                        } else {
                            Modifier
                        },
                    ),
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(YtmColors.Surface),
                contentAlignment = Alignment.Center,
            ) {
                LucideIcon(glyph = Lucide.MUSIC, size = 56.sp, tint = YtmColors.TextFaint)
            }
        }
        if (animatedCoverUrl != null) {
            AnimatedCoverVideo(
                clipUrl = animatedCoverUrl,
                isVisible = isTabVisible,
                modifier = Modifier.fillMaxSize(),
            )
        }
        if (fillWidth) {
            // Degradado sutil superior para garantizar legibilidad de la barra de estado y "Sonando desde..."
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(92.dp)
                    .align(Alignment.TopCenter)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.Black.copy(alpha = 0.40f),
                                Color.Transparent,
                            ),
                        ),
                    ),
            )
        }
    }

    @Composable
    fun TopFloatingBar(overArtwork: Boolean) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
                .padding(horizontal = 12.dp, vertical = metrics.headerTopPadDp.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(if (overArtwork) Color.Black.copy(alpha = 0.24f) else Color.White.copy(alpha = 0.10f))
                    .clickable(onClick = onClose)
                    .align(Alignment.CenterStart),
                contentAlignment = Alignment.Center,
            ) {
                LucideIcon(glyph = Lucide.CHEVRON_DOWN, size = 22.sp, tint = Color.White)
            }

            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(horizontal = 52.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    modifier = Modifier
                        .width(36.dp)
                        .height(4.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(Color.White.copy(alpha = 0.50f))
                        .clickable(onClick = onClose),
                )
            }
        }
    }

    @Composable
    fun MetadataAndInlineLyricsBlock() {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = track.title,
                        fontFamily = YtmFonts.Inter,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 23.sp,
                        lineHeight = 27.sp,
                        color = YtmColors.Text,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    val artistLine = track.artistLine()
                    if (artistLine.isNotBlank()) {
                        Spacer(Modifier.height(3.dp))
                        Text(
                            text = artistLine,
                            fontFamily = YtmFonts.Inter,
                            fontWeight = FontWeight.Medium,
                            fontSize = 15.5.sp,
                            color = YtmColors.TextDim,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = if (primaryArtistId != null && onArtistClick != null) {
                                Modifier.clickable { onArtistClick(primaryArtistId) }
                            } else {
                                Modifier
                            },
                        )
                    }
                }
                Spacer(Modifier.width(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (canOpenAudioConsole) {
                        VoxQuickActionCircle(
                            glyph = Lucide.EQUALIZER,
                            tint = if (isAudioConsoleOpen) accent else YtmColors.Text,
                            active = isAudioConsoleOpen,
                            onClick = onOpenAudioConsole,
                        )
                    }
                    VoxQuickActionCircle(
                        glyph = Lucide.HEART,
                        tint = if (liked) accent else YtmColors.Text,
                        filled = liked,
                        onClick = onLikeClick,
                    )
                    if (onTrackMenu != null) {
                        VoxQuickActionCircle(
                            glyph = Lucide.ELLIPSIS_VERTICAL,
                            tint = YtmColors.Text,
                            active = isTrackMenuOpen,
                            onClick = onTrackMenu,
                        )
                    }
                }
            }

            Spacer(Modifier.height(metrics.titleToLyricsGapDp.dp))

            VoxInlineLyricsSection(
                currentSource = currentSource,
                isLoading = lyricsState.isLoading,
                syncedFramePosMs = syncedFramePosMs,
                lyricsOffsetMs = lyricsOffsetMs,
                accent = accent,
                onOpenLyrics = onOpenLyrics,
            )
        }
    }

    if (metrics.fullBleedSquare) {
        Box(modifier = Modifier.fillMaxSize()) {
            // Carátula encuadrada estilo Voxtrona (sin deformar, con fundido limpio detrás del título)
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .height((metrics.artSizeDp * 1.18f).dp)
                    .swipeTrackGesture(
                        trackKey = track.id,
                        canNext = state.canSwipeNext(),
                        canPrevious = state.canSwipePrevious(),
                        distanceThreshold = 80.dp,
                        rotationDivisor = 48.dp,
                        translationFactor = 0.55f,
                        onNext = onNext,
                        onPrevious = onPrevious,
                    ),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                        .drawWithContent {
                            drawContent()
                            drawRect(
                                brush = Brush.verticalGradient(
                                    0.00f to Color.Black,
                                    0.50f to Color.Black,
                                    0.66f to Color.Black.copy(alpha = 0.78f),
                                    0.80f to Color.Black.copy(alpha = 0.42f),
                                    0.91f to Color.Black.copy(alpha = 0.14f),
                                    1.00f to Color.Transparent,
                                ),
                                blendMode = BlendMode.DstIn,
                            )
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    ArtVisualContent(fillWidth = true)
                }
                TopFloatingBar(overArtwork = true)
            }

            // Bloque desplazado hacia abajo (estilo Voxtrona) justo encima de la barra de progreso
            Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .padding(bottom = metrics.lyricsToSeekGapDp.dp),
            ) {
                MetadataAndInlineLyricsBlock()
            }
        }
    } else {
        // Modo compacto / 16:9 / tablet: barra segura superior + carátula 1:1 centrada con bordes redondeados + metadatos
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            TopFloatingBar(overArtwork = false)

            Box(
                modifier = Modifier
                    .size(metrics.artSizeDp.dp)
                    .swipeTrackGesture(
                        trackKey = track.id,
                        canNext = state.canSwipeNext(),
                        canPrevious = state.canSwipePrevious(),
                        distanceThreshold = 80.dp,
                        rotationDivisor = 48.dp,
                        translationFactor = 0.55f,
                        onNext = onNext,
                        onPrevious = onPrevious,
                    )
                    .shadow(16.dp, RoundedCornerShape(18.dp), clip = false)
                    .clip(RoundedCornerShape(18.dp))
                    .background(YtmColors.Surface),
                contentAlignment = Alignment.Center,
            ) {
                ArtVisualContent(fillWidth = false)
            }

            Box(modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp)) {
                MetadataAndInlineLyricsBlock()
            }
        }
    }
}

private val InlineLyricSlideEasing = CubicBezierEasing(0.22f, 1.0f, 0.36f, 1.0f)

@Composable
private fun VoxInlineLyricsSection(
    currentSource: com.ytmrs.android.model.LyricsSource?,
    isLoading: Boolean,
    syncedFramePosMs: State<Long>,
    lyricsOffsetMs: Int,
    accent: Color,
    onOpenLyrics: () -> Unit,
) {
    val synced = currentSource != null && currentSource.synced && currentSource.lines.isNotEmpty()
    val hasWordParts = remember(currentSource) {
        currentSource?.lines?.any { !it.instrumental && it.parts.isNotEmpty() } == true
    }
    // Compensación calibrada a AudioTrack HAL/ExoPlayer (equivalente neto a SONDA PC karaoke.rs)
    val baseLookaheadMs = if (hasWordParts) 105L else 70L
    val totalOffsetMs = baseLookaheadMs + lyricsOffsetMs.toLong()
    val clockMs = syncedFramePosMs.value + totalOffsetMs

    val activeIdx = if (synced) {
        currentSource!!.lines.indexOfLast { it.startMs <= clockMs }
    } else {
        -1
    }
    val activeLine = if (synced && activeIdx >= 0) currentSource!!.lines.getOrNull(activeIdx) else null
    val nextStartMs = if (synced && activeIdx >= 0) {
        currentSource!!.lines.getOrNull(activeIdx + 1)?.startMs
            ?: ((activeLine?.startMs ?: 0L) + (activeLine?.durMs?.coerceAtLeast(1_000L) ?: 1_000L))
    } else {
        0L
    }

    val idleLabel = androidx.compose.ui.res.stringResource(com.ytmrs.android.R.string.player_lyric_preview_idle)
    val loadingLabel = androidx.compose.ui.res.stringResource(com.ytmrs.android.R.string.player_loading_lyrics)
    val instrumentalLabel = androidx.compose.ui.res.stringResource(com.ytmrs.android.R.string.player_instrumental)

    val isInstrumentalSegment = activeLine != null && (activeLine.instrumental && activeLine.text.isBlank())
    val displayKey = when {
        synced && activeIdx >= 0 -> "line_${activeIdx}_${activeLine?.startMs ?: 0L}"
        isLoading -> "loading"
        else -> "idle"
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 46.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onOpenLyrics)
            .padding(vertical = 4.dp, horizontal = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (isInstrumentalSegment) {
            val dur = activeLine.durMs.coerceAtLeast(500L)
            Box(
                modifier = Modifier.size(18.dp),
                contentAlignment = Alignment.Center,
            ) {
                LucideIcon(
                    glyph = Lucide.MUSIC,
                    size = 15.sp,
                    tint = YtmColors.Text.copy(alpha = 0.28f),
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                        .drawWithContent {
                            drawContent()
                            val progress = (((syncedFramePosMs.value + totalOffsetMs) - activeLine.startMs).toFloat() / dur.toFloat())
                                .coerceIn(0f, 1f)
                            val fillTop = size.height * (1f - progress)
                            drawRect(
                                brush = Brush.verticalGradient(
                                    0f to Color.Transparent,
                                    0.12f to Color.Black,
                                    1f to Color.Black,
                                    startY = (fillTop - 6f).coerceAtLeast(0f),
                                    endY = size.height.coerceAtLeast(1f),
                                ),
                                topLeft = Offset(0f, fillTop),
                                size = Size(size.width, (size.height - fillTop).coerceAtLeast(0f)),
                                blendMode = BlendMode.DstIn,
                            )
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    LucideIcon(
                        glyph = Lucide.MUSIC,
                        size = 15.sp,
                        tint = accent,
                    )
                }
            }
        } else {
            LucideIcon(
                glyph = Lucide.MUSIC,
                size = 15.sp,
                tint = if (synced && activeLine != null) accent.copy(alpha = 0.92f) else YtmColors.TextDim,
            )
        }

        Spacer(Modifier.width(9.dp))

        Box(
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 38.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            when {
                displayKey.startsWith("line_") && activeLine != null && !isPlaceholderLyricText(activeLine.text) -> {
                    InlineKaraokeSweepText(
                        line = activeLine,
                        nextStartMs = nextStartMs,
                        clockMsProvider = { syncedFramePosMs.value + totalOffsetMs },
                        accent = accent,
                    )
                }
                isInstrumentalSegment -> {
                    Text(
                        text = instrumentalLabel,
                        fontFamily = YtmFonts.Inter,
                        fontWeight = FontWeight.Medium,
                        fontSize = 14.sp,
                        color = YtmColors.Text.copy(alpha = 0.65f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                displayKey == "loading" -> {
                    Text(
                        text = loadingLabel,
                        fontFamily = YtmFonts.Inter,
                        fontWeight = FontWeight.Medium,
                        fontSize = 14.sp,
                        color = YtmColors.TextDim,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                else -> {
                        Text(
                            text = idleLabel,
                            fontFamily = YtmFonts.Inter,
                            fontWeight = FontWeight.Medium,
                            fontSize = 14.sp,
                            color = YtmColors.Text.copy(alpha = 0.78f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                }
            }
        }

        Spacer(Modifier.width(6.dp))
        LucideIcon(
            glyph = Lucide.CHEVRON_RIGHT,
            size = 15.sp,
            tint = YtmColors.TextDim,
        )
    }
}

@Composable
private fun InlineKaraokeSweepText(
    line: com.ytmrs.android.model.LyricLine,
    nextStartMs: Long,
    clockMsProvider: () -> Long,
    accent: Color,
) {
    var textLayout by remember(line.text) { mutableStateOf<TextLayoutResult?>(null) }
    val softEdgePx = with(LocalDensity.current) { 14.dp.toPx() }
    val style = remember {
        TextStyle(
            fontFamily = YtmFonts.Inter,
            fontWeight = FontWeight.SemiBold,
            fontSize = 14.5.sp,
            lineHeight = 19.sp,
        )
    }

    Box(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = line.text,
            style = style.copy(color = YtmColors.Text.copy(alpha = 0.36f)),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = line.text,
            style = style.copy(
                color = YtmColors.Text,
                shadow = Shadow(
                    color = accent.copy(alpha = 0.38f),
                    offset = Offset.Zero,
                    blurRadius = 11f,
                ),
            ),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            onTextLayout = { textLayout = it },
            modifier = Modifier
                .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                .drawWithContent {
                    drawContent()
                    val layout = textLayout ?: return@drawWithContent
                    val progress = computeLineProgress(line, nextStartMs, clockMsProvider())
                    val lineCount = layout.lineCount
                    if (lineCount <= 0) return@drawWithContent

                    val widths = FloatArray(lineCount) { i ->
                        (layout.getLineRight(i) - layout.getLineLeft(i)).coerceAtLeast(1f)
                    }
                    val totalWidth = widths.sum().coerceAtLeast(1f)
                    val litWidthTotal = totalWidth * progress
                    var accWidth = 0f

                    for (i in 0 until lineCount) {
                        val top = layout.getLineTop(i)
                        val bottom = layout.getLineBottom(i)
                        val left = layout.getLineLeft(i)
                        val right = layout.getLineRight(i)
                        val w = widths[i]

                        val localLit = (litWidthTotal - accWidth).coerceIn(0f, w)
                        accWidth += w

                        val rowStartX = left
                        val rowEndX = (right + softEdgePx).coerceAtMost(size.width)
                        val fadeEnd = (rowStartX + localLit + softEdgePx * 0.5f).coerceAtLeast(rowStartX + 1f)
                        val fadeStart = (fadeEnd - softEdgePx).coerceAtLeast(rowStartX)

                        val brush = when {
                            localLit <= 0f -> Brush.horizontalGradient(
                                0f to Color.Transparent,
                                1f to Color.Transparent,
                                startX = rowStartX,
                                endX = rowEndX.coerceAtLeast(rowStartX + 2f),
                            )
                            localLit >= w -> Brush.horizontalGradient(
                                0f to Color.Black,
                                1f to Color.Black,
                                startX = rowStartX,
                                endX = rowEndX.coerceAtLeast(rowStartX + 2f),
                            )
                            else -> {
                                val span = (rowEndX - rowStartX).coerceAtLeast(softEdgePx + 2f)
                                val f0 = ((fadeStart - rowStartX) / span).coerceIn(0f, 0.99f)
                                val f1 = ((fadeEnd - rowStartX) / span).coerceIn(f0 + 0.005f, 1f)
                                Brush.horizontalGradient(
                                    0f to Color.Black,
                                    f0 to Color.Black,
                                    f1 to Color.Transparent,
                                    1f to Color.Transparent,
                                    startX = rowStartX,
                                    endX = rowStartX + span,
                                )
                            }
                        }

                        drawRect(
                            brush = brush,
                            topLeft = Offset(0f, top),
                            size = Size(size.width, (bottom - top).coerceAtLeast(1f)),
                            blendMode = BlendMode.DstIn,
                        )
                    }
                },
        )
    }
}

@Composable
private fun VoxPlayerControlsDock(
    track: Track,
    state: PlayerUiState,
    seekController: SeekBarController,
    accent: Color,
    activeTab: NowPlayingTab,
    autoplayEnabled: Boolean,
    showRemainingTime: Boolean,
    seekToControlsGap: androidx.compose.ui.unit.Dp,
    controlsToDockGap: androidx.compose.ui.unit.Dp,
    bottomCushion: androidx.compose.ui.unit.Dp,
    playButtonSize: androidx.compose.ui.unit.Dp,
    onToggleRemainingTime: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onToggleAutoplay: () -> Unit,
    onSelectTab: (NowPlayingTab) -> Unit,
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val duration = state.durationMs.coerceAtLeast(0L)
    val remainingMs = (duration - seekController.displayPositionMs).coerceAtLeast(0L)
    val rightTimeText = if (showRemainingTime && duration > 0L) {
        "-${formatTimeMs(remainingMs)}"
    } else {
        formatTimeMs(duration)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp),
    ) {
        YtmSeekBar(
            fraction = seekController.displayFraction,
            accent = accent,
            onSeekFraction = seekController.onDragFraction,
            onSeekFinished = seekController.onDragFinished,
        )
        Spacer(Modifier.height(2.dp))
        Box(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = formatTimeMs(seekController.displayPositionMs),
                fontFamily = YtmFonts.Inter,
                fontSize = 12.sp,
                color = YtmColors.TextDim,
                modifier = Modifier.align(Alignment.CenterStart),
            )
            Text(
                text = rightTimeText,
                fontFamily = YtmFonts.Inter,
                fontSize = 12.sp,
                color = YtmColors.TextDim,
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .clickable(onClick = onToggleRemainingTime),
            )
        }

        Spacer(Modifier.height(seekToControlsGap))

        // 3 controles principales centrados y robustos (sin slider ni botones de volumen)
        val isEpisode = track.isEpisode
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (isEpisode) {
                Box(
                    modifier = Modifier
                        .size(60.dp)
                        .clip(CircleShape)
                        .clickable { onSeekTo((state.positionMs - 15_000L).coerceAtLeast(0L)) },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "-15s",
                        fontFamily = YtmFonts.Inter,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 15.sp,
                        color = YtmColors.Text,
                    )
                }
            } else {
                Box(
                    modifier = Modifier
                        .size(60.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onPrevious),
                    contentAlignment = Alignment.Center,
                ) {
                    LucideIcon(glyph = Lucide.SKIP_BACK, size = 40.sp, tint = YtmColors.Text)
                }
            }

            Box(
                modifier = Modifier
                    .size(playButtonSize)
                    .clip(CircleShape)
                    .clickable(onClick = onPlayPause),
                contentAlignment = Alignment.Center,
            ) {
                if (state.isBuffering) {
                    CircularProgressIndicator(
                        color = YtmColors.Text,
                        strokeWidth = 3.dp,
                        modifier = Modifier.size(36.dp),
                    )
                } else {
                    PlayPauseVectorIcon(
                        isPlaying = state.isPlaying,
                        size = (playButtonSize.value * 0.71f).dp,
                        tint = YtmColors.Text,
                    )
                }
            }

            if (isEpisode) {
                Box(
                    modifier = Modifier
                        .size(60.dp)
                        .clip(CircleShape)
                        .clickable {
                            val target = if (state.durationMs > 0L) {
                                (state.positionMs + 30_000L).coerceAtMost(state.durationMs)
                            } else {
                                state.positionMs + 30_000L
                            }
                            onSeekTo(target)
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "+30s",
                        fontFamily = YtmFonts.Inter,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 15.sp,
                        color = YtmColors.Text,
                    )
                }
            } else {
                Box(
                    modifier = Modifier
                        .size(60.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onNext),
                    contentAlignment = Alignment.Center,
                ) {
                    LucideIcon(glyph = Lucide.SKIP_FORWARD, size = 40.sp, tint = YtmColors.Text)
                }
            }
        }

        Spacer(Modifier.height(controlsToDockGap))

        // Dock inferior contextual (en QUEUE muestra píldora Shuffle | Repeat | Autoplay; en ART/LYRICS muestra Letras | Compartir | Cola)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = bottomCushion),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (activeTab == NowPlayingTab.UP_NEXT) {
                Row(
                    modifier = Modifier
                        .height(44.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .background(Color.White.copy(alpha = 0.12f))
                        .border(0.75.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(22.dp)),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(width = 58.dp, height = 44.dp)
                            .clickable(onClick = onToggleShuffle),
                        contentAlignment = Alignment.Center,
                    ) {
                        LucideIcon(
                            glyph = Lucide.SHUFFLE,
                            size = 19.sp,
                            tint = if (state.shuffled) accent else YtmColors.Text,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .width(0.75.dp)
                            .height(22.dp)
                            .background(Color.White.copy(alpha = 0.14f)),
                    )
                    Box(
                        modifier = Modifier
                            .size(width = 58.dp, height = 44.dp)
                            .clickable(onClick = onCycleRepeat),
                        contentAlignment = Alignment.Center,
                    ) {
                        val repeatColor = if (state.repeatMode == RepeatMode.OFF) YtmColors.Text else accent
                        LucideIcon(
                            glyph = if (state.repeatMode == RepeatMode.ONE) Lucide.REPEAT_1 else Lucide.REPEAT,
                            size = 19.sp,
                            tint = repeatColor,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .width(0.75.dp)
                            .height(22.dp)
                            .background(Color.White.copy(alpha = 0.14f)),
                    )
                    Box(
                        modifier = Modifier
                            .size(width = 58.dp, height = 44.dp)
                            .clickable(onClick = onToggleAutoplay),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "∞",
                            fontFamily = YtmFonts.Inter,
                            fontWeight = FontWeight.Bold,
                            fontSize = 20.sp,
                            color = if (autoplayEnabled) accent else YtmColors.TextDim,
                        )
                    }
                }
            } else {
                val lyricsActive = activeTab == NowPlayingTab.LYRICS
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .clickable {
                            onSelectTab(if (lyricsActive) NowPlayingTab.ART else NowPlayingTab.LYRICS)
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(if (lyricsActive) Color.White.copy(alpha = 0.22f) else Color.Transparent),
                        contentAlignment = Alignment.Center,
                    ) {
                        LucideIcon(
                            glyph = Lucide.MIC_VOCAL,
                            size = 20.sp,
                            tint = if (lyricsActive) YtmColors.Text else YtmColors.TextDim,
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .width(68.dp)
                        .height(44.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .background(Color.White.copy(alpha = 0.12f))
                        .border(0.75.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(22.dp))
                        .clickable {
                            val shareText = "${track.title} · ${track.artistLine()}\nhttps://music.youtube.com/watch?v=${track.id}"
                            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_SUBJECT, track.title)
                                putExtra(Intent.EXTRA_TEXT, shareText)
                            }
                            runCatching {
                                context.startActivity(
                                    Intent.createChooser(
                                        sendIntent,
                                        com.ytmrs.android.theme.localizedContext(context)
                                            .getString(com.ytmrs.android.R.string.player_share_song),
                                    ),
                                )
                            }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    ShareVectorIcon(size = 19.dp, tint = YtmColors.Text)
                }
            }

            val queueActive = activeTab == NowPlayingTab.UP_NEXT
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .clickable {
                        onSelectTab(if (queueActive) NowPlayingTab.ART else NowPlayingTab.UP_NEXT)
                    },
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(if (queueActive) Color.White.copy(alpha = 0.22f) else Color.Transparent),
                    contentAlignment = Alignment.Center,
                ) {
                    LucideIcon(
                        glyph = Lucide.LIST_MUSIC,
                        size = 20.sp,
                        tint = if (queueActive) YtmColors.Text else YtmColors.TextDim,
                    )
                }
            }
        }
    }
}

@Composable
private fun CastVectorIcon(
    size: androidx.compose.ui.unit.Dp,
    tint: Color,
    filled: Boolean = false,
) {
    Canvas(modifier = Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val stroke = androidx.compose.ui.graphics.drawscope.Stroke(
            width = w * 0.09f,
            cap = androidx.compose.ui.graphics.StrokeCap.Round,
            join = androidx.compose.ui.graphics.StrokeJoin.Round,
        )
        // Marco de pantalla TV (abierto en la esquina inferior izquierda)
        val screenPath = androidx.compose.ui.graphics.Path().apply {
            moveTo(w * 0.08f, h * 0.36f)
            lineTo(w * 0.08f, h * 0.22f)
            quadraticTo(w * 0.08f, h * 0.14f, w * 0.16f, h * 0.14f)
            lineTo(w * 0.84f, h * 0.14f)
            quadraticTo(w * 0.92f, h * 0.14f, w * 0.92f, h * 0.22f)
            lineTo(w * 0.92f, h * 0.78f)
            quadraticTo(w * 0.92f, h * 0.86f, w * 0.84f, h * 0.86f)
            lineTo(w * 0.56f, h * 0.86f)
        }
        drawPath(path = screenPath, color = tint, style = stroke)
        if (filled) {
            drawRoundRect(
                color = tint.copy(alpha = 0.28f),
                topLeft = Offset(w * 0.16f, h * 0.22f),
                size = Size(w * 0.68f, h * 0.56f),
                cornerRadius = CornerRadius(w * 0.04f, w * 0.04f),
            )
        }
        // Ondas de transmisión en esquina inferior izquierda
        drawCircle(color = tint, radius = w * 0.055f, center = Offset(w * 0.14f, h * 0.82f))
        drawArc(
            color = tint,
            startAngle = -90f,
            sweepAngle = 90f,
            useCenter = false,
            topLeft = Offset(w * -0.10f, h * 0.62f),
            size = Size(w * 0.48f, h * 0.48f),
            style = stroke,
        )
        drawArc(
            color = tint,
            startAngle = -90f,
            sweepAngle = 90f,
            useCenter = false,
            topLeft = Offset(w * -0.24f, h * 0.48f),
            size = Size(w * 0.76f, h * 0.76f),
            style = stroke,
        )
    }
}

private fun safeSeekTargetMs(fraction: Float, durationMs: Long): Long =
    com.ytmrs.android.playback.SeekMath.targetFromFraction(fraction, durationMs)

private class SeekBarController(
    val displayPositionMs: Long,
    val displayFraction: Float,
    val onDragFraction: (Float) -> Unit,
    val onDragFinished: () -> Unit,
)

@Composable
private fun rememberSeekBarController(
    trackId: String,
    positionMs: Long,
    durationMs: Long,
    seekConfirmSeq: Long,
    onSeekTo: (Long) -> Unit,
): SeekBarController {
    var dragging by remember(trackId) { mutableStateOf(false) }
    var dragFraction by remember(trackId) { mutableFloatStateOf(0f) }
    var pendingSeekMs by remember(trackId) { mutableStateOf<Long?>(null) }
    var pendingBaselineSeq by remember(trackId) { mutableLongStateOf(0L) }

    val latestDurationMs by rememberUpdatedState(durationMs)
    val latestSeekConfirmSeq by rememberUpdatedState(seekConfirmSeq)
    val latestOnSeekTo by rememberUpdatedState(onSeekTo)

    LaunchedEffect(trackId, seekConfirmSeq, pendingSeekMs) {
        if (pendingSeekMs != null && seekConfirmSeq > pendingBaselineSeq) {
            pendingSeekMs = null
        }
    }

    val dur = durationMs.coerceAtLeast(1L)
    val displayPos = when {
        dragging -> (dragFraction.coerceIn(0f, 1f) * dur.toDouble()).toLong()
        pendingSeekMs != null -> pendingSeekMs!!.coerceIn(0L, dur)
        else -> positionMs.coerceIn(0L, dur)
    }
    val displayFrac = if (dragging) {
        dragFraction.coerceIn(0f, 1f)
    } else {
        (displayPos.toFloat() / dur.toFloat()).coerceIn(0f, 1f)
    }

    return SeekBarController(
        displayPositionMs = displayPos,
        displayFraction = displayFrac,
        onDragFraction = { f ->
            dragging = true
            dragFraction = f.coerceIn(0f, 1f)
        },
        onDragFinished = {
            val targetMs = safeSeekTargetMs(dragFraction, latestDurationMs)
            pendingBaselineSeq = latestSeekConfirmSeq
            pendingSeekMs = targetMs
            dragging = false
            latestOnSeekTo(targetMs)
        },
    )
}

@Composable
private fun YtmSeekBar(
    fraction: Float,
    accent: Color,
    onSeekFraction: (Float) -> Unit,
    onSeekFinished: () -> Unit,
) {
    var widthPx by remember { mutableFloatStateOf(1f) }
    val currentOnSeekFraction by rememberUpdatedState(onSeekFraction)
    val currentOnSeekFinished by rememberUpdatedState(onSeekFinished)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(28.dp)
            .onSizeChanged { widthPx = it.width.toFloat().coerceAtLeast(1f) }
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    val f = (offset.x / widthPx).coerceIn(0f, 1f)
                    currentOnSeekFraction(f)
                    currentOnSeekFinished()
                }
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragStart = { offset ->
                        currentOnSeekFraction((offset.x / widthPx).coerceIn(0f, 1f))
                    },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        currentOnSeekFraction((change.position.x / widthPx).coerceIn(0f, 1f))
                    },
                    onDragEnd = { currentOnSeekFinished() },
                    onDragCancel = { currentOnSeekFinished() },
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(14.dp),
        ) {
            val barH = 4.dp.toPx()
            val y = (size.height - barH) / 2f
            val r = CornerRadius(barH / 2f, barH / 2f)
            drawRoundRect(
                color = Color.White.copy(alpha = 0.18f),
                topLeft = Offset(0f, y),
                size = Size(size.width, barH),
                cornerRadius = r,
            )
            val fillW = (size.width * fraction.coerceIn(0f, 1f))
            if (fillW > 0f) {
                drawRoundRect(
                    color = accent,
                    topLeft = Offset(0f, y),
                    size = Size(fillW, barH),
                    cornerRadius = r,
                )
            }
            drawCircle(
                color = YtmColors.Text,
                radius = 6.dp.toPx(),
                center = Offset(fillW.coerceIn(6.dp.toPx(), (size.width - 6.dp.toPx()).coerceAtLeast(6.dp.toPx())), size.height / 2f),
            )
        }
    }
}

@Composable
private fun QueueBody(
    state: PlayerUiState,
    accent: Color,
    onJumpTo: (Int) -> Unit,
    onRemoveAt: (Int) -> Unit,
    onClearQueue: () -> Unit,
    onTrackMenu: ((Track) -> Unit)? = null,
) {
    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = androidx.compose.ui.res.stringResource(com.ytmrs.android.R.string.player_queue_count, state.queue.size),
                fontFamily = YtmFonts.Inter,
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp,
                color = YtmColors.Text,
            )
            if (state.queue.size > 1) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color.White.copy(alpha = 0.08f))
                        .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(16.dp))
                        .clickable(onClick = onClearQueue)
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                ) {
                    Text(
                        text = StringsEs.CLEAR_QUEUE,
                        fontFamily = YtmFonts.Inter,
                        fontSize = 12.5.sp,
                        color = YtmColors.TextDim,
                    )
                }
            }
        }

        if (state.queue.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    text = StringsEs.EMPTY_QUEUE,
                    fontFamily = YtmFonts.Inter,
                    fontSize = 14.5.sp,
                    color = YtmColors.TextDim,
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                itemsIndexed(state.queue, key = { idx, t -> "${t.id}_$idx" }) { idx, item ->
                    val isCurrent = idx == state.queueIndex
                    val thumbUrl = remember(item.thumbs) {
                        Thumb.pick(item.thumbs, 60)?.let { Thumb.sized(it, 120) }
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(YtmRadii.Thumb))
                            .background(if (isCurrent) Color.White.copy(alpha = 0.10f) else Color.Transparent)
                            .clickable { onJumpTo(idx) }
                            .padding(horizontal = 8.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(YtmRadii.Thumb))
                                .background(YtmColors.Surface),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (thumbUrl != null) {
                                AsyncImage(
                                    model = thumbUrl,
                                    contentDescription = item.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            } else {
                                LucideIcon(glyph = Lucide.MUSIC, size = 16.sp, tint = YtmColors.TextFaint)
                            }
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.title,
                                fontFamily = YtmFonts.Inter,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 14.sp,
                                color = if (isCurrent) accent else YtmColors.Text,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = item.artistLine(),
                                fontFamily = YtmFonts.Inter,
                                fontSize = 12.sp,
                                color = YtmColors.TextDim,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        if (onTrackMenu != null) {
                            TrackMenuButton(onClick = { onTrackMenu(item) })
                        }
                        if (!isCurrent) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .clickable { onRemoveAt(idx) },
                                contentAlignment = Alignment.Center,
                            ) {
                                LucideIcon(glyph = Lucide.X, size = 15.sp, tint = YtmColors.TextFaint)
                            }
                        }
                    }
                }
            }
        }
    }
}

private val LyricsScrollEasing = CubicBezierEasing(0.86f, 0f, 0.2f, 1f)

@Composable
private fun LyricsBody(
    lyricsState: LyricsUiState,
    syncedFramePosMs: State<Long>,
    accent: Color,
    lyricsScale: Float,
    lyricsOffsetMs: Int,
    showTranslation: Boolean,
    translationScale: Float,
    onSelectSource: (Int) -> Unit,
    onSeekTo: (Long) -> Unit,
    onOpenSearch: (() -> Unit)? = null,
    onImportLrc: (() -> Unit)? = null,
    isLandscape: Boolean = false,
) {
    val sources = lyricsState.result?.sources.orEmpty()
    val currentSource = sources.getOrNull(lyricsState.selectedSourceIndex) ?: sources.firstOrNull()
    val framePosMs = syncedFramePosMs.value

    Column(modifier = Modifier.fillMaxSize()) {
        if (!isLandscape) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(accent.copy(alpha = 0.20f)),
                    contentAlignment = Alignment.Center,
                ) {
                    LucideIcon(glyph = Lucide.MUSIC, size = 15.sp, tint = accent)
                }
                if (sources.isNotEmpty()) {
                    Spacer(Modifier.width(10.dp))
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        itemsIndexed(sources) { idx, src ->
                            val selected = idx == lyricsState.selectedSourceIndex
                            val onAccent = if (accent.luminance() > 0.5f) Color.Black else Color.White
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(if (selected) accent else Color.White.copy(alpha = 0.08f))
                                    .clickable { onSelectSource(idx) }
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                            ) {
                                Text(
                                    text = src.providerName,
                                    fontFamily = YtmFonts.Inter,
                                    fontWeight = FontWeight.Medium,
                                    fontSize = 12.sp,
                                    color = if (selected) onAccent else YtmColors.TextDim,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                } else {
                    Spacer(Modifier.weight(1f))
                }
                if (onOpenSearch != null) {
                    Spacer(Modifier.width(6.dp))
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.08f))
                            .clickable(onClick = onOpenSearch),
                        contentAlignment = Alignment.Center,
                    ) {
                        LucideIcon(glyph = Lucide.SEARCH, size = 14.sp, tint = YtmColors.Text)
                    }
                }
                if (onImportLrc != null) {
                    Spacer(Modifier.width(6.dp))
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.08f))
                            .clickable(onClick = onImportLrc),
                        contentAlignment = Alignment.Center,
                    ) {
                        LucideIcon(glyph = Lucide.LIST_MUSIC, size = 14.sp, tint = YtmColors.Text)
                    }
                }
            }
        }

        when {
            lyricsState.isLoading -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator(
                            color = accent,
                            strokeWidth = 2.5.dp,
                            modifier = Modifier.size(28.dp),
                        )
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = StringsEs.LOADING_LYRICS,
                            fontFamily = YtmFonts.Inter,
                            fontSize = 15.sp,
                            color = YtmColors.TextDim,
                        )
                    }
                }
            }

            currentSource == null || currentSource.lines.isEmpty() -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = androidx.compose.ui.res.stringResource(com.ytmrs.android.R.string.player_no_lyrics),
                        fontFamily = YtmFonts.Inter,
                        fontSize = 15.sp,
                        color = YtmColors.TextDim,
                    )
                }
            }

            currentSource.lines.all { it.instrumental || isPlaceholderLyricText(it.text) } -> {
                val allInstrumental = currentSource.lines.any { it.instrumental }
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = if (allInstrumental) androidx.compose.ui.res.stringResource(com.ytmrs.android.R.string.player_instrumental) else androidx.compose.ui.res.stringResource(com.ytmrs.android.R.string.player_no_lyrics),
                        fontFamily = YtmFonts.Inter,
                        fontSize = 15.sp,
                        color = YtmColors.TextDim,
                    )
                }
            }

            else -> {
                val hasWordParts = remember(currentSource) {
                    currentSource.lines.any { !it.instrumental && it.parts.isNotEmpty() }
                }
                val baseLookaheadMs = if (hasWordParts) 105L else 70L
                val totalOffsetMs = baseLookaheadMs + lyricsOffsetMs.toLong()
                val clockMs = framePosMs + totalOffsetMs
                val activeIdx = if (currentSource.synced) {
                    currentSource.lines.indexOfLast { it.startMs <= clockMs }.coerceAtLeast(0)
                } else {
                    -1
                }

                var prevActiveIdx by remember(currentSource) { mutableStateOf(activeIdx) }
                val stepDistance = kotlin.math.abs(activeIdx - prevActiveIdx)
                val isLargeSeek = stepDistance > 4
                LaunchedEffect(activeIdx) {
                    if (activeIdx >= 0 && activeIdx != prevActiveIdx) {
                        val line = currentSource.lines.getOrNull(activeIdx)
                        if (line != null) {
                            android.util.Log.d(
                                "YTM",
                                "LyricsSync: idx=$activeIdx lineStart=${line.startMs} clock=$clockMs framePos=$framePosMs lookahead=$baseLookaheadMs userOffset=$lyricsOffsetMs",
                            )
                        }
                        prevActiveIdx = activeIdx
                    }
                }

                val listState = rememberLazyListState()
                val scope = rememberCoroutineScope()
                var autoScroll by remember(currentSource) { mutableStateOf(true) }
                var manualScrollBump by remember(currentSource) { mutableStateOf(0) }
                var viewportHeightPx by remember { mutableStateOf(0) }

                LaunchedEffect(listState, currentSource) {
                    listState.interactionSource.interactions.collect { interaction ->
                        if (interaction is androidx.compose.foundation.interaction.DragInteraction.Start && currentSource.synced) {
                            autoScroll = false
                            manualScrollBump++
                        }
                    }
                }

                // Auto-reanudación a los 25s tras scroll manual (USER_SCROLL_RESUME = 25.0s en karaoke.rs)
                LaunchedEffect(autoScroll, manualScrollBump) {
                    if (!autoScroll && currentSource.synced) {
                        kotlinx.coroutines.delay(25_000L)
                        autoScroll = true
                    }
                }

                LaunchedEffect(activeIdx, autoScroll, viewportHeightPx) {
                    if (!autoScroll || activeIdx < 0 || !currentSource.synced || viewportHeightPx <= 0) return@LaunchedEffect
                    // Anchor exacto de SONDA PC: 37% desde arriba en retrato (karaoke.rs)
                    val targetY = (viewportHeightPx * if (isLandscape) 0.20f else 0.37f).toInt()
                    val scrollDurationMs = (750 + stepDistance.coerceAtMost(6) * 20)
                    val visibleItem = listState.layoutInfo.visibleItemsInfo.firstOrNull { it.index == activeIdx }
                    if (visibleItem != null) {
                        val delta = (visibleItem.offset - targetY).toFloat()
                        if (kotlin.math.abs(delta) > 4f) {
                            listState.animateScrollBy(
                                value = delta,
                                animationSpec = tween(durationMillis = scrollDurationMs, easing = LyricsScrollEasing),
                            )
                        }
                    } else {
                        listState.animateScrollToItem(index = activeIdx, scrollOffset = -targetY)
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .onSizeChanged { viewportHeightPx = it.height },
                ) {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                            .drawWithContent {
                                drawContent()
                                drawRect(
                                    brush = Brush.verticalGradient(
                                        0.0f to Color.Transparent,
                                        (if (isLandscape) 0.06f else 0.12f) to Color.Black,
                                        0.86f to Color.Black,
                                        1.0f to Color.Transparent,
                                    ),
                                    blendMode = BlendMode.DstIn,
                                )
                            },
                        contentPadding = if (isLandscape) {
                            PaddingValues(start = 4.dp, end = 12.dp, top = 12.dp, bottom = 72.dp)
                        } else {
                            PaddingValues(start = 24.dp, end = 24.dp, top = 40.dp, bottom = 140.dp)
                        },
                        verticalArrangement = Arrangement.spacedBy(if (isLandscape) 18.dp else 22.dp),
                    ) {
                        if (!currentSource.synced) {
                            item(key = "unsynced_hint") {
                                Text(
                                    text = StringsEs.LYRICS_UNSYNCED,
                                    fontFamily = YtmFonts.Inter,
                                    fontSize = 12.sp,
                                    color = YtmColors.TextFaint,
                                )
                            }
                        }
                        itemsIndexed(
                            items = currentSource.lines,
                            key = { idx, line -> "${idx}_${line.startMs}_${line.text.hashCode()}" },
                        ) { idx, line ->
                            val isActive = idx == activeIdx
                            val nextStartMs = currentSource.lines.getOrNull(idx + 1)?.startMs
                                ?: (line.startMs + line.durMs.coerceAtLeast(1000L))
                            val distance = if (activeIdx >= 0) kotlin.math.abs(idx - activeIdx) else 0

                            if (line.instrumental && line.text.isBlank()) {
                                if (isActive) {
                                    InstrumentalNoteRow(
                                        line = line,
                                        clockMsProvider = { framePosMs + totalOffsetMs },
                                        accent = accent,
                                        modifier = Modifier.clickable(enabled = currentSource.synced) {
                                            autoScroll = true
                                            onSeekTo(line.startMs)
                                        },
                                    )
                                }
                                return@itemsIndexed
                            }

                            // Cascada / ola escalonada al cambiar de línea activa (35 ms por línea, máx 240 ms)
                            var wavePhase by remember(idx) { mutableFloatStateOf(0f) }
                            LaunchedEffect(activeIdx) {
                                if (!currentSource.synced || activeIdx < 0 || isLargeSeek) {
                                    wavePhase = 0f
                                    return@LaunchedEffect
                                }
                                val direction = if (idx >= activeIdx) 1f else -1f
                                wavePhase = direction * 10f
                                kotlinx.coroutines.delay((distance * 35L).coerceAtMost(240L))
                                wavePhase = 0f
                            }
                            val cascadeTy by animateFloatAsState(
                                targetValue = wavePhase,
                                animationSpec = spring(
                                    dampingRatio = 0.78f,
                                    stiffness = Spring.StiffnessLow,
                                ),
                            )

                            // Escala fiel a SONDA PC (rest_scale = 0.95 -> active_scale = 1.0 en 166 ms)
                            val targetScale = when {
                                !currentSource.synced -> 1.0f
                                isActive -> 1.0f
                                else -> 0.95f
                            }
                            val scale by animateFloatAsState(
                                targetValue = targetScale,
                                animationSpec = tween(durationMillis = 166, easing = FastOutSlowInEasing),
                            )
                            val targetAlpha = when {
                                !currentSource.synced -> 0.85f
                                !autoScroll -> if (isActive) 1.0f else 0.85f
                                isActive -> 1.0f
                                distance == 1 -> if (idx < activeIdx) 0.52f else 0.65f
                                distance == 2 -> 0.38f
                                else -> 0.24f
                            }
                            val lineAlpha by animateFloatAsState(
                                targetValue = targetAlpha,
                                animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing),
                            )
                            val targetBlurDp = when {
                                !currentSource.synced || !autoScroll || isActive -> 0f
                                distance == 1 -> 0.8f
                                distance == 2 -> 1.6f
                                else -> 2.4f
                            }
                            val blurDp by animateFloatAsState(
                                targetValue = targetBlurDp,
                                animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
                            )

                            val blurModifier = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S && blurDp > 0.05f) {
                                Modifier.blur(blurDp.dp)
                            } else {
                                Modifier
                            }

                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .then(blurModifier)
                                    .graphicsLayer {
                                        translationY = cascadeTy
                                        scaleX = scale
                                        scaleY = scale
                                        transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0f, 0.5f)
                                    }
                                    .clickable(enabled = currentSource.synced) {
                                        autoScroll = true
                                        onSeekTo(line.startMs)
                                    },
                            ) {
                                val fontSp = (if (isLandscape) 27f else 25.5f) * lyricsScale
                                val lyricLineHeight = fontSp * 1.333f
                                if (!currentSource.synced || !isActive) {
                                    Text(
                                        text = line.text,
                                        fontFamily = YtmFonts.Inter,
                                        fontWeight = if (!currentSource.synced) FontWeight.Bold else FontWeight.SemiBold,
                                        fontSize = (if (!currentSource.synced) fontSp * 0.82f else fontSp).sp,
                                        lineHeight = (if (!currentSource.synced) lyricLineHeight * 0.82f else lyricLineHeight).sp,
                                        color = YtmColors.Text.copy(alpha = lineAlpha),
                                    )
                                } else {
                                    LyricsKaraokeLine(
                                        line = line,
                                        nextStartMs = nextStartMs,
                                        clockMsProvider = { framePosMs + totalOffsetMs },
                                        accent = accent,
                                        fontSizeSp = fontSp,
                                        lineHeightSp = lyricLineHeight,
                                    )
                                }

                                val translationText = line.translation?.takeIf { !isPlaceholderLyricText(it) }
                                if (showTranslation && translationText != null) {
                                    Spacer(Modifier.height(5.dp))
                                    val transSp = fontSp * 0.667f * translationScale
                                    Text(
                                        text = translationText,
                                        fontFamily = YtmFonts.Inter,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = transSp.sp,
                                        lineHeight = (transSp * 1.30f).sp,
                                        color = YtmColors.Text.copy(
                                            alpha = if (isActive || !currentSource.synced || !autoScroll) 0.60f else 0.34f,
                                        ),
                                    )
                                }
                            }
                        }
                    }

                    // Botón píldora en la parte superior igual que SONDA PC (nowplaying.rs)
                    if (!autoScroll && currentSource.synced) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .padding(top = 8.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color.White.copy(alpha = 0.12f))
                                .border(1.dp, Color.White.copy(alpha = 0.20f), RoundedCornerShape(12.dp))
                                .clickable {
                                    autoScroll = true
                                    scope.launch {
                                        if (activeIdx >= 0 && viewportHeightPx > 0) {
                                            val targetY = (viewportHeightPx * if (isLandscape) 0.20f else 0.37f).toInt()
                                            listState.animateScrollToItem(index = activeIdx, scrollOffset = -targetY)
                                        }
                                    }
                                }
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                        ) {
                            Text(
                                text = StringsEs.RESUME_AUTOSCROLL,
                                fontFamily = YtmFonts.Inter,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 14.sp,
                                color = YtmColors.Text,
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Dibuja la línea activa con relleno continuo de izquierda a derecha, borde difuso
 * (~14 dp), brillo sutil y olaje vertical letra por letra (como `karaoke.rs`).
 * Solo esta línea se redibuja a 60 fps al leer `clockMsProvider` dentro del Canvas.
 */
@Composable
private fun LyricsKaraokeLine(
    line: com.ytmrs.android.model.LyricLine,
    nextStartMs: Long,
    clockMsProvider: () -> Long,
    accent: Color,
    fontSizeSp: Float,
    lineHeightSp: Float,
) {
    val useLetterWave = remember(line.text) {
        line.text.length <= 120 && !hasComplexScript(line.text)
    }
    if (!useLetterWave) {
        FallbackGradientKaraokeLine(
            line = line,
            nextStartMs = nextStartMs,
            clockMsProvider = clockMsProvider,
            accent = accent,
            fontSizeSp = fontSizeSp,
            lineHeightSp = lineHeightSp,
        )
        return
    }

    val textMeasurer = rememberTextMeasurer()
    val style = remember(fontSizeSp, lineHeightSp) {
        TextStyle(
            fontFamily = YtmFonts.Inter,
            fontWeight = FontWeight.Bold,
            fontSize = fontSizeSp.sp,
            lineHeight = lineHeightSp.sp,
        )
    }
    val charLayouts = remember(line.text, style) {
        line.text.map { ch ->
            if (ch.isWhitespace()) null else textMeasurer.measure(ch.toString(), style)
        }
    }
    var textLayout by remember(line.text, style) { mutableStateOf<TextLayoutResult?>(null) }
    val amplitudePx = with(LocalDensity.current) { (fontSizeSp * 0.085f).sp.toPx() }
    val glowShadow = remember(accent) {
        Shadow(color = accent.copy(alpha = 0.42f), offset = Offset.Zero, blurRadius = 14f)
    }

    Box(modifier = Modifier.fillMaxWidth()) {
        // Medición invisible para obtener posiciones exactas con kerning y saltos de línea
        Text(
            text = line.text,
            style = style.copy(color = Color.Transparent),
            onTextLayout = { textLayout = it },
        )

        Canvas(modifier = Modifier.matchParentSize()) {
            val layout = textLayout ?: return@Canvas
            val totalChars = line.text.length.coerceAtLeast(1)
            val nowMs = clockMsProvider()
            // Palabra no cantada al 30% (dim_alpha = 0.3 de karaoke.rs)
            val dimAlpha = 0.30f

            if (line.parts.isNotEmpty()) {
                // Barrido y onda por cada palabra/sílaba con SWIPE_LEAD = 0.1 y SWIPE_DURATION = 1.6 (karaoke.rs)
                val partSpans = buildLineWordTimings(line, nextStartMs)
                for (timing in partSpans) {
                    val pStart = timing.startMs
                    val pDur = timing.durMs
                    val len = (timing.endChar - timing.startChar).coerceAtLeast(1)
                    val sd = (pDur * 1.6f).coerceAtLeast(160f)
                    val elapsed = (nowMs - pStart).toFloat()
                    val wordP = ((elapsed + pDur * 0.10f) / sd).coerceIn(0f, 1f)
                    val glowDecayDur = (pDur * 1.2f).coerceAtLeast(1200f)
                    val glowAlpha = if (elapsed >= 0f) {
                        (1f - (elapsed / glowDecayDur).coerceIn(0f, 1f)) * 0.42f
                    } else 0f
                    val wordGlow = if (glowAlpha > 0.02f) {
                        Shadow(color = accent.copy(alpha = glowAlpha), offset = Offset.Zero, blurRadius = 14f)
                    } else null

                    for (i in timing.startChar until timing.endChar) {
                        val chLayout = charLayouts[i] ?: continue
                        if (i >= layout.layoutInput.text.length) break
                        val box = layout.getBoundingBox(i)
                        val charFrac = (i - timing.startChar).toFloat() / len.toFloat()
                        val litAlpha = ((wordP * 1.2f - charFrac) / 0.16f).coerceIn(0f, 1f)
                        val waveWindow = 0.45f
                        val waveP = ((wordP + 0.08f - charFrac * 0.7f) / waveWindow).coerceIn(0f, 1f)
                        val lift = desktopWaveLift(waveP)
                        val offsetY = -(amplitudePx * 0.65f) * lift
                        val pos = Offset(box.left, box.top + offsetY)

                        if (litAlpha < 1f) {
                            drawText(
                                textLayoutResult = chLayout,
                                color = YtmColors.Text,
                                topLeft = pos,
                                alpha = dimAlpha * (1f - litAlpha) + litAlpha * 0.08f,
                            )
                        }
                        if (litAlpha > 0f) {
                            drawText(
                                textLayoutResult = chLayout,
                                color = YtmColors.Text,
                                topLeft = pos,
                                alpha = litAlpha,
                                shadow = if (litAlpha > 0.2f) wordGlow else null,
                            )
                        }
                    }
                }
            } else {
                // Line-timed: prorrateo rítmico por longitud de palabra ajustado a la ventana vocal real
                val wordTimings = buildLineWordTimings(line, nextStartMs)
                for (wt in wordTimings) {
                    val fadeMs = (wt.durMs.toFloat() * 1.15f).coerceIn(190f, 680f)
                    val wP = ((nowMs - wt.startMs).toFloat() / fadeMs).coerceIn(0f, 1f)
                    val litAlpha = WaveEaseInOut.transform(wP)
                    val waveP = wP.coerceIn(0f, 1f)
                    val lift = desktopWaveLift(waveP)
                    val offsetY = -(amplitudePx * 0.55f) * lift

                    for (i in wt.startChar until wt.endChar) {
                        val chLayout = charLayouts[i] ?: continue
                        if (i >= layout.layoutInput.text.length) break
                        val box = layout.getBoundingBox(i)
                        val pos = Offset(box.left, box.top + offsetY)
                        if (litAlpha < 1f) {
                            drawText(
                                textLayoutResult = chLayout,
                                color = YtmColors.Text,
                                topLeft = pos,
                                alpha = dimAlpha * (1f - litAlpha) + litAlpha * 0.08f,
                            )
                        }
                        if (litAlpha > 0f) {
                            drawText(
                                textLayoutResult = chLayout,
                                color = YtmColors.Text,
                                topLeft = pos,
                                alpha = litAlpha,
                                shadow = if (litAlpha > 0.25f) glowShadow else null,
                            )
                        }
                    }
                }
            }
        }
    }
}

private val WaveEaseInOut = CubicBezierEasing(0.42f, 0f, 0.58f, 1f)
private val WaveEaseOut = CubicBezierEasing(0f, 0f, 0.58f, 1f)

private fun desktopWaveLift(p: Float): Float {
    if (p <= 0f || p >= 1f) return 0f
    val crest = 0.4f // LETTER_WAVE_CREST = 0.4 en karaoke.rs
    return if (p < crest) {
        WaveEaseInOut.transform(p / crest)
    } else {
        1f - WaveEaseOut.transform((p - crest) / (1f - crest))
    }
}

private fun hasComplexScript(text: String): Boolean {
    for (ch in text) {
        val block = Character.UnicodeBlock.of(ch)
        if (block == Character.UnicodeBlock.ARABIC ||
            block == Character.UnicodeBlock.HEBREW ||
            block == Character.UnicodeBlock.DEVANAGARI ||
            block == Character.UnicodeBlock.THAI ||
            block == Character.UnicodeBlock.COMBINING_DIACRITICAL_MARKS
        ) {
            return true
        }
    }
    return false
}

@Composable
private fun FallbackGradientKaraokeLine(
    line: com.ytmrs.android.model.LyricLine,
    nextStartMs: Long,
    clockMsProvider: () -> Long,
    accent: Color,
    fontSizeSp: Float,
    lineHeightSp: Float,
) {
    var textLayout by remember(line.text) { mutableStateOf<TextLayoutResult?>(null) }
    val softEdgePx = with(LocalDensity.current) { 14.dp.toPx() }
    val style = TextStyle(
        fontFamily = YtmFonts.Inter,
        fontWeight = FontWeight.Bold,
        fontSize = fontSizeSp.sp,
        lineHeight = lineHeightSp.sp,
    )

    Box(modifier = Modifier.fillMaxWidth()) {
        // Capa base atenuada (30% opacidad, dim_alpha = 0.3 de karaoke.rs)
        Text(
            text = line.text,
            style = style.copy(color = YtmColors.Text.copy(alpha = 0.30f)),
        )

        // Capa iluminada en blanco con brillo sutil y máscara de degradado horizontal por renglón
        Text(
            text = line.text,
            style = style.copy(
                color = YtmColors.Text,
                shadow = Shadow(
                    color = accent.copy(alpha = 0.42f),
                    offset = Offset.Zero,
                    blurRadius = 14f,
                ),
            ),
            onTextLayout = { textLayout = it },
            modifier = Modifier
                .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                .drawWithContent {
                    drawContent()
                    val layout = textLayout ?: return@drawWithContent
                    val progress = computeLineProgress(line, nextStartMs, clockMsProvider())
                    val lineCount = layout.lineCount
                    if (lineCount <= 0) return@drawWithContent

                    // Repartir el progreso continuo proporcionalmente al ancho de cada renglón visual
                    val widths = FloatArray(lineCount) { i ->
                        (layout.getLineRight(i) - layout.getLineLeft(i)).coerceAtLeast(1f)
                    }
                    val totalWidth = widths.sum().coerceAtLeast(1f)
                    val litWidthTotal = totalWidth * progress
                    var accWidth = 0f

                    for (i in 0 until lineCount) {
                        val top = layout.getLineTop(i)
                        val bottom = layout.getLineBottom(i)
                        val left = layout.getLineLeft(i)
                        val right = layout.getLineRight(i)
                        val w = widths[i]

                        val localLit = (litWidthTotal - accWidth).coerceIn(0f, w)
                        accWidth += w

                        val rowStartX = left
                        val rowEndX = (right + softEdgePx).coerceAtMost(size.width)
                        val fadeEnd = (rowStartX + localLit + softEdgePx * 0.5f).coerceAtLeast(rowStartX + 1f)
                        val fadeStart = (fadeEnd - softEdgePx).coerceAtLeast(rowStartX)

                        val brush = if (localLit <= 0f) {
                            Brush.horizontalGradient(
                                0f to Color.Transparent,
                                1f to Color.Transparent,
                                startX = rowStartX,
                                endX = rowEndX.coerceAtLeast(rowStartX + 2f),
                            )
                        } else if (localLit >= w) {
                            Brush.horizontalGradient(
                                0f to Color.Black,
                                1f to Color.Black,
                                startX = rowStartX,
                                endX = rowEndX.coerceAtLeast(rowStartX + 2f),
                            )
                        } else {
                            val span = (rowEndX - rowStartX).coerceAtLeast(softEdgePx + 2f)
                            val f0 = ((fadeStart - rowStartX) / span).coerceIn(0f, 0.99f)
                            val f1 = ((fadeEnd - rowStartX) / span).coerceIn(f0 + 0.005f, 1f)
                            Brush.horizontalGradient(
                                0f to Color.Black,
                                f0 to Color.Black,
                                f1 to Color.Transparent,
                                1f to Color.Transparent,
                                startX = rowStartX,
                                endX = rowStartX + span,
                            )
                        }

                        drawRect(
                            brush = brush,
                            topLeft = Offset(0f, top),
                            size = Size(size.width, (bottom - top).coerceAtLeast(1f)),
                            blendMode = BlendMode.DstIn,
                        )
                    }
                },
        )
    }
}

@Composable
private fun InstrumentalNoteRow(
    line: com.ytmrs.android.model.LyricLine,
    clockMsProvider: () -> Long,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    val dur = line.durMs.coerceAtLeast(500L)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(
            modifier = Modifier.size(34.dp),
            contentAlignment = Alignment.Center,
        ) {
            // Nota base atenuada
            LucideIcon(
                glyph = Lucide.MUSIC,
                size = 28.sp,
                tint = YtmColors.Text.copy(alpha = 0.25f),
            )
            // Relleno continuo de abajo hacia arriba proporcional al tiempo restante
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                    .drawWithContent {
                        drawContent()
                        val progress = ((clockMsProvider() - line.startMs).toFloat() / dur.toFloat())
                            .coerceIn(0f, 1f)
                        val fillTop = size.height * (1f - progress)
                        drawRect(
                            brush = Brush.verticalGradient(
                                0f to Color.Transparent,
                                0.08f to Color.Black,
                                1f to Color.Black,
                                startY = (fillTop - 10f).coerceAtLeast(0f),
                                endY = size.height.coerceAtLeast(1f),
                            ),
                            topLeft = Offset(0f, fillTop),
                            size = Size(size.width, (size.height - fillTop).coerceAtLeast(0f)),
                            blendMode = BlendMode.DstIn,
                        )
                    },
                contentAlignment = Alignment.Center,
            ) {
                LucideIcon(
                    glyph = Lucide.MUSIC,
                    size = 28.sp,
                    tint = accent.copy(alpha = 0.95f),
                )
            }
        }
    }
}

internal data class LineWordTiming(
    val startChar: Int,
    val endChar: Int,
    val startMs: Long,
    val durMs: Long,
)

internal fun estimateLineVocalSpanMs(
    line: com.ytmrs.android.model.LyricLine,
    nextStartMs: Long,
): Long {
    val rawGap = (nextStartMs - line.startMs).coerceAtLeast(450L)
    if (line.durMs in 450L..rawGap) {
        return (line.durMs * 0.92).toLong().coerceAtLeast(450L)
    }
    val visibleChars = line.text.trim().length.coerceAtLeast(1)
    val estimatedVocalMs = (visibleChars * 125L).coerceIn(1_150L, 6_400L)
    val cappedGap = (rawGap * 0.90).toLong().coerceAtLeast(450L)
    return minOf(cappedGap, estimatedVocalMs).coerceAtLeast(450L)
}

internal fun buildLineWordTimings(
    line: com.ytmrs.android.model.LyricLine,
    nextStartMs: Long,
): List<LineWordTiming> {
    val totalChars = line.text.length.coerceAtLeast(1)
    if (line.parts.isNotEmpty()) {
        val out = ArrayList<LineWordTiming>(line.parts.size)
        var cursor = 0
        for (pIdx in line.parts.indices) {
            val part = line.parts[pIdx]
            val found = line.text.indexOf(part.text, startIndex = cursor)
            val startChar = if (found >= 0) found else cursor
            val endChar = (startChar + part.text.length).coerceAtMost(totalChars)
            cursor = endChar
            val nextPStart = line.parts.getOrNull(pIdx + 1)?.startMs ?: nextStartMs
            val dur = if (part.durMs > 0L) part.durMs else (nextPStart - part.startMs).coerceAtLeast(140L)
            out.add(LineWordTiming(startChar, endChar, part.startMs, dur))
        }
        return out
    }

    val spans = mutableListOf<Pair<Int, Int>>()
    var idx = 0
    while (idx < totalChars) {
        if (line.text[idx].isWhitespace()) {
            idx++
            continue
        }
        var end = idx
        while (end < totalChars && !line.text[end].isWhitespace()) end++
        spans.add(idx to end)
        idx = end
    }
    if (spans.isEmpty()) return emptyList()

    val vocalSpanMs = estimateLineVocalSpanMs(line, nextStartMs)
    val weights = FloatArray(spans.size) { i ->
        (spans[i].second - spans[i].first).toFloat() + 1.5f
    }
    val totalWeight = weights.sum().coerceAtLeast(1f)
    val out = ArrayList<LineWordTiming>(spans.size)
    var accWeight = 0f
    for (i in spans.indices) {
        val (sChar, eChar) = spans[i]
        val wStart = line.startMs + ((accWeight / totalWeight) * vocalSpanMs.toFloat()).toLong()
        accWeight += weights[i]
        val wEnd = line.startMs + ((accWeight / totalWeight) * vocalSpanMs.toFloat()).toLong()
        val dur = (wEnd - wStart).coerceAtLeast(160L)
        out.add(LineWordTiming(sChar, eChar, wStart, dur))
    }
    return out
}

internal fun computeLineProgress(
    line: com.ytmrs.android.model.LyricLine,
    nextStartMs: Long,
    clockMs: Long,
): Float {
    val timings = buildLineWordTimings(line, nextStartMs)
    if (timings.isNotEmpty()) {
        val totalChars = timings.sumOf { (it.endChar - it.startChar).coerceAtLeast(1) }.coerceAtLeast(1)
        var accChars = 0
        for (timing in timings) {
            val len = (timing.endChar - timing.startChar).coerceAtLeast(1)
            val end = timing.startMs + timing.durMs
            if (clockMs < timing.startMs) {
                return accChars.toFloat() / totalChars.toFloat()
            }
            if (clockMs < end) {
                val partFrac = (clockMs - timing.startMs).toFloat() / timing.durMs.coerceAtLeast(1L).toFloat()
                return (accChars + len * partFrac) / totalChars.toFloat()
            }
            accChars += len
        }
        return 1f
    }

    val span = estimateLineVocalSpanMs(line, nextStartMs)
    return ((clockMs - line.startMs).toFloat() / span.toFloat()).coerceIn(0f, 1f)
}

private fun formatTimeMs(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val m = totalSec / 60L
    val s = totalSec % 60L
    return "$m:${s.toString().padStart(2, '0')}"
}
