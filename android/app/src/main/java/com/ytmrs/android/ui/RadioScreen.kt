package com.ytmrs.android.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ytmrs.android.R
import com.ytmrs.android.model.Card
import com.ytmrs.android.model.ExplorePage
import com.ytmrs.android.model.HomePage
import com.ytmrs.android.model.Mood
import com.ytmrs.android.model.ShelfKind
import com.ytmrs.android.theme.LocalYtmAccent
import com.ytmrs.android.theme.Lucide
import com.ytmrs.android.theme.LucideIcon
import com.ytmrs.android.theme.YtmColors
import com.ytmrs.android.theme.YtmFonts

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RadioScreen(
    homePage: HomePage?,
    explorePage: ExplorePage?,
    onCardClick: (Card) -> Unit,
    onMoodClick: (Mood) -> Unit,
    onOpenJam: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val accent = LocalYtmAccent.current
    val quickMixes = homePage?.shelves.orEmpty()
        .mapNotNull { (it.kind as? ShelfKind.Cards)?.items }
        .flatten()
        .take(12)
    val charts = explorePage?.charts.orEmpty()
    val moods = explorePage?.moods.orEmpty().flatMap { it.moods }.take(24)

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 148.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        item {
            Text(
                text = stringResource(R.string.radio_title),
                fontFamily = YtmFonts.Inter,
                fontWeight = FontWeight.Bold,
                fontSize = 24.sp,
                color = YtmColors.Text,
            )
        }

        // Acceso rápido a Jam (movido fuera de la barra inferior)
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(accent.copy(alpha = 0.16f))
                    .border(1.dp, accent.copy(alpha = 0.36f), RoundedCornerShape(16.dp))
                    .clickable(onClick = onOpenJam)
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(accent.copy(alpha = 0.25f)),
                    contentAlignment = Alignment.Center,
                ) {
                    LucideIcon(glyph = Lucide.USERS, size = 20.sp, tint = YtmColors.Text)
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.nav_jam),
                        fontFamily = YtmFonts.Inter,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 16.sp,
                        color = YtmColors.Text,
                    )
                    Text(
                        text = stringResource(R.string.radio_jam_card_desc),
                        fontFamily = YtmFonts.Inter,
                        fontSize = 13.sp,
                        color = YtmColors.TextDim,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                LucideIcon(glyph = Lucide.CHEVRON_RIGHT, size = 20.sp, tint = YtmColors.TextDim)
            }
        }

        if (quickMixes.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = stringResource(R.string.radio_title),
                        fontFamily = YtmFonts.Inter,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 18.sp,
                        color = YtmColors.Text,
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(quickMixes, key = { "${it.title}_${it.target}" }) { card ->
                            ShelfCardItem(card = card, onClick = { onCardClick(card) })
                        }
                    }
                }
            }
        }

        if (charts.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = stringResource(R.string.nav_charts),
                        fontFamily = YtmFonts.Inter,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 18.sp,
                        color = YtmColors.Text,
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(charts, key = { "${it.title}_${it.target}" }) { card ->
                            ShelfCardItem(card = card, onClick = { onCardClick(card) })
                        }
                    }
                }
            }
        }

        if (moods.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = stringResource(R.string.radio_stations_title),
                        fontFamily = YtmFonts.Inter,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 18.sp,
                        color = YtmColors.Text,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        moods.forEach { mood ->
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(Color.White.copy(alpha = 0.08f))
                                    .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(16.dp))
                                    .clickable { onMoodClick(mood) }
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                            ) {
                                Text(
                                    text = mood.title,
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
}
