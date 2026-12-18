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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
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
import com.ytmrs.android.model.Card
import com.ytmrs.android.model.SearchFilter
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
private fun SearchFilter.localizedLabel(): String = when (this) {
    SearchFilter.ALL -> androidx.compose.ui.res.stringResource(com.ytmrs.android.R.string.search_filter_all)
    SearchFilter.SONGS -> androidx.compose.ui.res.stringResource(com.ytmrs.android.R.string.search_filter_songs)
    SearchFilter.ALBUMS -> androidx.compose.ui.res.stringResource(com.ytmrs.android.R.string.search_filter_albums)
    SearchFilter.ARTISTS -> androidx.compose.ui.res.stringResource(com.ytmrs.android.R.string.search_filter_artists)
    SearchFilter.PLAYLISTS -> androidx.compose.ui.res.stringResource(com.ytmrs.android.R.string.library_playlists)
    SearchFilter.COMMUNITY -> androidx.compose.ui.res.stringResource(com.ytmrs.android.R.string.search_filter_community)
    SearchFilter.VIDEOS -> androidx.compose.ui.res.stringResource(com.ytmrs.android.R.string.search_filter_videos)
    SearchFilter.PODCASTS -> androidx.compose.ui.res.stringResource(com.ytmrs.android.R.string.nav_podcasts)
}

private val ORDERED_FILTERS = listOf(
    SearchFilter.ALL,
    SearchFilter.SONGS,
    SearchFilter.VIDEOS,
    SearchFilter.ALBUMS,
    SearchFilter.ARTISTS,
    SearchFilter.PLAYLISTS,
    SearchFilter.PODCASTS,
    SearchFilter.COMMUNITY,
)

