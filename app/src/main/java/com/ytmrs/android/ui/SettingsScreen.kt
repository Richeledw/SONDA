package com.ytmrs.android.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.PowerManager
import android.provider.Settings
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
    LANGUAGE("Idioma", Lucide.COMPASS),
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
    SettingsSection.LANGUAGE -> androidx.compose.ui.res.stringResource(R.string.settings_language)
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
    modifier: Modifier = Modifier,
) {
    var query by remember { mutableStateOf("") }
    val accent = LocalYtmAccent.current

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
            if (activeSection != null) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.08f))
                        .clickable { onSelectSection(null) },
                    contentAlignment = Alignment.Center,
                ) {
                    LucideIcon(glyph = Lucide.CHEVRON_LEFT, size = 18.sp, tint = YtmColors.Text)
                }
                Spacer(Modifier.width(10.dp))
            }
            Text(
                text = activeSection?.localizedTitle() ?: androidx.compose.ui.res.stringResource(R.string.settings_title),
                fontFamily = YtmFonts.Inter,
                fontWeight = FontWeight.ExtraBold,
                fontSize = if (activeSection == null) 28.sp else 22.sp,
                color = YtmColors.Text,
            )
        }

        if (activeSection == null) {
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
                            text = "Buscar ajustes",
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
            val groups = remember(q) {
                val baseGroups = listOf(
                    listOf(SettingsSection.ACCOUNT, SettingsSection.APPEARANCE),
                    listOf(SettingsSection.PLAYBACK, SettingsSection.LYRICS, SettingsSection.CONNECTIONS),
                    listOf(SettingsSection.GENERAL, SettingsSection.LANGUAGE, SettingsSection.ABOUT),
                )
                if (q.isEmpty()) {
                    baseGroups
                } else {
                    val flat = SettingsSection.entries.filter { sec ->
                        sec.title.lowercase().contains(q) || sectionKeywords(sec).any { it.contains(q) }
                    }
                    if (flat.isEmpty()) emptyList() else listOf(flat)
                }
            }

            if (groups.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = "Ningún ajuste coincide con «$query»",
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
                    items(groups.size) { gIdx ->
                        val group = groups[gIdx]
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(18.dp))
                                .background(Color.White.copy(alpha = 0.06f))
                                .border(1.dp, Color.White.copy(alpha = 0.06f), RoundedCornerShape(18.dp)),
                        ) {
                            group.forEachIndexed { idx, section ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onSelectSection(section) }
                                        .padding(horizontal = 16.dp, vertical = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(30.dp)
                                            .clip(CircleShape)
                                            .background(Color.White.copy(alpha = 0.08f)),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        LucideIcon(glyph = section.glyph, size = 15.sp, tint = YtmColors.Text)
                                    }
                                    Spacer(Modifier.width(14.dp))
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
                                    LucideIcon(glyph = Lucide.CHEVRON_RIGHT, size = 16.sp, tint = YtmColors.TextFaint)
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
        } else {
            Spacer(Modifier.height(14.dp))
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 192.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                when (activeSection!!) {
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
                                            "Tu cuenta de YouTube Music está conectada."
                                        } else {
                                            "Inicia sesión para obtener tu feed de Inicio, biblioteca y Me gusta."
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
                                        text = if (session != null) StringsEs.SIGN_OUT else StringsEs.SIGN_IN_GOOGLE,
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
                                    text = "Editar perfil local",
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
                                    title = "Audio Opus (calidad alta)",
                                    desc = "Usa Opus (itag 251) cuando está disponible en lugar de AAC (140).",
                                    checked = settings.preferOpus,
                                    accent = accent,
                                    onCheckedChange = { v -> onUpdateSettings { it.copy(preferOpus = v) } },
                                )
                                SettingDivider()
                                SettingToggleRow(
                                    title = "Reproducir canciones similares automáticamente",
                                    desc = "Mantiene la música sonando al llegar al final de la cola.",
                                    checked = settings.autoplay,
                                    accent = accent,
                                    onCheckedChange = { v -> onUpdateSettings { it.copy(autoplay = v) } },
                                )
                                SettingDivider()
                                SettingToggleRow(
                                    title = "Filtrar resultados poco confiables",
                                    desc = "Evita duplicados, títulos repetidos y pistas no oficiales en radio y reproducción automática.",
                                    checked = settings.filterUnreliable,
                                    accent = accent,
                                    onCheckedChange = { v -> onUpdateSettings { it.copy(filterUnreliable = v) } },
                                )
                                SettingDivider()
                                SettingToggleRow(
                                    title = "Descargar solo por Wi-Fi",
                                    desc = "Evita usar datos móviles al descargar canciones o álbumes.",
                                    checked = settings.wifiOnlyDownloads,
                                    accent = accent,
                                    onCheckedChange = { v -> onUpdateSettings { it.copy(wifiOnlyDownloads = v) } },
                                )
                                SettingDivider()
                                SettingToggleRow(
                                    title = "Recordar posición",
                                    desc = "Guarda la cola y la posición para retomarlas al abrir la app.",
                                    checked = settings.rememberPosition,
                                    accent = accent,
                                    onCheckedChange = { v -> onUpdateSettings { it.copy(rememberPosition = v) } },
                                )
                                SettingDivider()
                                SettingCycleRow(
                                    title = "Al quitar la app de recientes",
                                    desc = "Elige si la música se detiene o sigue sonando al cerrar la app.",
                                    value = if (settings.stopOnTaskRemoved) "Detener la música" else "Seguir reproduciendo",
                                    onClick = {
                                        onUpdateSettings { it.copy(stopOnTaskRemoved = !it.stopOnTaskRemoved) }
                                    },
                                )
                            }
                        }
                        item { BatteryOptimizationCard() }
                    }

                    SettingsSection.LYRICS -> item {
                        SettingsCard {
                            SettingStepperRow(
                                title = "Tamaño de letra",
                                desc = "Escala del texto en la vista de letras sincronizadas.",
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
                                title = "Sincronía de letras",
                                desc = "Ajuste fino en milisegundos (-500 a +500 ms). Valores positivos adelantan la letra.",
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
                                title = "Mostrar traducción",
                                desc = "Muestra la traducción debajo de cada línea cuando está disponible.",
                                checked = settings.showTranslation,
                                accent = accent,
                                onCheckedChange = { v -> onUpdateSettings { it.copy(showTranslation = v) } },
                            )
                            SettingDivider()
                            SettingStepperRow(
                                title = "Tamaño de traducción",
                                desc = "Escala del texto traducido respecto a la línea principal.",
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
                                title = "Idioma de traducción",
                                desc = "Idioma al que se traducen las letras.",
                                value = when (settings.translationLang) {
                                    "es" -> "Español"
                                    "en" -> "Inglés"
                                    "pt" -> "Portugués"
                                    "fr" -> "Francés"
                                    else -> settings.translationLang.uppercase()
                                },
                                onClick = {
                                    val langs = listOf("es", "en", "pt", "fr")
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
                                title = "Modo",
                                desc = "Páginas claras u oscuras. Reproduciendo ahora se queda oscuro, sobre la portada del álbum.",
                                value = settings.themeMode.label,
                                onClick = {
                                    val all = ThemeMode.entries
                                    val next = all[(settings.themeMode.ordinal + 1) % all.size]
                                    onUpdateSettings { it.copy(themeMode = next) }
                                },
                            )
                            SettingDivider()
                            SettingCycleRow(
                                title = "Color de acento",
                                desc = "El color de la portada del álbum o el rojo por defecto.",
                                value = settings.accentChoice.label,
                                onClick = {
                                    val all = AccentChoice.entries
                                    val next = all[(settings.accentChoice.ordinal + 1) % all.size]
                                    onUpdateSettings { it.copy(accentChoice = next) }
                                },
                            )
                            SettingDivider()
                            SettingToggleRow(
                                title = "Controles con color de acento",
                                desc = "El botón de reproducción en el color de acento, como la línea de progreso.",
                                checked = settings.accentControls,
                                accent = accent,
                                onCheckedChange = { v -> onUpdateSettings { it.copy(accentControls = v) } },
                            )
                            SettingDivider()
                            SettingToggleRow(
                                title = "Mostrar siempre el control de seek",
                                desc = "Mantiene visible la línea de progreso en el mini reproductor.",
                                checked = settings.alwaysShowSeek,
                                accent = accent,
                                onCheckedChange = { v -> onUpdateSettings { it.copy(alwaysShowSeek = v) } },
                            )
                            SettingDivider()
                            SettingToggleRow(
                                title = "Fondo animado",
                                desc = "La portada del álbum se mueve despacio detrás de todo.",
                                checked = settings.animatedBg,
                                accent = accent,
                                onCheckedChange = { v -> onUpdateSettings { it.copy(animatedBg = v) } },
                            )
                            SettingDivider()
                            SettingStepperRow(
                                title = "Background speed",
                                desc = "Velocidad de movimiento del fondo. 100% es el valor del tema.",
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
                                title = "Background brightness",
                                desc = "Ajusta el brillo del degradado detrás de las páginas. 100% es el del tema.",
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
                                title = "Fondo plano",
                                desc = "Un solo color detrás de las páginas y de Sonando ahora, sin degradado.",
                                checked = settings.flatBg,
                                accent = accent,
                                onCheckedChange = { v -> onUpdateSettings { it.copy(flatBg = v) } },
                            )
                            SettingDivider()
                            SettingToggleRow(
                                title = "Vidrio esmerilado",
                                desc = "Los menús y barras flotantes dejan ver suavemente lo que hay detrás.",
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
                                    title = "SponsorBlock",
                                    desc = "Omite segmentos no musicales cuando están disponibles.",
                                    checked = settings.sponsorBlock,
                                    accent = accent,
                                    onCheckedChange = { v -> onUpdateSettings { it.copy(sponsorBlock = v) } },
                                )
                            }
                        }
                        item {
                            SpotifyImportSection(accent = accent)
                        }
                    }

                    SettingsSection.GENERAL -> {
                        item {
                            SettingsCard {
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
                    }

                    SettingsSection.LANGUAGE -> {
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
                            Text(
                                text = androidx.compose.ui.res.stringResource(R.string.settings_language),
                                fontFamily = YtmFonts.Inter,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp,
                                color = YtmColors.Text,
                                modifier = Modifier.padding(bottom = 8.dp),
                            )
                            SettingsCard {
                                SettingDropdownRow(
                                    title = androidx.compose.ui.res.stringResource(R.string.settings_language),
                                    desc = androidx.compose.ui.res.stringResource(R.string.settings_language_desc),
                                    selectedKey = settings.appLanguage,
                                    options = appLangOptions,
                                    onSelect = { code ->
                                        onUpdateSettings { it.copy(appLanguage = code) }
                                    },
                                )
                            }
                        }
                        item {
                            val infoLangOptions = listOf(
                                "es" to "Español",
                                "en" to "English",
                                "de" to "Deutsch",
                                "ja" to "日本語",
                                "fr" to "Français",
                                "pt" to "Português",
                                "ru" to "Русский",
                                "it" to "Italiano",
                            )
                            val countryOptions = listOf(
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
                            Text(
                                text = androidx.compose.ui.res.stringResource(R.string.settings_song_info),
                                fontFamily = YtmFonts.Inter,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp,
                                color = YtmColors.Text,
                                modifier = Modifier.padding(top = 6.dp, bottom = 8.dp),
                            )
                            SettingsCard {
                                SettingDropdownRow(
                                    title = androidx.compose.ui.res.stringResource(R.string.settings_song_info_language),
                                    desc = androidx.compose.ui.res.stringResource(R.string.settings_song_info_language_desc),
                                    selectedKey = settings.songInfoLang,
                                    options = infoLangOptions,
                                    onSelect = { hl ->
                                        onUpdateSettings { it.copy(songInfoLang = hl) }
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
                            }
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
                                            text = "Basado en el proyecto original ytm-rs (github.com/grapedjuice/ytm-rs, GPL-3.0).",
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
                                                    "Ya tienes la última versión."
                                                } else {
                                                    "Actualizaciones"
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
                                            text = "Buscando actualizaciones...",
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
                                                    text = "Nueva versión disponible (${st.release.tagName})",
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
                                                        text = "Instalar",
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
                                            text = "Descargando ${(st.progress * 100).roundToInt()}%...",
                                            fontFamily = YtmFonts.Inter,
                                            fontSize = 13.5.sp,
                                            color = YtmColors.Text,
                                        )
                                    }
                                    is com.ytmrs.android.update.UpdateUiState.Verifying -> {
                                        Text(
                                            text = "Verificando integridad SHA-256...",
                                            fontFamily = YtmFonts.Inter,
                                            fontSize = 13.5.sp,
                                            color = YtmColors.Text,
                                        )
                                    }
                                    is com.ytmrs.android.update.UpdateUiState.Installing -> {
                                        Text(
                                            text = "Instalando actualización...",
                                            fontFamily = YtmFonts.Inter,
                                            fontSize = 13.5.sp,
                                            color = YtmColors.Text,
                                        )
                                    }
                                    is com.ytmrs.android.update.UpdateUiState.NeedsPermission -> {
                                        Text(
                                            text = "Permite instalar aplicaciones desconocidas para SONDA e inténtalo de nuevo.",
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
                                                    text = "Abrir SONDA",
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
                                                    text = "Reintentar",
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

private fun sectionKeywords(section: SettingsSection): List<String> = when (section) {
    SettingsSection.ACCOUNT -> listOf("google", "sesión", "perfil", "foto", "nombre")
    SettingsSection.PLAYBACK -> listOf("opus", "calidad", "autoplay", "wifi", "descargas", "aleatorio", "recordar", "posición", "detener")
    SettingsSection.LYRICS -> listOf("tamaño", "traducción", "idioma", "desfase", "sincronización")
    SettingsSection.APPEARANCE -> listOf("tema", "oscuro", "acento", "fondo", "vidrio", "barra", "brillo", "animación")
    SettingsSection.CONNECTIONS -> listOf("sponsorblock", "segmentos")
    SettingsSection.GENERAL -> listOf("inicio", "pestaña", "abrir", "start")
    SettingsSection.LANGUAGE -> listOf("país", "idioma", "language", "country", "sprache", "言語", "langue")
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
    val transferState by com.ytmrs.android.transfer.SpotifyImporter.state.collectAsStateWithLifecycle()
    var showTransferDialog by remember { mutableStateOf(false) }
    var showLoginDialog by remember { mutableStateOf(false) }
    var playlistLink by remember { mutableStateOf("") }

    Text(
        text = "Importar",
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
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xFF1DB954)),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "S",
                    fontFamily = YtmFonts.Inter,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 18.sp,
                    color = Color.Black,
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Transferir desde Spotify",
                    fontFamily = YtmFonts.Inter,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.5.sp,
                    color = YtmColors.Text,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "Copia tus canciones favoritas o cualquier lista a SONDA. La transferencia se hace en segundo plano.",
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
                    text = "Abrir",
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
                    text = "Cuenta de Spotify",
                    fontFamily = YtmFonts.Inter,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.5.sp,
                    color = YtmColors.Text,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = if (spDc != null) {
                        "Sesión iniciada. Listas privadas y canciones favoritas habilitadas."
                    } else {
                        "Sin iniciar sesión. Necesario para tus canciones favoritas y listas privadas. Las listas públicas funcionan sin iniciar sesión."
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
                    text = if (spDc != null) "Cerrar sesión" else "Iniciar sesión en Spotify",
                    fontFamily = YtmFonts.Inter,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 12.5.sp,
                    color = if (spDc != null) YtmColors.Text else YtmColors.OnText,
                )
            }
        }
    }

    if (showTransferDialog) {
        androidx.compose.ui.window.Dialog(onDismissRequest = { showTransferDialog = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(Color(0xFF1A181F))
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = "Transferir desde Spotify",
                    fontFamily = YtmFonts.Inter,
                    fontWeight = FontWeight.Bold,
                    fontSize = 17.sp,
                    color = YtmColors.Text,
                )
                Text(
                    text = "Pega el enlace de una lista pública (sin iniciar sesión) o importa tus favoritas si iniciaste sesión.",
                    fontFamily = YtmFonts.Inter,
                    fontSize = 12.5.sp,
                    color = YtmColors.TextDim,
                )
                androidx.compose.foundation.text.BasicTextField(
                    value = playlistLink,
                    onValueChange = { playlistLink = it },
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

                when (val st = transferState) {
                    is com.ytmrs.android.transfer.SpotifyTransferState.Running -> {
                        Text(
                            text = if (st.total > 0) {
                                "Importando ${st.playlistName}: ${st.processed}/${st.total} (${st.matched} encontradas)"
                            } else {
                                st.playlistName
                            },
                            fontFamily = YtmFonts.Inter,
                            fontSize = 12.5.sp,
                            color = accent,
                        )
                    }
                    is com.ytmrs.android.transfer.SpotifyTransferState.Completed -> {
                        Text(
                            text = "Listo: ${st.matched} de ${st.total} canciones importadas en '${st.playlistName}'.",
                            fontFamily = YtmFonts.Inter,
                            fontWeight = FontWeight.Medium,
                            fontSize = 12.5.sp,
                            color = Color(0xFF4ADE80),
                        )
                    }
                    is com.ytmrs.android.transfer.SpotifyTransferState.Error -> {
                        Text(
                            text = st.message,
                            fontFamily = YtmFonts.Inter,
                            fontSize = 12.5.sp,
                            color = Color(0xFFF87171),
                        )
                    }
                    else -> Unit
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (spDc != null) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(16.dp))
                                .background(Color.White.copy(alpha = 0.10f))
                                .clickable {
                                    com.ytmrs.android.transfer.SpotifyImporter.startTransfer(context, "liked")
                                }
                                .padding(horizontal = 12.dp, vertical = 9.dp),
                        ) {
                            Text(
                                text = "Favoritas",
                                fontFamily = YtmFonts.Inter,
                                fontWeight = FontWeight.Medium,
                                fontSize = 12.5.sp,
                                color = YtmColors.Text,
                            )
                        }
                    }
                    Spacer(Modifier.weight(1f))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color.White.copy(alpha = 0.10f))
                            .clickable { showTransferDialog = false }
                            .padding(horizontal = 14.dp, vertical = 9.dp),
                    ) {
                        Text(
                            text = "Cerrar",
                            fontFamily = YtmFonts.Inter,
                            fontSize = 13.sp,
                            color = YtmColors.Text,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(16.dp))
                            .background(YtmColors.Text)
                            .clickable {
                                com.ytmrs.android.transfer.SpotifyImporter.startTransfer(context, playlistLink)
                            }
                            .padding(horizontal = 14.dp, vertical = 9.dp),
                    ) {
                        Text(
                            text = "Importar",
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

    if (showLoginDialog) {
        androidx.compose.ui.window.Dialog(onDismissRequest = { showLoginDialog = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(520.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(YtmColors.Bg),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(YtmColors.Surface)
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Iniciar sesión en Spotify",
                        fontFamily = YtmFonts.Inter,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.5.sp,
                        color = YtmColors.Text,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = "Cerrar",
                        fontFamily = YtmFonts.Inter,
                        fontSize = 13.sp,
                        color = YtmColors.TextDim,
                        modifier = Modifier.clickable { showLoginDialog = false },
                    )
                }
                androidx.compose.ui.viewinterop.AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { ctx ->
                        android.webkit.WebView(ctx).apply {
                            val cm = android.webkit.CookieManager.getInstance()
                            cm.setAcceptCookie(true)
                            cm.setAcceptThirdPartyCookies(this, true)
                            settings.javaScriptEnabled = true
                            settings.domStorageEnabled = true
                            webViewClient = object : android.webkit.WebViewClient() {
                                override fun onPageFinished(view: android.webkit.WebView?, url: String?) {
                                    cm.flush()
                                    val cookies = cm.getCookie("https://open.spotify.com") ?: ""
                                    val spDcCookie = cookies.split(';')
                                        .map { it.trim() }
                                        .firstOrNull { it.startsWith("sp_dc=") }
                                        ?.removePrefix("sp_dc=")
                                    if (!spDcCookie.isNullOrBlank()) {
                                        com.ytmrs.android.transfer.SpotifyImporter.saveSpDc(ctx, spDcCookie)
                                        showLoginDialog = false
                                    }
                                }
                            }
                            loadUrl("https://accounts.spotify.com/en/login?continue=https%3A%2F%2Fopen.spotify.com%2F")
                        }
                    },
                )
            }
        }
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

@Composable
private fun BatteryOptimizationCard() {
    val context = LocalContext.current
    val pm = remember { context.getSystemService(Context.POWER_SERVICE) as? PowerManager }
    var ignoringBattery by remember {
        mutableStateOf(pm?.isIgnoringBatteryOptimizations(context.packageName) == true)
    }
    val brand = remember { android.os.Build.MANUFACTURER.orEmpty() }
    val oemGuide = remember(brand) {
        when (brand.lowercase()) {
            "xiaomi", "redmi", "poco" ->
                "En $brand: Ajustes > Aplicaciones > SONDA > Ahorro de batería > Sin restricciones, y activa Inicio automático."
            "samsung" ->
                "En Samsung: Ajustes > Cuidado del dispositivo > Batería > Límites de uso en segundo plano > Aplicaciones nunca inactivas > añade SONDA."
            "tecno", "infinix", "itel", "transsion" ->
                "En $brand: Administrador de teléfono / Maratón de energía > Gestión de aplicaciones > activa Inicio automático y Batería sin restricciones para SONDA."
            "huawei", "honor" ->
                "En $brand: Ajustes > Batería > Inicio de aplicaciones > desactiva Gestión automática para SONDA y permite inicio en segundo plano."
            "oppo", "realme", "oneplus" ->
                "En $brand: Ajustes > Aplicaciones > SONDA > Uso de batería > Permitir actividad en segundo plano y Permitir inicio automático."
            else ->
                "En $brand: Ajustes > Aplicaciones > SONDA > Batería > Sin restricciones."
        }
    }

    SettingsCard {
        Text(
            text = "La música se pausa en segundo plano",
            fontFamily = YtmFonts.Inter,
            fontWeight = FontWeight.SemiBold,
            fontSize = 14.sp,
            color = YtmColors.Text,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = if (ignoringBattery) {
                "Optimización de batería desactivada para SONDA. $oemGuide"
            } else {
                "Tu dispositivo ($brand) puede pausar la app con la pantalla apagada. $oemGuide"
            },
            fontFamily = YtmFonts.Inter,
            fontSize = 12.5.sp,
            color = YtmColors.TextDim,
        )
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (!ignoringBattery) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(18.dp))
                        .background(YtmColors.Text)
                        .clickable {
                            val intent = Intent(
                                Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                                Uri.parse("package:${context.packageName}"),
                            )
                            runCatching { context.startActivity(intent) }.onFailure {
                                context.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
                            }
                            ignoringBattery = pm?.isIgnoringBatteryOptimizations(context.packageName) == true
                        }
                        .padding(horizontal = 14.dp, vertical = 9.dp),
                ) {
                    Text(
                        text = "Permitir segundo plano",
                        fontFamily = YtmFonts.Inter,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 12.5.sp,
                        color = YtmColors.OnText,
                    )
                }
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(18.dp))
                    .background(Color.White.copy(alpha = 0.10f))
                    .clickable {
                        val appInfoIntent = Intent(
                            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                            Uri.parse("package:${context.packageName}"),
                        )
                        runCatching { context.startActivity(appInfoIntent) }
                    }
                    .padding(horizontal = 14.dp, vertical = 9.dp),
            ) {
                Text(
                    text = "Ajustes de la app",
                    fontFamily = YtmFonts.Inter,
                    fontWeight = FontWeight.Medium,
                    fontSize = 12.5.sp,
                    color = YtmColors.Text,
                )
            }
        }
    }
}
