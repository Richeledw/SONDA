package com.ytmrs.android.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import com.ytmrs.android.model.ArtistPage
import com.ytmrs.android.model.Card
import com.ytmrs.android.model.CollectionPage
import com.ytmrs.android.model.MoodPage
import com.ytmrs.android.model.ShelfKind
import com.ytmrs.android.model.Thumb
import com.ytmrs.android.model.Track
import com.ytmrs.android.theme.LocalYtmAccent
import com.ytmrs.android.theme.Lucide
import com.ytmrs.android.theme.LucideIcon
import com.ytmrs.android.theme.StringsEs
import com.ytmrs.android.theme.YtmColors
import com.ytmrs.android.theme.YtmFonts
import com.ytmrs.android.theme.YtmRadii

@Composable
fun DetailHostScreen(
    state: DetailUiState,
    currentPlayingId: String?,
    savedAlbumIds: Set<String> = emptySet(),
    savedPlaylistIds: Set<String> = emptySet(),
    onBack: () -> Unit,
    onRetry: () -> Unit,
    onLoadMorePlaylist: () -> Unit,
    onPlayTracks: (List<Track>, Int) -> Unit,
    onShuffleTracks: (List<Track>) -> Unit,
    onOpenCard: (Card) -> Unit,
    onTrackMenu: ((Track) -> Unit)? = null,
    onOwnedTrackMenu: ((CollectionPage, Int, Track, String) -> Unit)? = null,
    onToggleSaveCollection: ((CollectionPage, Boolean) -> Unit)? = null,
    onDownloadAll: ((CollectionPage) -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val accent = LocalYtmAccent.current

    Column(modifier = modifier.fillMaxSize()) {
        // Barra superior de navegación atrás
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onBack),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.08f)),
                    contentAlignment = Alignment.Center,
                ) {
                    LucideIcon(glyph = Lucide.CHEVRON_LEFT, size = 20.sp, tint = YtmColors.Text)
                }
            }
            Spacer(Modifier.width(12.dp))
            Text(
                text = state.collection?.title
                    ?: state.artist?.name
                    ?: state.mood?.let { StringsEs.browseLabel(it.title) }
                    ?: "",
                fontFamily = YtmFonts.Inter,
                fontWeight = FontWeight.SemiBold,
                fontSize = 16.sp,
                color = YtmColors.Text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        when {
            state.isLoading -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator(
                            color = accent,
                            strokeWidth = 2.5.dp,
                            modifier = Modifier.size(30.dp),
                        )
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = StringsEs.LOADING,
                            fontFamily = YtmFonts.Inter,
                            fontSize = 15.sp,
                            color = YtmColors.TextDim,
                        )
                    }
                }
            }

            state.error != null -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = StringsEs.LOAD_FAILED,
                            fontFamily = YtmFonts.Inter,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 16.sp,
                            color = YtmColors.Text,
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = androidx.compose.ui.res.stringResource(com.ytmrs.android.R.string.err_prefix, state.error.orEmpty()),
                            fontFamily = YtmFonts.Inter,
                            fontSize = 13.sp,
                            color = YtmColors.TextDim,
                        )
                        Spacer(Modifier.height(16.dp))
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(20.dp))
                                .background(YtmColors.Text)
                                .clickable(onClick = onRetry)
                                .padding(horizontal = 20.dp, vertical = 10.dp),
                        ) {
                            Text(
                                text = StringsEs.TRY_AGAIN,
                                fontFamily = YtmFonts.Inter,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 14.sp,
                                color = YtmColors.OnText,
                            )
                        }
                    }
                }
            }

            state.collection != null -> CollectionBody(
                collection = state.collection,
                currentPlayingId = currentPlayingId,
                savedAlbumIds = savedAlbumIds,
                savedPlaylistIds = savedPlaylistIds,
                accent = accent,
                isLoadingMore = state.isLoadingMore,
                onLoadMore = onLoadMorePlaylist,
                onPlayTracks = onPlayTracks,
                onShuffleTracks = onShuffleTracks,
                onTrackMenu = onTrackMenu,
                onOwnedTrackMenu = onOwnedTrackMenu,
                onToggleSaveCollection = onToggleSaveCollection,
                onDownloadAll = onDownloadAll,
            )

            state.mood != null -> MoodBody(
                mood = state.mood,
                onCardClick = onOpenCard,
                onPlayTracks = onPlayTracks,
                onTrackMenu = onTrackMenu,
            )

            state.artist != null -> ArtistBody(
                artist = state.artist,
                currentPlayingId = currentPlayingId,
                accent = accent,
                onPlayTracks = onPlayTracks,
                onOpenCard = onOpenCard,
                onTrackMenu = onTrackMenu,
            )

            else -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = StringsEs.NO_RESULTS,
                        fontFamily = YtmFonts.Inter,
                        fontSize = 15.sp,
                        color = YtmColors.TextDim,
                    )
                }
            }
        }
    }
}