@Composable
fun SearchScreen(
    state: SearchUiState,
    currentPlayingId: String?,
    onSelectFilter: (SearchFilter) -> Unit,
    onSuggestionClick: (String) -> Unit,
    onRetry: () -> Unit,
    onTrackClick: (Track, Track?) -> Unit,
    onCardClick: (Card) -> Unit,
    onTrackMenu: ((Track) -> Unit)? = null,
    onRemoveHistory: ((String) -> Unit)? = null,
    onClearHistory: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val accent = LocalYtmAccent.current

    Column(modifier = modifier.fillMaxSize()) {
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(ORDERED_FILTERS) { filter ->
                val selected = filter == state.filter
                val bg = if (selected) YtmColors.Text else Color.White.copy(alpha = 0.09f)
                val fg = if (selected) YtmColors.OnText else YtmColors.Text
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(YtmRadii.Chip))
                        .background(bg)
                        .border(
                            width = 1.dp,
                            color = Color.White.copy(alpha = if (selected) 0f else 0.08f),
                            shape = RoundedCornerShape(YtmRadii.Chip),
                        )
                        .clickable { onSelectFilter(filter) }
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                ) {
                    Text(
                        text = filter.localizedLabel(),
                        fontFamily = YtmFonts.Inter,
                        fontWeight = FontWeight.Medium,
                        fontSize = 13.sp,
                        color = fg,
                        maxLines = 1,
                    )
                }
            }
        }

        if (state.suggestions.isNotEmpty() && !state.isLoading) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(vertical = 6.dp, horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                items(state.suggestions) { suggestion ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(YtmRadii.Thumb))
                            .clickable { onSuggestionClick(suggestion) }
                            .padding(horizontal = 10.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        LucideIcon(glyph = Lucide.SEARCH, size = 16.sp, tint = YtmColors.TextDim)
                        Spacer(Modifier.width(12.dp))
                        Text(
                            text = suggestion,
                            fontFamily = YtmFonts.Inter,
                            fontSize = 14.5.sp,
                            color = YtmColors.Text,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
            return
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
                        .padding(horizontal = 24.dp),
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

            !state.hasSearched -> {
                if (state.history.isNotEmpty()) {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 192.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        item(key = "hdr_recent") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = androidx.compose.ui.res.stringResource(com.ytmrs.android.R.string.search_recent_title),
                                    fontFamily = YtmFonts.Inter,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.sp,
                                    color = YtmColors.Text,
                                )
                                if (onClearHistory != null) {
                                    Text(
                                        text = androidx.compose.ui.res.stringResource(com.ytmrs.android.R.string.search_clear_history),
                                        fontFamily = YtmFonts.Inter,
                                        fontWeight = FontWeight.Medium,
                                        fontSize = 13.sp,
                                        color = accent,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(10.dp))
                                            .clickable(onClick = onClearHistory)
                                            .padding(horizontal = 8.dp, vertical = 4.dp),
                                    )
                                }
                            }
                        }
                        items(state.history, key = { "hist_$it" }) { item ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(YtmRadii.Thumb))
                                    .clickable { onSuggestionClick(item) }
                                    .padding(horizontal = 8.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                LucideIcon(glyph = Lucide.HISTORY, size = 16.sp, tint = YtmColors.TextDim)
                                Spacer(Modifier.width(12.dp))
                                Text(
                                    text = item,
                                    fontFamily = YtmFonts.Inter,
                                    fontSize = 14.5.sp,
                                    color = YtmColors.Text,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                if (onRemoveHistory != null) {
                                    Box(
                                        modifier = Modifier
                                            .size(36.dp)
                                            .clip(CircleShape)
                                            .clickable { onRemoveHistory(item) },
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        LucideIcon(glyph = Lucide.X, size = 16.sp, tint = YtmColors.TextFaint)
                                    }
                                }
                            }
                        }
                    }
                } else {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(
                            text = StringsEs.SEARCH_HINT,
                            fontFamily = YtmFonts.Inter,
                            fontSize = 14.5.sp,
                            color = YtmColors.TextFaint,
                        )
                    }
                }
            }

            state.topResult == null &&
                state.tracks.isEmpty() &&
                state.cards.isEmpty() &&
                state.allArtists.isEmpty() &&
                state.allAlbums.isEmpty() &&
                state.allVideos.isEmpty() &&
                state.allPlaylists.isEmpty() &&
                state.allPodcasts.isEmpty() -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = StringsEs.NO_RESULTS,
                        fontFamily = YtmFonts.Inter,
                        fontSize = 15.sp,
                        color = YtmColors.TextDim,
                    )
                }
            }

            else -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 192.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    state.topResult?.let { top ->
                        item(key = "hdr_top_result") {
                            Text(
                                text = androidx.compose.ui.res.stringResource(com.ytmrs.android.R.string.search_top_result),
                                fontFamily = YtmFonts.Inter,
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp,
                                color = YtmColors.Text,
                                modifier = Modifier.padding(top = 4.dp, bottom = 2.dp),
                            )
                        }
                        item(key = "top_result_card") {
                            TopResultCard(
                                card = top,
                                onClick = {
                                    val t = top.target
                                    if (t is com.ytmrs.android.model.Target.Song) {
                                        onTrackClick(t.track, state.tracks.getOrNull(1))
                                    } else {
                                        onCardClick(top)
                                    }
                                },
                            )
                        }
                    }

                    if (state.filter == SearchFilter.ALL) {
                        if (state.tracks.isNotEmpty()) {
                            item(key = "hdr_all_songs") {
                                Text(
                                    text = androidx.compose.ui.res.stringResource(com.ytmrs.android.R.string.search_filter_songs),
                                    fontFamily = YtmFonts.Inter,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 16.sp,
                                    color = YtmColors.Text,
                                    modifier = Modifier.padding(top = 8.dp, bottom = 2.dp),
                                )
                            }
                        }
                        itemsIndexed(state.tracks, key = { idx, t -> "${t.id}_$idx" }) { idx, track ->
                            val nextTrack = state.tracks.getOrNull(idx + 1)
                            SearchTrackRow(
                                track = track,
                                isCurrent = track.id == currentPlayingId,
                                accent = accent,
                                onClick = { onTrackClick(track, nextTrack) },
                                onMenuClick = onTrackMenu?.let { cb -> { cb(track) } },
                            )
                        }
                        if (state.allArtists.isNotEmpty()) {
                            item(key = "hdr_all_artists") {
                                Text(
                                    text = androidx.compose.ui.res.stringResource(com.ytmrs.android.R.string.search_filter_artists),
                                    fontFamily = YtmFonts.Inter,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 16.sp,
                                    color = YtmColors.Text,
                                    modifier = Modifier.padding(top = 10.dp, bottom = 2.dp),
                                )
                            }
                            items(state.allArtists, key = { "art_${it.title}_${it.target.hashCode()}" }) { card ->
                                SearchCardRow(card = card, onClick = { onCardClick(card) })
                            }
                        }
                        if (state.allAlbums.isNotEmpty()) {
                            item(key = "hdr_all_albums") {
                                Text(
                                    text = androidx.compose.ui.res.stringResource(com.ytmrs.android.R.string.search_filter_albums),
                                    fontFamily = YtmFonts.Inter,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 16.sp,
                                    color = YtmColors.Text,
                                    modifier = Modifier.padding(top = 10.dp, bottom = 2.dp),
                                )
                            }
                            items(state.allAlbums, key = { "alb_${it.title}_${it.target.hashCode()}" }) { card ->
                                SearchCardRow(card = card, onClick = { onCardClick(card) })
                            }
                        }
                        if (state.allVideos.isNotEmpty()) {
                            item(key = "hdr_all_videos") {
                                Text(
                                    text = androidx.compose.ui.res.stringResource(com.ytmrs.android.R.string.search_filter_videos),
                                    fontFamily = YtmFonts.Inter,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 16.sp,
                                    color = YtmColors.Text,
                                    modifier = Modifier.padding(top = 10.dp, bottom = 2.dp),
                                )
                            }
                            itemsIndexed(state.allVideos, key = { idx, t -> "vid_${t.id}_$idx" }) { idx, track ->
                                SearchTrackRow(
                                    track = track,
                                    isCurrent = track.id == currentPlayingId,
                                    accent = accent,
                                    onClick = { onTrackClick(track, state.allVideos.getOrNull(idx + 1)) },
                                    onMenuClick = onTrackMenu?.let { cb -> { cb(track) } },
                                )
                            }
                        }
                        if (state.allPlaylists.isNotEmpty()) {
                            item(key = "hdr_all_playlists") {
                                Text(
                                    text = androidx.compose.ui.res.stringResource(com.ytmrs.android.R.string.library_playlists),
                                    fontFamily = YtmFonts.Inter,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 16.sp,
                                    color = YtmColors.Text,
                                    modifier = Modifier.padding(top = 10.dp, bottom = 2.dp),
                                )
                            }
                            items(state.allPlaylists, key = { "pl_${it.title}_${it.target.hashCode()}" }) { card ->
                                SearchCardRow(card = card, onClick = { onCardClick(card) })
                            }
                        }
                        if (state.allPodcasts.isNotEmpty()) {
                            item(key = "hdr_all_podcasts") {
                                Text(
                                    text = androidx.compose.ui.res.stringResource(com.ytmrs.android.R.string.nav_podcasts),
                                    fontFamily = YtmFonts.Inter,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 16.sp,
                                    color = YtmColors.Text,
                                    modifier = Modifier.padding(top = 10.dp, bottom = 2.dp),
                                )
                            }
                            items(state.allPodcasts, key = { "pod_${it.title}_${it.target.hashCode()}" }) { card ->
                                SearchCardRow(card = card, onClick = { onCardClick(card) })
                            }
                        }
                    } else {
                        if (state.cards.isNotEmpty() && state.tracks.isNotEmpty()) {
                            item(key = "hdr_shows") {
                                Text(
                                    text = androidx.compose.ui.res.stringResource(com.ytmrs.android.R.string.search_filter_shows),
                                    fontFamily = YtmFonts.Inter,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.sp,
                                    color = YtmColors.Text,
                                    modifier = Modifier.padding(top = 4.dp, bottom = 2.dp),
                                )
                            }
                        }
                        items(state.cards) { card ->
                            SearchCardRow(card = card, onClick = { onCardClick(card) })
                        }
                        if (state.cards.isNotEmpty() && state.tracks.isNotEmpty()) {
                            item(key = "hdr_episodes") {
                                Text(
                                    text = androidx.compose.ui.res.stringResource(com.ytmrs.android.R.string.search_filter_episodes),
                                    fontFamily = YtmFonts.Inter,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.sp,
                                    color = YtmColors.Text,
                                    modifier = Modifier.padding(top = 8.dp, bottom = 2.dp),
                                )
                            }
                        }
                        itemsIndexed(state.tracks, key = { idx, t -> "${t.id}_$idx" }) { idx, track ->
                            val nextTrack = state.tracks.getOrNull(idx + 1)
                            SearchTrackRow(
                                track = track,
                                isCurrent = track.id == currentPlayingId,
                                accent = accent,
                                onClick = { onTrackClick(track, nextTrack) },
                                onMenuClick = onTrackMenu?.let { cb -> { cb(track) } },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchTrackRow(
    track: Track,
    isCurrent: Boolean,
    accent: Color,
    onClick: () -> Unit,
    onMenuClick: (() -> Unit)? = null,
) {
    val thumbUrl = remember(track.thumbs) {
        Thumb.pick(track.thumbs, 60)?.let { Thumb.sized(it, 120) }
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(YtmRadii.Thumb))
            .background(if (isCurrent) Color.White.copy(alpha = 0.08f) else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(50.dp)
                .clip(RoundedCornerShape(YtmRadii.Thumb))
                .background(YtmColors.Surface),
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
                LucideIcon(glyph = Lucide.MUSIC, size = 18.sp, tint = YtmColors.TextFaint)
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
            val sub = buildString {
                val artists = track.artistLine()
                if (artists.isNotBlank()) append(artists)
                if (track.album != null && track.album.name.isNotBlank()) {
                    if (isNotEmpty()) append(" • ")
                    append(track.album.name)
                }
                if (track.durationSec != null) {
                    if (isNotEmpty()) append(" • ")
                    append(formatDurationSec(track.durationSec))
                }
            }
            if (sub.isNotBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = sub,
                    fontFamily = YtmFonts.Inter,
                    fontSize = 12.5.sp,
                    color = YtmColors.TextDim,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        val epProg = if (track.isEpisode) EpisodeProgressStore.get(track.id) else null
        if (epProg != null && epProg.played) {
            Text(
                text = androidx.compose.ui.res.stringResource(com.ytmrs.android.R.string.search_played),
                fontFamily = YtmFonts.Inter,
                fontWeight = FontWeight.Medium,
                fontSize = 10.sp,
                color = accent,
                modifier = Modifier
                    .padding(end = 4.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(accent.copy(alpha = 0.16f))
                    .padding(horizontal = 6.dp, vertical = 2.dp),
            )
        }
        if (onMenuClick != null) {
            TrackMenuButton(onClick = onMenuClick)
        }
    }
}

@Composable
private fun SearchCardRow(
    card: Card,
    onClick: () -> Unit,
) {
    val thumbUrl = remember(card.thumbs) {
        Thumb.pick(card.thumbs, 60)?.let { Thumb.sized(it, 120) }
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(YtmRadii.Thumb))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(50.dp)
                .clip(if (card.round) CircleShape else RoundedCornerShape(YtmRadii.Thumb))
                .background(YtmColors.Surface),
            contentAlignment = Alignment.Center,
        ) {
            if (thumbUrl != null) {
                AsyncImage(
                    model = thumbUrl,
                    contentDescription = card.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                LucideIcon(glyph = Lucide.MUSIC, size = 18.sp, tint = YtmColors.TextFaint)
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = card.title,
                fontFamily = YtmFonts.Inter,
                fontWeight = FontWeight.SemiBold,
                fontSize = 14.5.sp,
                color = YtmColors.Text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (card.subtitle.isNotBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = card.subtitle,
                    fontFamily = YtmFonts.Inter,
                    fontSize = 12.5.sp,
                    color = YtmColors.TextDim,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun TopResultCard(
    card: Card,
    onClick: () -> Unit,
) {
    val thumbUrl = remember(card.thumbs) {
        Thumb.pick(card.thumbs, 180)?.let { Thumb.sized(it, 360) }
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(YtmRadii.Card))
            .background(Color.White.copy(alpha = 0.08f))
            .clickable(onClick = onClick)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(68.dp)
                .clip(if (card.round) CircleShape else RoundedCornerShape(YtmRadii.Thumb))
                .background(YtmColors.Surface),
            contentAlignment = Alignment.Center,
        ) {
            if (thumbUrl != null) {
                AsyncImage(
                    model = thumbUrl,
                    contentDescription = card.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                LucideIcon(glyph = Lucide.MUSIC, size = 24.sp, tint = YtmColors.TextFaint)
            }
        }
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = card.title,
                fontFamily = YtmFonts.Inter,
                fontWeight = FontWeight.Bold,
                fontSize = 17.sp,
                color = YtmColors.Text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (card.subtitle.isNotBlank()) {
                Spacer(Modifier.height(3.dp))
                Text(
                    text = card.subtitle,
                    fontFamily = YtmFonts.Inter,
                    fontSize = 13.sp,
                    color = YtmColors.TextDim,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        LucideIcon(glyph = Lucide.CHEVRON_RIGHT, size = 18.sp, tint = YtmColors.TextDim)
    }
}

private fun formatDurationSec(sec: Int): String {
    val m = sec / 60
    val s = sec % 60
    return "$m:${s.toString().padStart(2, '0')}"
}
