package com.ytmrs.android.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.ytmrs.android.R
import com.ytmrs.android.auth.AuthSession
import com.ytmrs.android.theme.LocalYtmAccent
import com.ytmrs.android.theme.Lucide
import com.ytmrs.android.theme.LucideIcon
import com.ytmrs.android.theme.StringsEs
import com.ytmrs.android.theme.YtmColors
import com.ytmrs.android.theme.YtmFonts
import com.ytmrs.android.theme.YtmRadii
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

enum class SettingsSection(val title: String, val glyph: String) {
    ACCOUNT("Cuenta", Lucide.CIRCLE_USER),
    PLAYBACK("Reproducción", Lucide.PLAY),
    LYRICS("Letras", Lucide.MIC_VOCAL),
    APPEARANCE("Apariencia", Lucide.HEADPHONES),
    CONNECTIONS("Conexiones", Lucide.RADIO),
    GENERAL("General", Lucide.SETTINGS),
    ABOUT("Acerca de", Lucide.MUSIC),
}

@Composable
private fun SettingsSection.localizedTitle(): String = when (this) {
    SettingsSection.ACCOUNT -> androidx.compose.ui.res.stringResource(R.string.settings_account)
    SettingsSection.PLAYBACK -> androidx.compose.ui.res.stringResource(R.string.settings_playback)
    SettingsSection.LYRICS -> androidx.compose.ui.res.stringResource(R.string.settings_lyrics)
    SettingsSection.APPEARANCE -> androidx.compose.ui.res.stringResource(R.string.settings_appearance)
    SettingsSection.CONNECTIONS -> androidx.compose.ui.res.stringResource(R.string.settings_connections)
    SettingsSection.GENERAL -> androidx.compose.ui.res.stringResource(R.string.settings_general)
    SettingsSection.ABOUT -> androidx.compose.ui.res.stringResource(R.string.settings_about)
}

