package com.ytmrs.android.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.ytmrs.android.jam.JamClient
import com.ytmrs.android.jam.JamUiState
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
fun JamScreen(
    state: JamUiState,
    defaultName: String,
    onStartHost: (String) -> Unit,
    onJoinRoom: (String, String) -> Unit,
    onSetControl: (Boolean, Boolean) -> Unit,
    onSetGuestLimit: (Int?) -> Unit = {},
    onLeaveOrEnd: () -> Unit,
    queue: List<Track> = emptyList(),
    queueIndex: Int = 0,
    onPlayQueueIndex: (Int) -> Unit = {},
    onOpenSearch: () -> Unit = {},
    initialJoinCode: String? = null,
    modifier: Modifier = Modifier,
) {
    val accent = LocalYtmAccent.current
    val context = LocalContext.current
    var displayName by remember(defaultName) { mutableStateOf(defaultName) }
    var joinCode by remember(initialJoinCode) { mutableStateOf(initialJoinCode.orEmpty()) }
    var copied by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 8.dp, bottom = 192.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Text(
                text = StringsEs.NAV_LISTEN_TOGETHER,
                fontFamily = YtmFonts.Inter,
                fontWeight = FontWeight.Bold,
                fontSize = 26.sp,
                color = YtmColors.Text,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = StringsEs.JAM_INTRO,
                fontFamily = YtmFonts.Inter,
                fontSize = 13.5.sp,
                color = YtmColors.TextDim,
            )
        }

        if (state.error != null) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(YtmRadii.Card))
                        .background(Color(0xFF441820))
                        .padding(12.dp),
                ) {
                    Text(
                        text = state.error,
                        fontFamily = YtmFonts.Inter,
                        fontSize = 13.sp,
                        color = YtmColors.Text,
                    )
                }
            }
        }

        if (!state.active) {
            item {
                JamCard {
                    Text(
                        text = androidx.compose.ui.res.stringResource(com.ytmrs.android.R.string.jam_your_name),
                        fontFamily = YtmFonts.Inter,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.5.sp,
                        color = YtmColors.Text,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = androidx.compose.ui.res.stringResource(com.ytmrs.android.R.string.jam_your_name_desc),
                        fontFamily = YtmFonts.Inter,
                        fontSize = 12.5.sp,
                        color = YtmColors.TextDim,
                    )
                    Spacer(Modifier.height(10.dp))
                    JamTextField(
                        value = displayName,
                        onValueChange = { displayName = it },
                        placeholder = androidx.compose.ui.res.stringResource(com.ytmrs.android.R.string.jam_your_name),
                    )
                }
            }

            item {
                JamCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = androidx.compose.ui.res.stringResource(com.ytmrs.android.R.string.jam_host_title),
                                fontFamily = YtmFonts.Inter,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 15.sp,
                                color = YtmColors.Text,
                            )
                            Spacer(Modifier.height(3.dp))
                            Text(
                                text = androidx.compose.ui.res.stringResource(com.ytmrs.android.R.string.jam_host_desc),
                                fontFamily = YtmFonts.Inter,
                                fontSize = 12.5.sp,
                                color = YtmColors.TextDim,
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(20.dp))
                                .background(YtmColors.Text)
                                .clickable { onStartHost(displayName) }
                                .padding(horizontal = 18.dp, vertical = 10.dp),
                        ) {
                            Text(
                                text = androidx.compose.ui.res.stringResource(com.ytmrs.android.R.string.jam_start),
                                fontFamily = YtmFonts.Inter,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 13.5.sp,
                                color = YtmColors.OnText,
                            )
                        }
                    }
                }
            }

            item {
                JamCard {
                    Text(
                        text = androidx.compose.ui.res.stringResource(com.ytmrs.android.R.string.jam_join_title),
                        fontFamily = YtmFonts.Inter,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 15.sp,
                        color = YtmColors.Text,
                    )
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = androidx.compose.ui.res.stringResource(com.ytmrs.android.R.string.jam_join_desc),
                        fontFamily = YtmFonts.Inter,
                        fontSize = 12.5.sp,
                        color = YtmColors.TextDim,
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        JamTextField(
                            value = joinCode,
                            onValueChange = { joinCode = it.uppercase().take(7) },
                            placeholder = "ABC234",
                            modifier = Modifier.weight(1f),
                        )
                        Spacer(Modifier.width(10.dp))
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(20.dp))
                                .background(Color.White.copy(alpha = 0.14f))
                                .clickable { onJoinRoom(joinCode, displayName) }
                                .padding(horizontal = 18.dp, vertical = 10.dp),
                        ) {
                            Text(
                                text = androidx.compose.ui.res.stringResource(com.ytmrs.android.R.string.jam_join_btn),
                                fontFamily = YtmFonts.Inter,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 13.5.sp,
                                color = YtmColors.Text,
                            )
                        }
                    }
                }
            }
        } else if (state.connecting) {
            item {
                JamCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(
                            color = accent,
                            strokeWidth = 2.5.dp,
                            modifier = Modifier.size(22.dp),
                        )
                        Spacer(Modifier.width(12.dp))
                        Text(
                            text = androidx.compose.ui.res.stringResource(com.ytmrs.android.R.string.jam_connecting),
                            fontFamily = YtmFonts.Inter,
                            fontSize = 14.sp,
                            color = YtmColors.Text,
                        )
                    }
                }
            }
        } else {
            item {
                JamCard {
                    Text(
                        text = androidx.compose.ui.res.stringResource(com.ytmrs.android.R.string.jam_share_code_hint),
                        fontFamily = YtmFonts.Inter,
                        fontSize = 12.5.sp,
                        color = YtmColors.TextDim,
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = state.code,
                            fontFamily = YtmFonts.Inter,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 26.sp,
                            letterSpacing = 3.sp,
                            color = accent,
                        )
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(18.dp))
                                .background(Color.White.copy(alpha = 0.12f))
                                .clickable {
                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    cm.setPrimaryClip(ClipData.newPlainText("jam", JamClient.shareLink(state.code)))
                                    copied = true
                                }
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                        ) {
                            Text(
                                text = if (copied) androidx.compose.ui.res.stringResource(com.ytmrs.android.R.string.jam_code_copied) else androidx.compose.ui.res.stringResource(com.ytmrs.android.R.string.jam_copy_link),
                                fontFamily = YtmFonts.Inter,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 12.5.sp,
                                color = YtmColors.Text,
                            )
                        }
                    }
                }
            }

            if (state.isHost) {
                item {
                    JamCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = androidx.compose.ui.res.stringResource(com.ytmrs.android.R.string.jam_allow_add),
                                    fontFamily = YtmFonts.Inter,
                                    fontWeight = FontWeight.Medium,
                                    fontSize = 14.sp,
                                    color = YtmColors.Text,
                                )
                            }
                            Switch(
                                checked = state.allowQueue,
                                onCheckedChange = { onSetControl(state.allowControl, it) },
                                colors = SwitchDefaults.colors(checkedTrackColor = accent),
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = androidx.compose.ui.res.stringResource(com.ytmrs.android.R.string.jam_allow_control),
                                    fontFamily = YtmFonts.Inter,
                                    fontWeight = FontWeight.Medium,
                                    fontSize = 14.sp,
                                    color = YtmColors.Text,
                                )
                            }
                            Switch(
                                checked = state.allowControl,
                                onCheckedChange = { onSetControl(it, state.allowQueue) },
                                colors = SwitchDefaults.colors(checkedTrackColor = accent),
                            )
                        }
                        if (state.allowQueue) {
                            Spacer(Modifier.height(10.dp))
                            Text(
                                text = androidx.compose.ui.res.stringResource(com.ytmrs.android.R.string.jam_guest_limit_label),
                                fontFamily = YtmFonts.Inter,
                                fontWeight = FontWeight.Medium,
                                fontSize = 13.5.sp,
                                color = YtmColors.Text,
                            )
                            Spacer(Modifier.height(6.dp))
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                val options: List<Int?> = listOf(5, 10, 20, null)
                                options.forEach { limit ->
                                    val selected = state.guestWaitingLimit == limit
                                    val label = limit?.toString()
                                        ?: androidx.compose.ui.res.stringResource(com.ytmrs.android.R.string.jam_guest_limit_unlimited)
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(16.dp))
                                            .background(if (selected) accent.copy(alpha = 0.28f) else Color.White.copy(alpha = 0.08f))
                                            .border(
                                                1.dp,
                                                if (selected) accent else Color.White.copy(alpha = 0.12f),
                                                RoundedCornerShape(16.dp),
                                            )
                                            .clickable { onSetGuestLimit(limit) }
                                            .padding(horizontal = 12.dp, vertical = 6.dp),
                                    ) {
                                        Text(
                                            text = label,
                                            fontFamily = YtmFonts.Inter,
                                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                            fontSize = 12.5.sp,
                                            color = YtmColors.Text,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item {
                JamCard {
                    Text(
                        text = androidx.compose.ui.res.stringResource(com.ytmrs.android.R.string.jam_participants_count, state.members.size),
                        fontFamily = YtmFonts.Inter,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.5.sp,
                        color = YtmColors.Text,
                    )
                    Spacer(Modifier.height(8.dp))
                    state.members.forEach { member ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.08f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                LucideIcon(glyph = Lucide.CIRCLE_USER, size = 15.sp, tint = YtmColors.TextDim)
                            }
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = member.name,
                                fontFamily = YtmFonts.Inter,
                                fontSize = 13.5.sp,
                                color = YtmColors.Text,
                                modifier = Modifier.weight(1f),
                            )
                            if (member.id == state.hostId) {
                                Text(
                                    text = androidx.compose.ui.res.stringResource(com.ytmrs.android.R.string.jam_host_badge),
                                    fontFamily = YtmFonts.Inter,
                                    fontSize = 12.sp,
                                    color = accent,
                                )
                            }
                        }
                    }
                }
            }

            item {
                JamCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = androidx.compose.ui.res.stringResource(com.ytmrs.android.R.string.player_queue_count, queue.size),
                            fontFamily = YtmFonts.Inter,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.5.sp,
                            color = YtmColors.Text,
                        )
                        if (state.isHost || state.allowQueue) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(Color.White.copy(alpha = 0.12f))
                                    .clickable(onClick = onOpenSearch)
                                    .padding(horizontal = 10.dp, vertical = 5.dp),
                            ) {
                                Text(
                                    text = androidx.compose.ui.res.stringResource(com.ytmrs.android.R.string.jam_add_songs),
                                    fontFamily = YtmFonts.Inter,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 12.sp,
                                    color = YtmColors.Text,
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    if (queue.isEmpty()) {
                        Text(
                            text = androidx.compose.ui.res.stringResource(com.ytmrs.android.R.string.jam_queue_empty),
                            fontFamily = YtmFonts.Inter,
                            fontSize = 12.5.sp,
                            color = YtmColors.TextDim,
                        )
                    } else {
                        val canControl = state.isHost || state.allowControl
                        queue.forEachIndexed { idx, track ->
                            val isCurrent = idx == queueIndex
                            val thumb = Thumb.pick(track.thumbs, 100)?.let { Thumb.sized(it, 140) }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (isCurrent) accent.copy(alpha = 0.14f) else Color.Transparent)
                                    .clickable(enabled = canControl) { onPlayQueueIndex(idx) }
                                    .padding(horizontal = 6.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(RoundedCornerShape(7.dp))
                                        .background(Color.White.copy(alpha = 0.08f)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    if (thumb != null) {
                                        AsyncImage(
                                            model = thumb,
                                            contentDescription = track.title,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize(),
                                        )
                                    } else {
                                        LucideIcon(glyph = Lucide.MUSIC, size = 16.sp, tint = YtmColors.TextDim)
                                    }
                                }
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = track.title,
                                        fontFamily = YtmFonts.Inter,
                                        fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Medium,
                                        fontSize = 13.5.sp,
                                        color = if (isCurrent) accent else YtmColors.Text,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    val artists = track.artistLine()
                                    if (artists.isNotBlank()) {
                                        Text(
                                            text = artists,
                                            fontFamily = YtmFonts.Inter,
                                            fontSize = 12.sp,
                                            color = YtmColors.TextDim,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                                if (isCurrent) {
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = androidx.compose.ui.res.stringResource(com.ytmrs.android.R.string.jam_now_playing),
                                        fontFamily = YtmFonts.Inter,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 11.sp,
                                        color = accent,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(Color(0xFF4A1B24))
                        .clickable(onClick = onLeaveOrEnd)
                        .padding(vertical = 12.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = if (state.isHost) androidx.compose.ui.res.stringResource(com.ytmrs.android.R.string.jam_end) else androidx.compose.ui.res.stringResource(com.ytmrs.android.R.string.jam_leave),
                        fontFamily = YtmFonts.Inter,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.sp,
                        color = YtmColors.Text,
                    )
                }
            }
        }
    }
}

@Composable
private fun JamCard(content: @Composable () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(YtmRadii.Card))
            .background(Color.White.copy(alpha = 0.06f))
            .border(1.dp, Color.White.copy(alpha = 0.06f), RoundedCornerShape(YtmRadii.Card))
            .padding(14.dp),
    ) {
        content()
    }
}

@Composable
private fun JamTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .height(40.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(Color.White.copy(alpha = 0.08f))
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        if (value.isEmpty()) {
            Text(
                text = placeholder,
                fontFamily = YtmFonts.Inter,
                fontSize = 13.5.sp,
                color = YtmColors.TextFaint,
            )
        }
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            textStyle = TextStyle(
                fontFamily = YtmFonts.Inter,
                fontSize = 13.5.sp,
                color = YtmColors.Text,
            ),
            cursorBrush = SolidColor(YtmColors.Text),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
