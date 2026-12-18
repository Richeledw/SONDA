package com.ytmrs.android.ui

import com.ytmrs.android.R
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.ui.res.stringResource
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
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
import com.ytmrs.android.model.Chip
import com.ytmrs.android.model.Shelf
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    state: HomeUiState,
    onSelectChip: (Chip) -> Unit,
    onRetry: () -> Unit,
    onRefresh: () -> Unit = onRetry,
    onLoadMore: () -> Unit,
    onCardClick: (Card) -> Unit,
    onTrackClick: (Track) -> Unit,
    onTrackMenu: ((Track) -> Unit)? = null,
    onGoToDownloads: (() -> Unit)? = null,
    isSignedIn: Boolean = true,
    onSignInClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val accent = LocalYtmAccent.current

    when {
        state.isLoading && state.page == null -> {
            Box(
                modifier = modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator(
                        color = accent,
                        strokeWidth = 2.5.dp,
                        modifier = Modifier.size(32.dp),
                    )
                    Spacer(Modifier.height(14.dp))
                    Text(
                        text = StringsEs.LOADING,
                        fontFamily = YtmFonts.Inter,
                        fontSize = 15.sp,
                        color = YtmColors.TextDim,
                    )
                }
            }
        }

        state.error != null && state.page == null -> {
            Box(
                modifier = modifier
                    .fillMaxSize()
                    .padding(horizontal = 24.dp),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = androidx.compose.ui.res.stringResource(R.string.offline_title),
                        fontFamily = YtmFonts.Inter,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 17.sp,
                        color = YtmColors.Text,
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = androidx.compose.ui.res.stringResource(R.string.offline_home_desc),
                        fontFamily = YtmFonts.Inter,
                        fontSize = 13.sp,
                        color = YtmColors.TextDim,
                    )
                    Spacer(Modifier.height(16.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (onGoToDownloads != null) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(20.dp))
                                    .background(accent)
                                    .clickable(onClick = onGoToDownloads)
                                    .padding(horizontal = 20.dp, vertical = 10.dp),
                            ) {
                                Text(
                                    text = androidx.compose.ui.res.stringResource(R.string.offline_go_downloads),
                                    fontFamily = YtmFonts.Inter,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 14.sp,
                                    color = YtmColors.OnText,
                                )
                            }
                        }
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
        }

        state.page != null && state.page.shelves.isEmpty() -> {
            Box(
                modifier = modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = StringsEs.NO_RESULTS,
                    fontFamily = YtmFonts.Inter,
                    fontSize = 15.sp,
                    color = YtmColors.TextDim,
                )
            }
        }

        state.page != null -> {
            val listState = rememberLazyListState()
            val shouldLoadMore by remember {
                derivedStateOf {
                    val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
                    val total = listState.layoutInfo.totalItemsCount
                    total > 0 && lastVisible >= total - 2
                }
            }

            LaunchedEffect(shouldLoadMore) {
                if (shouldLoadMore && state.page.continuation != null && !state.isLoadingMore) {
                    onLoadMore()
                }
            }

            PullToRefreshBox(
                isRefreshing = state.isRefreshing,
                onRefresh = onRefresh,
                modifier = modifier.fillMaxSize(),
            ) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(top = 8.dp, bottom = 192.dp),
                    verticalArrangement = Arrangement.spacedBy(26.dp),
                ) {
                    if (state.page.chips.isNotEmpty()) {
                        item(key = "chips") {
                            ChipRow(
                                chips = state.page.chips,
                                onSelectChip = onSelectChip,
                            )
                        }
                    }

                    if (!isSignedIn && onSignInClick != null) {
                        item(key = "sign_in_hint") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(Color.White.copy(alpha = 0.06f))
                                    .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(14.dp))
                                    .clickable(onClick = onSignInClick)
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                LucideIcon(
                                    glyph = Lucide.CIRCLE_USER,
                                    size = 18.sp,
                                    tint = accent,
                                )
                                Text(
                                    text = stringResource(R.string.home_sign_in_personalize),
                                    fontFamily = YtmFonts.Inter,
                                    fontSize = 13.sp,
                                    color = YtmColors.TextDim,
                                    modifier = Modifier.weight(1f),
                                )
                                LucideIcon(
                                    glyph = Lucide.CHEVRON_RIGHT,
                                    size = 16.sp,
                                    tint = YtmColors.TextFaint,
                                )
                            }
                        }
                    }

                    items(
                        items = state.page.shelves,
                        key = { "${it.title}_${it.hashCode()}" },
                    ) { shelf ->
                        ShelfSection(
                            shelf = shelf,
                            onCardClick = onCardClick,
                            onTrackClick = onTrackClick,
                            onTrackMenu = onTrackMenu,
                        )
                    }

                    if (state.isLoadingMore) {
                        item(key = "loading_more") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 16.dp),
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
            }
        }
    }
}

