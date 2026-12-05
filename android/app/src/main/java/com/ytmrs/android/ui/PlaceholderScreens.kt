package com.ytmrs.android.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ytmrs.android.theme.Lucide
import com.ytmrs.android.theme.LucideIcon
import com.ytmrs.android.theme.StringsEs
import com.ytmrs.android.theme.YtmColors
import com.ytmrs.android.theme.YtmFonts
import com.ytmrs.android.theme.YtmRadii

@Composable
fun PlaceholderTabScreen(
    title: String,
    glyph: String,
    description: String,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp, vertical = 18.dp),
    ) {
        Text(
            text = title,
            fontFamily = YtmFonts.Inter,
            fontWeight = FontWeight.ExtraBold,
            fontSize = 26.sp,
            color = YtmColors.Text,
        )
        Spacer(Modifier.height(16.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(YtmRadii.Panel))
                .background(YtmColors.Surface.copy(alpha = 0.85f))
                .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(YtmRadii.Panel))
                .padding(20.dp),
        ) {
            Column(
                horizontalAlignment = Alignment.Start,
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                LucideIcon(glyph = glyph, size = 24.sp, tint = YtmColors.Text)
                Text(
                    text = description,
                    fontFamily = YtmFonts.Inter,
                    fontSize = 14.sp,
                    color = YtmColors.TextDim,
                )
            }
        }
    }
}

@Composable
fun ExplorePlaceholder(modifier: Modifier = Modifier) {
    PlaceholderTabScreen(
        title = androidx.compose.ui.res.stringResource(com.ytmrs.android.R.string.nav_explore),
        glyph = Lucide.COMPASS,
        description = androidx.compose.ui.res.stringResource(com.ytmrs.android.R.string.explore_subtitle),
        modifier = modifier,
    )
}

@Composable
fun LibraryPlaceholder(modifier: Modifier = Modifier) {
    PlaceholderTabScreen(
        title = androidx.compose.ui.res.stringResource(com.ytmrs.android.R.string.nav_library),
        glyph = Lucide.LIBRARY,
        description = androidx.compose.ui.res.stringResource(com.ytmrs.android.R.string.library_signin_prompt),
        modifier = modifier,
    )
}

@Composable
fun JamPlaceholder(modifier: Modifier = Modifier) {
    PlaceholderTabScreen(
        title = androidx.compose.ui.res.stringResource(com.ytmrs.android.R.string.nav_jam),
        glyph = Lucide.USERS,
        description = androidx.compose.ui.res.stringResource(com.ytmrs.android.R.string.jam_host_desc),
        modifier = modifier,
    )
}
