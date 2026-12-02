package com.ytmrs.android.ui

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.ytmrs.android.theme.Lucide
import com.ytmrs.android.theme.LucideIcon
import com.ytmrs.android.theme.YtmColors
import com.ytmrs.android.theme.YtmFonts
import com.ytmrs.android.transfer.SpotifyAccountSummary
import com.ytmrs.android.transfer.SpotifyImporter
import com.ytmrs.android.transfer.SpotifyTransferState

@Composable
fun SpotifyTransferDialog(
    accent: Color,
    onDismiss: () -> Unit,
    onOpenLogin: () -> Unit,
) {
    val context = LocalContext.current
    val spDc by SpotifyImporter.spDc.collectAsStateWithLifecycle()
    val transferState by SpotifyImporter.state.collectAsStateWithLifecycle()
    var playlistLink by remember { mutableStateOf("") }
    var selectedSource by remember { mutableStateOf<String?>(null) }
    var targetPlaylistName by remember { mutableStateOf("") }
    var accountSummary by remember { mutableStateOf<SpotifyAccountSummary?>(null) }
    var loadingLibrary by remember { mutableStateOf(false) }
    var libraryError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        SpotifyImporter.resetState()
    }

    LaunchedEffect(spDc) {
        if (!spDc.isNullOrBlank()) {
            loadingLibrary = true
            libraryError = null
            runCatching { SpotifyImporter.fetchAccountSummary(context) }
                .onSuccess { summary ->
                    accountSummary = summary
                    if (summary != null && selectedSource == null && playlistLink.isBlank()) {
                        selectedSource = "liked"
                        targetPlaylistName = com.ytmrs.android.theme.localizedContext(context).getString(com.ytmrs.android.R.string.transfer_liked_from_spotify)
                    }
                }
                .onFailure { err ->
                    libraryError = err.message ?: com.ytmrs.android.theme.localizedContext(context).getString(com.ytmrs.android.R.string.transfer_library_read_err)
                }
            loadingLibrary = false
        } else {
            accountSummary = null
            libraryError = null
        }
    }

    val effectiveSource = playlistLink.trim().takeIf { it.isNotBlank() } ?: selectedSource

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(YtmColors.Bg)
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 14.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = androidx.compose.ui.res.stringResource(com.ytmrs.android.R.string.transfer_title),
                        fontFamily = YtmFonts.Inter,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 20.sp,
                        color = YtmColors.Text,
                    )
                    Text(
                        text = androidx.compose.ui.res.stringResource(com.ytmrs.android.R.string.transfer_subtitle),
                        fontFamily = YtmFonts.Inter,
                        fontSize = 12.5.sp,
                        color = YtmColors.TextDim,
                    )
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color.White.copy(alpha = 0.08f))
                        .clickable { onDismiss() }
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                ) {
                    Text(
                        text = androidx.compose.ui.res.stringResource(com.ytmrs.android.R.string.action_close),
                        fontFamily = YtmFonts.Inter,
                        fontSize = 12.5.sp,
                        color = YtmColors.Text,
                    )
                }
            }

            if (transferState is SpotifyTransferState.Completed) {
                val st = transferState as SpotifyTransferState.Completed
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color.White.copy(alpha = 0.06f))
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = androidx.compose.ui.res.stringResource(com.ytmrs.android.R.string.transfer_completed),
                        fontFamily = YtmFonts.Inter,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        color = accent,
                    )
                    Text(
                        text = st.playlistName,
                        fontFamily = YtmFonts.Inter,
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                        color = YtmColors.Text,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color.White.copy(alpha = 0.06f))
                                .padding(12.dp),
                        ) {
                            Text(
                                text = "${st.matched}",
                                fontFamily = YtmFonts.Inter,
                                fontWeight = FontWeight.Bold,
                                fontSize = 20.sp,
                                color = YtmColors.Text,
                            )
                            Text(
                                text = androidx.compose.ui.res.stringResource(com.ytmrs.android.R.string.transfer_added),
                                fontFamily = YtmFonts.Inter,
                                fontSize = 11.5.sp,
                                color = YtmColors.TextDim,
                            )
                        }
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color.White.copy(alpha = 0.06f))
                                .padding(12.dp),
                        ) {
                            Text(
                                text = "${st.unmatchedTitles.size}",
                                fontFamily = YtmFonts.Inter,
                                fontWeight = FontWeight.Bold,
                                fontSize = 20.sp,
                                color = YtmColors.Text,
                            )
                            Text(
                                text = androidx.compose.ui.res.stringResource(com.ytmrs.android.R.string.transfer_not_in_ytm),
                                fontFamily = YtmFonts.Inter,
                                fontSize = 11.5.sp,
                                color = YtmColors.TextDim,
                            )
                        }
                    }
                    if (st.unmatchedTitles.isNotEmpty()) {
                        Text(
                            text = androidx.compose.ui.res.stringResource(com.ytmrs.android.R.string.transfer_not_added_count, st.unmatchedTitles.size),
                            fontFamily = YtmFonts.Inter,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 11.sp,
                            color = YtmColors.TextDim,
                        )
                        st.unmatchedTitles.take(15).forEach { title ->
                            Text(
                                text = "• $title",
                                fontFamily = YtmFonts.Inter,
                                fontSize = 12.sp,
                                color = YtmColors.TextDim,
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(16.dp))
                            .background(YtmColors.Text)
                            .clickable { SpotifyImporter.resetState() }
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                    ) {
                        Text(
                            text = androidx.compose.ui.res.stringResource(com.ytmrs.android.R.string.transfer_another),
                            fontFamily = YtmFonts.Inter,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.sp,
                            color = YtmColors.OnText,
                        )
                    }
                }
            } else {
                // 1 · QUÉ COPIAR
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color.White.copy(alpha = 0.06f))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = androidx.compose.ui.res.stringResource(com.ytmrs.android.R.string.transfer_step1),
                        fontFamily = YtmFonts.Inter,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        color = YtmColors.TextDim,
                    )
                    if (!spDc.isNullOrBlank()) {
                        if (loadingLibrary) {
                            Text(
                                text = androidx.compose.ui.res.stringResource(com.ytmrs.android.R.string.transfer_loading_lists),
                                fontFamily = YtmFonts.Inter,
                                fontSize = 12.5.sp,
                                color = YtmColors.TextDim,
                            )
                        } else if (libraryError != null) {
                            Text(
                                text = libraryError!!,
                                fontFamily = YtmFonts.Inter,
                                fontSize = 12.5.sp,
                                color = Color(0xFFFF6B6B),
                            )
                        } else {
                            val likedSelected = selectedSource == "liked" && playlistLink.isBlank()
                            val lc = remember(context) { com.ytmrs.android.theme.localizedContext(context) }
                            SpotifySelectableRow(
                                title = androidx.compose.ui.res.stringResource(com.ytmrs.android.R.string.transfer_liked_songs),
                                subtitle = accountSummary?.likedCount?.let { androidx.compose.ui.res.stringResource(com.ytmrs.android.R.string.transfer_songs_count, it) }
                                    ?: androidx.compose.ui.res.stringResource(com.ytmrs.android.R.string.transfer_your_liked),
                                selected = likedSelected,
                                accent = accent,
                                isLiked = true,
                                artUrl = null,
                                onClick = {
                                    playlistLink = ""
                                    selectedSource = "liked"
                                    targetPlaylistName = lc.getString(com.ytmrs.android.R.string.transfer_liked_from_spotify)
                                },
                            )
                            val playlists = accountSummary?.playlists.orEmpty()
                            if (playlists.isNotEmpty()) {
                                val playlistLabel = androidx.compose.ui.res.stringResource(com.ytmrs.android.R.string.transfer_playlist_label)
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(max = 240.dp)
                                        .verticalScroll(rememberScrollState()),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    playlists.forEach { pl ->
                                        val isSel = selectedSource == pl.id && playlistLink.isBlank()
                                        SpotifySelectableRow(
                                            title = pl.name,
                                            subtitle = buildString {
                                                append(playlistLabel)
                                                if (pl.owner.isNotBlank()) append(" · ${pl.owner}")
                                                if (pl.trackCount > 0) append(" (${pl.trackCount})")
                                            },
                                            selected = isSel,
                                            accent = accent,
                                            isLiked = false,
                                            artUrl = pl.artUrl,
                                            onClick = {
                                                playlistLink = ""
                                                selectedSource = pl.id
                                                targetPlaylistName = lc.getString(com.ytmrs.android.R.string.transfer_from_spotify_fmt, pl.name)
                                            },
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Text(
                        text = androidx.compose.ui.res.stringResource(com.ytmrs.android.R.string.transfer_paste_url),
                        fontFamily = YtmFonts.Inter,
                        fontSize = 12.sp,
                        color = YtmColors.TextDim,
                    )
                    BasicTextField(
                        value = playlistLink,
                        onValueChange = {
                            playlistLink = it
                            if (it.isNotBlank()) selectedSource = null
                        },
                        singleLine = true,
                        textStyle = TextStyle(
                            fontFamily = YtmFonts.Inter,
                            fontSize = 13.5.sp,
                            color = YtmColors.Text,
                        ),
                        cursorBrush = SolidColor(accent),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color.White.copy(alpha = 0.08f))
                            .padding(horizontal = 12.dp, vertical = 11.dp),
                        decorationBox = { inner ->
                            if (playlistLink.isEmpty()) {
                                Text(
                                    text = "https://open.spotify.com/playlist/...",
                                    fontFamily = YtmFonts.Inter,
                                    fontSize = 13.5.sp,
                                    color = YtmColors.TextFaint,
                                )
                            }
                            inner()
                        },
                    )
                }

                // 2 · CUENTA DE SPOTIFY
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color.White.copy(alpha = 0.06f))
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = androidx.compose.ui.res.stringResource(com.ytmrs.android.R.string.transfer_step2),
                            fontFamily = YtmFonts.Inter,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            color = YtmColors.TextDim,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = if (!spDc.isNullOrBlank()) {
                                accountSummary?.displayName ?: androidx.compose.ui.res.stringResource(com.ytmrs.android.R.string.transfer_signed_in)
                            } else {
                                androidx.compose.ui.res.stringResource(com.ytmrs.android.R.string.transfer_not_signed_in)
                            },
                            fontFamily = YtmFonts.Inter,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.sp,
                            color = YtmColors.Text,
                        )
                        Text(
                            text = if (!spDc.isNullOrBlank()) {
                                androidx.compose.ui.res.stringResource(com.ytmrs.android.R.string.transfer_signed_in_tiers)
                            } else {
                                androidx.compose.ui.res.stringResource(com.ytmrs.android.R.string.transfer_needs_signin_desc)
                            },
                            fontFamily = YtmFonts.Inter,
                            fontSize = 12.sp,
                            color = YtmColors.TextDim,
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color.White.copy(alpha = 0.12f))
                            .clickable {
                                if (!spDc.isNullOrBlank()) {
                                    SpotifyImporter.signOut(context)
                                }
                                onOpenLogin()
                            }
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                    ) {
                        Text(
                            text = if (!spDc.isNullOrBlank()) androidx.compose.ui.res.stringResource(com.ytmrs.android.R.string.transfer_change_btn) else androidx.compose.ui.res.stringResource(com.ytmrs.android.R.string.transfer_signin_btn),
                            fontFamily = YtmFonts.Inter,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 12.5.sp,
                            color = YtmColors.Text,
                        )
                    }
                }

                // 3 · NUEVA LISTA DE YOUTUBE MUSIC
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color.White.copy(alpha = 0.06f))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = androidx.compose.ui.res.stringResource(com.ytmrs.android.R.string.transfer_step3),
                        fontFamily = YtmFonts.Inter,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        color = YtmColors.TextDim,
                    )
                    BasicTextField(
                        value = targetPlaylistName,
                        onValueChange = { targetPlaylistName = it },
                        singleLine = true,
                        textStyle = TextStyle(
                            fontFamily = YtmFonts.Inter,
                            fontSize = 13.5.sp,
                            color = YtmColors.Text,
                        ),
                        cursorBrush = SolidColor(accent),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color.White.copy(alpha = 0.08f))
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        decorationBox = { inner ->
                            if (targetPlaylistName.isEmpty()) {
                                Text(
                                    text = androidx.compose.ui.res.stringResource(com.ytmrs.android.R.string.transfer_playlist_name_hint),
                                    fontFamily = YtmFonts.Inter,
                                    fontSize = 13.5.sp,
                                    color = YtmColors.TextFaint,
                                )
                            }
                            inner()
                        },
                    )
                    Text(
                        text = androidx.compose.ui.res.stringResource(com.ytmrs.android.R.string.transfer_private_note),
                        fontFamily = YtmFonts.Inter,
                        fontSize = 11.5.sp,
                        color = YtmColors.TextDim,
                    )
                }

                when (val st = transferState) {
                    is SpotifyTransferState.Running -> {
                        Text(
                            text = if (st.total > 0) {
                                androidx.compose.ui.res.stringResource(com.ytmrs.android.R.string.transfer_progress_fmt, st.playlistName, st.processed, st.total, st.matched)
                            } else {
                                st.playlistName
                            },
                            fontFamily = YtmFonts.Inter,
                            fontSize = 13.sp,
                            color = accent,
                        )
                    }
                    is SpotifyTransferState.Error -> {
                        Text(
                            text = st.message,
                            fontFamily = YtmFonts.Inter,
                            fontSize = 12.5.sp,
                            color = Color(0xFFFF6B6B),
                        )
                    }
                    else -> Unit
                }

                val canStart = effectiveSource != null && transferState !is SpotifyTransferState.Running
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(22.dp))
                        .background(if (canStart) YtmColors.Text else Color.White.copy(alpha = 0.10f))
                        .clickable(enabled = canStart) {
                            SpotifyImporter.startTransfer(
                                context = context,
                                rawSource = effectiveSource!!,
                                customPlaylistName = targetPlaylistName.takeIf { it.isNotBlank() },
                            )
                        }
                        .padding(vertical = 13.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = if (transferState is SpotifyTransferState.Running) androidx.compose.ui.res.stringResource(com.ytmrs.android.R.string.transfer_transferring) else androidx.compose.ui.res.stringResource(com.ytmrs.android.R.string.transfer_start_btn),
                        fontFamily = YtmFonts.Inter,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = if (canStart) YtmColors.OnText else YtmColors.TextFaint,
                    )
                }
            }
        }
    }
}