@Composable
private fun CollectionBody(
    collection: CollectionPage,
    currentPlayingId: String?,
    savedAlbumIds: Set<String>,
    savedPlaylistIds: Set<String>,
    accent: Color,
    isLoadingMore: Boolean,
    onLoadMore: () -> Unit,
    onPlayTracks: (List<Track>, Int) -> Unit,
    onShuffleTracks: (List<Track>) -> Unit,
    onTrackMenu: ((Track) -> Unit)? = null,
    onOwnedTrackMenu: ((CollectionPage, Int, Track, String) -> Unit)? = null,
    onToggleSaveCollection: ((CollectionPage, Boolean) -> Unit)? = null,
    onDownloadAll: ((CollectionPage) -> Unit)? = null,
) {
    var confirmRemoveLibrary by remember { mutableStateOf(false) }
    val cleanId = collection.id.removePrefix("VL")
    val isAutoList = cleanId == "LM" || cleanId == "SE"
    val canSaveToLibrary = !isAutoList && (if (collection.isAlbum) collection.saveId != null else !collection.owned)
    val isSaved = if (collection.isAlbum) cleanId in savedAlbumIds else cleanId in savedPlaylistIds
    val thumbUrl = remember(collection.thumbs) {
        Thumb.pick(collection.thumbs, 300)?.let { Thumb.sized(it, 600) }
    }
    val listState = rememberLazyListState()
    val shouldLoadMore by remember {
        derivedStateOf {
            val last = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            val total = listState.layoutInfo.totalItemsCount
            total > 0 && last >= total - 3
        }
    }
    LaunchedEffect(shouldLoadMore) {
        if (shouldLoadMore && collection.continuation != null && !isLoadingMore) {
            onLoadMore()
        }
    }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item(key = "header") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    modifier = Modifier
                        .size(200.dp)
                        .clip(RoundedCornerShape(YtmRadii.Cover))
                        .background(YtmColors.Surface),
                    contentAlignment = Alignment.Center,
                ) {
                    if (thumbUrl != null) {
                        AsyncImage(
                            model = thumbUrl,
                            contentDescription = collection.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        LucideIcon(glyph = Lucide.MUSIC, size = 36.sp, tint = YtmColors.TextFaint)
                    }
                }
                Spacer(Modifier.height(14.dp))
                Text(
                    text = collection.title,
                    fontFamily = YtmFonts.Inter,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 22.sp,
                    color = YtmColors.Text,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (collection.subtitle.isNotBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = collection.subtitle,
                        fontFamily = YtmFonts.Inter,
                        fontSize = 13.5.sp,
                        color = YtmColors.TextDim,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.height(14.dp))
                val context = androidx.compose.ui.platform.LocalContext.current
                val resumeIndex = remember(collection.id, collection.tracks, currentPlayingId) {
                    if (collection.isAlbum) {
                        -1
                    } else {
                        val savedId = com.ytmrs.android.playback.PlaylistProgressStore.lastTrackId(context, collection.id)
                        if (savedId != null) {
                            collection.tracks.indexOfFirst { it.id == savedId }.takeIf { it > 0 } ?: -1
                        } else {
                            -1
                        }
                    }
                }
                val playCollectionTracks: (List<Track>, Int) -> Unit = { tracks, idx ->
                    if (!collection.isAlbum) {
                        tracks.getOrNull(idx)?.let { t ->
                            com.ytmrs.android.playback.PlaylistProgressStore.save(context, collection.id, t.id)
                        }
                    }
                    onPlayTracks(tracks, idx)
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(22.dp))
                            .background(YtmColors.Text)
                            .clickable(enabled = collection.tracks.isNotEmpty()) {
                                playCollectionTracks(collection.tracks, 0)
                            }
                            .padding(horizontal = 20.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        LucideIcon(glyph = Lucide.PLAY, size = 16.sp, tint = YtmColors.OnText)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = StringsEs.PLAY,
                            fontFamily = YtmFonts.Inter,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.sp,
                            color = YtmColors.OnText,
                        )
                    }

                    if (resumeIndex > 0) {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(22.dp))
                                .background(accent.copy(alpha = 0.22f))
                                .border(1.dp, accent.copy(alpha = 0.55f), RoundedCornerShape(22.dp))
                                .clickable {
                                    playCollectionTracks(collection.tracks, resumeIndex)
                                }
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            LucideIcon(glyph = Lucide.PLAY, size = 15.sp, tint = YtmColors.Text)
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = androidx.compose.ui.res.stringResource(com.ytmrs.android.R.string.playlist_resume),
                                fontFamily = YtmFonts.Inter,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 14.sp,
                                color = YtmColors.Text,
                            )
                        }
                    }

                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(22.dp))
                            .background(Color.White.copy(alpha = 0.10f))
                            .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(22.dp))
                            .clickable(enabled = collection.tracks.isNotEmpty()) {
                                onShuffleTracks(collection.tracks)
                            }
                            .padding(horizontal = 18.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        LucideIcon(glyph = Lucide.SHUFFLE, size = 16.sp, tint = YtmColors.Text)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = StringsEs.SHUFFLE,
                            fontFamily = YtmFonts.Inter,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.sp,
                            color = YtmColors.Text,
                        )
                    }
                }
                if ((canSaveToLibrary && onToggleSaveCollection != null) || (collection.tracks.isNotEmpty() && onDownloadAll != null)) {
                    Spacer(Modifier.height(10.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (canSaveToLibrary && onToggleSaveCollection != null) {
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(22.dp))
                                    .background(
                                        if (isSaved) accent.copy(alpha = 0.18f) else Color.White.copy(alpha = 0.08f),
                                    )
                                    .border(
                                        1.dp,
                                        if (isSaved) accent.copy(alpha = 0.55f) else Color.White.copy(alpha = 0.12f),
                                        RoundedCornerShape(22.dp),
                                    )
                                    .clickable {
                                        if (isSaved) {
                                            confirmRemoveLibrary = true
                                        } else {
                                            onToggleSaveCollection(collection, true)
                                        }
                                    }
                                    .padding(horizontal = 16.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                LucideIcon(
                                    glyph = if (isSaved) Lucide.X else Lucide.LIBRARY,
                                    size = 15.sp,
                                    tint = if (isSaved) accent else YtmColors.Text,
                                )
                                Spacer(Modifier.width(7.dp))
                                Text(
                                    text = if (isSaved) androidx.compose.ui.res.stringResource(com.ytmrs.android.R.string.ui_remove_library) else androidx.compose.ui.res.stringResource(com.ytmrs.android.R.string.ui_save_library),
                                    fontFamily = YtmFonts.Inter,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 13.sp,
                                    color = if (isSaved) accent else YtmColors.Text,
                                )
                            }
                        }

                        if (collection.tracks.isNotEmpty() && onDownloadAll != null) {
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(22.dp))
                                    .background(Color.White.copy(alpha = 0.08f))
                                    .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(22.dp))
                                    .clickable { onDownloadAll(collection) }
                                    .padding(horizontal = 16.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                LucideIcon(glyph = Lucide.DOWNLOAD, size = 15.sp, tint = YtmColors.Text)
                                Spacer(Modifier.width(7.dp))
                                Text(
                                    text = androidx.compose.ui.res.stringResource(com.ytmrs.android.R.string.detail_download_all),
                                    fontFamily = YtmFonts.Inter,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 13.sp,
                                    color = YtmColors.Text,
                                )
                            }
                        }
                    }
                }
            }
        }

        itemsIndexed(collection.tracks, key = { idx, t -> "${t.id}_$idx" }) { idx, track ->
            val isCurrent = track.id == currentPlayingId
            val rowContext = androidx.compose.ui.platform.LocalContext.current
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(YtmRadii.Thumb))
                    .background(if (isCurrent) Color.White.copy(alpha = 0.08f) else Color.Transparent)
                    .clickable {
                        if (!collection.isAlbum) {
                            com.ytmrs.android.playback.PlaylistProgressStore.save(rowContext, collection.id, track.id)
                        }
                        onPlayTracks(collection.tracks, idx)
                    }
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "${idx + 1}",
                    fontFamily = YtmFonts.Inter,
                    fontSize = 13.sp,
                    color = if (isCurrent) accent else YtmColors.TextFaint,
                    modifier = Modifier.width(28.dp),
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = track.title,
                        fontFamily = YtmFonts.Inter,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.5.sp,
                        color = if (isCurrent) accent else YtmColors.Text,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    val artists = track.artistLine()
                    if (artists.isNotBlank()) {
                        Text(
                            text = artists,
                            fontFamily = YtmFonts.Inter,
                            fontSize = 12.5.sp,
                            color = YtmColors.TextDim,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                if (track.durationSec != null) {
                    Text(
                        text = "${track.durationSec / 60}:${(track.durationSec % 60).toString().padStart(2, '0')}",
                        fontFamily = YtmFonts.Inter,
                        fontSize = 12.sp,
                        color = YtmColors.TextDim,
                    )
                }
                val epProg = EpisodeProgressStore.get(track.id)
                if (track.isEpisode && epProg != null) {
                    Spacer(Modifier.width(6.dp))
                    if (epProg.played) {
                        Text(
                            text = androidx.compose.ui.res.stringResource(com.ytmrs.android.R.string.detail_played),
                            fontFamily = YtmFonts.Inter,
                            fontWeight = FontWeight.Medium,
                            fontSize = 10.sp,
                            color = accent,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(accent.copy(alpha = 0.16f))
                                .padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                    } else if (epProg.positionMs > 5_000L && epProg.durationMs > 0L) {
                        val remMin = ((epProg.durationMs - epProg.positionMs) / 60_000L).coerceAtLeast(1L)
                        Text(
                            text = androidx.compose.ui.res.stringResource(com.ytmrs.android.R.string.detail_min_remaining, remMin),
                            fontFamily = YtmFonts.Inter,
                            fontSize = 10.5.sp,
                            color = YtmColors.TextDim,
                        )
                    }
                }
                if (onTrackMenu != null) {
                    val setId = if (collection.owned) collection.setIds.getOrNull(idx) else null
                    TrackMenuButton(
                        onClick = {
                            if (setId != null && onOwnedTrackMenu != null) {
                                onOwnedTrackMenu(collection, idx, track, setId)
                            } else {
                                onTrackMenu(track)
                            }
                        },
                    )
                }
            }
        }

        if (isLoadingMore) {
            item(key = "more") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = StringsEs.LOADING,
                        fontFamily = YtmFonts.Inter,
                        fontSize = 13.sp,
                        color = YtmColors.TextFaint,
                    )
                }
            }
        }
    }

    if (confirmRemoveLibrary && onToggleSaveCollection != null) {
        AlertDialog(
            onDismissRequest = { confirmRemoveLibrary = false },
            containerColor = YtmColors.Menu,
            titleContentColor = YtmColors.Text,
            textContentColor = YtmColors.TextDim,
            title = {
                Text(
                    text = androidx.compose.ui.res.stringResource(com.ytmrs.android.R.string.detail_remove_library_title),
                    fontFamily = YtmFonts.Inter,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                )
            },
            text = {
                Text(
                    text = androidx.compose.ui.res.stringResource(com.ytmrs.android.R.string.detail_remove_library_msg, collection.title),
                    fontFamily = YtmFonts.Inter,
                    fontSize = 13.5.sp,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmRemoveLibrary = false
                        onToggleSaveCollection(collection, false)
                    },
                ) {
                    Text(androidx.compose.ui.res.stringResource(com.ytmrs.android.R.string.action_remove), color = accent)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmRemoveLibrary = false }) {
                    Text(androidx.compose.ui.res.stringResource(com.ytmrs.android.R.string.action_cancel), color = YtmColors.TextDim)
                }
            },
        )
    }
}

