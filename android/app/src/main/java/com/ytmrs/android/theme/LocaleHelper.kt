package com.ytmrs.android.theme

import android.app.LocaleManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.res.Configuration
import android.os.Build
import android.os.LocaleList
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import com.ytmrs.android.R
import java.util.Locale

fun currentAppLanguageSelection(context: Context): String {
    val firstLocale: Locale? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        val lm = context.getSystemService(LocaleManager::class.java)
        val list = lm?.applicationLocales
        if (list != null && !list.isEmpty) list[0] else null
    } else {
        val list = AppCompatDelegate.getApplicationLocales()
        if (!list.isEmpty) list[0] else null
    }
    val lang = firstLocale?.language?.lowercase().orEmpty()
    return if (lang.isBlank()) "system" else lang
}

fun effectiveAppLanguage(context: Context): String {
    val selected = currentAppLanguageSelection(context)
    return if (selected == "system") {
        StringsEs.resolveSystemLanguage()
    } else {
        StringsEs.normalizeSupported(selected)
    }
}

fun setUserAppLanguage(context: Context, code: String) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        val lm = context.getSystemService(LocaleManager::class.java) ?: return
        val target = if (code == "system" || code.isBlank()) {
            LocaleList.getEmptyLocaleList()
        } else {
            LocaleList.forLanguageTags(code)
        }
        if (lm.applicationLocales != target) {
            lm.applicationLocales = target
        }
    } else {
        val localeList = if (code == "system" || code.isBlank()) {
            LocaleListCompat.getEmptyLocaleList()
        } else {
            LocaleListCompat.forLanguageTags(code)
        }
        if (AppCompatDelegate.getApplicationLocales() != localeList) {
            AppCompatDelegate.setApplicationLocales(localeList)
        }
    }
}

fun localizedContext(context: Context): Context {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) return context
    val lang = effectiveAppLanguage(context)
    val locale = LocaleListCompat.forLanguageTags(lang)[0] ?: Locale(lang)
    val config = Configuration(context.resources.configuration)
    config.setLocale(locale)
    return context.createConfigurationContext(config)
}

fun syncNotificationChannels(context: Context) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
    val lctx = localizedContext(context)
    val nm = lctx.getSystemService(NotificationManager::class.java) ?: return
    val playback = NotificationChannel(
        "ytm_playback",
        lctx.getString(R.string.channel_playback_name),
        NotificationManager.IMPORTANCE_LOW,
    ).apply {
        description = lctx.getString(R.string.channel_playback_desc)
        setShowBadge(false)
    }
    val downloads = NotificationChannel(
        "sonda_downloads",
        lctx.getString(R.string.channel_downloads_name),
        NotificationManager.IMPORTANCE_LOW,
    )
    val importCh = NotificationChannel(
        "sonda_import",
        lctx.getString(R.string.channel_import_name),
        NotificationManager.IMPORTANCE_LOW,
    )
    nm.createNotificationChannel(playback)
    nm.createNotificationChannel(downloads)
    nm.createNotificationChannel(importCh)
}
