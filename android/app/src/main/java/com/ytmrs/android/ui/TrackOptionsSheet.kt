package com.ytmrs.android.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.ytmrs.android.model.Thumb
import com.ytmrs.android.model.Track
import com.ytmrs.android.theme.LocalYtmAccent
import com.ytmrs.android.theme.Lucide
import com.ytmrs.android.theme.LucideIcon
import com.ytmrs.android.theme.YtmColors
import com.ytmrs.android.theme.YtmFonts
import com.ytmrs.android.theme.YtmRadii
import kotlinx.coroutines.launch

private val MenuSheetEnterEasing = CubicBezierEasing(0.22f, 1.0f, 0.36f, 1.0f)
private val MenuSheetExitEasing = CubicBezierEasing(0.4f, 0.0f, 1.0f, 1.0f)

/**
 * Hoja inferior de opciones para una canción (`⋮`) renderizada dentro de la misma ventana
 * acelerada por hardware para garantizar apertura, arrastre y cierre fluidos sin cortes ni
 * parpadeos de DialogWindow.
 */
@Composable
fun TrackOptionsSheet(
    track: Track,
    onDismiss: () -> Unit,
    onPlayNext: (Track) -> Unit,
    onAddToQueue: (Track) -> Unit,
    onStartRadio: (Track) -> Unit,
    onGoToAlbum: ((String) -> Unit)? = null,
    castDeviceName: String? = null,
    onCastClick: (() -> Unit)? = null,
    onGoToArtist: ((String) -> Unit)? = null,
    onAddToPlaylist: ((Track) -> Unit)? = null,
    onRemoveFromPlaylist: ((Track) -> Unit)? = null,
    isDownloaded: Boolean = false,
    onDownload: ((Track) -> Unit)? = null,
    onDeleteDownload: ((Track) -> Unit)? = null,
    playbackSpeed: Float = 1.0f,
    onSetPlaybackSpeed: ((Float) -> Unit)? = null,
) {
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val initialFallbackPx = with(density) { 520.dp.toPx() }
    var sheetHeightPx by remember { mutableFloatStateOf(initialFallbackPx) }
    // openProgress: 0f = oculto abajo, 1f = completamente abierto
    val openProgress = remember { Animatable(0f) }
    val dragOffsetPx = remember { Animatable(0f) }
    var closing by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        openProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 270, easing = MenuSheetEnterEasing),
        )
    }

    fun requestClose(velocityPxPerSec: Float = 0f, afterClose: (() -> Unit)? = null) {
        if (closing) return
        closing = true
        scope.launch {
            if (velocityPxPerSec > 300f && sheetHeightPx > 1f) {
                launch {
                    openProgress.animateTo(
                        targetValue = 0f,
                        animationSpec = tween(durationMillis = 175, easing = MenuSheetExitEasing),
                    )
                }
                dragOffsetPx.animateTo(
                    targetValue = sheetHeightPx,
                    initialVelocity = velocityPxPerSec,
                    animationSpec = spring(
                        dampingRatio = 1.0f,
                        stiffness = 520f,
                    ),
                )
            } else {
                openProgress.animateTo(
                    targetValue = 0f,
                    animationSpec = tween(durationMillis = 205, easing = MenuSheetExitEasing),
                )
            }
            onDismiss()
            afterClose?.invoke()
        }
    }

    BackHandler(enabled = !closing) {
        requestClose()
    }

    val thumbUrl = remember(track.thumbs) {
        Thumb.pick(track.thumbs, 120)?.let { Thumb.sized(it, 180) }
    }
    val albumId = track.album?.id?.takeIf { it.isNotBlank() }
    val artistId = track.artists.firstOrNull { !it.id.isNullOrBlank() }?.id

    val dragFraction = (dragOffsetPx.value / sheetHeightPx.coerceAtLeast(1f)).coerceIn(0f, 1f)
    val effectiveVisibility = (openProgress.value * (1f - dragFraction * 0.85f)).coerceIn(0f, 1f)
    val sheetTranslationY = (1f - openProgress.value) * sheetHeightPx + dragOffsetPx.value
    val sheetScale = 0.965f + 0.035f * openProgress.value

    Box(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                // Bloquea toques al fondo y cierra suavemente al tocar el velo oscuro
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent()
                        val down = event.changes.firstOrNull()
                        if (down != null && down.pressed && !down.previousPressed) {
                            down.consume()
                            requestClose()
                        }
                    }
                }
            },
        contentAlignment = Alignment.BottomCenter,
    ) {
        // Velo oscuro animado
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = 0.66f * effectiveVisibility }
                .background(Color.Black),
        )

        val sheetShape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp)
        Column(
            modifier = Modifier
                .widthIn(max = 480.dp)
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
                .onSizeChanged { size ->
                    if (size.height > 0) {
                        sheetHeightPx = size.height.toFloat()
                    }
                }
                .graphicsLayer {
                    translationY = sheetTranslationY
                    scaleX = sheetScale
                    scaleY = sheetScale
                    alpha = (openProgress.value * 1.15f).coerceIn(0f, 1f)
                }
                .pointerInput(Unit) {
                    // Consumir toques dentro de la hoja para que no lleguen al velo
                    awaitPointerEventScope {
                        while (true) {
                            awaitPointerEvent()
                        }
                    }
                }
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
                        if (dragOffsetPx.value > sheetHeightPx * 0.22f || velocity > 1150f) {
                            requestClose(velocityPxPerSec = velocity.coerceAtLeast(0f))
                        } else {
                            scope.launch {
                                dragOffsetPx.animateTo(
                                    targetValue = 0f,
                                    animationSpec = spring(
                                        dampingRatio = 0.92f,
                                        stiffness = Spring.StiffnessMediumLow,
                                    ),
                                )
                            }
                        }
                    },
                )
                .clip(sheetShape)
                .background(GlassNavDefaults.GlassSurfaceColor.copy(alpha = 0.975f))
                .border(0.75.dp, Color.White.copy(alpha = 0.12f), sheetShape)
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(bottom = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Manija superior
            Box(
                modifier = Modifier
                    .padding(top = 10.dp, bottom = 6.dp)
                    .width(36.dp)
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(Color.White.copy(alpha = 0.26f)),
            )

            // Cabecera de la canción
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .clip(RoundedCornerShape(YtmRadii.Thumb))
                        .background(Color.White.copy(alpha = 0.08f)),
                    contentAlignment = Alignment.Center,
                ) {
                    if (thumbUrl != null) {
                        AsyncImage(
                            model = thumbUrl,
                            contentDescription = track.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        LucideIcon(glyph = Lucide.MUSIC, size = 20.sp, tint = YtmColors.TextFaint)
                    }
                }
                Spacer(Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = track.title,
                        fontFamily = YtmFonts.Inter,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 15.5.sp,
                        color = YtmColors.Text,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    val sub = buildString {
                        val artist = track.artistLine()
                        if (artist.isNotBlank()) append(artist)
                        track.durationSec?.let { d ->
                            if (isNotEmpty()) append(" • ")
                            append("${d / 60}:${(d % 60).toString().padStart(2, '0')}")
                        }
                    }
                    if (sub.isNotBlank()) {
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = sub,
                            fontFamily = YtmFonts.Inter,
                            fontSize = 13.sp,
                            color = YtmColors.TextDim,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            HorizontalDivider(
                color = Color.White.copy(alpha = 0.08f),
                modifier = Modifier.padding(vertical = 6.dp),
            )

            if (track.isEpisode && onSetPlaybackSpeed != null) {
                val speeds = listOf(0.75f, 1.0f, 1.25f, 1.5f, 1.75f, 2.0f)
                val accent = LocalYtmAccent.current
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 8.dp),
                ) {
                    Text(
                        text = androidx.compose.ui.res.stringResource(com.ytmrs.android.R.string.track_playback_speed),
                        fontFamily = YtmFonts.Inter,
                        fontWeight = FontWeight.Medium,
                        fontSize = 13.sp,
                        color = YtmColors.TextDim,
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        for (s in speeds) {
                            val selected = kotlin.math.abs(playbackSpeed - s) < 0.05f
                            val label = when {
                                kotlin.math.abs(s - 1.0f) < 0.05f -> "1x"
                                kotlin.math.abs(s - 2.0f) < 0.05f -> "2x"
                                kotlin.math.abs(s - 1.5f) < 0.05f -> "1.5x"
                                else -> "${s}x"
                            }
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (selected) accent.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.07f))
                                    .clickable { onSetPlaybackSpeed(s) }
                                    .padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = label,
                                    fontFamily = YtmFonts.Inter,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                    fontSize = 12.sp,
                                    color = if (selected) accent else YtmColors.Text,
                                )
                            }
                        }
                    }
                }
                HorizontalDivider(
                    color = Color.White.copy(alpha = 0.08f),
                    modifier = Modifier.padding(vertical = 6.dp),
                )
            }

            TrackOptionRow(
                glyph = Lucide.SKIP_FORWARD,
                label = androidx.compose.ui.res.stringResource(com.ytmrs.android.R.string.track_play_next),
                onClick = { requestClose { onPlayNext(track) } },
            )
            if (onCastClick != null) {
                val castLabel = if (!castDeviceName.isNullOrBlank()) {
                    androidx.compose.ui.res.stringResource(com.ytmrs.android.R.string.player_casting_to, castDeviceName)
                } else {
                    androidx.compose.ui.res.stringResource(com.ytmrs.android.R.string.player_cast)
                }
                TrackOptionRow(
                    glyph = Lucide.RADIO,
                    label = castLabel,
                    onClick = { requestClose { onCastClick() } },
                )
            }
            TrackOptionRow(
                glyph = Lucide.LIST_MUSIC,
                label = androidx.compose.ui.res.stringResource(com.ytmrs.android.R.string.track_add_queue),
                onClick = { requestClose { onAddToQueue(track) } },
            )
            TrackOptionRow(
                glyph = Lucide.RADIO,
                label = androidx.compose.ui.res.stringResource(com.ytmrs.android.R.string.track_start_radio),
                onClick = { requestClose { onStartRadio(track) } },
            )
            if (onAddToPlaylist != null) {
                TrackOptionRow(
                    glyph = Lucide.LIST_MUSIC,
                    label = androidx.compose.ui.res.stringResource(com.ytmrs.android.R.string.track_add_playlist),
                    onClick = { requestClose { onAddToPlaylist(track) } },
                )
            }
            if (onRemoveFromPlaylist != null) {
                TrackOptionRow(
                    glyph = Lucide.X,
                    label = androidx.compose.ui.res.stringResource(com.ytmrs.android.R.string.track_remove_playlist),
                    onClick = { requestClose { onRemoveFromPlaylist(track) } },
                )
            }
            if (isDownloaded && onDeleteDownload != null) {
                TrackOptionRow(
                    glyph = Lucide.TRASH_2,
                    label = androidx.compose.ui.res.stringResource(com.ytmrs.android.R.string.track_delete_download),
                    onClick = { requestClose { onDeleteDownload(track) } },
                )
            } else if (!isDownloaded && onDownload != null) {
                TrackOptionRow(
                    glyph = Lucide.DOWNLOAD,
                    label = androidx.compose.ui.res.stringResource(com.ytmrs.android.R.string.track_download),
                    onClick = { requestClose { onDownload(track) } },
                )
            }

            if ((albumId != null && onGoToAlbum != null) || (artistId != null && onGoToArtist != null)) {
                HorizontalDivider(
                    color = Color.White.copy(alpha = 0.08f),
                    modifier = Modifier.padding(vertical = 6.dp),
                )
            }

            if (albumId != null && onGoToAlbum != null) {
                TrackOptionRow(
                    glyph = Lucide.DISC_3,
                    label = androidx.compose.ui.res.stringResource(com.ytmrs.android.R.string.track_go_album),
                    onClick = { requestClose { onGoToAlbum(albumId) } },
                )
            }

            if (artistId != null && onGoToArtist != null) {
                TrackOptionRow(
                    glyph = Lucide.USER,
                    label = androidx.compose.ui.res.stringResource(com.ytmrs.android.R.string.track_go_artist),
                    onClick = { requestClose { onGoToArtist(artistId) } },
                )
            }
        }
    }
}

