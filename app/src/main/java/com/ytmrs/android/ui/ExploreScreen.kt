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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ytmrs.android.model.Card
import com.ytmrs.android.model.Mood
import com.ytmrs.android.model.MoodGroup
import com.ytmrs.android.model.Shelf
import com.ytmrs.android.model.ShelfKind
import com.ytmrs.android.model.Track
import com.ytmrs.android.theme.LocalYtmAccent
import com.ytmrs.android.theme.StringsEs
import com.ytmrs.android.theme.YtmColors
import com.ytmrs.android.theme.YtmFonts
import com.ytmrs.android.theme.YtmRadii

@Composable
fun ExploreScreen(
    state: ExploreUiState,
    onRetry: () -> Unit,
    onCardClick: (Card) -> Unit,
    onTrackClick: (Track, List<Track>) -> Unit,
    onMoodClick: (Mood) -> Unit,
    onTrackMenu: ((Track) -> Unit)? = null,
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

        state.page != null -> {
            val page = state.page
            LazyColumn(
                modifier = modifier.fillMaxSize(),
                contentPadding = PaddingValues(top = 8.dp, bottom = 192.dp),
                verticalArrangement = Arrangement.spacedBy(26.dp),
            ) {
                item(key = "explore_title") {
                    Text(
                        text = StringsEs.NAV_EXPLORE,
                        fontFamily = YtmFonts.Inter,
                        fontWeight = FontWeight.Bold,
                        fontSize = 26.sp,
                        color = YtmColors.Text,
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                }

                if (page.newAlbums.isNotEmpty()) {
                    item(key = "ex_new_albums") {
                        ShelfSection(
                            shelf = Shelf(
                                title = StringsEs.NAV_NEW_RELEASES,
                                strapline = null,
                                strapThumb = null,
                                kind = ShelfKind.Cards(page.newAlbums),
                            ),
                            onCardClick = onCardClick,
                            onTrackClick = { t -> onTrackClick(t, listOf(t)) },
                        )
                    }
                }

                if (page.topSongs.isNotEmpty()) {
                    item(key = "ex_top_songs") {
                        ShelfSection(
                            shelf = Shelf(
                                title = StringsEs.NAV_TOP_SONGS,
                                strapline = null,
                                strapThumb = null,
                                kind = ShelfKind.Songs(page.topSongs, 4),
                            ),
                            onCardClick = onCardClick,
                            onTrackClick = { t -> onTrackClick(t, page.topSongs) },
                            onTrackMenu = onTrackMenu,
                        )
                    }
                }

                if (page.charts.isNotEmpty()) {
                    item(key = "ex_charts") {
                        ShelfSection(
                            shelf = Shelf(
                                title = StringsEs.NAV_CHARTS,
                                strapline = null,
                                strapThumb = null,
                                kind = ShelfKind.Cards(page.charts),
                            ),
                            onCardClick = onCardClick,
                            onTrackClick = { t -> onTrackClick(t, listOf(t)) },
                        )
                    }
                }

                if (page.podcasts.isNotEmpty()) {
                    item(key = "ex_podcasts") {
                        ShelfSection(
                            shelf = Shelf(
                                title = androidx.compose.ui.res.stringResource(com.ytmrs.android.R.string.nav_podcasts),
                                strapline = null,
                                strapThumb = null,
                                kind = ShelfKind.Cards(page.podcasts),
                            ),
                            onCardClick = onCardClick,
                            onTrackClick = { t -> onTrackClick(t, listOf(t)) },
                        )
                    }
                }

                items(page.moods, key = { it.title }) { group ->
                    MoodGroupSection(
                        group = group,
                        onMoodClick = onMoodClick,
                    )
                }
            }
        }
    }
}

@Composable
private fun MoodGroupSection(
    group: MoodGroup,
    onMoodClick: (Mood) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
    ) {
        Text(
            text = StringsEs.browseLabel(group.title),
            fontFamily = YtmFonts.Inter,
            fontWeight = FontWeight.Bold,
            fontSize = 20.sp,
            color = YtmColors.Text,
        )
        Spacer(Modifier.height(12.dp))
        val rows = group.moods.chunked(2)
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            rows.forEach { pair ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    pair.forEach { mood ->
                        MoodButton(
                            mood = mood,
                            onClick = { onMoodClick(mood) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                    if (pair.size == 1) {
                        Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun MoodButton(
    mood: Mood,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val stripeColor = if (mood.colorArgb != 0L) {
        Color(mood.colorArgb or 0xFF000000L)
    } else {
        LocalYtmAccent.current
    }

    Row(
        modifier = modifier
            .height(48.dp)
            .clip(RoundedCornerShape(YtmRadii.Card))
            .background(Color.White.copy(alpha = 0.08f))
            .border(1.dp, Color.White.copy(alpha = 0.06f), RoundedCornerShape(YtmRadii.Card))
            .clickable(onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .width(6.dp)
                .fillMaxHeight()
                .background(stripeColor),
        )
        Text(
            text = StringsEs.browseLabel(mood.title),
            fontFamily = YtmFonts.Inter,
            fontWeight = FontWeight.SemiBold,
            fontSize = 14.sp,
            color = YtmColors.Text,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 12.dp),
        )
    }
}
