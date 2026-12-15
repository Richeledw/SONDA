package com.ytmrs.android.ui

import android.content.Intent
import android.content.res.Configuration
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode as AnimRepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.ytmrs.android.model.SongRating
import com.ytmrs.android.model.Thumb
import com.ytmrs.android.model.Track
import com.ytmrs.android.playback.PlayerUiState
import com.ytmrs.android.playback.RepeatMode
import com.ytmrs.android.theme.CastTvVectorIcon
import com.ytmrs.android.theme.Lucide
import com.ytmrs.android.theme.LucideIcon
import com.ytmrs.android.theme.PlayPauseVectorIcon
import com.ytmrs.android.theme.ShareVectorIcon
import com.ytmrs.android.theme.StringsEs
import com.ytmrs.android.theme.YtmColors
import com.ytmrs.android.theme.YtmFonts
import com.ytmrs.android.theme.YtmRadii

enum class NowPlayingTab {
    ART,
    UP_NEXT,
    LYRICS,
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
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (isLandscape) {
                        Modifier
                    } else {
                        Modifier.statusBarsPadding().navigationBarsPadding()
                    },
                ),
        ) {
        if (isLandscape) {
            LandscapeNowPlayingBody(
                track = track,
                animatedCoverUrl = animatedCoverUrl,
                state = state,
                lyricsState = lyricsState,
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
            return@Box
        }

        Column(modifier = Modifier.fillMaxSize()) {
            // Cabecera: Cerrar (48dp) + selector en el centro + menú ⋮ (48dp) a la derecha
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onClose),
                    contentAlignment = Alignment.Center,
                ) {
                    LucideIcon(glyph = Lucide.CHEVRON_DOWN, size = 24.sp, tint = YtmColors.Text)
                }

                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.Center,
                ) {
                    NowPlayingTabSelector(
                        activeTab = activeTab,
                        onSelectTab = { activeTab = it },
                    )
                }

                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .clickable(enabled = onTrackMenu != null) { onTrackMenu?.invoke(track) },
                    contentAlignment = Alignment.Center,
                ) {
                    LucideIcon(glyph = Lucide.ELLIPSIS_VERTICAL, size = 20.sp, tint = YtmColors.Text)
                }
            }

            AnimatedContent(
                targetState = activeTab,
                transitionSpec = {
                    val dir = if (targetState.ordinal >= initialState.ordinal) 1 else -1
                    (slideInHorizontally(
                        animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing),
                    ) { w -> dir * (w * 0.25f).toInt() } +
                        fadeIn(tween(durationMillis = 240, easing = FastOutSlowInEasing))) togetherWith
                        (slideOutHorizontally(
                            animationSpec = tween(durationMillis = 240, easing = FastOutSlowInEasing),
                        ) { w -> -dir * (w * 0.25f).toInt() } +
                            fadeOut(tween(durationMillis = 180, easing = FastOutSlowInEasing)))
                },
                modifier = Modifier.weight(1f).fillMaxWidth(),
            ) { tab ->
                when (tab) {
                NowPlayingTab.ART -> ArtworkPlayerBody(
                    track = track,
                    animatedCoverUrl = animatedCoverUrl,
                    isTabVisible = activeTab == NowPlayingTab.ART,
                    state = state,
                    accent = accent,
                    rating = rating,
                    onPlayPause = onPlayPause,
                    onNext = onNext,
                    onPrevious = onPrevious,
                    onSeekTo = onSeekTo,
                    onToggleShuffle = onToggleShuffle,
                    onCycleRepeat = onCycleRepeat,
                    onOpenQueue = { activeTab = NowPlayingTab.UP_NEXT },
                    onOpenLyrics = { activeTab = NowPlayingTab.LYRICS },
                    onLikeClick = onLikeClick,
                    onDislikeClick = onDislikeClick,
                    onTrackMenu = onTrackMenu?.let { cb -> { cb(track) } },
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
                        trackId = track.id,
                        lyricsState = lyricsState,
                        positionMs = state.positionMs,
                        isPlaying = state.isPlaying,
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
        Thumb.pick(track.thumbs, 500)?.let { Thumb.sized(it, 900) }
    }
    val seekController = rememberSeekBarController(
        positionMs = state.positionMs,
        durationMs = state.durationMs,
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
                                modifier = Modifier.fillMaxSize(),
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
                        trackId = track.id,
                        lyricsState = lyricsState,
                        positionMs = state.positionMs,
                        isPlaying = state.isPlaying,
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
private fun ArtworkPlayerBody(
    track: Track,
    animatedCoverUrl: String?,
    isTabVisible: Boolean,
    state: PlayerUiState,
    accent: Color,
    rating: SongRating?,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onOpenQueue: () -> Unit,
    onOpenLyrics: () -> Unit,
    onLikeClick: () -> Unit,
    onDislikeClick: () -> Unit,
    onTrackMenu: (() -> Unit)? = null,
) {
    val artUrl = remember(track.thumbs) {
        Thumb.pick(track.thumbs, 500)?.let { Thumb.sized(it, 900) }
    }
    val seekController = rememberSeekBarController(
        positionMs = state.positionMs,
        durationMs = state.durationMs,
        onSeekTo = onSeekTo,
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        // Carátula grande con sombra y radio 12dp ajustada sin desbordarse en pantallas pequeñas
        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentAlignment = Alignment.Center,
        ) {
            val side = minOf(maxWidth, maxHeight)
            val density = LocalDensity.current
            val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
            val swipeThresholdPx = with(density) { 80.dp.toPx() }
            var coverDragX by remember(track.id) { mutableFloatStateOf(0f) }
            val animatedCoverDragX by animateFloatAsState(
                targetValue = coverDragX,
                animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
            )
            Box(
                modifier = Modifier
                    .size(side)
                    .graphicsLayer {
                        translationX = animatedCoverDragX * 0.55f
                        rotationZ = (animatedCoverDragX / 48f).coerceIn(-5f, 5f)
                        alpha = (1f - (kotlin.math.abs(animatedCoverDragX) / (swipeThresholdPx * 3.5f))).coerceIn(0.65f, 1f)
                    }
                    .pointerInput(track.id, swipeThresholdPx) {
                        detectHorizontalDragGestures(
                            onDragEnd = {
                                when {
                                    coverDragX <= -swipeThresholdPx -> {
                                        haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
                                        onNext()
                                    }
                                    coverDragX >= swipeThresholdPx -> {
                                        haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
                                        onPrevious()
                                    }
                                }
                                coverDragX = 0f
                            },
                            onDragCancel = { coverDragX = 0f },
                            onHorizontalDrag = { change, dragAmount ->
                                change.consume()
                                coverDragX = (coverDragX + dragAmount).coerceIn(-swipeThresholdPx * 1.6f, swipeThresholdPx * 1.6f)
                            },
                        )
                    }
                    .shadow(20.dp, RoundedCornerShape(YtmRadii.Cover), clip = false)
                    .clip(RoundedCornerShape(YtmRadii.Cover))
                    .background(YtmColors.Surface),
                contentAlignment = Alignment.Center,
            ) {
                Crossfade(
                    targetState = artUrl,
                    animationSpec = tween(durationMillis = 360),
                    modifier = Modifier.fillMaxSize(),
                ) { url ->
                    if (url != null) {
                        AsyncImage(
                            model = url,
                            contentDescription = track.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            LucideIcon(glyph = Lucide.MUSIC, size = 48.sp, tint = YtmColors.TextFaint)
                        }
                    }
                }
                if (animatedCoverUrl != null) {
                    AnimatedCoverVideo(
                        clipUrl = animatedCoverUrl,
                        isVisible = isTabVisible,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        // Título (24-28sp), artista (17sp) a la izquierda + Me gusta / No me gusta / Opciones
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = track.title,
                    fontFamily = YtmFonts.Inter,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 24.sp,
                    color = YtmColors.Text,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = track.artistLine(),
                    fontFamily = YtmFonts.Inter,
                    fontWeight = FontWeight.Medium,
                    fontSize = 17.sp,
                    color = YtmColors.TextDim,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                val liked = rating == SongRating.LIKE
                val disliked = rating == SongRating.DISLIKE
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
                        tint = if (liked) accent else YtmColors.TextDim,
                        filled = liked,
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
                        tint = if (disliked) accent else YtmColors.TextDim,
                        filled = disliked,
                    )
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        // Barra de progreso fina limpia (sin óvalo oscuro)
        Column(modifier = Modifier.fillMaxWidth()) {
            YtmSeekBar(
                fraction = seekController.displayFraction,
                accent = accent,
                onSeekFraction = seekController.onDragFraction,
                onSeekFinished = seekController.onDragFinished,
            )
            Spacer(Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = formatTimeMs(seekController.displayPositionMs),
                    fontFamily = YtmFonts.Inter,
                    fontSize = 12.sp,
                    color = YtmColors.TextDim,
                )
                Text(
                    text = formatTimeMs(state.durationMs),
                    fontFamily = YtmFonts.Inter,
                    fontSize = 12.sp,
                    color = YtmColors.TextDim,
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        // 5 controles centrados exactamente en el medio con zonas táctiles uniformes de 48dp
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val isEpisode = state.currentTrack?.isEpisode == true
            if (isEpisode) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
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
                        fontSize = 13.5.sp,
                        color = YtmColors.Text,
                    )
                }
            } else {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onToggleShuffle),
                    contentAlignment = Alignment.Center,
                ) {
                    LucideIcon(
                        glyph = Lucide.SHUFFLE,
                        size = 20.sp,
                        tint = if (state.shuffled) accent else YtmColors.TextDim,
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
                LucideIcon(glyph = Lucide.SKIP_BACK, size = 24.sp, tint = YtmColors.Text)
            }

            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(CircleShape)
                    .background(YtmColors.Text)
                    .clickable(onClick = onPlayPause),
                contentAlignment = Alignment.Center,
            ) {
                if (state.isBuffering) {
                    CircularProgressIndicator(
                        color = YtmColors.OnText,
                        strokeWidth = 2.5.dp,
                        modifier = Modifier.size(26.dp),
                    )
                } else {
                    PlayPauseVectorIcon(
                        isPlaying = state.isPlaying,
                        size = 28.dp,
                        tint = YtmColors.OnText,
                    )
                }
            }

            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onNext),
                contentAlignment = Alignment.Center,
            ) {
                LucideIcon(glyph = Lucide.SKIP_FORWARD, size = 24.sp, tint = YtmColors.Text)
            }

            if (isEpisode) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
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
                        fontSize = 13.5.sp,
                        color = YtmColors.Text,
                    )
                }
            } else {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onCycleRepeat),
                    contentAlignment = Alignment.Center,
                ) {
                    val repeatColor = if (state.repeatMode == RepeatMode.OFF) YtmColors.TextDim else accent
                    LucideIcon(
                        glyph = if (state.repeatMode == RepeatMode.ONE) Lucide.REPEAT_1 else Lucide.REPEAT,
                        size = 20.sp,
                        tint = repeatColor,
                    )
                }
            }
        }

        // Fila inferior centrada: Compartir y Transmitir a TV
        val context = androidx.compose.ui.platform.LocalContext.current
        var tvNoticeVisible by remember { mutableStateOf(false) }
        LaunchedEffect(tvNoticeVisible) {
            if (tvNoticeVisible) {
                kotlinx.coroutines.delay(1800L)
                tvNoticeVisible = false
            }
        }
        val shareInteraction = remember { MutableInteractionSource() }
        val sharePressed by shareInteraction.collectIsPressedAsState()
        val tvInteraction = remember { MutableInteractionSource() }
        val tvPressed by tvInteraction.collectIsPressedAsState()

        if (tvNoticeVisible) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .padding(bottom = 4.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color.White.copy(alpha = 0.14f))
                    .padding(horizontal = 14.dp, vertical = 6.dp),
            ) {
                Text(
                    text = androidx.compose.ui.res.stringResource(com.ytmrs.android.R.string.player_coming_soon),
                    fontFamily = YtmFonts.Inter,
                    fontWeight = FontWeight.Medium,
                    fontSize = 12.sp,
                    color = YtmColors.Text,
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(28.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .clickable(
                        interactionSource = shareInteraction,
                        indication = null,
                    ) {
                        val shareText = "${track.title} · ${track.artistLine()}\nhttps://music.youtube.com/watch?v=${track.id}"
                        val sendIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_SUBJECT, track.title)
                            putExtra(Intent.EXTRA_TEXT, shareText)
                        }
                        runCatching {
                            context.startActivity(Intent.createChooser(sendIntent, com.ytmrs.android.theme.localizedContext(context).getString(com.ytmrs.android.R.string.player_share_song)))
                        }
                    },
                contentAlignment = Alignment.Center,
            ) {
                ShareVectorIcon(
                    size = 20.dp,
                    tint = if (sharePressed) accent else YtmColors.TextDim,
                )
            }
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .clickable(
                        interactionSource = tvInteraction,
                        indication = null,
                    ) {
                        tvNoticeVisible = true
                    },
                contentAlignment = Alignment.Center,
            ) {
                CastTvVectorIcon(
                    size = 20.dp,
                    tint = if (tvPressed) accent else YtmColors.TextDim.copy(alpha = 0.45f),
                )
            }
        }
    }
}

