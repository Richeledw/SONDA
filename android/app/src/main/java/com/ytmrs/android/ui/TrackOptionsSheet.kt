package com.ytmrs.android.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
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

/**
 * Hoja inferior de opciones para una canción (`⋮`), replicando el orden y los textos
 * exactos de escritorio (`widgets.rs` -> `song_actions_rest` + `locales/es-ES/`).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrackOptionsSheet(
    track: Track,
    onDismiss: () -> Unit,
    onPlayNext: (Track) -> Unit,
    onAddToQueue: (Track) -> Unit,
    onStartRadio: (Track) -> Unit,
    onGoToAlbum: ((String) -> Unit)? = null,
    onGoToArtist: ((String) -> Unit)? = null,
    onAddToPlaylist: ((Track) -> Unit)? = null,
    onRemoveFromPlaylist: ((Track) -> Unit)? = null,
    isDownloaded: Boolean = false,
    onDownload: ((Track) -> Unit)? = null,
    onDeleteDownload: ((Track) -> Unit)? = null,
    playbackSpeed: Float = 1.0f,
    onSetPlaybackSpeed: ((Float) -> Unit)? = null,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val thumbUrl = remember(track.thumbs) {
        Thumb.pick(track.thumbs, 120)?.let { Thumb.sized(it, 180) }
    }
    val albumId = track.album?.id?.takeIf { it.isNotBlank() }
    val artistId = track.artists.firstOrNull { !it.id.isNullOrBlank() }?.id

    BackHandler(enabled = true) { onDismiss() }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        sheetMaxWidth = 480.dp,
        containerColor = GlassNavDefaults.GlassSurfaceColor.copy(alpha = 0.92f),
        contentColor = YtmColors.Text,
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(top = 10.dp, bottom = 6.dp)
                    .width(36.dp)
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(Color.White.copy(alpha = 0.22f)),
            )
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(bottom = 16.dp),
        ) {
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
                onClick = {
                    onDismiss()
                    onPlayNext(track)
                },
            )
            TrackOptionRow(
                glyph = Lucide.LIST_MUSIC,
                label = androidx.compose.ui.res.stringResource(com.ytmrs.android.R.string.track_add_queue),
                onClick = {
                    onDismiss()
                    onAddToQueue(track)
                },
            )
            TrackOptionRow(
                glyph = Lucide.RADIO,
                label = androidx.compose.ui.res.stringResource(com.ytmrs.android.R.string.track_start_radio),
                onClick = {
                    onDismiss()
                    onStartRadio(track)
                },
            )
            if (onAddToPlaylist != null) {
                TrackOptionRow(
                    glyph = Lucide.LIST_MUSIC,
                    label = androidx.compose.ui.res.stringResource(com.ytmrs.android.R.string.track_add_playlist),
                    onClick = {
                        onDismiss()
                        onAddToPlaylist(track)
                    },
                )
            }
            if (onRemoveFromPlaylist != null) {
                TrackOptionRow(
                    glyph = Lucide.X,
                    label = androidx.compose.ui.res.stringResource(com.ytmrs.android.R.string.track_remove_playlist),
                    onClick = {
                        onDismiss()
                        onRemoveFromPlaylist(track)
                    },
                )
            }
            if (isDownloaded && onDeleteDownload != null) {
                TrackOptionRow(
                    glyph = Lucide.TRASH_2,
                    label = androidx.compose.ui.res.stringResource(com.ytmrs.android.R.string.track_delete_download),
                    onClick = {
                        onDismiss()
                        onDeleteDownload(track)
                    },
                )
            } else if (!isDownloaded && onDownload != null) {
                TrackOptionRow(
                    glyph = Lucide.DOWNLOAD,
                    label = androidx.compose.ui.res.stringResource(com.ytmrs.android.R.string.track_download),
                    onClick = {
                        onDismiss()
                        onDownload(track)
                    },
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
                    onClick = {
                        onDismiss()
                        onGoToAlbum(albumId)
                    },
                )
            }

            if (artistId != null && onGoToArtist != null) {
                TrackOptionRow(
                    glyph = Lucide.USER,
                    label = androidx.compose.ui.res.stringResource(com.ytmrs.android.R.string.track_go_artist),
                    onClick = {
                        onDismiss()
                        onGoToArtist(artistId)
                    },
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
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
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
    Box(
        modifier = modifier
            .size(36.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        LucideIcon(glyph = Lucide.ELLIPSIS_VERTICAL, size = 16.sp, tint = YtmColors.TextDim)
    }
}
