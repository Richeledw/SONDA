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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.ytmrs.android.R
import com.ytmrs.android.model.Card
import com.ytmrs.android.model.Shelf
import com.ytmrs.android.model.ShelfKind
import com.ytmrs.android.model.Target
import com.ytmrs.android.model.Thumb
import com.ytmrs.android.model.Track
import com.ytmrs.android.playback.PlayerController
import com.ytmrs.android.theme.LocalYtmAccent
import com.ytmrs.android.theme.Lucide
import com.ytmrs.android.theme.LucideIcon
import com.ytmrs.android.theme.PlayPauseVectorIcon
import com.ytmrs.android.theme.YtmColors
import com.ytmrs.android.theme.YtmFonts
import com.ytmrs.android.theme.YtmTheme
import com.ytmrs.android.ui.DetailViewModel
import com.ytmrs.android.ui.ExploreViewModel
import com.ytmrs.android.ui.HomeViewModel
import com.ytmrs.android.ui.SearchViewModel
import com.ytmrs.android.ui.initNetworkStrings

private enum class TvSection {
    HOME,
    SEARCH,
    EXPLORE,
    PLAYER,
}

@Composable
fun TvApp(
    homeViewModel: HomeViewModel = viewModel(),
    exploreViewModel: ExploreViewModel = viewModel(),
    searchViewModel: SearchViewModel = viewModel(),
    detailViewModel: DetailViewModel = viewModel(),
) {
    val context = LocalContext.current
    initNetworkStrings(context)
    val playerController = remember { PlayerController.getInstance(context) }

    val homeState by homeViewModel.state.collectAsStateWithLifecycle()
    val exploreState by exploreViewModel.state.collectAsStateWithLifecycle()
    val searchState by searchViewModel.state.collectAsStateWithLifecycle()
    val playerState by playerController.state.collectAsStateWithLifecycle()
    val lyricsState by detailViewModel.lyrics.collectAsStateWithLifecycle()

    var section by remember { mutableStateOf(TvSection.HOME) }

    LaunchedEffect(playerState.currentTrack?.id) {
        val t = playerState.currentTrack
        homeViewModel.updateAccentForTrack(t)
        if (t != null) {
            detailViewModel.ensureLyricsFor(t, playerState.durationMs)
        }
    }

    LaunchedEffect(section) {
        if (section == TvSection.EXPLORE && exploreState.page == null && !exploreState.isLoading) {
            exploreViewModel.loadExplore(null)
        }
    }

    YtmTheme(accent = homeState.dynamicAccent) {
        val accent = LocalYtmAccent.current

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(YtmColors.Bg),
        ) {
            Row(modifier = Modifier.fillMaxSize()) {
                // Rail lateral de navegación Android TV (10-foot D-pad)
                Column(
                    modifier = Modifier
                        .width(210.dp)
                        .fillMaxHeight()
                        .background(Color(0xFF101015))
                        .padding(horizontal = 16.dp, vertical = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = stringResource(R.string.app_name),
                        fontFamily = YtmFonts.Inter,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 22.sp,
                        color = YtmColors.Text,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    )
                    Spacer(Modifier.height(10.dp))

                    TvNavItem(
                        label = stringResource(R.string.nav_home),
                        glyph = Lucide.HOUSE,
                        selected = section == TvSection.HOME,
                        accent = accent,
                        onClick = { section = TvSection.HOME },
                    )
                    TvNavItem(
                        label = stringResource(R.string.nav_search_music),
                        glyph = Lucide.SEARCH,
                        selected = section == TvSection.SEARCH,
                        accent = accent,
                        onClick = { section = TvSection.SEARCH },
                    )
                    TvNavItem(
                        label = stringResource(R.string.nav_explore),
                        glyph = Lucide.COMPASS,
                        selected = section == TvSection.EXPLORE,
                        accent = accent,
                        onClick = { section = TvSection.EXPLORE },
                    )
                    TvNavItem(
                        label = stringResource(R.string.player_now_playing),
                        glyph = Lucide.MUSIC,
                        selected = section == TvSection.PLAYER,
                        accent = accent,
                        onClick = { section = TvSection.PLAYER },
                    )
                }

                // Contenido principal
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                ) {
                    when (section) {
                        TvSection.HOME -> TvHomeContent(
                            shelves = homeState.page?.shelves.orEmpty(),
                            isLoading = homeState.isLoading && homeState.page == null,
                            onTrackClick = { list, idx ->
                                playerController.playList(list, idx)
                                section = TvSection.PLAYER
                            },
                            onCardClick = { card ->
                                val t = card.target
                                if (t is Target.Song) {
                                    playerController.playTrack(t.track)
                                    section = TvSection.PLAYER
                                }
                            },
                        )

                        TvSection.SEARCH -> TvSearchContent(
                            query = searchState.query,
                            tracks = searchState.tracks,
                            history = searchState.history,
                            isLoading = searchState.isLoading,
                            onQueryChange = searchViewModel::onQueryChange,
                            onSearch = { searchViewModel.search(it) },
                            onTrackClick = { idx ->
                                playerController.playList(searchState.tracks, idx)
                                section = TvSection.PLAYER
                            },
                        )

                        TvSection.EXPLORE -> {
                            val ep = exploreState.page
                            val exploreShelves = remember(ep) {
                                buildList {
                                    if (ep != null) {
                                        if (ep.topSongs.isNotEmpty()) {
                                            add(Shelf("", null, null, ShelfKind.Songs(ep.topSongs, 4)))
                                        }
                                        if (ep.newAlbums.isNotEmpty()) {
                                            add(Shelf("", null, null, ShelfKind.Cards(ep.newAlbums)))
                                        }
                                        if (ep.charts.isNotEmpty()) {
                                            add(Shelf("", null, null, ShelfKind.Cards(ep.charts)))
                                        }
                                    }
                                }
                            }
                            TvHomeContent(
                                shelves = exploreShelves,
                                isLoading = exploreState.isLoading && ep == null,
                                onTrackClick = { list, idx ->
                                    playerController.playList(list, idx)
                                    section = TvSection.PLAYER
                                },
                                onCardClick = { card ->
                                    val t = card.target
                                    if (t is Target.Song) {
                                        playerController.playTrack(t.track)
                                        section = TvSection.PLAYER
                                    }
                                },
                            )
                        }

                        TvSection.PLAYER -> TvNowPlayingScreen(
                            state = playerState,
                            lyricsState = lyricsState,
                            onTogglePlayPause = playerController::togglePlayPause,
                            onNext = playerController::next,
                            onPrevious = playerController::previous,
                            onSeekBy = { delta ->
                                val target = (playerState.positionMs + delta).coerceAtLeast(0L)
                                playerController.seekTo(target)
                            },
                            onBack = { section = TvSection.HOME },
                        )
                    }

                    // Barra inferior persistente de TV cuando se navega fuera del reproductor
                    val activeTrack = playerState.currentTrack
                    if (section != TvSection.PLAYER && activeTrack != null) {
                        TvFocusableSurface(
                            onClick = { section = TvSection.PLAYER },
                            shape = RoundedCornerShape(18.dp),
                            backgroundColor = Color(0xEE181820),
                            focusedBackgroundColor = Color(0xFF242430),
                            focusedScale = 1.02f,
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .padding(horizontal = 32.dp, vertical = 18.dp),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                            ) {
                                val thumbUrl = remember(activeTrack.thumbs) {
                                    Thumb.pick(activeTrack.thumbs, 120)
                                }
                                if (thumbUrl != null) {
                                    AsyncImage(
                                        model = thumbUrl,
                                        contentDescription = activeTrack.title,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(48.dp)
                                            .clip(RoundedCornerShape(10.dp)),
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = activeTrack.title,
                                        fontFamily = YtmFonts.Inter,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 15.sp,
                                        color = YtmColors.Text,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = activeTrack.artistLine(),
                                        fontFamily = YtmFonts.Inter,
                                        fontSize = 13.sp,
                                        color = YtmColors.TextDim,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(CircleShape)
                                        .background(accent),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    PlayPauseVectorIcon(
                                        isPlaying = playerState.isPlaying,
                                        size = 20.dp,
                                        tint = Color.White,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TvNavItem(
    label: String,
    glyph: String,
    selected: Boolean,
    accent: Color,
    onClick: () -> Unit,
) {
    TvFocusableSurface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        backgroundColor = if (selected) accent.copy(alpha = 0.22f) else Color.Transparent,
        focusedBackgroundColor = accent.copy(alpha = 0.34f),
        focusedScale = 1.04f,
        contentAlignment = Alignment.CenterStart,
        modifier = Modifier.fillMaxWidth(),
    ) { focused ->
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            LucideIcon(
                glyph = glyph,
                size = 20.sp,
                tint = if (selected || focused) YtmColors.Text else YtmColors.TextDim,
            )
            Text(
                text = label,
                fontFamily = YtmFonts.Inter,
                fontWeight = if (selected || focused) FontWeight.SemiBold else FontWeight.Medium,
                fontSize = 15.sp,
                color = if (selected || focused) YtmColors.Text else YtmColors.TextDim,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun TvHomeContent(
    shelves: List<Shelf>,
    isLoading: Boolean,
    onTrackClick: (List<Track>, Int) -> Unit,
    onCardClick: (Card) -> Unit,
) {
    if (isLoading) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = LocalYtmAccent.current)
        }
        return
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 32.dp, end = 32.dp, top = 28.dp, bottom = 110.dp),
        verticalArrangement = Arrangement.spacedBy(28.dp),
    ) {
        items(shelves, key = { "${it.title}_${it.hashCode()}" }) { shelf ->
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (shelf.title.isNotBlank()) {
                    Text(
                        text = shelf.title,
                        fontFamily = YtmFonts.Inter,
                        fontWeight = FontWeight.Bold,
                        fontSize = 20.sp,
                        color = YtmColors.Text,
                    )
                }
                when (val k = shelf.kind) {
                    is ShelfKind.Songs -> {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                            itemsIndexed(k.tracks, key = { idx, t -> "${t.id}_$idx" }) { idx, track ->
                                TvMediaCard(
                                    title = track.title,
                                    subtitle = track.artistLine(),
                                    thumbs = track.thumbs,
                                    onClick = { onTrackClick(k.tracks, idx) },
                                )
                            }
                        }
                    }
                    is ShelfKind.Cards -> {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                            items(k.items, key = { "${it.title}_${it.target.hashCode()}" }) { card ->
                                TvMediaCard(
                                    title = card.title,
                                    subtitle = card.subtitle,
                                    thumbs = card.thumbs,
                                    onClick = { onCardClick(card) },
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
private fun TvMediaCard(
    title: String,
    subtitle: String,
    thumbs: List<Thumb>,
    onClick: () -> Unit,
) {
    val artUrl = remember(thumbs) { Thumb.pick(thumbs, 240)?.let { Thumb.sized(it, 480) } }
    TvFocusableSurface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        focusedScale = 1.07f,
        modifier = Modifier.width(172.dp),
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color.White.copy(alpha = 0.08f)),
            ) {
                if (artUrl != null) {
                    AsyncImage(
                        model = artUrl,
                        contentDescription = title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            Text(
                text = title,
                fontFamily = YtmFonts.Inter,
                fontWeight = FontWeight.SemiBold,
                fontSize = 14.sp,
                color = YtmColors.Text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                fontFamily = YtmFonts.Inter,
                fontSize = 12.sp,
                color = YtmColors.TextDim,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun TvSearchContent(
    query: String,
    tracks: List<Track>,
    history: List<String>,
    isLoading: Boolean,
    onQueryChange: (String) -> Unit,
    onSearch: (String) -> Unit,
    onTrackClick: (Int) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(start = 32.dp, end = 32.dp, top = 28.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(Color.White.copy(alpha = 0.09f))
                .padding(horizontal = 18.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            LucideIcon(glyph = Lucide.SEARCH, size = 20.sp, tint = YtmColors.TextDim)
            Box(modifier = Modifier.weight(1f)) {
                if (query.isEmpty()) {
                    Text(
                        text = stringResource(R.string.nav_search_music),
                        fontFamily = YtmFonts.Inter,
                        fontSize = 16.sp,
                        color = YtmColors.TextFaint,
                    )
                }
                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    singleLine = true,
                    textStyle = TextStyle(
                        fontFamily = YtmFonts.Inter,
                        fontSize = 16.sp,
                        color = YtmColors.Text,
                    ),
                    cursorBrush = SolidColor(YtmColors.Text),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { onSearch(query) }),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        if (isLoading) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = LocalYtmAccent.current)
            }
        } else if (tracks.isEmpty() && history.isNotEmpty()) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                items(history, key = { "tvh_$it" }) { h ->
                    TvFocusableSurface(
                        onClick = { onSearch(h) },
                        shape = RoundedCornerShape(20.dp),
                    ) {
                        Text(
                            text = h,
                            fontFamily = YtmFonts.Inter,
                            fontSize = 14.sp,
                            color = YtmColors.Text,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                        )
                    }
                }
            }
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                itemsIndexed(tracks, key = { idx, t -> "${t.id}_$idx" }) { idx, track ->
                    TvFocusableSurface(
                        onClick = { onTrackClick(idx) },
                        shape = RoundedCornerShape(14.dp),
                        focusedScale = 1.02f,
                        contentAlignment = Alignment.CenterStart,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            val artUrl = remember(track.thumbs) { Thumb.pick(track.thumbs, 120) }
                            if (artUrl != null) {
                                AsyncImage(
                                    model = artUrl,
                                    contentDescription = track.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(50.dp)
                                        .clip(RoundedCornerShape(10.dp)),
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = track.title,
                                    fontFamily = YtmFonts.Inter,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 15.sp,
                                    color = YtmColors.Text,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = track.artistLine(),
                                    fontFamily = YtmFonts.Inter,
                                    fontSize = 13.sp,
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
    }
}