private fun safeSeekTargetMs(fraction: Float, durationMs: Long): Long {
    val dur = durationMs.coerceAtLeast(1L)
    val raw = (fraction.coerceIn(0f, 1f) * dur.toDouble()).toLong()
    if (dur <= 3_000L) return raw.coerceIn(0L, dur)
    return raw.coerceIn(0L, (dur - 1_500L).coerceAtLeast(0L))
}

private class SeekBarController(
    val displayPositionMs: Long,
    val displayFraction: Float,
    val onDragFraction: (Float) -> Unit,
    val onDragFinished: () -> Unit,
)

@Composable
private fun rememberSeekBarController(
    positionMs: Long,
    durationMs: Long,
    onSeekTo: (Long) -> Unit,
): SeekBarController {
    var dragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(0f) }
    var pendingSeekMs by remember { mutableStateOf<Long?>(null) }

    LaunchedEffect(positionMs, pendingSeekMs) {
        val pending = pendingSeekMs ?: return@LaunchedEffect
        if (kotlin.math.abs(positionMs - pending) < 1_000L) {
            pendingSeekMs = null
        } else {
            kotlinx.coroutines.delay(1_200L)
            if (pendingSeekMs == pending) {
                pendingSeekMs = null
            }
        }
    }

    val dur = durationMs.coerceAtLeast(1L)
    val displayPos = when {
        dragging -> (dragFraction.coerceIn(0f, 1f) * dur.toDouble()).toLong()
        pendingSeekMs != null -> pendingSeekMs!!
        else -> positionMs.coerceAtLeast(0L)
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
            val targetMs = safeSeekTargetMs(dragFraction, durationMs)
            pendingSeekMs = targetMs
            dragging = false
            onSeekTo(targetMs)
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
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(28.dp)
            .onSizeChanged { widthPx = it.width.toFloat().coerceAtLeast(1f) }
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    val f = (offset.x / widthPx).coerceIn(0f, 1f)
                    onSeekFraction(f)
                    onSeekFinished()
                }
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragStart = { offset ->
                        onSeekFraction((offset.x / widthPx).coerceIn(0f, 1f))
                    },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        onSeekFraction((change.position.x / widthPx).coerceIn(0f, 1f))
                    },
                    onDragEnd = { onSeekFinished() },
                    onDragCancel = { onSeekFinished() },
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
    trackId: String,
    lyricsState: LyricsUiState,
    positionMs: Long,
    isPlaying: Boolean,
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

    // Reloj interpolado a 60fps mediante withFrameNanos entre actualizaciones del reproductor
    var framePosMs by remember(trackId) { mutableLongStateOf(positionMs) }
    LaunchedEffect(trackId, isPlaying, positionMs) {
        framePosMs = positionMs
        if (!isPlaying) return@LaunchedEffect
        val anchorPos = positionMs
        var anchorNanos = -1L
        while (true) {
            withFrameNanos { now ->
                if (anchorNanos < 0L) {
                    anchorNanos = now
                } else {
                    framePosMs = anchorPos + (now - anchorNanos) / 1_000_000L
                }
            }
        }
    }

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
                val baseLookaheadMs = if (hasWordParts) 250L else 215L
                val totalOffsetMs = baseLookaheadMs + lyricsOffsetMs.toLong()
                val clockMs = framePosMs + totalOffsetMs
                val activeIdx = if (currentSource.synced) {
                    currentSource.lines.indexOfLast { it.startMs <= clockMs }.coerceAtLeast(0)
                } else {
                    -1
                }

                var prevActiveIdx by remember(currentSource) { mutableStateOf(activeIdx) }
                val isLargeSeek = kotlin.math.abs(activeIdx - prevActiveIdx) > 4
                LaunchedEffect(activeIdx) {
                    if (activeIdx >= 0 && activeIdx != prevActiveIdx) {
                        val line = currentSource.lines.getOrNull(activeIdx)
                        if (line != null) {
                            android.util.Log.d(
                                "YTM",
                                "LyricsSync: idx=$activeIdx lineStart=${line.startMs} clock=$clockMs playerPos=$positionMs lookahead=$baseLookaheadMs userOffset=$lyricsOffsetMs",
                            )
                        }
                        prevActiveIdx = activeIdx
                    }
                }

                val listState = rememberLazyListState()
                val scope = rememberCoroutineScope()
                var autoScroll by remember(currentSource) { mutableStateOf(true) }
                var viewportHeightPx by remember { mutableStateOf(0) }

                LaunchedEffect(listState, currentSource) {
                    listState.interactionSource.interactions.collect { interaction ->
                        if (interaction is androidx.compose.foundation.interaction.DragInteraction.Start && currentSource.synced) {
                            autoScroll = false
                        }
                    }
                }

                LaunchedEffect(activeIdx, autoScroll, viewportHeightPx) {
                    if (!autoScroll || activeIdx < 0 || !currentSource.synced || viewportHeightPx <= 0) return@LaunchedEffect
                    val targetY = (viewportHeightPx * if (isLandscape) 0.10f else 0.24f).toInt()
                    val visibleItem = listState.layoutInfo.visibleItemsInfo.firstOrNull { it.index == activeIdx }
                    if (visibleItem != null) {
                        val delta = (visibleItem.offset - targetY).toFloat()
                        if (kotlin.math.abs(delta) > 4f) {
                            listState.animateScrollBy(
                                value = delta,
                                animationSpec = tween(durationMillis = 650, easing = LyricsScrollEasing),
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
                                        (if (isLandscape) 0.03f else 0.07f) to Color.Black,
                                        0.88f to Color.Black,
                                        1.0f to Color.Transparent,
                                    ),
                                    blendMode = BlendMode.DstIn,
                                )
                            },
                        contentPadding = if (isLandscape) {
                            PaddingValues(start = 4.dp, end = 12.dp, top = 2.dp, bottom = 72.dp)
                        } else {
                            PaddingValues(start = 24.dp, end = 24.dp, top = 44.dp, bottom = 140.dp)
                        },
                        verticalArrangement = Arrangement.spacedBy(if (isLandscape) 16.dp else 20.dp),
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
                                label = "cascadeTy",
                            )

                            val targetScale = when {
                                !currentSource.synced -> 1.0f
                                isActive -> 1.03f
                                distance <= 1 -> 0.96f
                                else -> 0.92f
                            }
                            val scale by animateFloatAsState(
                                targetValue = targetScale,
                                animationSpec = spring(
                                    dampingRatio = 0.82f,
                                    stiffness = Spring.StiffnessMediumLow,
                                ),
                                label = "lyricScale",
                            )
                            val targetAlpha = when {
                                !currentSource.synced -> 1.0f
                                isActive -> 1.0f
                                idx < activeIdx -> (0.38f - distance * 0.03f).coerceAtLeast(0.24f)
                                else -> (0.48f - distance * 0.03f).coerceAtLeast(0.28f)
                            }
                            val lineAlpha by animateFloatAsState(
                                targetValue = targetAlpha,
                                animationSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing),
                                label = "lyricAlpha",
                            )

                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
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
                                val lyricLineHeight = if (isLandscape) 31f * lyricsScale else 29f * lyricsScale
                                if (!currentSource.synced || !isActive) {
                                    Text(
                                        text = line.text,
                                        fontFamily = YtmFonts.Inter,
                                        fontWeight = if (!currentSource.synced) FontWeight.Bold else FontWeight.SemiBold,
                                        fontSize = (22f * lyricsScale).sp,
                                        lineHeight = lyricLineHeight.sp,
                                        color = YtmColors.Text.copy(alpha = lineAlpha),
                                    )
                                } else {
                                    LyricsKaraokeLine(
                                        line = line,
                                        nextStartMs = nextStartMs,
                                        clockMsProvider = { framePosMs + totalOffsetMs },
                                        accent = accent,
                                        fontSizeSp = 22f * lyricsScale,
                                        lineHeightSp = lyricLineHeight,
                                    )
                                }

                                val translationText = line.translation?.takeIf { !isPlaceholderLyricText(it) }
                                if (showTranslation && translationText != null) {
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = translationText,
                                        fontFamily = YtmFonts.Inter,
                                        fontWeight = FontWeight.Normal,
                                        fontSize = (15f * lyricsScale * translationScale).sp,
                                        lineHeight = (20f * lyricsScale * translationScale).sp,
                                        color = YtmColors.Text.copy(
                                            alpha = if (isActive || !currentSource.synced) 0.65f else 0.34f,
                                        ),
                                    )
                                }
                            }
                        }
                    }

                    if (!autoScroll && currentSource.synced) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(bottom = 18.dp)
                                .clip(RoundedCornerShape(20.dp))
                                .background(YtmColors.Menu.copy(alpha = 0.92f))
                                .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(20.dp))
                                .clickable {
                                    autoScroll = true
                                    scope.launch {
                                        if (activeIdx >= 0 && viewportHeightPx > 0) {
                                            val targetY = (viewportHeightPx * 0.24f).toInt()
                                            listState.animateScrollToItem(index = activeIdx, scrollOffset = -targetY)
                                        }
                                    }
                                }
                                .padding(horizontal = 16.dp, vertical = 9.dp),
                        ) {
                            Text(
                                text = StringsEs.RESUME_AUTOSCROLL,
                                fontFamily = YtmFonts.Inter,
                                fontWeight = FontWeight.Medium,
                                fontSize = 13.sp,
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
            val progress = computeLineProgress(line, nextStartMs, clockMsProvider())
            val waveWindow = (6f / totalChars.toFloat()).coerceIn(0.14f, 0.35f)
            val softSpan = (3f / totalChars.toFloat()).coerceIn(0.06f, 0.18f)
            val swipeLead = 0.04f

            for (i in line.text.indices) {
                val chLayout = charLayouts[i] ?: continue
                if (i >= layout.layoutInput.text.length) break
                val box = layout.getBoundingBox(i)
                val charPos = i.toFloat() / totalChars.toFloat()

                // Olaje vertical: sube cuando el frente del relleno cruza la letra y vuelve a bajar
                val waveP = ((progress + swipeLead - charPos) / waveWindow).coerceIn(0f, 1f)
                val lift = desktopWaveLift(waveP)
                val offsetY = -amplitudePx * lift

                // Relleno continuo con borde difuso
                val litAlpha = ((progress - charPos + softSpan * 0.5f) / softSpan).coerceIn(0f, 1f)
                val pos = Offset(box.left, box.top + offsetY)

                if (litAlpha < 1f) {
                    drawText(
                        textLayoutResult = chLayout,
                        color = YtmColors.Text,
                        topLeft = pos,
                        alpha = 0.45f * (1f - litAlpha) + litAlpha * 0.1f,
                    )
                }
                if (litAlpha > 0f) {
                    drawText(
                        textLayoutResult = chLayout,
                        color = YtmColors.Text,
                        topLeft = pos,
                        alpha = litAlpha,
                        shadow = if (litAlpha > 0.2f) glowShadow else null,
                    )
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
        // Capa base atenuada (~45% opacidad)
        Text(
            text = line.text,
            style = style.copy(color = YtmColors.Text.copy(alpha = 0.45f)),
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

private fun computeLineProgress(
    line: com.ytmrs.android.model.LyricLine,
    nextStartMs: Long,
    clockMs: Long,
): Float {
    if (line.parts.isNotEmpty()) {
        val totalChars = line.parts.sumOf { it.text.length }.coerceAtLeast(1)
        var accChars = 0
        for (i in line.parts.indices) {
            val part = line.parts[i]
            val len = part.text.length
            val start = part.startMs
            val nextPartStart = line.parts.getOrNull(i + 1)?.startMs ?: nextStartMs
            val dur = if (part.durMs > 0L) part.durMs else (nextPartStart - start).coerceAtLeast(120L)
            val end = start + dur
            if (clockMs < start) {
                return accChars.toFloat() / totalChars.toFloat()
            }
            if (clockMs < end) {
                val partFrac = (clockMs - start).toFloat() / dur.toFloat()
                return (accChars + len * partFrac) / totalChars.toFloat()
            }
            accChars += len
        }
        return 1f
    }

    // Plan B: sin tiempos por palabra, repartir continuamente entre inicio de esta línea e inicio de la siguiente
    val span = (nextStartMs - line.startMs).coerceAtLeast(line.durMs).coerceAtLeast(400L)
    return ((clockMs - line.startMs).toFloat() / span.toFloat()).coerceIn(0f, 1f)
}

private fun formatTimeMs(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val m = totalSec / 60L
    val s = totalSec % 60L
    return "$m:${s.toString().padStart(2, '0')}"
}
