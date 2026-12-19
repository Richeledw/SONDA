package com.ytmrs.android.tv

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.ytmrs.android.R
import com.ytmrs.android.model.Thumb
import com.ytmrs.android.playback.PlayerUiState
import com.ytmrs.android.theme.LocalYtmAccent
import com.ytmrs.android.theme.Lucide
import com.ytmrs.android.theme.LucideIcon
import com.ytmrs.android.theme.PlayPauseVectorIcon
import com.ytmrs.android.theme.YtmColors
import com.ytmrs.android.theme.YtmFonts
import com.ytmrs.android.ui.LyricsUiState

@Composable
fun TvNowPlayingScreen(
    state: PlayerUiState,
    lyricsState: LyricsUiState,
    onTogglePlayPause: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onSeekBy: (Long) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val accent = LocalYtmAccent.current
    val track = state.currentTrack
    val artUrl = remember(track?.thumbs) {
        track?.thumbs?.let { Thumb.pick(it, 600)?.let { url -> Thumb.sized(url, 1080) } }
    }
    val activeSource = lyricsState.result?.sources?.firstOrNull()
    val lines = activeSource?.lines.orEmpty()
    val activeIdx = remember(lines, state.positionMs) {
        if (lines.isEmpty()) -1
        else lines.indexOfLast { it.startMs <= state.positionMs + 250L }
    }
    val lyricsListState = rememberLazyListState()
    LaunchedEffect(activeIdx) {
        if (activeIdx >= 0) {
            runCatching { lyricsListState.animateScrollToItem((activeIdx - 2).coerceAtLeast(0)) }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        accent.copy(alpha = 0.28f),
                        Color(0xFF0E0E12),
                        Color(0xFF09090C),
                    )
                )
            )
            .padding(horizontal = 44.dp, vertical = 32.dp),
    ) {
        if (track == null) {
            Column(
                modifier = Modifier.align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Text(
                    text = stringResource(R.string.nav_no_results),
                    fontFamily = YtmFonts.Inter,
                    fontSize = 22.sp,
                    color = YtmColors.TextDim,
                )
                TvFocusableSurface(
                    onClick = onBack,
                    modifier = Modifier.padding(top = 8.dp),
                    shape = RoundedCornerShape(24.dp),
                ) {
                    Text(
                        text = stringResource(R.string.nav_home),
                        fontFamily = YtmFonts.Inter,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 16.sp,
                        color = YtmColors.Text,
                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp),
                    )
                }
            }
            return@Box
        }

        Row(
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.spacedBy(44.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Columna izquierda: portada grande + metadatos + progreso + controles D-pad
            Column(
                modifier = Modifier
                    .weight(0.46f)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.Center,
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.76f)
                        .aspectRatio(1f)
                        .clip(RoundedCornerShape(22.dp))
                        .background(Color.White.copy(alpha = 0.08f)),
                ) {
                    if (artUrl != null) {
                        AsyncImage(
                            model = artUrl,
                            contentDescription = track.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }

                Spacer(Modifier.height(22.dp))
                Text(
                    text = track.title,
                    fontFamily = YtmFonts.Inter,
                    fontWeight = FontWeight.Bold,
                    fontSize = 28.sp,
                    color = YtmColors.Text,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = track.artistLine(),
                    fontFamily = YtmFonts.Inter,
                    fontSize = 18.sp,
                    color = YtmColors.TextDim,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )

                Spacer(Modifier.height(20.dp))
                // Barra de progreso pasiva + tiempos
                val dur = state.durationMs.coerceAtLeast(1L)
                val frac = (state.positionMs.toFloat() / dur.toFloat()).coerceIn(0f, 1f)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(Color.White.copy(alpha = 0.18f)),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(frac)
                            .clip(RoundedCornerShape(3.dp))
                            .background(accent),
                    )
                }
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = formatTvTime(state.positionMs),
                        fontFamily = YtmFonts.Inter,
                        fontSize = 13.sp,
                        color = YtmColors.TextDim,
                    )
                    Text(
                        text = formatTvTime(state.durationMs),
                        fontFamily = YtmFonts.Inter,
                        fontSize = 13.sp,
                        color = YtmColors.TextDim,
                    )
                }

                Spacer(Modifier.height(22.dp))
                // Controles de transporte enfocables por D-pad
                Row(
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TvFocusableSurface(
                        onClick = { onSeekBy(-10_000L) },
                        shape = CircleShape,
                        modifier = Modifier.size(52.dp),
                    ) {
                        LucideIcon(glyph = Lucide.CHEVRON_LEFT, size = 22.sp, tint = YtmColors.Text)
                    }
                    TvFocusableSurface(
                        onClick = onPrevious,
                        shape = CircleShape,
                        modifier = Modifier.size(56.dp),
                    ) {
                        LucideIcon(glyph = Lucide.SKIP_BACK, size = 24.sp, tint = YtmColors.Text)
                    }
                    TvFocusableSurface(
                        onClick = onTogglePlayPause,
                        shape = CircleShape,
                        backgroundColor = YtmColors.Text,
                        focusedBackgroundColor = accent,
                        modifier = Modifier.size(68.dp),
                    ) { focused ->
                        PlayPauseVectorIcon(
                            isPlaying = state.isPlaying,
                            size = 30.dp,
                            tint = if (focused) Color.White else YtmColors.OnText,
                        )
                    }
                    TvFocusableSurface(
                        onClick = onNext,
                        shape = CircleShape,
                        modifier = Modifier.size(56.dp),
                    ) {
                        LucideIcon(glyph = Lucide.SKIP_FORWARD, size = 24.sp, tint = YtmColors.Text)
                    }
                    TvFocusableSurface(
                        onClick = { onSeekBy(10_000L) },
                        shape = CircleShape,
                        modifier = Modifier.size(52.dp),
                    ) {
                        LucideIcon(glyph = Lucide.CHEVRON_RIGHT, size = 22.sp, tint = YtmColors.Text)
                    }
                }
            }

            // Columna derecha: letras sincronizadas tamaño TV (10-foot)
            Box(
                modifier = Modifier
                    .weight(0.54f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(24.dp))
                    .background(Color.White.copy(alpha = 0.04f))
                    .padding(horizontal = 28.dp, vertical = 20.dp),
            ) {
                if (lines.isEmpty()) {
                    Text(
                        text = stringResource(R.string.player_no_lyrics),
                        fontFamily = YtmFonts.Inter,
                        fontSize = 20.sp,
                        color = YtmColors.TextFaint,
                        modifier = Modifier.align(Alignment.Center),
                    )
                } else {
                    LazyColumn(
                        state = lyricsListState,
                        contentPadding = PaddingValues(vertical = 48.dp),
                        verticalArrangement = Arrangement.spacedBy(18.dp),
                    ) {
                        itemsIndexed(lines) { idx, line ->
                            val isActive = idx == activeIdx
                            Text(
                                text = line.text,
                                fontFamily = YtmFonts.Inter,
                                fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
                                fontSize = if (isActive) 28.sp else 21.sp,
                                lineHeight = if (isActive) 36.sp else 28.sp,
                                color = if (isActive) YtmColors.Text else YtmColors.Text.copy(alpha = 0.36f),
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun formatTvTime(ms: Long): String {
    val totalSec = (ms.coerceAtLeast(0L) / 1000L)
    val mins = totalSec / 60L
    val secs = totalSec % 60L
    return "%d:%02d".format(mins, secs)
}
