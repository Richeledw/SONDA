package com.ytmrs.android.ui

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.ytmrs.android.model.Card
import com.ytmrs.android.model.Target
import com.ytmrs.android.model.Thumb
import com.ytmrs.android.model.Track
import com.ytmrs.android.theme.LocalYtmAccent
import com.ytmrs.android.theme.Lucide
import com.ytmrs.android.theme.LucideIcon
import com.ytmrs.android.theme.YtmColors
import com.ytmrs.android.theme.YtmFonts
import com.ytmrs.android.theme.YtmRadii

/**
 * Hoja inferior para elegir una lista existente o crear una "Nueva lista"
 * al tocar "Añadir a una lista" en el menú de una canción.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddToPlaylistSheet(
    track: Track,
    playlists: List<Card>,
    isLoading: Boolean,
    onDismiss: () -> Unit,
    onSelectPlaylist: (playlistId: String, playlistTitle: String) -> Unit,
    onCreatePlaylist: (title: String) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val accent = LocalYtmAccent.current
    var newListDialogOpen by remember { mutableStateOf(false) }
    var newListName by remember { mutableStateOf("") }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = YtmColors.Surface,
        contentColor = YtmColors.Text,
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(top = 10.dp, bottom = 6.dp)
                    .width(36.dp)
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(Color.White.copy(alpha = 0.22f)),
            )
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(bottom = 16.dp),
        ) {
            Text(
                text = androidx.compose.ui.res.stringResource(com.ytmrs.android.R.string.playlist_add_title),
                fontFamily = YtmFonts.Inter,
                fontWeight = FontWeight.Bold,
                fontSize = 17.sp,
                color = YtmColors.Text,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
            )
            Text(
                text = track.title,
                fontFamily = YtmFonts.Inter,
                fontSize = 13.sp,
                color = YtmColors.TextDim,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 20.dp),
            )
            Spacer(Modifier.height(10.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        newListName = ""
                        newListDialogOpen = true
                    }
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(YtmRadii.Thumb))
                        .background(accent.copy(alpha = 0.18f)),
                    contentAlignment = Alignment.Center,
                ) {
                    LucideIcon(glyph = Lucide.LIST_MUSIC, size = 20.sp, tint = accent)
                }
                Spacer(Modifier.width(14.dp))
                Text(
                    text = androidx.compose.ui.res.stringResource(com.ytmrs.android.R.string.library_new_playlist),
                    fontFamily = YtmFonts.Inter,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 15.sp,
                    color = accent,
                )
            }

            HorizontalDivider(
                color = Color.White.copy(alpha = 0.08f),
                modifier = Modifier.padding(vertical = 4.dp),
            )

            if (isLoading && playlists.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 28.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(color = accent, strokeWidth = 2.5.dp, modifier = Modifier.size(28.dp))
                }
            } else if (playlists.isEmpty()) {
                Text(
                    text = androidx.compose.ui.res.stringResource(com.ytmrs.android.R.string.playlist_empty_saved),
                    fontFamily = YtmFonts.Inter,
                    fontSize = 13.5.sp,
                    color = YtmColors.TextDim,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 20.dp),
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp),
                ) {
                    items(playlists, key = { (it.target as? Target.Playlist)?.id ?: it.title }) { card ->
                        val plId = (card.target as? Target.Playlist)?.id ?: return@items
                        if (plId == "LM" || plId == "SE") return@items
                        val thumb = remember(card.thumbs) {
                            Thumb.pick(card.thumbs, 100)?.let { Thumb.sized(it, 140) }
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onDismiss()
                                    onSelectPlaylist(plId, card.title)
                                }
                                .padding(horizontal = 20.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(YtmRadii.Thumb))
                                    .background(Color.White.copy(alpha = 0.08f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (thumb != null) {
                                    AsyncImage(
                                        model = thumb,
                                        contentDescription = card.title,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                } else {
                                    LucideIcon(glyph = Lucide.MUSIC, size = 18.sp, tint = YtmColors.TextFaint)
                                }
                            }
                            Spacer(Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = card.title,
                                    fontFamily = YtmFonts.Inter,
                                    fontWeight = FontWeight.Medium,
                                    fontSize = 14.5.sp,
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
            }
        }
    }

    if (newListDialogOpen) {
        AlertDialog(
            onDismissRequest = { newListDialogOpen = false },
            containerColor = YtmColors.Menu,
            titleContentColor = YtmColors.Text,
            textContentColor = YtmColors.TextDim,
            title = {
                Text(
                    text = androidx.compose.ui.res.stringResource(com.ytmrs.android.R.string.library_new_playlist),
                    fontFamily = YtmFonts.Inter,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = androidx.compose.ui.res.stringResource(com.ytmrs.android.R.string.playlist_create_desc),
                        fontFamily = YtmFonts.Inter,
                        fontSize = 13.sp,
                        color = YtmColors.TextDim,
                    )
                    OutlinedTextField(
                        value = newListName,
                        onValueChange = { if (it.length <= 100) newListName = it },
                        singleLine = true,
                        placeholder = { Text(androidx.compose.ui.res.stringResource(com.ytmrs.android.R.string.playlist_name_hint)) },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = YtmColors.Text,
                            unfocusedTextColor = YtmColors.Text,
                            focusedBorderColor = accent,
                            unfocusedBorderColor = Color.White.copy(alpha = 0.22f),
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = newListName.isNotBlank(),
                    onClick = {
                        val title = newListName.trim()
                        newListDialogOpen = false
                        onDismiss()
                        onCreatePlaylist(title)
                    },
                ) {
                    Text(androidx.compose.ui.res.stringResource(com.ytmrs.android.R.string.action_create), color = if (newListName.isNotBlank()) accent else YtmColors.TextFaint)
                }
            },
            dismissButton = {
                TextButton(onClick = { newListDialogOpen = false }) {
                    Text(androidx.compose.ui.res.stringResource(com.ytmrs.android.R.string.action_cancel), color = YtmColors.TextDim)
                }
            },
        )
    }
}