@Composable
fun SettingsScreen(
    settings: AppSettings,
    session: AuthSession?,
    displayName: String?,
    photoModel: Any?,
    activeSection: SettingsSection?,
    onSelectSection: (SettingsSection?) -> Unit,
    onEditProfileClick: () -> Unit,
    onUpdateSettings: ((AppSettings) -> AppSettings) -> Unit,
    onSignInClick: () -> Unit,
    onSignOutClick: () -> Unit,
    onShowWelcome: () -> Unit = {},
    onBack: () -> Unit = {},
    onOpenJam: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    var query by remember { mutableStateOf("") }
    val accent = LocalYtmAccent.current
    val context = androidx.compose.ui.platform.LocalContext.current

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
    ) {
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.08f))
                    .clickable {
                        if (activeSection != null) onSelectSection(null) else onBack()
                    },
                contentAlignment = Alignment.Center,
            ) {
                LucideIcon(glyph = Lucide.CHEVRON_LEFT, size = 20.sp, tint = YtmColors.Text)
            }
            Spacer(Modifier.width(12.dp))
            Text(
                text = activeSection?.localizedTitle() ?: androidx.compose.ui.res.stringResource(R.string.settings_title),
                fontFamily = YtmFonts.Inter,
                fontWeight = FontWeight.ExtraBold,
                fontSize = if (activeSection == null) 28.sp else 22.sp,
                color = YtmColors.Text,
            )
        }

        AnimatedContent(
            targetState = activeSection,
            transitionSpec = {
                val forward = initialState == null && targetState != null
                val dir = if (forward) 1 else -1
                (slideInHorizontally(
                    animationSpec = tween(durationMillis = 240, easing = FastOutSlowInEasing),
                ) { w -> dir * (w * 0.25f).toInt() } +
                    fadeIn(tween(durationMillis = 220, easing = FastOutSlowInEasing))) togetherWith
                    (slideOutHorizontally(
                        animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
                    ) { w -> -dir * (w * 0.25f).toInt() } +
                        fadeOut(tween(durationMillis = 160, easing = FastOutSlowInEasing)))
            },
            modifier = Modifier.fillMaxSize(),
        ) { currentSection ->
            if (currentSection == null) {
                Column(modifier = Modifier.fillMaxSize()) {
                    Spacer(Modifier.height(12.dp))
            // Buscador "Buscar ajustes"
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(42.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color.White.copy(alpha = 0.07f))
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                LucideIcon(glyph = Lucide.SEARCH, size = 16.sp, tint = YtmColors.TextDim)
                Spacer(Modifier.width(10.dp))
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    if (query.isEmpty()) {
                        Text(
                            text = androidx.compose.ui.res.stringResource(R.string.settings_search_box),
                            fontFamily = YtmFonts.Inter,
                            fontSize = 14.sp,
                            color = YtmColors.TextFaint,
                        )
                    }
                    BasicTextField(
                        value = query,
                        onValueChange = { query = it },
                        singleLine = true,
                        textStyle = TextStyle(
                            fontFamily = YtmFonts.Inter,
                            fontSize = 14.sp,
                            color = YtmColors.Text,
                        ),
                        cursorBrush = SolidColor(YtmColors.Text),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                if (query.isNotEmpty()) {
                    LucideIcon(
                        glyph = Lucide.X,
                        size = 15.sp,
                        tint = YtmColors.TextDim,
                        modifier = Modifier.clickable { query = "" },
                    )
                }
            }

            Spacer(Modifier.height(16.dp))

            val q = query.trim().lowercase()
            val sectionTitles = SettingsSection.entries.associateWith { it.localizedTitle().lowercase() }
            val groups = remember(q, sectionTitles) {
                val baseGroups = listOf(
                    listOf(SettingsSection.ACCOUNT, SettingsSection.APPEARANCE),
                    listOf(SettingsSection.PLAYBACK, SettingsSection.LYRICS, SettingsSection.CONNECTIONS),
                    listOf(SettingsSection.GENERAL, SettingsSection.ABOUT),
                )
                if (q.isEmpty()) {
                    baseGroups
                } else {
                    val flat = SettingsSection.entries.filter { sec ->
                        sectionTitles[sec].orEmpty().contains(q) || sectionKeywords(sec).any { it.contains(q) }
                    }
                    if (flat.isEmpty()) emptyList() else listOf(flat)
                }
            }

            if (groups.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = androidx.compose.ui.res.stringResource(R.string.settings_search_empty, query),
                        fontFamily = YtmFonts.Inter,
                        fontSize = 14.sp,
                        color = YtmColors.TextDim,
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 192.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    if (q.isEmpty()) {
                        item {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(20.dp))
                                    .background(Color.White.copy(alpha = 0.06f))
                                    .border(1.dp, Color.White.copy(alpha = 0.06f), RoundedCornerShape(20.dp)),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onSelectSection(SettingsSection.ACCOUNT) }
                                        .padding(horizontal = 16.dp, vertical = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    LucideIcon(glyph = Lucide.CIRCLE_USER, size = 20.sp, tint = YtmColors.Text)
                                    Spacer(Modifier.width(16.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = SettingsSection.ACCOUNT.localizedTitle(),
                                            fontFamily = YtmFonts.Inter,
                                            fontWeight = FontWeight.Medium,
                                            fontSize = 15.sp,
                                            color = YtmColors.Text,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = displayName?.takeIf { it.isNotBlank() }
                                                ?: androidx.compose.ui.res.stringResource(R.string.status_signed_out),
                                            fontFamily = YtmFonts.Inter,
                                            fontSize = 13.sp,
                                            color = YtmColors.TextDim,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    LucideIcon(glyph = Lucide.CHEVRON_RIGHT, size = 18.sp, tint = YtmColors.TextFaint)
                                }
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 52.dp)
                                        .height(0.5.dp)
                                        .background(Color.White.copy(alpha = 0.08f)),
                                )
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable(onClick = onOpenJam)
                                        .padding(horizontal = 16.dp, vertical = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    LucideIcon(glyph = Lucide.USERS, size = 20.sp, tint = YtmColors.Text)
                                    Spacer(Modifier.width(16.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = androidx.compose.ui.res.stringResource(R.string.nav_jam),
                                            fontFamily = YtmFonts.Inter,
                                            fontWeight = FontWeight.Medium,
                                            fontSize = 15.sp,
                                            color = YtmColors.Text,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = androidx.compose.ui.res.stringResource(R.string.radio_jam_card_desc),
                                            fontFamily = YtmFonts.Inter,
                                            fontSize = 13.sp,
                                            color = YtmColors.TextDim,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    LucideIcon(glyph = Lucide.CHEVRON_RIGHT, size = 18.sp, tint = YtmColors.TextFaint)
                                }
                            }
                        }
                    }
                    val renderedGroups = if (q.isEmpty()) {
                        listOf(
                            listOf(SettingsSection.APPEARANCE, SettingsSection.PLAYBACK, SettingsSection.LYRICS),
                            listOf(SettingsSection.CONNECTIONS, SettingsSection.GENERAL, SettingsSection.ABOUT),
                        )
                    } else {
                        groups
                    }
                    items(renderedGroups.size) { gIdx ->
                        val group = renderedGroups[gIdx]
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(20.dp))
                                .background(Color.White.copy(alpha = 0.06f))
                                .border(1.dp, Color.White.copy(alpha = 0.06f), RoundedCornerShape(20.dp)),
                        ) {
                            group.forEachIndexed { idx, section ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onSelectSection(section) }
                                        .padding(horizontal = 16.dp, vertical = 16.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    LucideIcon(glyph = section.glyph, size = 20.sp, tint = YtmColors.Text)
                                    Spacer(Modifier.width(16.dp))
                                    Text(
                                        text = section.localizedTitle(),
                                        fontFamily = YtmFonts.Inter,
                                        fontWeight = FontWeight.Medium,
                                        fontSize = 15.sp,
                                        color = YtmColors.Text,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f),
                                    )
                                    LucideIcon(glyph = Lucide.CHEVRON_RIGHT, size = 18.sp, tint = YtmColors.TextFaint)
                                }
                                if (idx < group.lastIndex) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(start = 60.dp, end = 16.dp)
                                            .height(0.5.dp)
                                            .background(Color.White.copy(alpha = 0.08f)),
                                    )
                                }
                            }
                        }
                    }
                }
            }
                }
            } else {
                Column(modifier = Modifier.fillMaxSize()) {
                    Spacer(Modifier.height(14.dp))
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 192.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                when (currentSection!!) {
                    SettingsSection.ACCOUNT -> item {
                        SettingsCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(CircleShape)
                                        .background(Color.White.copy(alpha = 0.08f))
                                        .clickable(onClick = onEditProfileClick),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    if (photoModel != null) {
                                        AsyncImage(
                                            model = photoModel,
                                            contentDescription = displayName ?: StringsEs.SIGNED_IN_AS,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize(),
                                        )
                                    } else {
                                        LucideIcon(glyph = Lucide.CIRCLE_USER, size = 24.sp, tint = YtmColors.TextDim)
                                    }
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = displayName ?: StringsEs.NOT_SIGNED_IN,
                                        fontFamily = YtmFonts.Inter,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 14.5.sp,
                                        color = YtmColors.Text,
                                    )
                                    Spacer(Modifier.height(3.dp))
                                    Text(
                                        text = if (session != null) {
                                            androidx.compose.ui.res.stringResource(R.string.settings_account_connected)
                                        } else {
                                            androidx.compose.ui.res.stringResource(R.string.settings_account_disconnected)
                                        },
                                        fontFamily = YtmFonts.Inter,
                                        fontSize = 12.5.sp,
                                        color = YtmColors.TextDim,
                                    )
                                }
                                Spacer(Modifier.width(10.dp))
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(20.dp))
                                        .background(
                                            if (session != null) Color.White.copy(alpha = 0.12f) else YtmColors.Text
                                        )
                                        .clickable(onClick = if (session != null) onSignOutClick else onSignInClick)
                                        .padding(horizontal = 14.dp, vertical = 9.dp),
                                ) {
                                    Text(
                                        text = if (session != null) androidx.compose.ui.res.stringResource(R.string.settings_sign_out) else androidx.compose.ui.res.stringResource(R.string.settings_sign_in_with_google),
                                        fontFamily = YtmFonts.Inter,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 12.5.sp,
                                        color = if (session != null) YtmColors.Text else YtmColors.OnText,
                                    )
                                }
                            }
                            Spacer(Modifier.height(12.dp))
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(Color.White.copy(alpha = 0.08f))
                                    .clickable(onClick = onEditProfileClick)
                                    .padding(vertical = 9.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = androidx.compose.ui.res.stringResource(R.string.settings_edit_local_profile),
                                    fontFamily = YtmFonts.Inter,
                                    fontWeight = FontWeight.Medium,
                                    fontSize = 13.sp,
                                    color = YtmColors.Text,
                                )
                            }
                        }
                    }

                    SettingsSection.PLAYBACK -> {
                        item {
                            SettingsCard {
                                SettingToggleRow(
                                    title = androidx.compose.ui.res.stringResource(R.string.settings_opus_title),
                                    desc = androidx.compose.ui.res.stringResource(R.string.settings_opus_desc),
                                    checked = settings.preferOpus,
                                    accent = accent,
                                    onCheckedChange = { v -> onUpdateSettings { it.copy(preferOpus = v) } },
                                )
                                SettingDivider()
                                SettingToggleRow(
                                    title = androidx.compose.ui.res.stringResource(R.string.settings_autoplay_title),
                                    desc = androidx.compose.ui.res.stringResource(R.string.settings_autoplay_desc),
                                    checked = settings.autoplay,
                                    accent = accent,
                                    onCheckedChange = { v -> onUpdateSettings { it.copy(autoplay = v) } },
                                )
                                SettingDivider()
                                SettingStepperRow(
                                    title = androidx.compose.ui.res.stringResource(R.string.settings_crossfade_title),
                                    desc = androidx.compose.ui.res.stringResource(R.string.settings_crossfade_desc),
                                    valueText = if (settings.crossfadeSec <= 0) {
                                        androidx.compose.ui.res.stringResource(R.string.settings_crossfade_off)
                                    } else {
                                        "${settings.crossfadeSec}s"
                                    },
                                    onMinus = {
                                        onUpdateSettings { it.copy(crossfadeSec = (it.crossfadeSec - 1).coerceAtLeast(0)) }
                                    },
                                    onPlus = {
                                        onUpdateSettings { it.copy(crossfadeSec = (it.crossfadeSec + 1).coerceAtMost(12)) }
                                    },
                                )
                                SettingDivider()
                                SettingToggleRow(
                                    title = androidx.compose.ui.res.stringResource(R.string.settings_filter_title),
                                    desc = androidx.compose.ui.res.stringResource(R.string.settings_filter_desc),
                                    checked = settings.filterUnreliable,
                                    accent = accent,
                                    onCheckedChange = { v -> onUpdateSettings { it.copy(filterUnreliable = v) } },
                                )
                                SettingDivider()
                                SettingToggleRow(
                                    title = androidx.compose.ui.res.stringResource(R.string.settings_wifi_dl_title),
                                    desc = androidx.compose.ui.res.stringResource(R.string.settings_wifi_dl_desc),
                                    checked = settings.wifiOnlyDownloads,
                                    accent = accent,
                                    onCheckedChange = { v -> onUpdateSettings { it.copy(wifiOnlyDownloads = v) } },
                                )
                                SettingDivider()
                                SettingToggleRow(
                                    title = androidx.compose.ui.res.stringResource(R.string.settings_remember_pos_title),
                                    desc = androidx.compose.ui.res.stringResource(R.string.settings_remember_pos_desc),
                                    checked = settings.rememberPosition,
                                    accent = accent,
                                    onCheckedChange = { v -> onUpdateSettings { it.copy(rememberPosition = v) } },
                                )
                                SettingDivider()
                                SettingCycleRow(
                                    title = androidx.compose.ui.res.stringResource(R.string.settings_stop_removed_title),
                                    desc = androidx.compose.ui.res.stringResource(R.string.settings_stop_removed_desc),
                                    value = if (settings.stopOnTaskRemoved) {
                                        androidx.compose.ui.res.stringResource(R.string.settings_stop_music)
                                    } else {
                                        androidx.compose.ui.res.stringResource(R.string.settings_keep_playing)
                                    },
                                    onClick = {
                                        onUpdateSettings { it.copy(stopOnTaskRemoved = !it.stopOnTaskRemoved) }
                                    },
                                )
                            }
                        }
                        item {
                            EqualizerSettingsContent(
                                settings = settings,
                                accent = accent,
                                onUpdateSettings = onUpdateSettings,
                            )
                        }
                    }

                    SettingsSection.LYRICS -> item {
                        SettingsCard {
                            SettingStepperRow(
                                title = androidx.compose.ui.res.stringResource(R.string.settings_lyrics_size_title),
                                desc = androidx.compose.ui.res.stringResource(R.string.settings_lyrics_size_desc),
                                valueText = "${(settings.lyricsScale * 100).roundToInt()}%",
                                onMinus = {
                                    onUpdateSettings {
                                        it.copy(lyricsScale = (it.lyricsScale - 0.1f).coerceAtLeast(0.7f))
                                    }
                                },
                                onPlus = {
                                    onUpdateSettings {
                                        it.copy(lyricsScale = (it.lyricsScale + 0.1f).coerceAtMost(1.5f))
                                    }
                                },
                            )
                            SettingDivider()
                            SettingStepperRow(
                                title = androidx.compose.ui.res.stringResource(R.string.settings_lyrics_sync_title),
                                desc = androidx.compose.ui.res.stringResource(R.string.settings_lyrics_sync_desc),
                                valueText = "${if (settings.lyricsOffsetMs > 0) "+" else ""}${settings.lyricsOffsetMs} ms",
                                onMinus = {
                                    onUpdateSettings {
                                        it.copy(lyricsOffsetMs = (it.lyricsOffsetMs - 25).coerceAtLeast(-500))
                                    }
                                },
                                onPlus = {
                                    onUpdateSettings {
                                        it.copy(lyricsOffsetMs = (it.lyricsOffsetMs + 25).coerceAtMost(500))
                                    }
                                },
                            )
                            SettingDivider()
                            SettingToggleRow(
                                title = androidx.compose.ui.res.stringResource(R.string.settings_show_trans_title),
                                desc = androidx.compose.ui.res.stringResource(R.string.settings_show_trans_desc),
                                checked = settings.showTranslation,
                                accent = accent,
                                onCheckedChange = { v -> onUpdateSettings { it.copy(showTranslation = v) } },
                            )
                            SettingDivider()
                            SettingStepperRow(
                                title = androidx.compose.ui.res.stringResource(R.string.settings_trans_size_title),
                                desc = androidx.compose.ui.res.stringResource(R.string.settings_trans_size_desc),
                                valueText = "${(settings.translationScale * 100).roundToInt()}%",
                                onMinus = {
                                    onUpdateSettings {
                                        it.copy(translationScale = (it.translationScale - 0.1f).coerceAtLeast(0.6f))
                                    }
                                },
                                onPlus = {
                                    onUpdateSettings {
                                        it.copy(translationScale = (it.translationScale + 0.1f).coerceAtMost(1.4f))
                                    }
                                },
                            )
                            SettingDivider()
                            SettingCycleRow(
                                title = androidx.compose.ui.res.stringResource(R.string.settings_trans_lang_title),
                                desc = androidx.compose.ui.res.stringResource(R.string.settings_trans_lang_desc),
                                value = when (settings.translationLang) {
                                    "" -> androidx.compose.ui.res.stringResource(
                                        R.string.settings_language_system,
                                        com.ytmrs.android.theme.effectiveAppLanguage(context).uppercase(),
                                    )
                                    "es" -> "Español"
                                    "en" -> "English"
                                    "pt" -> "Português"
                                    "fr" -> "Français"
                                    else -> settings.translationLang.uppercase()
                                },
                                onClick = {
                                    val langs = listOf("", "es", "en", "pt", "fr", "de", "it", "ja", "ru")
                                    val idx = langs.indexOf(settings.translationLang)
                                    val next = langs[(idx + 1) % langs.size]
                                    onUpdateSettings { it.copy(translationLang = next) }
                                },
                            )
                        }
                    }

                    SettingsSection.APPEARANCE -> item {
                        SettingsCard {
                            SettingCycleRow(
                                title = androidx.compose.ui.res.stringResource(R.string.settings_theme_mode_title),
                                desc = androidx.compose.ui.res.stringResource(R.string.settings_theme_mode_desc),
                                value = settings.themeMode.localizedLabel(),
                                onClick = {
                                    val all = ThemeMode.entries
                                    val next = all[(settings.themeMode.ordinal + 1) % all.size]
                                    onUpdateSettings { it.copy(themeMode = next) }
                                },
                            )
                            SettingDivider()
                            SettingCycleRow(
                                title = androidx.compose.ui.res.stringResource(R.string.settings_accent_title),
                                desc = androidx.compose.ui.res.stringResource(R.string.settings_accent_desc),
                                value = settings.accentChoice.localizedLabel(),
                                onClick = {
                                    val all = AccentChoice.entries
                                    val next = all[(settings.accentChoice.ordinal + 1) % all.size]
                                    onUpdateSettings { it.copy(accentChoice = next) }
                                },
                            )
                            SettingDivider()
                            SettingToggleRow(
                                title = androidx.compose.ui.res.stringResource(R.string.settings_accent_controls_title),
                                desc = androidx.compose.ui.res.stringResource(R.string.settings_accent_controls_desc),
                                checked = settings.accentControls,
                                accent = accent,
                                onCheckedChange = { v -> onUpdateSettings { it.copy(accentControls = v) } },
                            )
                            SettingDivider()
                            SettingToggleRow(
                                title = androidx.compose.ui.res.stringResource(R.string.settings_always_seek_title),
                                desc = androidx.compose.ui.res.stringResource(R.string.settings_always_seek_desc),
                                checked = settings.alwaysShowSeek,
                                accent = accent,
                                onCheckedChange = { v -> onUpdateSettings { it.copy(alwaysShowSeek = v) } },
                            )
                            SettingDivider()
                            SettingToggleRow(
                                title = androidx.compose.ui.res.stringResource(R.string.settings_animated_bg_title),
                                desc = androidx.compose.ui.res.stringResource(R.string.settings_animated_bg_desc),
                                checked = settings.animatedBg,
                                accent = accent,
                                onCheckedChange = { v -> onUpdateSettings { it.copy(animatedBg = v) } },
                            )
                            SettingDivider()
                            SettingToggleRow(
                                title = androidx.compose.ui.res.stringResource(R.string.settings_animated_covers_title),
                                desc = androidx.compose.ui.res.stringResource(R.string.settings_animated_covers_desc),
                                checked = settings.animatedCovers,
                                accent = accent,
                                onCheckedChange = { v -> onUpdateSettings { it.copy(animatedCovers = v) } },
                            )
                            SettingDivider()
                            SettingStepperRow(
                                title = androidx.compose.ui.res.stringResource(R.string.settings_bg_speed_title),
                                desc = androidx.compose.ui.res.stringResource(R.string.settings_bg_speed_desc),
                                valueText = "${(settings.bgSpeed * 100).roundToInt()}%",
                                onMinus = {
                                    onUpdateSettings {
                                        it.copy(bgSpeed = (it.bgSpeed - 0.25f).coerceAtLeast(0.25f))
                                    }
                                },
                                onPlus = {
                                    onUpdateSettings {
                                        it.copy(bgSpeed = (it.bgSpeed + 0.25f).coerceAtMost(3.0f))
                                    }
                                },
                            )
                            SettingDivider()
                            SettingStepperRow(
                                title = androidx.compose.ui.res.stringResource(R.string.settings_bg_brightness_title),
                                desc = androidx.compose.ui.res.stringResource(R.string.settings_bg_brightness_desc),
                                valueText = "${(settings.bgBrightness * 100).roundToInt()}%",
                                onMinus = {
                                    onUpdateSettings {
                                        it.copy(bgBrightness = (it.bgBrightness - 0.1f).coerceAtLeast(0.5f))
                                    }
                                },
                                onPlus = {
                                    onUpdateSettings {
                                        it.copy(bgBrightness = (it.bgBrightness + 0.1f).coerceAtMost(2.0f))
                                    }
                                },
                            )
                            SettingDivider()
                            SettingToggleRow(
                                title = androidx.compose.ui.res.stringResource(R.string.settings_flat_bg_title),
                                desc = androidx.compose.ui.res.stringResource(R.string.settings_flat_bg_desc),
                                checked = settings.flatBg,
                                accent = accent,
                                onCheckedChange = { v -> onUpdateSettings { it.copy(flatBg = v) } },
                            )
                            SettingDivider()
                            SettingToggleRow(
                                title = androidx.compose.ui.res.stringResource(R.string.settings_frosted_title),
                                desc = androidx.compose.ui.res.stringResource(R.string.settings_frosted_desc),
                                checked = settings.frostedGlass,
                                accent = accent,
                                onCheckedChange = { v -> onUpdateSettings { it.copy(frostedGlass = v) } },
                            )
                        }
                    }

                    SettingsSection.CONNECTIONS -> {
                        item {
                            SettingsCard {
                                SettingToggleRow(
                                    title = androidx.compose.ui.res.stringResource(R.string.settings_sponsorblock_title),
                                    desc = androidx.compose.ui.res.stringResource(R.string.settings_sponsorblock_desc),
                                    checked = settings.sponsorBlock,
                                    accent = accent,
                                    onCheckedChange = { v -> onUpdateSettings { it.copy(sponsorBlock = v) } },
                                )
                            }
                        }
                    }

                    SettingsSection.GENERAL -> {
                        item {
                            val sysLangName = java.util.Locale.getDefault().displayLanguage.replaceFirstChar { it.uppercase() }
                            val appLangOptions = listOf(
                                "system" to androidx.compose.ui.res.stringResource(R.string.settings_language_system, sysLangName),
                                "en" to "English",
                                "es" to "Español",
                                "de" to "Deutsch",
                                "ja" to "日本語",
                                "fr" to "Français",
                                "pt" to "Português",
                                "ru" to "Русский",
                                "it" to "Italiano",
                            )
                            val sysCountry = java.util.Locale.getDefault().country.ifBlank { "US" }
                            val countryOptions = listOf(
                                "" to androidx.compose.ui.res.stringResource(R.string.settings_language_system, sysCountry),
                                "CO" to "${androidx.compose.ui.res.stringResource(R.string.country_co)} (CO)",
                                "US" to "${androidx.compose.ui.res.stringResource(R.string.country_us)} (US)",
                                "ES" to "${androidx.compose.ui.res.stringResource(R.string.country_es)} (ES)",
                                "MX" to "${androidx.compose.ui.res.stringResource(R.string.country_mx)} (MX)",
                                "AR" to "${androidx.compose.ui.res.stringResource(R.string.country_ar)} (AR)",
                                "CL" to "${androidx.compose.ui.res.stringResource(R.string.country_cl)} (CL)",
                                "PE" to "${androidx.compose.ui.res.stringResource(R.string.country_pe)} (PE)",
                                "BR" to "${androidx.compose.ui.res.stringResource(R.string.country_br)} (BR)",
                                "GB" to "${androidx.compose.ui.res.stringResource(R.string.country_gb)} (GB)",
                                "DE" to "${androidx.compose.ui.res.stringResource(R.string.country_de)} (DE)",
                                "FR" to "${androidx.compose.ui.res.stringResource(R.string.country_fr)} (FR)",
                                "IT" to "${androidx.compose.ui.res.stringResource(R.string.country_it)} (IT)",
                                "JP" to "${androidx.compose.ui.res.stringResource(R.string.country_jp)} (JP)",
                            )
                            SettingsCard {
                                SettingDropdownRow(
                                    title = androidx.compose.ui.res.stringResource(R.string.settings_language),
                                    desc = androidx.compose.ui.res.stringResource(R.string.settings_language_desc),
                                    selectedKey = com.ytmrs.android.theme.currentAppLanguageSelection(context),
                                    options = appLangOptions,
                                    onSelect = { code ->
                                        com.ytmrs.android.theme.setUserAppLanguage(context, code)
                                        val resolvedHl = if (code == "system") {
                                            com.ytmrs.android.theme.StringsEs.resolveSystemLanguage()
                                        } else {
                                            code
                                        }
                                        com.ytmrs.android.theme.StringsEs.setLanguage(resolvedHl)
                                        onUpdateSettings { it.copy(songInfoLang = resolvedHl) }
                                    },
                                )
                                SettingDivider()
                                SettingDropdownRow(
                                    title = androidx.compose.ui.res.stringResource(R.string.settings_song_info_country),
                                    desc = androidx.compose.ui.res.stringResource(R.string.settings_song_info_country_desc),
                                    selectedKey = settings.countryCode,
                                    options = countryOptions,
                                    onSelect = { gl ->
                                        onUpdateSettings { it.copy(countryCode = gl) }
                                    },
                                )
                                SettingDivider()
                                SettingCycleRow(
                                    title = androidx.compose.ui.res.stringResource(R.string.settings_start_tab),
                                    desc = androidx.compose.ui.res.stringResource(R.string.settings_start_tab_desc),
                                    value = when (settings.startTab) {
                                        "EXPLORE" -> androidx.compose.ui.res.stringResource(R.string.nav_explore)
                                        "LIBRARY" -> androidx.compose.ui.res.stringResource(R.string.nav_library)
                                        else -> androidx.compose.ui.res.stringResource(R.string.nav_home)
                                    },
                                    onClick = {
                                        val tabs = listOf("HOME", "EXPLORE", "LIBRARY")
                                        val next = tabs[(tabs.indexOf(settings.startTab) + 1) % tabs.size]
                                        onUpdateSettings { it.copy(startTab = next) }
                                    },
                                )
                            }
                        }
                        item {
                            SpotifyImportSection(accent = accent)
                        }
                    }

                    SettingsSection.ABOUT -> {
                        item {
                            val context = LocalContext.current
                            val scope = rememberCoroutineScope()
                            val updateState by com.ytmrs.android.update.AppUpdater.state.collectAsStateWithLifecycle()
                            val verName = remember { com.ytmrs.android.update.AppUpdater.currentVersionName(context) }

                            SettingsCard {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Image(
                                        painter = painterResource(id = R.drawable.ic_sonda_logo),
                                        contentDescription = "SONDA",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(44.dp)
                                            .clip(RoundedCornerShape(10.dp)),
                                    )
                                    Spacer(Modifier.width(12.dp))
                                    Column {
                                        Text(
                                            text = "SONDA · v$verName",
                                            fontFamily = YtmFonts.Inter,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 15.sp,
                                            color = YtmColors.Text,
                                        )
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            text = androidx.compose.ui.res.stringResource(R.string.settings_about_base),
                                            fontFamily = YtmFonts.Inter,
                                            fontSize = 13.sp,
                                            color = YtmColors.TextDim,
                                        )
                                    }
                                }
                                SettingDivider()
                                SettingToggleRow(
                                    title = androidx.compose.ui.res.stringResource(R.string.settings_notify_updates),
                                    desc = androidx.compose.ui.res.stringResource(R.string.settings_notify_updates_desc),
                                    checked = settings.notifyUpdates,
                                    accent = accent,
                                    onCheckedChange = { enabled ->
                                        onUpdateSettings { it.copy(notifyUpdates = enabled) }
                                    },
                                )
                                SettingDivider()
                                when (val st = updateState) {
                                    is com.ytmrs.android.update.UpdateUiState.Idle,
                                    is com.ytmrs.android.update.UpdateUiState.UpToDate -> {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Text(
                                                text = if (st is com.ytmrs.android.update.UpdateUiState.UpToDate) {
                                                    androidx.compose.ui.res.stringResource(R.string.update_up_to_date)
                                                } else {
                                                    androidx.compose.ui.res.stringResource(R.string.settings_updates)
                                                },
                                                fontFamily = YtmFonts.Inter,
                                                fontSize = 13.5.sp,
                                                color = YtmColors.TextDim,
                                                modifier = Modifier.weight(1f),
                                            )
                                            Spacer(Modifier.width(10.dp))
                                            Box(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(16.dp))
                                                    .background(Color.White.copy(alpha = 0.10f))
                                                    .clickable {
                                                        scope.launch {
                                                            com.ytmrs.android.update.AppUpdater.checkForUpdate(context)
                                                        }
                                                    }
                                                    .padding(horizontal = 14.dp, vertical = 8.dp),
                                            ) {
                                                Text(
                                                    text = androidx.compose.ui.res.stringResource(R.string.settings_check_updates),
                                                    fontFamily = YtmFonts.Inter,
                                                    fontWeight = FontWeight.SemiBold,
                                                    fontSize = 13.sp,
                                                    color = YtmColors.Text,
                                                )
                                            }
                                        }
                                    }
                                    is com.ytmrs.android.update.UpdateUiState.Checking -> {
                                        Text(
                                            text = androidx.compose.ui.res.stringResource(R.string.update_checking),
                                            fontFamily = YtmFonts.Inter,
                                            fontSize = 13.5.sp,
                                            color = YtmColors.TextDim,
                                        )
                                    }
                                    is com.ytmrs.android.update.UpdateUiState.Available -> {
                                        Column(modifier = Modifier.fillMaxWidth()) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                Text(
                                                    text = androidx.compose.ui.res.stringResource(R.string.update_available_title, st.release.tagName),
                                                    fontFamily = YtmFonts.Inter,
                                                    fontWeight = FontWeight.SemiBold,
                                                    fontSize = 13.5.sp,
                                                    color = YtmColors.Text,
                                                    modifier = Modifier.weight(1f),
                                                )
                                                Spacer(Modifier.width(8.dp))
                                                Box(
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(16.dp))
                                                        .background(YtmColors.Text)
                                                        .clickable {
                                                            scope.launch {
                                                                com.ytmrs.android.update.AppUpdater.downloadAndInstall(context, st.release)
                                                            }
                                                        }
                                                        .padding(horizontal = 14.dp, vertical = 8.dp),
                                                ) {
                                                    Text(
                                                        text = androidx.compose.ui.res.stringResource(R.string.action_install),
                                                        fontFamily = YtmFonts.Inter,
                                                        fontWeight = FontWeight.SemiBold,
                                                        fontSize = 13.sp,
                                                        color = YtmColors.OnText,
                                                    )
                                                }
                                            }
                                            if (st.release.releaseNotes.isNotBlank()) {
                                                Spacer(Modifier.height(6.dp))
                                                Text(
                                                    text = st.release.releaseNotes,
                                                    fontFamily = YtmFonts.Inter,
                                                    fontSize = 12.sp,
                                                    color = YtmColors.TextDim,
                                                )
                                            }
                                        }
                                    }
                                    is com.ytmrs.android.update.UpdateUiState.Downloading -> {
                                        Text(
                                            text = androidx.compose.ui.res.stringResource(R.string.update_downloading, (st.progress * 100).roundToInt()),
                                            fontFamily = YtmFonts.Inter,
                                            fontSize = 13.5.sp,
                                            color = YtmColors.Text,
                                        )
                                    }
                                    is com.ytmrs.android.update.UpdateUiState.Verifying -> {
                                        Text(
                                            text = androidx.compose.ui.res.stringResource(R.string.update_verifying),
                                            fontFamily = YtmFonts.Inter,
                                            fontSize = 13.5.sp,
                                            color = YtmColors.Text,
                                        )
                                    }
                                    is com.ytmrs.android.update.UpdateUiState.Installing -> {
                                        Text(
                                            text = androidx.compose.ui.res.stringResource(R.string.update_installing),
                                            fontFamily = YtmFonts.Inter,
                                            fontSize = 13.5.sp,
                                            color = YtmColors.Text,
                                        )
                                    }
                                    is com.ytmrs.android.update.UpdateUiState.NeedsPermission -> {
                                        Text(
                                            text = androidx.compose.ui.res.stringResource(R.string.update_unknown_sources),
                                            fontFamily = YtmFonts.Inter,
                                            fontSize = 13.sp,
                                            color = YtmColors.TextDim,
                                        )
                                    }
                                    is com.ytmrs.android.update.UpdateUiState.ReadyToLaunch -> {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Text(
                                                text = st.message,
                                                fontFamily = YtmFonts.Inter,
                                                fontSize = 13.5.sp,
                                                color = YtmColors.Text,
                                                modifier = Modifier.weight(1f),
                                            )
                                            Box(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(16.dp))
                                                    .background(YtmColors.Text)
                                                    .clickable { com.ytmrs.android.update.AppUpdater.relaunchApp(context) }
                                                    .padding(horizontal = 14.dp, vertical = 8.dp),
                                            ) {
                                                Text(
                                                    text = androidx.compose.ui.res.stringResource(R.string.update_open_sonda),
                                                    fontFamily = YtmFonts.Inter,
                                                    fontWeight = FontWeight.SemiBold,
                                                    fontSize = 13.sp,
                                                    color = YtmColors.OnText,
                                                )
                                            }
                                        }
                                    }
                                    is com.ytmrs.android.update.UpdateUiState.Error -> {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Text(
                                                text = st.message,
                                                fontFamily = YtmFonts.Inter,
                                                fontSize = 12.5.sp,
                                                color = YtmColors.TextDim,
                                                modifier = Modifier.weight(1f),
                                            )
                                            Spacer(Modifier.width(8.dp))
                                            Box(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(16.dp))
                                                    .background(Color.White.copy(alpha = 0.10f))
                                                    .clickable {
                                                        scope.launch {
                                                            com.ytmrs.android.update.AppUpdater.checkForUpdate(context)
                                                        }
                                                    }
                                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                            ) {
                                                Text(
                                                    text = androidx.compose.ui.res.stringResource(R.string.action_retry),
                                                    fontFamily = YtmFonts.Inter,
                                                    fontWeight = FontWeight.SemiBold,
                                                    fontSize = 12.5.sp,
                                                    color = YtmColors.Text,
                                                )
                                            }
                                        }
                                    }
                                }
                                SettingDivider()
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = androidx.compose.ui.res.stringResource(R.string.settings_export_logs),
                                            fontFamily = YtmFonts.Inter,
                                            fontWeight = FontWeight.Medium,
                                            fontSize = 14.sp,
                                            color = YtmColors.Text,
                                        )
                                        Text(
                                            text = androidx.compose.ui.res.stringResource(R.string.settings_export_logs_desc),
                                            fontFamily = YtmFonts.Inter,
                                            fontSize = 12.sp,
                                            color = YtmColors.TextDim,
                                        )
                                    }
                                    Spacer(Modifier.width(10.dp))
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(16.dp))
                                            .background(Color.White.copy(alpha = 0.10f))
                                            .clickable {
                                                com.ytmrs.android.diag.SondaLogBuffer.exportAndShare(context)
                                            }
                                            .padding(horizontal = 14.dp, vertical = 8.dp),
                                    ) {
                                        Text(
                                            text = androidx.compose.ui.res.stringResource(R.string.settings_export_btn),
                                            fontFamily = YtmFonts.Inter,
                                            fontWeight = FontWeight.SemiBold,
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
            }
        }
    }
}

