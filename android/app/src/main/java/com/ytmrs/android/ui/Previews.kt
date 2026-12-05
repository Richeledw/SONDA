package com.ytmrs.android.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.tooling.preview.PreviewFontScale
import androidx.compose.ui.tooling.preview.PreviewScreenSizes
import androidx.compose.ui.unit.dp
import com.ytmrs.android.model.Link
import com.ytmrs.android.model.LyricLine
import com.ytmrs.android.model.LyricsResult
import com.ytmrs.android.model.LyricsSource
import com.ytmrs.android.model.Track
import com.ytmrs.android.playback.PlayerUiState
import com.ytmrs.android.playback.RepeatMode
import com.ytmrs.android.theme.YtmColors
import com.ytmrs.android.theme.YtmTheme

private val sampleTrack = Track(
    id = "sample123",
    title = "El Fin del Mundo (con Axolotes Mexicanos)",
    artists = listOf(Link("La La Love You", null)),
    album = Link("El Fin del Mundo", null),
    durationSec = 188,
)

private val samplePlayerState = PlayerUiState(
    currentTrack = sampleTrack,
    queue = listOf(sampleTrack),
    queueIndex = 0,
    isPlaying = true,
    positionMs = 45_000L,
    durationMs = 188_000L,
)

private val sampleLyricsState = LyricsUiState(
    isLoading = false,
    result = LyricsResult(
        videoId = "sample123",
        sources = listOf(
            LyricsSource(
                providerName = "LRCLib",
                synced = true,
                lines = listOf(
                    LyricLine(0L, 4_000L, "Hola, yo", instrumental = false),
                    LyricLine(4_000L, 9_000L, "Venía a decirte que bailaras a mi lado", instrumental = false),
                ),
            ),
        ),
    ),
)

@PreviewScreenSizes
@PreviewFontScale
@Composable
private fun PreviewTabSelector() {
    YtmTheme {
        androidx.compose.foundation.layout.Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(YtmColors.Bg)
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier.padding(13.dp),
                contentAlignment = androidx.compose.ui.Alignment.Center,
            ) {
                com.ytmrs.android.theme.LucideIcon(
                    glyph = com.ytmrs.android.theme.Lucide.CHEVRON_DOWN,
                    size = androidx.compose.ui.unit.TextUnit(22f, androidx.compose.ui.unit.TextUnitType.Sp),
                    tint = YtmColors.Text,
                )
            }
            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = androidx.compose.ui.Alignment.Center,
            ) {
                NowPlayingTabSelector(
                    activeTab = NowPlayingTab.ART,
                    onSelectTab = {},
                )
            }
            Box(
                modifier = Modifier.padding(13.dp),
                contentAlignment = androidx.compose.ui.Alignment.Center,
            ) {
                com.ytmrs.android.theme.LucideIcon(
                    glyph = com.ytmrs.android.theme.Lucide.ELLIPSIS_VERTICAL,
                    size = androidx.compose.ui.unit.TextUnit(20f, androidx.compose.ui.unit.TextUnitType.Sp),
                    tint = YtmColors.Text,
                )
            }
        }
    }
}

@PreviewScreenSizes
@PreviewFontScale
@Composable
private fun PreviewMiniPlayer() {
    YtmTheme {
        Box(modifier = Modifier.background(YtmColors.Bg)) {
            PlayerBar(
                state = samplePlayerState,
                accent = Color(0xFFFF3048),
                accentControls = false,
                alwaysShowSeek = true,
                frostedGlass = true,
                onOpenNowPlaying = {},
                onOpenQueue = {},
                onPlayPause = {},
                onNext = {},
                onPrevious = {},
                onSeekTo = {},
            )
        }
    }
}

@PreviewScreenSizes
@PreviewFontScale
@Composable
private fun PreviewNowPlayingFull() {
    YtmTheme {
        NowPlayingScreen(
            state = samplePlayerState,
            lyricsState = sampleLyricsState,
            accent = Color(0xFFFF3048),
            onClose = {},
            onPlayPause = {},
            onNext = {},
            onPrevious = {},
            onSeekTo = {},
            onToggleShuffle = {},
            onCycleRepeat = {},
            onJumpToQueue = {},
            onRemoveFromQueue = {},
            onClearQueue = {},
            onSelectLyricsSource = {},
        )
    }
}
