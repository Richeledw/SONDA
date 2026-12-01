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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.ytmrs.android.model.Card
import com.ytmrs.android.model.LibraryTab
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
fun LibraryScreen(
    isSignedIn: Boolean,
    state: LibraryUiState,
    currentPlayingId: String?,
    downloads: List<com.ytmrs.android.downloads.DownloadedTrackEntity> = emptyList(),
    totalDownloadBytes: Long = 0L,
    showDetail: Boolean = false,
    userPlaylists: List<Card> = emptyList(),
    onSignInClick: () -> Unit,
    onSelectTab: (LibraryTab) -> Unit,
    onOpenSection: (LibraryTab) -> Unit = { onSelectTab(it) },
    onBackFromSection: () -> Unit = {},
    onCreatePlaylist: (String) -> Unit = {},
    onRetry: () -> Unit,
    onCardClick: (Card) -> Unit,
    onTrackClick: (Track, List<Track>) -> Unit,
    onTrackMenu: ((Track) -> Unit)? = null,
    onDeleteDownload: ((String) -> Unit)? = null,
    onDeleteAllDownloads: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val accent = LocalYtmAccent.current
    var confirmDeleteAll by remember { mutableStateOf(false) }
    var pendingDeleteId by remember { mutableStateOf<Pair<String, String>?>(null) }
    var createPlaylistOpen by remember { mutableStateOf(false) }
    var newPlaylistTitle by remember { mutableStateOf("") }
    var spotifyTransferOpen by remember { mutableStateOf(false) }
    var spotifyLoginOpen by remember { mutableStateOf(false) }

    if (spotifyTransferOpen) {
        SpotifyTransferDialog(
            accent = accent,
            onDismiss = { spotifyTransferOpen = false },
            onOpenLogin = { spotifyLoginOpen = true },
        )
    }
    if (spotifyLoginOpen) {
        SpotifyLoginDialog(onDismiss = { spotifyLoginOpen = false })
    }

    if (createPlaylistOpen) {
        AlertDialog(
            onDismissRequest = { createPlaylistOpen = false },
            containerColor = YtmColors.Menu,
            titleContentColor = YtmColors.Text,
            textContentColor = YtmColors.TextDim,
            title = {
                Text(
                    text = "Nueva lista",
                    fontFamily = YtmFonts.Inter,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                )
            },
            text = {
                androidx.compose.foundation.text.BasicTextField(
                    value = newPlaylistTitle,
                    onValueChange = { if (it.length <= 60) newPlaylistTitle = it },
                    singleLine = true,
                    textStyle = androidx.compose.ui.text.TextStyle(
                        fontFamily = YtmFonts.Inter,
                        fontSize = 15.sp,
                        color = YtmColors.Text,
                    ),
                    cursorBrush = androidx.compose.ui.graphics.SolidColor(YtmColors.Text),
                    decorationBox = { inner ->
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color.White.copy(alpha = 0.08f))
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                        ) {
                            if (newPlaylistTitle.isEmpty()) {
                                Text(
                                    text = "Nombre de la lista",
                                    fontFamily = YtmFonts.Inter,
                                    fontSize = 15.sp,
                                    color = YtmColors.TextFaint,
                                )
                            }
                            inner()
                        }
                    },
                )
            },
            confirmButton = {
                TextButton(
                    enabled = newPlaylistTitle.trim().isNotEmpty(),
                    onClick = {
                        val title = newPlaylistTitle.trim()
                        createPlaylistOpen = false
                        newPlaylistTitle = ""
                        onCreatePlaylist(title)
                    },
                ) {
                    Text("Crear", color = accent, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { createPlaylistOpen = false }) {
                    Text("Cancelar", color = YtmColors.TextDim)
                }
            },
        )
    }

    if (!showDetail) {
        val sectionItems = remember {
            listOf(
                LibraryTab.DOWNLOADS to Lucide.DOWNLOAD,
                LibraryTab.HISTORY to Lucide.HISTORY,
                LibraryTab.LIKED to Lucide.HEART,
                LibraryTab.ALBUMS to Lucide.DISC_3,
                LibraryTab.ARTISTS to Lucide.USER,
                LibraryTab.PODCASTS to Lucide.RADIO,
            )
        }
        val playlistCards = remember(userPlaylists, state.selectedTab, state.cards) {
            userPlaylists.ifEmpty {
                if (state.selectedTab == LibraryTab.PLAYLISTS) state.cards else emptyList()
            }
        }

        LazyColumn(
            modifier = modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 192.dp),
        ) {
            item {
                Text(
                    text = StringsEs.NAV_LIBRARY,
                    fontFamily = YtmFonts.Inter,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 28.sp,
                    color = YtmColors.Text,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                )
            }

            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(Color.White.copy(alpha = 0.05f))
                        .border(1.dp, Color.White.copy(alpha = 0.06f), RoundedCornerShape(18.dp)),
                ) {
                    sectionItems.forEachIndexed { idx, (tab, glyph) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onOpenSection(tab) }
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            LucideIcon(glyph = glyph, size = 18.sp, tint = YtmColors.Text)
                            Spacer(Modifier.width(14.dp))
                            Text(
                                text = tab.label,
                                fontFamily = YtmFonts.Inter,
                                fontWeight = FontWeight.Medium,
                                fontSize = 15.5.sp,
                                color = YtmColors.Text,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            if (tab == LibraryTab.DOWNLOADS && downloads.isNotEmpty()) {
                                Text(
                                    text = "${downloads.size}",
                                    fontFamily = YtmFonts.Inter,
                                    fontSize = 13.sp,
                                    color = YtmColors.TextDim,
                                )
                                Spacer(Modifier.width(8.dp))
                            }
                            LucideIcon(glyph = Lucide.CHEVRON_RIGHT, size = 16.sp, tint = YtmColors.TextFaint)
                        }
                        if (idx < sectionItems.lastIndex) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 48.dp, end = 16.dp)
                                    .height(0.5.dp)
                                    .background(Color.White.copy(alpha = 0.08f)),
                            )
                        }
                    }
                }
            }

            item {
                Spacer(Modifier.height(22.dp))
                Text(
                    text = "Listas de reproducción",
                    fontFamily = YtmFonts.Inter,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                    color = YtmColors.Text,
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
                Spacer(Modifier.height(12.dp))
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    item {
                        Column(
                            modifier = Modifier
                                .width(152.dp)
                                .clickable {
                                    if (!isSignedIn) {
                                        onSignInClick()
                                    } else {
                                        newPlaylistTitle = ""
                                        createPlaylistOpen = true
                                    }
                                },
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(152.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(Color.White.copy(alpha = 0.08f))
                                    .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(16.dp)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = "+",
                                    fontFamily = YtmFonts.Inter,
                                    fontWeight = FontWeight.Light,
                                    fontSize = 38.sp,
                                    color = YtmColors.Text,
                                )
                            }
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = "Nueva lista",
                                fontFamily = YtmFonts.Inter,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 14.sp,
                                color = YtmColors.Text,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "Guardada en YouTube",
                                fontFamily = YtmFonts.Inter,
                                fontSize = 12.sp,
                                color = YtmColors.TextDim,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

                    item {
                        Column(
                            modifier = Modifier
                                .width(152.dp)
                                .clickable { spotifyTransferOpen = true },
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(152.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(Color(0xFF1DB954).copy(alpha = 0.16f))
                                    .border(1.dp, Color(0xFF1DB954).copy(alpha = 0.35f), RoundedCornerShape(16.dp)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(52.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(Color(0xFF1DB954)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = "S",
                                        fontFamily = YtmFonts.Inter,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 24.sp,
                                        color = Color.Black,
                                    )
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = "Importar de Spotify",
                                fontFamily = YtmFonts.Inter,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 14.sp,
                                color = YtmColors.Text,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "Listas y favoritas",
                                fontFamily = YtmFonts.Inter,
                                fontSize = 12.sp,
                                color = YtmColors.TextDim,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

                    items(playlistCards) { card ->
                        Column(
                            modifier = Modifier
                                .width(152.dp)
                                .clickable { onCardClick(card) },
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(152.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(Color.White.copy(alpha = 0.08f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                val thumb = Thumb.pick(card.thumbs, 360)?.let { Thumb.sized(it, 480) }
                                if (thumb != null) {
                                    AsyncImage(
                                        model = thumb,
                                        contentDescription = card.title,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                } else {
                                    LucideIcon(glyph = Lucide.LIST_MUSIC, size = 30.sp, tint = YtmColors.TextDim)
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = card.title,
                                fontFamily = YtmFonts.Inter,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 14.sp,
                                color = YtmColors.Text,
                                maxLines = 1,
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

            if (!isSignedIn) {
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 28.dp, vertical = 28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = "Inicia sesión en tu cuenta de Google para ver tus canciones favoritas, playlists e historial de YouTube Music.",
                            fontFamily = YtmFonts.Inter,
                            fontSize = 13.5.sp,
                            lineHeight = 19.sp,
                            color = YtmColors.TextDim,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(Modifier.height(16.dp))
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(22.dp))
                                .background(YtmColors.Text)
                                .clickable(onClick = onSignInClick)
                                .padding(horizontal = 24.dp, vertical = 11.dp),
                        ) {
                            Text(
                                text = "Iniciar sesión",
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
        return
    }

    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.08f))
                    .clickable(onClick = onBackFromSection),
                contentAlignment = Alignment.Center,
            ) {
                LucideIcon(glyph = Lucide.CHEVRON_LEFT, size = 18.sp, tint = YtmColors.Text)
            }
            Spacer(Modifier.width(12.dp))
            Text(
                text = state.selectedTab.label,
                fontFamily = YtmFonts.Inter,
                fontWeight = FontWeight.Bold,
                fontSize = 22.sp,
                color = YtmColors.Text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        Spacer(Modifier.height(4.dp))

        if (state.selectedTab == LibraryTab.DOWNLOADS) {
            DownloadsBody(
                downloads = downloads,
                totalBytes = totalDownloadBytes,
                currentPlayingId = currentPlayingId,
                accent = accent,
                onTrackClick = onTrackClick,
                onTrackMenu = onTrackMenu,
                onRequestDeleteOne = { id, title -> pendingDeleteId = id to title },
                onRequestDeleteAll = { confirmDeleteAll = true },
            )
            if (confirmDeleteAll && onDeleteAllDownloads != null) {
                AlertDialog(
                    onDismissRequest = { confirmDeleteAll = false },
                    containerColor = YtmColors.Menu,
                    titleContentColor = YtmColors.Text,
                    textContentColor = YtmColors.TextDim,
                    title = { Text("¿Borrar todas las descargas?", fontFamily = YtmFonts.Inter, fontWeight = FontWeight.Bold, fontSize = 18.sp) },
                    text = { Text("Se eliminarán todas las canciones descargadas de este dispositivo.", fontFamily = YtmFonts.Inter, fontSize = 13.5.sp) },
                    confirmButton = {
                        TextButton(onClick = { confirmDeleteAll = false; onDeleteAllDownloads() }) {
                            Text("Borrar todo", color = accent)
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { confirmDeleteAll = false }) {
                            Text("Cancelar", color = YtmColors.TextDim)
                        }
                    },
                )
            }
            pendingDeleteId?.let { (id, title) ->
                AlertDialog(
                    onDismissRequest = { pendingDeleteId = null },
                    containerColor = YtmColors.Menu,
                    titleContentColor = YtmColors.Text,
                    textContentColor = YtmColors.TextDim,
                    title = { Text("¿Eliminar descarga?", fontFamily = YtmFonts.Inter, fontWeight = FontWeight.Bold, fontSize = 18.sp) },
                    text = { Text("Se eliminará \"$title\" del almacenamiento local.", fontFamily = YtmFonts.Inter, fontSize = 13.5.sp) },
                    confirmButton = {
                        TextButton(onClick = { pendingDeleteId = null; onDeleteDownload?.invoke(id) }) {
                            Text("Eliminar", color = accent)
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { pendingDeleteId = null }) {
                            Text("Cancelar", color = YtmColors.TextDim)
                        }
                    },
                )
            }
            return
        }

        if (!isSignedIn) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.08f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        LucideIcon(glyph = Lucide.LIBRARY, size = 28.sp, tint = YtmColors.Text)
                    }
                    Spacer(Modifier.height(16.dp))
                    Text(
                        text = StringsEs.NAV_LIBRARY,
                        fontFamily = YtmFonts.Inter,
                        fontWeight = FontWeight.Bold,
                        fontSize = 22.sp,
                        color = YtmColors.Text,
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = StringsEs.LIBRARY_SIGN_IN_HINT,
                        fontFamily = YtmFonts.Inter,
                        fontSize = 14.sp,
                        color = YtmColors.TextDim,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(20.dp))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(20.dp))
                            .background(YtmColors.Text)
                            .clickable(onClick = onSignInClick)
                            .padding(horizontal = 22.dp, vertical = 11.dp),
                    ) {
                        Text(
                            text = StringsEs.SIGN_IN_GOOGLE,
                            fontFamily = YtmFonts.Inter,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.sp,
                            color = YtmColors.OnText,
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
                            text = "Error: ${state.error}",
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

            state.selectedTab == LibraryTab.LIKED || state.selectedTab == LibraryTab.HISTORY -> {
                if (state.tracks.isEmpty()) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(
                            text = StringsEs.LIBRARY_EMPTY,
                            fontFamily = YtmFonts.Inter,
                            fontSize = 15.sp,
                            color = YtmColors.TextDim,
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(top = 4.dp, bottom = 192.dp),
                    ) {
                        itemsIndexed(
                            items = state.tracks,
                            key = { idx, t -> "${t.id}_$idx" },
                        ) { _, track ->
                            LibraryTrackRow(
                                track = track,
                                isPlaying = track.id == currentPlayingId,
                                accent = accent,
                                onClick = { onTrackClick(track, state.tracks) },
                                onMenuClick = onTrackMenu?.let { cb -> { cb(track) } },
                            )
                        }
                    }
                }
            }

            else -> {
                if (state.cards.isEmpty()) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(
                            text = StringsEs.LIBRARY_EMPTY,
                            fontFamily = YtmFonts.Inter,
                            fontSize = 15.sp,
                            color = YtmColors.TextDim,
                        )
                    }
                } else {
                    val rows = state.cards.chunked(2)
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        items(rows) { pair ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                            ) {
                                pair.forEach { card ->
                                    LibraryCardItem(
                                        card = card,
                                        onClick = { onCardClick(card) },
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                                if (pair.size == 1) {
                                    Spacer(Modifier.weight(1f))
                                }
                            }
                        }
                        item { Spacer(Modifier.height(92.dp)) }
                    }
                }
            }
        }
    }
}

@Composable
private fun LibraryCardItem(
    card: Card,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val thumb = Thumb.pick(card.thumbs, 360)?.let { Thumb.sized(it, 480) }
    val shape = if (card.round) CircleShape else RoundedCornerShape(YtmRadii.Card)

    Column(
        modifier = modifier.clickable(onClick = onClick),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(shape)
                .background(YtmColors.Surface),
        ) {
            if (thumb != null) {
                AsyncImage(
                    model = thumb,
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

@Composable
private fun LibraryTrackRow(
    track: Track,
    isPlaying: Boolean,
    accent: Color,
    onClick: () -> Unit,
    onMenuClick: (() -> Unit)? = null,
) {
    val thumb = Thumb.pick(track.thumbs, 120)?.let { Thumb.sized(it, 160) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .background(if (isPlaying) Color.White.copy(alpha = 0.08f) else Color.Transparent)
            .padding(horizontal = 16.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(RoundedCornerShape(YtmRadii.Thumb))
                .background(YtmColors.Surface),
        ) {
            if (thumb != null) {
                AsyncImage(
                    model = thumb,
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
                fontWeight = if (isPlaying) FontWeight.SemiBold else FontWeight.Medium,
                fontSize = 14.5.sp,
                color = if (isPlaying) accent else YtmColors.Text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            val sub = track.artistLine()
            if (sub.isNotBlank()) {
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
        if (onMenuClick != null) {
            TrackMenuButton(onClick = onMenuClick)
        }
    }
}

@Composable
private fun DownloadsBody(
    downloads: List<com.ytmrs.android.downloads.DownloadedTrackEntity>,
    totalBytes: Long,
    currentPlayingId: String?,
    accent: Color,
    onTrackClick: (Track, List<Track>) -> Unit,
    onTrackMenu: ((Track) -> Unit)?,
    onRequestDeleteOne: (String, String) -> Unit,
    onRequestDeleteAll: () -> Unit,
) {
    val tracks = remember(downloads) { downloads.map { it.toTrack() } }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "${downloads.size} ${if (downloads.size == 1) "canción" else "canciones"} • ${formatSize(totalBytes)}",
                fontFamily = YtmFonts.Inter,
                fontSize = 13.sp,
                color = YtmColors.TextDim,
            )
            if (downloads.isNotEmpty()) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color.White.copy(alpha = 0.08f))
                        .clickable(onClick = onRequestDeleteAll)
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                ) {
                    Text(
                        text = "Borrar todo",
                        fontFamily = YtmFonts.Inter,
                        fontWeight = FontWeight.Medium,
                        fontSize = 12.5.sp,
                        color = YtmColors.Text,
                    )
                }
            }
        }

        if (downloads.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(24.dp),
                ) {
                    LucideIcon(glyph = Lucide.DOWNLOAD, size = 34.sp, tint = YtmColors.TextFaint)
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "Sin descargas todavía",
                        fontFamily = YtmFonts.Inter,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 16.sp,
                        color = YtmColors.Text,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Usa \"Descargar\" en cualquier canción o \"Descargar todo\" en un álbum o lista.",
                        fontFamily = YtmFonts.Inter,
                        fontSize = 13.sp,
                        color = YtmColors.TextDim,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(top = 6.dp, bottom = 192.dp),
            ) {
                itemsIndexed(downloads, key = { _, d -> d.videoId }) { idx, entity ->
                    val track = tracks[idx]
                    val isPlaying = track.id == currentPlayingId
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onTrackClick(track, tracks) }
                            .background(if (isPlaying) Color.White.copy(alpha = 0.08f) else Color.Transparent)
                            .padding(horizontal = 16.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(YtmRadii.Thumb))
                                .background(YtmColors.Surface),
                            contentAlignment = Alignment.Center,
                        ) {
                            val localCover = entity.coverPath?.takeIf { java.io.File(it).exists() }
                            if (localCover != null) {
                                AsyncImage(
                                    model = java.io.File(localCover),
                                    contentDescription = entity.title,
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
                                text = entity.title,
                                fontFamily = YtmFonts.Inter,
                                fontWeight = if (isPlaying) FontWeight.SemiBold else FontWeight.Medium,
                                fontSize = 14.5.sp,
                                color = if (isPlaying) accent else YtmColors.Text,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            val sub = buildString {
                                if (entity.artistsText.isNotBlank()) append(entity.artistsText)
                                if (entity.sizeBytes > 0) {
                                    if (isNotEmpty()) append(" • ")
                                    append(formatSize(entity.sizeBytes))
                                }
                            }
                            if (sub.isNotBlank()) {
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
                        if (onTrackMenu != null) {
                            TrackMenuButton(onClick = { onTrackMenu(track) })
                        }
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .clickable { onRequestDeleteOne(entity.videoId, entity.title) },
                            contentAlignment = Alignment.Center,
                        ) {
                            LucideIcon(glyph = Lucide.TRASH_2, size = 16.sp, tint = YtmColors.TextDim)
                        }
                    }
                }
            }
        }
    }
}

private fun formatSize(bytes: Long): String {
    if (bytes < 1024L) return "$bytes B"
    val kb = bytes / 1024.0
    if (kb < 1024.0) return String.format(java.util.Locale.US, "%.0f KB", kb)
    val mb = kb / 1024.0
    if (mb < 1024.0) return String.format(java.util.Locale.US, "%.1f MB", mb)
    val gb = mb / 1024.0
    return String.format(java.util.Locale.US, "%.2f GB", gb)
}