private fun sectionKeywords(section: SettingsSection): List<String> = when (section) {
    SettingsSection.ACCOUNT -> listOf("google", "sesión", "perfil", "foto", "nombre")
    SettingsSection.PLAYBACK -> listOf("opus", "calidad", "autoplay", "wifi", "descargas", "aleatorio", "recordar", "posición", "detener", "ecualizador", "eq", "bandas", "graves", "agudos", "clipping", "flat", "bass", "crossfeed", "auriculares", "binaural")
    SettingsSection.LYRICS -> listOf("tamaño", "traducción", "idioma", "desfase", "sincronización")
    SettingsSection.APPEARANCE -> listOf("tema", "oscuro", "acento", "fondo", "vidrio", "barra", "brillo", "animación")
    SettingsSection.CONNECTIONS -> listOf("sponsorblock", "segmentos")
    SettingsSection.GENERAL -> listOf("país", "idioma", "inicio", "pestaña", "abrir", "language", "country", "start", "spotify", "importar", "transferir")
    SettingsSection.ABOUT -> listOf("sonda", "versión", "gpl", "actualizaciones")
}

@Composable
private fun SettingsCard(content: @Composable () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(YtmRadii.Panel))
            .background(Color.White.copy(alpha = 0.06f))
            .border(1.dp, Color.White.copy(alpha = 0.06f), RoundedCornerShape(YtmRadii.Panel))
            .padding(16.dp),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            content()
        }
    }
}

