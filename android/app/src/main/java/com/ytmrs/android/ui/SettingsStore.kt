package com.ytmrs.android.ui

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.ytmrs.android.R
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore by preferencesDataStore(name = "ytm_settings")

enum class ThemeMode(val label: String) {
    SYSTEM("Sistema"),
    DARK("Oscuro"),
    LIGHT("Claro"),
}

@Composable
fun ThemeMode.localizedLabel(): String = when (this) {
    ThemeMode.SYSTEM -> stringResource(R.string.theme_mode_system)
    ThemeMode.DARK -> stringResource(R.string.theme_mode_dark)
    ThemeMode.LIGHT -> stringResource(R.string.theme_mode_light)
}

enum class AccentChoice(val label: String) {
    THEME("Tema (Carátula)"),
    DEFAULT("Por defecto (#FF3048)"),
}

@Composable
fun AccentChoice.localizedLabel(): String = when (this) {
    AccentChoice.THEME -> stringResource(R.string.accent_theme)
    AccentChoice.DEFAULT -> stringResource(R.string.accent_default)
}

data class AppSettings(
    // Reproducción
    val preferOpus: Boolean = true,
    val autoplay: Boolean = true,
    val filterUnreliable: Boolean = true,
    val wifiOnlyDownloads: Boolean = false,
    val stopOnTaskRemoved: Boolean = true,
    val smartShuffle: Boolean = false,
    val rememberPosition: Boolean = true,
    val crossfadeSec: Int = 3,
    // Ecualizador y Crossfeed
    val eqEnabled: Boolean = false,
    val eqNoClip: Boolean = true,
    val eqBands: List<Float> = List(10) { 0f },
    val crossfeedEnabled: Boolean = false,
    val crossfeedAmount: Float = 0.50f,
    // Letras
    val lyricsScale: Float = 1.0f,
    val lyricsOffsetMs: Int = 0,
    val showTranslation: Boolean = true,
    val translationScale: Float = 0.85f,
    val translationLang: String = "",
    // Apariencia
    val themeMode: ThemeMode = ThemeMode.DARK,
    val accentChoice: AccentChoice = AccentChoice.THEME,
    val accentControls: Boolean = false,
    val alwaysShowSeek: Boolean = true,
    val animatedBg: Boolean = true,
    val animatedCovers: Boolean = true,
    val bgSpeed: Float = 1.0f,
    val bgBrightness: Float = 1.0f,
    val flatBg: Boolean = false,
    val frostedGlass: Boolean = true,
    // Conexiones
    val sponsorBlock: Boolean = false,
    // General
    val songInfoLang: String = "",
    val countryCode: String = "",
    val startTab: String = "HOME",
    val notifyUpdates: Boolean = true,
    // Perfil local (solo en el dispositivo)
    val localProfileName: String? = null,
    val localProfilePhotoPath: String? = null,
    val hasSeenOnboarding: Boolean = false,
    val lastSeenVersionCode: Int = 0,
)