@Composable
private fun ArtistBody(
    artist: ArtistPage,
    currentPlayingId: String?,
    accent: Color,
    onPlayTracks: (List<Track>, Int) -> Unit,
    onOpenCard: (Card) -> Unit,
    onTrackMenu: ((Track) -> Unit)? = null,
) {
    val bannerUrl = remember(artist.banner) {
        Thumb.pick(artist.banner, 400)?.let { Thumb.sized(it, 800) }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 8.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        item(key = "artist_header") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    modifier = Modifier
                        .size(140.dp)
                        .clip(CircleShape)
                        .background(YtmColors.Surface),
                    contentAlignment = Alignment.Center,
                ) {
                    if (bannerUrl != null) {
                        AsyncImage(
                            model = bannerUrl,
                            contentDescription = artist.name,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        LucideIcon(glyph = Lucide.USER, size = 40.sp, tint = YtmColors.TextFaint)
                    }
                }
                Spacer(Modifier.height(12.dp))
                Text(
                    text = artist.name,
                    fontFamily = YtmFonts.Inter,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 24.sp,
                    color = YtmColors.Text,
                )
                if (!artist.subscribers.isNullOrBlank()) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = artist.subscribers,
                        fontFamily = YtmFonts.Inter,
                        fontSize = 13.sp,
                        color = YtmColors.TextDim,
                    )
                }
            }
        }

        if (artist.topSongs.isNotEmpty()) {
            item(key = "top_songs_title") {
                Text(
                    text = StringsEs.TOP_SONGS,
                    fontFamily = YtmFonts.Inter,
                    fontWeight = FontWeight.Bold,
                    fontSize = 20.sp,
                    color = YtmColors.Text,
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
            }
            itemsIndexed(artist.topSongs, key = { idx, t -> "top_${t.id}_$idx" }) { idx, track ->
                val isCurrent = track.id == currentPlayingId
                val thumbUrl = remember(track.thumbs) {
                    Thumb.pick(track.thumbs, 60)?.let { Thumb.sized(it, 120) }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .clip(RoundedCornerShape(YtmRadii.Thumb))
                        .background(if (isCurrent) Color.White.copy(alpha = 0.08f) else Color.Transparent)
                        .clickable { onPlayTracks(artist.topSongs, idx) }
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(RoundedCornerShape(YtmRadii.Thumb))
                            .background(YtmColors.Surface),
                    ) {
                        if (thumbUrl != null) {
                            AsyncImage(
                                model = thumbUrl,
                                contentDescription = track.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = track.title,
                            fontFamily = YtmFonts.Inter,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.5.sp,
                            color = if (isCurrent) accent else YtmColors.Text,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = track.artistLine(),
                            fontFamily = YtmFonts.Inter,
                            fontSize = 12.5.sp,
                            color = YtmColors.TextDim,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (onTrackMenu != null) {
                        TrackMenuButton(onClick = { onTrackMenu(track) })
                    }
                }
            }
        }

        if (artist.albums.isNotEmpty()) {
            item(key = "artist_albums") {
                ArtistCardShelf(
                    title = StringsEs.ALBUMS_SINGLES,
                    cards = artist.albums,
                    onOpenCard = onOpenCard,
                )
            }
        }

        if (artist.similar.isNotEmpty()) {
            item(key = "artist_similar") {
                ArtistCardShelf(
                    title = StringsEs.SIMILAR_ARTISTS,
                    cards = artist.similar,
                    onOpenCard = onOpenCard,
                )
            }
        }
    }
}

@Composable
private fun ArtistCardShelf(
    title: String,
    cards: List<Card>,
    onOpenCard: (Card) -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = title,
            fontFamily = YtmFonts.Inter,
            fontWeight = FontWeight.Bold,
            fontSize = 20.sp,
            color = YtmColors.Text,
            modifier = Modifier.padding(horizontal = 16.dp),
        )
        Spacer(Modifier.height(10.dp))
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            items(cards) { card ->
                val thumbUrl = remember(card.thumbs) {
                    Thumb.pick(card.thumbs, 180)?.let { Thumb.sized(it, 360) }
                }
                Column(
                    modifier = Modifier
                        .width(150.dp)
                        .clip(RoundedCornerShape(YtmRadii.Card))
                        .clickable { onOpenCard(card) },
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(1f)
                            .clip(if (card.round) CircleShape else RoundedCornerShape(YtmRadii.Card))
                            .background(YtmColors.Surface),
                    ) {
                        if (thumbUrl != null) {
                            AsyncImage(
                                model = thumbUrl,
                                contentDescription = card.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = card.title,
                        fontFamily = YtmFonts.Inter,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.sp,
                        color = YtmColors.Text,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (card.subtitle.isNotBlank()) {
                        Text(
                            text = card.subtitle,
                            fontFamily = YtmFonts.Inter,
                            fontSize = 12.sp,
                            color = YtmColors.TextDim,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MoodBody(
    mood: MoodPage,
    onCardClick: (Card) -> Unit,
    onPlayTracks: (List<Track>, Int) -> Unit,
    onTrackMenu: ((Track) -> Unit)? = null,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 8.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(26.dp),
    ) {
        items(
            items = mood.shelves,
            key = { "${it.title}_${it.hashCode()}" },
        ) { shelf ->
            val tracks = (shelf.kind as? ShelfKind.Songs)?.tracks.orEmpty()
            ShelfSection(
                shelf = shelf,
                onCardClick = onCardClick,
                onTrackClick = { t ->
                    val idx = tracks.indexOfFirst { it.id == t.id }.coerceAtLeast(0)
                    onPlayTracks(tracks.ifEmpty { listOf(t) }, idx)
                },
                onTrackMenu = onTrackMenu,
            )
        }
    }
}