@Composable
private fun SettingDivider() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp)
            .height(0.5.dp)
            .background(Color.White.copy(alpha = 0.08f)),
    )
}

@Composable
private fun SettingToggleRow(
    title: String,
    desc: String,
    checked: Boolean,
    accent: Color,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                fontFamily = YtmFonts.Inter,
                fontWeight = FontWeight.SemiBold,
                fontSize = 14.sp,
                color = YtmColors.Text,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = desc,
                fontFamily = YtmFonts.Inter,
                fontSize = 12.sp,
                color = YtmColors.TextDim,
            )
        }
        Spacer(Modifier.width(12.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = accent,
                uncheckedThumbColor = Color.White,
                uncheckedTrackColor = Color.White.copy(alpha = 0.22f),
            ),
        )
    }
}

@Composable
private fun SettingCycleRow(
    title: String,
    desc: String,
    value: String,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                fontFamily = YtmFonts.Inter,
                fontWeight = FontWeight.SemiBold,
                fontSize = 14.sp,
                color = YtmColors.Text,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = desc,
                fontFamily = YtmFonts.Inter,
                fontSize = 12.sp,
                color = YtmColors.TextDim,
            )
        }
        Spacer(Modifier.width(12.dp))
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(10.dp))
                .background(Color.White.copy(alpha = 0.09f))
                .padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = value,
                fontFamily = YtmFonts.Inter,
                fontWeight = FontWeight.Medium,
                fontSize = 12.5.sp,
                color = YtmColors.Text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.width(6.dp))
            LucideIcon(glyph = Lucide.CHEVRON_DOWN, size = 13.sp, tint = YtmColors.TextDim)
        }
    }
}