class SettingsStore(private val context: Context) {
    companion object {
        private val KEY_OPUS = booleanPreferencesKey("prefer_opus")
        private val KEY_AUTOPLAY = booleanPreferencesKey("autoplay")
        private val KEY_FILTER_UNRELIABLE = booleanPreferencesKey("filter_unreliable")
        private val KEY_WIFI_ONLY_DOWNLOADS = booleanPreferencesKey("wifi_only_downloads")
        private val KEY_STOP_ON_TASK_REMOVED = booleanPreferencesKey("stop_on_task_removed")
        private val KEY_SMART_SHUFFLE = booleanPreferencesKey("smart_shuffle")
        private val KEY_REMEMBER_POS = booleanPreferencesKey("remember_pos")
        private val KEY_CROSSFADE_SEC = androidx.datastore.preferences.core.intPreferencesKey("crossfade_sec")
        private val KEY_EQ_ENABLED = booleanPreferencesKey("eq_enabled")
        private val KEY_EQ_NO_CLIP = booleanPreferencesKey("eq_no_clip")
        private val KEY_EQ_BANDS = stringPreferencesKey("eq_bands")
        private val KEY_CROSSFEED_ENABLED = booleanPreferencesKey("crossfeed_enabled")
        private val KEY_CROSSFEED_AMOUNT = floatPreferencesKey("crossfeed_amount")

        private fun parseEqBands(raw: String?): List<Float> {
            if (raw.isNullOrBlank()) return List(10) { 0f }
            val parts = raw.split(',').mapNotNull { it.trim().toFloatOrNull() }
            return List(10) { i -> parts.getOrElse(i) { 0f }.coerceIn(-12f, 12f) }
        }
        private val KEY_LYRICS_SCALE = floatPreferencesKey("lyrics_scale")
        private val KEY_LYRICS_OFFSET_MS = androidx.datastore.preferences.core.intPreferencesKey("lyrics_offset_ms")
        private val KEY_SHOW_TRANSLATION = booleanPreferencesKey("show_translation")
        private val KEY_TRANSLATION_SCALE = floatPreferencesKey("translation_scale")
        private val KEY_TRANSLATION_LANG = stringPreferencesKey("translation_lang")
        private val KEY_THEME_MODE = stringPreferencesKey("theme_mode")
        private val KEY_ACCENT_CHOICE = stringPreferencesKey("accent_choice")
        private val KEY_ACCENT_CONTROLS = booleanPreferencesKey("accent_controls")
        private val KEY_ALWAYS_SEEK = booleanPreferencesKey("always_seek")
        private val KEY_ANIMATED_BG = booleanPreferencesKey("animated_bg")
        private val KEY_ANIMATED_COVERS = booleanPreferencesKey("animated_covers")
        private val KEY_BG_SPEED = floatPreferencesKey("bg_speed")
        private val KEY_BG_BRIGHTNESS = floatPreferencesKey("bg_brightness")
        private val KEY_FLAT_BG = booleanPreferencesKey("flat_bg")
        private val KEY_FROSTED_GLASS = booleanPreferencesKey("frosted_glass")
        private val KEY_SPONSORBLOCK = booleanPreferencesKey("sponsorblock")
        private val KEY_APP_LANG = stringPreferencesKey("app_language")
        private val KEY_SONG_LANG = stringPreferencesKey("song_lang")
        private val KEY_COUNTRY = stringPreferencesKey("country_code")
        private val KEY_START_TAB = stringPreferencesKey("start_tab")
        private val KEY_NOTIFY_UPDATES = booleanPreferencesKey("notify_updates")
        private val KEY_LOCAL_PROFILE_NAME = stringPreferencesKey("local_profile_name")
        private val KEY_LOCAL_PROFILE_PHOTO = stringPreferencesKey("local_profile_photo")
        private val KEY_HAS_SEEN_ONBOARDING = booleanPreferencesKey("has_seen_onboarding")
        private val KEY_LAST_SEEN_VERSION_CODE = androidx.datastore.preferences.core.intPreferencesKey("last_seen_version_code")
    }