@Composable
private fun SpotifySelectableRow(
    title: String,
    subtitle: String,
    selected: Boolean,
    accent: Color,
    isLiked: Boolean,
    artUrl: String?,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) Color.White.copy(alpha = 0.08f) else Color.White.copy(alpha = 0.03f))
            .then(
                if (selected) {
                    Modifier.border(1.5.dp, accent, RoundedCornerShape(12.dp))
                } else {
                    Modifier
                }
            )
            .clickable { onClick() }
            .padding(horizontal = 10.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (isLiked) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(
                        Brush.linearGradient(
                            listOf(Color(0xFF4528DC), Color(0xFF7B6EF6)),
                        ),
                    ),
                contentAlignment = Alignment.Center,
            ) {
                LucideIcon(glyph = Lucide.HEART, size = 18.sp, tint = Color.White)
            }
        } else if (!artUrl.isNullOrBlank()) {
            AsyncImage(
                model = artUrl,
                contentDescription = title,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color.White.copy(alpha = 0.08f)),
            )
        } else {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(0xFF1DB954).copy(alpha = 0.25f)),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = title.firstOrNull()?.uppercase() ?: "S",
                    fontFamily = YtmFonts.Inter,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    color = YtmColors.Text,
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                fontFamily = YtmFonts.Inter,
                fontWeight = FontWeight.SemiBold,
                fontSize = 13.5.sp,
                color = YtmColors.Text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                fontFamily = YtmFonts.Inter,
                fontSize = 11.5.sp,
                color = YtmColors.TextDim,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(10.dp))
        Box(
            modifier = Modifier
                .size(20.dp)
                .clip(CircleShape)
                .border(1.8.dp, if (selected) accent else YtmColors.TextFaint, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            if (selected) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(accent),
                )
            }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun SpotifyLoginDialog(
    onDismiss: () -> Unit,
) {
    var loading by remember { mutableStateOf(true) }
    var errorText by remember { mutableStateOf<String?>(null) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(YtmColors.Bg)
                .statusBarsPadding(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(YtmColors.Surface)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = androidx.compose.ui.res.stringResource(com.ytmrs.android.R.string.transfer_signin_spotify),
                    fontFamily = YtmFonts.Inter,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    color = YtmColors.Text,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = androidx.compose.ui.res.stringResource(com.ytmrs.android.R.string.action_close),
                    fontFamily = YtmFonts.Inter,
                    fontSize = 13.sp,
                    color = YtmColors.TextDim,
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onDismiss() }
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                )
            }
            if (loading) {
                LinearProgressIndicator(
                    color = Color(0xFF1DB954),
                    trackColor = Color.White.copy(alpha = 0.08f),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { ctx ->
                        WebView(ctx).apply {
                            webViewRef = this
                            layoutParams = ViewGroup.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT,
                            )
                            val cm = CookieManager.getInstance()
                            cm.setAcceptCookie(true)
                            cm.setAcceptThirdPartyCookies(this, true)
                            SpotifyImporter.clearSpotifyWebViewCookies()
                            settings.javaScriptEnabled = true
                            settings.domStorageEnabled = true
                            @Suppress("DEPRECATION")
                            settings.databaseEnabled = true
                            settings.javaScriptCanOpenWindowsAutomatically = true
                            webChromeClient = WebChromeClient()
                            webViewClient = object : WebViewClient() {
                                override fun shouldOverrideUrlLoading(
                                    view: WebView?,
                                    request: WebResourceRequest?,
                                ): Boolean {
                                    val nextUrl = request?.url?.toString() ?: return false
                                    if (nextUrl.startsWith("https://accounts.google.com/o/oauth2") &&
                                        !nextUrl.contains("prompt=")
                                    ) {
                                        val sep = if ('?' in nextUrl) '&' else '?'
                                        view?.loadUrl("${nextUrl}${sep}prompt=select_account")
                                        return true
                                    }
                                    return !(nextUrl.startsWith("https://") || nextUrl.startsWith("http://"))
                                }

                                override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                                    loading = true
                                    errorText = null
                                }

                                override fun onPageFinished(view: WebView?, url: String?) {
                                    loading = false
                                    cm.flush()
                                    if (url?.startsWith("https://open.spotify.com") == true) {
                                        val cookies = cm.getCookie("https://open.spotify.com") ?: ""
                                        val spDcCookie = cookies.split(";")
                                            .map { it.trim() }
                                            .firstOrNull { it.startsWith("sp_dc=") }
                                            ?.removePrefix("sp_dc=")
                                        if (!spDcCookie.isNullOrBlank()) {
                                            SpotifyImporter.saveSpDc(ctx, spDcCookie)
                                            onDismiss()
                                        }
                                    }
                                }

                                override fun onReceivedError(
                                    view: WebView?,
                                    request: WebResourceRequest?,
                                    error: WebResourceError?,
                                ) {
                                    if (request?.isForMainFrame == true) {
                                        loading = false
                                        errorText = error?.description?.toString()?.takeIf { it.isNotBlank() }
                                            ?: com.ytmrs.android.theme.localizedContext(ctx).getString(com.ytmrs.android.R.string.transfer_load_failed)
                                    }
                                }
                            }
                            loadUrl("https://accounts.spotify.com/en/login?continue=https%3A%2F%2Fopen.spotify.com%2F")
                        }
                    },
                )
                errorText?.let { msg ->
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(YtmColors.Bg)
                            .padding(24.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = msg,
                            fontFamily = YtmFonts.Inter,
                            fontSize = 14.sp,
                            color = YtmColors.TextDim,
                        )
                        Spacer(Modifier.height(12.dp))
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(16.dp))
                                .background(YtmColors.Text)
                                .clickable {
                                    errorText = null
                                    loading = true
                                    webViewRef?.reload()
                                }
                                .padding(horizontal = 16.dp, vertical = 9.dp),
                        ) {
                            Text(
                                text = androidx.compose.ui.res.stringResource(com.ytmrs.android.R.string.action_retry),
                                fontFamily = YtmFonts.Inter,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 13.sp,
                                color = YtmColors.OnText,
                            )
                        }
                    }
                }
            }
        }
    }
}