@Composable
private fun SettingStepperRow(
    title: String,
    desc: String,
    valueText: String,
    onMinus: () -> Unit,
    onPlus: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                fontFamily = YtmFonts.Inter,
                fontWeight = FontWeight.SemiBold,
                fontSize = 14.sp,
                color = YtmColors.Text,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = desc,
                fontFamily = YtmFonts.Inter,
                fontSize = 12.sp,
                color = YtmColors.TextDim,
            )
        }
        Spacer(Modifier.width(12.dp))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.10f))
                    .clickable(onClick = onMinus),
                contentAlignment = Alignment.Center,
            ) {
                Text("-", color = YtmColors.Text, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            }
            Text(
                text = valueText,
                fontFamily = YtmFonts.Inter,
                fontWeight = FontWeight.Medium,
                fontSize = 13.sp,
                color = YtmColors.Text,
            )
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.10f))
                    .clickable(onClick = onPlus),
                contentAlignment = Alignment.Center,
            ) {
                Text("+", color = YtmColors.Text, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            }
        }
    }
}

@Composable
private fun SpotifyImportSection(accent: Color) {
    val context = LocalContext.current
    val spDc by com.ytmrs.android.transfer.SpotifyImporter.spDc.collectAsStateWithLifecycle()
    var showTransferDialog by remember { mutableStateOf(false) }
    var showLoginDialog by remember { mutableStateOf(false) }

    Text(
        text = androidx.compose.ui.res.stringResource(R.string.settings_import_section),
        fontFamily = YtmFonts.Inter,
        fontWeight = FontWeight.Bold,
        fontSize = 15.sp,
        color = YtmColors.Text,
        modifier = Modifier.padding(top = 6.dp, bottom = 8.dp),
    )
    SettingsCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Image(
                painter = painterResource(id = R.drawable.ic_spotify_logo),
                contentDescription = "Spotify",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(10.dp)),
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = androidx.compose.ui.res.stringResource(R.string.settings_transfer_spotify_title),
                    fontFamily = YtmFonts.Inter,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.5.sp,
                    color = YtmColors.Text,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = androidx.compose.ui.res.stringResource(R.string.settings_transfer_spotify_desc),
                    fontFamily = YtmFonts.Inter,
                    fontSize = 12.5.sp,
                    color = YtmColors.TextDim,
                )
            }
            Spacer(Modifier.width(10.dp))
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(18.dp))
                    .background(YtmColors.Text)
                    .clickable { showTransferDialog = true }
                    .padding(horizontal = 16.dp, vertical = 9.dp),
            ) {
                Text(
                    text = androidx.compose.ui.res.stringResource(R.string.action_open),
                    fontFamily = YtmFonts.Inter,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 13.sp,
                    color = YtmColors.OnText,
                )
            }
        }

        SettingDivider()

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = androidx.compose.ui.res.stringResource(R.string.settings_spotify_account),
                    fontFamily = YtmFonts.Inter,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.5.sp,
                    color = YtmColors.Text,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = if (spDc != null) {
                        androidx.compose.ui.res.stringResource(R.string.settings_spotify_signed_in)
                    } else {
                        androidx.compose.ui.res.stringResource(R.string.settings_spotify_signed_out)
                    },
                    fontFamily = YtmFonts.Inter,
                    fontSize = 12.5.sp,
                    color = YtmColors.TextDim,
                )
            }
            Spacer(Modifier.width(10.dp))
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(18.dp))
                    .background(if (spDc != null) Color.White.copy(alpha = 0.12f) else YtmColors.Text)
                    .clickable {
                        if (spDc != null) {
                            com.ytmrs.android.transfer.SpotifyImporter.signOut(context)
                        } else {
                            showLoginDialog = true
                        }
                    }
                    .padding(horizontal = 14.dp, vertical = 9.dp),
            ) {
                Text(
                    text = if (spDc != null) androidx.compose.ui.res.stringResource(R.string.settings_sign_out) else androidx.compose.ui.res.stringResource(R.string.transfer_signin_spotify),
                    fontFamily = YtmFonts.Inter,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 12.5.sp,
                    color = if (spDc != null) YtmColors.Text else YtmColors.OnText,
                )
            }
        }
    }

    if (showTransferDialog) {
        SpotifyTransferDialog(
            accent = accent,
            onDismiss = { showTransferDialog = false },
            onOpenLogin = { showLoginDialog = true },
        )
    }

    if (showLoginDialog) {
        SpotifyLoginDialog(onDismiss = { showLoginDialog = false })
    }
}