@Composable
private fun ChipRow(
    chips: List<Chip>,
    onSelectChip: (Chip) -> Unit,
) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(chips, key = { it.title }) { chip ->
            val bg = if (chip.selected) YtmColors.Text else Color.White.copy(alpha = 0.09f)
            val fg = if (chip.selected) YtmColors.OnText else YtmColors.Text
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(YtmRadii.Chip))
                    .background(bg)
                    .border(
                        width = 1.dp,
                        color = Color.White.copy(alpha = if (chip.selected) 0f else 0.08f),
                        shape = RoundedCornerShape(YtmRadii.Chip),
                    )
                    .clickable { onSelectChip(chip) }
                    .padding(horizontal = 14.dp, vertical = 8.dp),
            ) {
                Text(
                    text = chip.title,
                    fontFamily = YtmFonts.Inter,
                    fontWeight = FontWeight.Medium,
                    fontSize = 13.5.sp,
                    color = fg,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
internal fun ShelfSection(
    shelf: Shelf,
    onCardClick: (Card) -> Unit,
    onTrackClick: (Track) -> Unit,
    onTrackMenu: ((Track) -> Unit)? = null,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(horizontal = 16.dp)) {
            if (!shelf.strapline.isNullOrBlank()) {
                Text(
                    text = shelf.strapline.uppercase(),
                    fontFamily = YtmFonts.Inter,
                    fontWeight = FontWeight.Medium,
                    fontSize = 11.5.sp,
                    color = YtmColors.TextDim,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(2.dp))
            }
            Text(
                text = shelf.title,
                fontFamily = YtmFonts.Inter,
                fontWeight = FontWeight.Bold,
                fontSize = 21.sp,
                color = YtmColors.Text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        Spacer(Modifier.height(12.dp))

        when (val kind = shelf.kind) {
            is ShelfKind.Cards -> {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    items(kind.items) { card ->
                        ShelfCardItem(card = card, onClick = { onCardClick(card) })
                    }
                }
            }

            is ShelfKind.Songs -> {
                val perCol = kind.rows.coerceIn(1, 4)
                val columns = kind.tracks.chunked(perCol)
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    items(columns) { colTracks ->
                        Column(
                            modifier = Modifier.width(296.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            colTracks.forEach { track ->
                                SongCompactRow(
                                    track = track,
                                    onClick = { onTrackClick(track) },
                                    onMenuClick = onTrackMenu?.let { cb -> { cb(track) } },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun ShelfCardItem(
    card: Card,
    onClick: () -> Unit,
) {
    val thumbUrl = remember(card.thumbs) {
        Thumb.pick(card.thumbs, 180)?.let { Thumb.sized(it, 360) }
    }
    val shape = if (card.round) CircleShape else RoundedCornerShape(YtmRadii.Card)

    Column(
        modifier = Modifier
            .width(156.dp)
            .clip(RoundedCornerShape(YtmRadii.Card))
            .clickable(onClick = onClick),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(shape)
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
                LucideIcon(glyph = Lucide.MUSIC, size = 28.sp, tint = YtmColors.TextFaint)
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
            Spacer(Modifier.height(2.dp))
            Text(
                text = card.subtitle,
                fontFamily = YtmFonts.Inter,
                fontWeight = FontWeight.Normal,
                fontSize = 12.5.sp,
                color = YtmColors.TextDim,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun SongCompactRow(
    track: Track,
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
            .clickable(onClick = onClick)
            .padding(vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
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
                color = YtmColors.Text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            val artists = track.artistLine()
            if (artists.isNotBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = artists,
                    fontFamily = YtmFonts.Inter,
                    fontWeight = FontWeight.Normal,
                    fontSize = 13.sp,
                    color = YtmColors.TextDim,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (onMenuClick != null) {
            TrackMenuButton(onClick = onMenuClick)
        }
    }
}