@Composable
private fun TrackOptionRow(
    glyph: String,
    label: String,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (pressed) 0.985f else 1f,
        animationSpec = tween(durationMillis = 110, easing = FastOutSlowInEasing),
    )
    val bgAlpha by animateFloatAsState(
        targetValue = if (pressed) 0.09f else 0f,
        animationSpec = tween(durationMillis = 110, easing = FastOutSlowInEasing),
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .background(Color.White.copy(alpha = bgAlpha))
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            )
            .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        LucideIcon(glyph = glyph, size = 20.sp, tint = YtmColors.Text)
        Spacer(Modifier.width(16.dp))
        Text(
            text = label,
            fontFamily = YtmFonts.Inter,
            fontWeight = FontWeight.Medium,
            fontSize = 15.sp,
            color = YtmColors.Text,
        )
    }
}

@Composable
fun TrackMenuButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.86f else 1f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMedium),
    )
    val bgAlpha by animateFloatAsState(
        targetValue = if (pressed) 0.16f else 0f,
        animationSpec = tween(durationMillis = 120),
    )
    Box(
        modifier = modifier
            .size(36.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(CircleShape)
            .background(Color.White.copy(alpha = bgAlpha))
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        LucideIcon(glyph = Lucide.ELLIPSIS_VERTICAL, size = 16.sp, tint = YtmColors.TextDim)
    }
}