    val settings: Flow<AppSettings> = context.settingsDataStore.data.map { p ->
        AppSettings(
            preferOpus = p[KEY_OPUS] ?: true,
            autoplay = p[KEY_AUTOPLAY] ?: true,
            filterUnreliable = p[KEY_FILTER_UNRELIABLE] ?: true,
            wifiOnlyDownloads = p[KEY_WIFI_ONLY_DOWNLOADS] ?: false,
            stopOnTaskRemoved = p[KEY_STOP_ON_TASK_REMOVED] ?: true,
            smartShuffle = p[KEY_SMART_SHUFFLE] ?: false,
            rememberPosition = p[KEY_REMEMBER_POS] ?: true,
            crossfadeSec = (p[KEY_CROSSFADE_SEC] ?: 3).coerceIn(0, 12),
            eqEnabled = p[KEY_EQ_ENABLED] ?: false,
            eqNoClip = p[KEY_EQ_NO_CLIP] ?: true,
            eqBands = parseEqBands(p[KEY_EQ_BANDS]),
            crossfeedEnabled = p[KEY_CROSSFEED_ENABLED] ?: false,
            crossfeedAmount = (p[KEY_CROSSFEED_AMOUNT] ?: 0.50f).coerceIn(0f, 1f),
            lyricsScale = p[KEY_LYRICS_SCALE] ?: 1.0f,
            lyricsOffsetMs = p[KEY_LYRICS_OFFSET_MS] ?: 0,
            showTranslation = p[KEY_SHOW_TRANSLATION] ?: true,
            translationScale = p[KEY_TRANSLATION_SCALE] ?: 0.85f,
            translationLang = p[KEY_TRANSLATION_LANG] ?: "",
            themeMode = p[KEY_THEME_MODE]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() } ?: ThemeMode.DARK,
            accentChoice = p[KEY_ACCENT_CHOICE]?.let { runCatching { AccentChoice.valueOf(it) }.getOrNull() } ?: AccentChoice.THEME,
            accentControls = p[KEY_ACCENT_CONTROLS] ?: false,
            alwaysShowSeek = p[KEY_ALWAYS_SEEK] ?: true,
            animatedBg = p[KEY_ANIMATED_BG] ?: true,
            animatedCovers = p[KEY_ANIMATED_COVERS] ?: true,
            bgSpeed = p[KEY_BG_SPEED] ?: 1.0f,
            bgBrightness = p[KEY_BG_BRIGHTNESS] ?: 1.0f,
            flatBg = p[KEY_FLAT_BG] ?: false,
            frostedGlass = p[KEY_FROSTED_GLASS] ?: true,
            sponsorBlock = p[KEY_SPONSORBLOCK] ?: false,
            songInfoLang = p[KEY_SONG_LANG] ?: "",
            countryCode = p[KEY_COUNTRY] ?: "",
            startTab = p[KEY_START_TAB] ?: "HOME",
            notifyUpdates = p[KEY_NOTIFY_UPDATES] ?: true,
            localProfileName = p[KEY_LOCAL_PROFILE_NAME]?.takeIf { it.isNotBlank() },
            localProfilePhotoPath = p[KEY_LOCAL_PROFILE_PHOTO]?.takeIf { it.isNotBlank() },
            hasSeenOnboarding = p[KEY_HAS_SEEN_ONBOARDING] ?: false,
            lastSeenVersionCode = p[KEY_LAST_SEEN_VERSION_CODE] ?: 0,
        )
    }

    suspend fun update(transform: (AppSettings) -> AppSettings) {
        context.settingsDataStore.edit { p ->
            val current = AppSettings(
                preferOpus = p[KEY_OPUS] ?: true,
                autoplay = p[KEY_AUTOPLAY] ?: true,
                filterUnreliable = p[KEY_FILTER_UNRELIABLE] ?: true,
                wifiOnlyDownloads = p[KEY_WIFI_ONLY_DOWNLOADS] ?: false,
                stopOnTaskRemoved = p[KEY_STOP_ON_TASK_REMOVED] ?: true,
                smartShuffle = p[KEY_SMART_SHUFFLE] ?: false,
                rememberPosition = p[KEY_REMEMBER_POS] ?: true,
                crossfadeSec = (p[KEY_CROSSFADE_SEC] ?: 3).coerceIn(0, 12),
                eqEnabled = p[KEY_EQ_ENABLED] ?: false,
                eqNoClip = p[KEY_EQ_NO_CLIP] ?: true,
                eqBands = parseEqBands(p[KEY_EQ_BANDS]),
                crossfeedEnabled = p[KEY_CROSSFEED_ENABLED] ?: false,
                crossfeedAmount = (p[KEY_CROSSFEED_AMOUNT] ?: 0.50f).coerceIn(0f, 1f),
                lyricsScale = p[KEY_LYRICS_SCALE] ?: 1.0f,
            lyricsOffsetMs = p[KEY_LYRICS_OFFSET_MS] ?: 0,
            showTranslation = p[KEY_SHOW_TRANSLATION] ?: true,
            translationScale = p[KEY_TRANSLATION_SCALE] ?: 0.85f,
            translationLang = p[KEY_TRANSLATION_LANG] ?: "",
                themeMode = p[KEY_THEME_MODE]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() } ?: ThemeMode.DARK,
                accentChoice = p[KEY_ACCENT_CHOICE]?.let { runCatching { AccentChoice.valueOf(it) }.getOrNull() } ?: AccentChoice.THEME,
                accentControls = p[KEY_ACCENT_CONTROLS] ?: false,
                alwaysShowSeek = p[KEY_ALWAYS_SEEK] ?: true,
                animatedBg = p[KEY_ANIMATED_BG] ?: true,
                animatedCovers = p[KEY_ANIMATED_COVERS] ?: true,
                bgSpeed = p[KEY_BG_SPEED] ?: 1.0f,
                bgBrightness = p[KEY_BG_BRIGHTNESS] ?: 1.0f,
                flatBg = p[KEY_FLAT_BG] ?: false,
                frostedGlass = p[KEY_FROSTED_GLASS] ?: true,
                sponsorBlock = p[KEY_SPONSORBLOCK] ?: false,
                songInfoLang = p[KEY_SONG_LANG] ?: "",
                countryCode = p[KEY_COUNTRY] ?: "",
                startTab = p[KEY_START_TAB] ?: "HOME",
                notifyUpdates = p[KEY_NOTIFY_UPDATES] ?: true,
                localProfileName = p[KEY_LOCAL_PROFILE_NAME]?.takeIf { it.isNotBlank() },
                localProfilePhotoPath = p[KEY_LOCAL_PROFILE_PHOTO]?.takeIf { it.isNotBlank() },
                hasSeenOnboarding = p[KEY_HAS_SEEN_ONBOARDING] ?: false,
                lastSeenVersionCode = p[KEY_LAST_SEEN_VERSION_CODE] ?: 0,
            )
            val next = transform(current)
            p[KEY_OPUS] = next.preferOpus
            p[KEY_AUTOPLAY] = next.autoplay
            p[KEY_FILTER_UNRELIABLE] = next.filterUnreliable
            p[KEY_WIFI_ONLY_DOWNLOADS] = next.wifiOnlyDownloads
            p[KEY_STOP_ON_TASK_REMOVED] = next.stopOnTaskRemoved
            p[KEY_SMART_SHUFFLE] = next.smartShuffle
            p[KEY_REMEMBER_POS] = next.rememberPosition
            p[KEY_CROSSFADE_SEC] = next.crossfadeSec.coerceIn(0, 12)
            p[KEY_EQ_ENABLED] = next.eqEnabled
            p[KEY_EQ_NO_CLIP] = next.eqNoClip
            p[KEY_EQ_BANDS] = next.eqBands.take(10).joinToString(",")
            p[KEY_CROSSFEED_ENABLED] = next.crossfeedEnabled
            p[KEY_CROSSFEED_AMOUNT] = next.crossfeedAmount.coerceIn(0f, 1f)
            p[KEY_LYRICS_SCALE] = next.lyricsScale
            p[KEY_LYRICS_OFFSET_MS] = next.lyricsOffsetMs
            p[KEY_SHOW_TRANSLATION] = next.showTranslation
            p[KEY_TRANSLATION_SCALE] = next.translationScale
            p[KEY_TRANSLATION_LANG] = next.translationLang
            p[KEY_THEME_MODE] = next.themeMode.name
            p[KEY_ACCENT_CHOICE] = next.accentChoice.name
            p[KEY_ACCENT_CONTROLS] = next.accentControls
            p[KEY_ALWAYS_SEEK] = next.alwaysShowSeek
            p[KEY_ANIMATED_BG] = next.animatedBg
            p[KEY_ANIMATED_COVERS] = next.animatedCovers
            p[KEY_BG_SPEED] = next.bgSpeed
            p[KEY_BG_BRIGHTNESS] = next.bgBrightness
            p[KEY_FLAT_BG] = next.flatBg
            p[KEY_FROSTED_GLASS] = next.frostedGlass
            p[KEY_SPONSORBLOCK] = next.sponsorBlock
            p[KEY_SONG_LANG] = next.songInfoLang
            p[KEY_COUNTRY] = next.countryCode
            p[KEY_START_TAB] = next.startTab
            p[KEY_NOTIFY_UPDATES] = next.notifyUpdates
            p[KEY_HAS_SEEN_ONBOARDING] = next.hasSeenOnboarding
            p[KEY_LAST_SEEN_VERSION_CODE] = next.lastSeenVersionCode
            if (next.localProfileName.isNullOrBlank()) {
                p.remove(KEY_LOCAL_PROFILE_NAME)
            } else {
                p[KEY_LOCAL_PROFILE_NAME] = next.localProfileName.take(30)
            }
            if (next.localProfilePhotoPath.isNullOrBlank()) {
                p.remove(KEY_LOCAL_PROFILE_PHOTO)
            } else {
                p[KEY_LOCAL_PROFILE_PHOTO] = next.localProfilePhotoPath
            }
        }
    }

    suspend fun migrateLegacyAppLanguageIfNeeded() {
        context.settingsDataStore.edit { p ->
            val legacy = p[KEY_APP_LANG]
            if (!legacy.isNullOrBlank()) {
                if (legacy != "system" && com.ytmrs.android.theme.currentAppLanguageSelection(context) == "system") {
                    com.ytmrs.android.theme.setUserAppLanguage(context, legacy)
                }
                p.remove(KEY_APP_LANG)
            }
        }
    }
}