@Composable
private fun SettingDropdownRow(
    title: String,
    desc: String,
    selectedKey: String,
    options: List<Pair<String, String>>,
    onSelect: (String) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    val selectedLabel = options.firstOrNull { it.first == selectedKey }?.second ?: selectedKey
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                fontFamily = YtmFonts.Inter,
                fontWeight = FontWeight.Medium,
                fontSize = 14.5.sp,
                color = YtmColors.Text,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = desc,
                fontFamily = YtmFonts.Inter,
                fontSize = 12.5.sp,
                color = YtmColors.TextDim,
            )
        }
        Spacer(Modifier.width(12.dp))
        Box {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color.White.copy(alpha = 0.08f))
                    .clickable { expanded = true }
                    .padding(horizontal = 12.dp, vertical = 7.dp),
            ) {
                Text(
                    text = selectedLabel,
                    fontFamily = YtmFonts.Inter,
                    fontWeight = FontWeight.Medium,
                    fontSize = 13.sp,
                    color = YtmColors.Text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            androidx.compose.material3.DropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false },
                modifier = Modifier.background(Color(0xFF1F1D24)),
            ) {
                for ((key, label) in options) {
                    androidx.compose.material3.DropdownMenuItem(
                        text = {
                            Text(
                                text = if (key == selectedKey) "$label  ✓" else label,
                                fontFamily = YtmFonts.Inter,
                                fontWeight = if (key == selectedKey) FontWeight.SemiBold else FontWeight.Normal,
                                fontSize = 13.5.sp,
                                color = YtmColors.Text,
                            )
                        },
                        onClick = {
                            expanded = false
                            onSelect(key)
                        },
                    )
                }
            }
        }
    }
}
