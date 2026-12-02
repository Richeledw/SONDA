package com.ytmrs.android.theme

import android.app.LocaleManager
import android.content.Context
import android.content.res.Configuration
import android.os.Build
import android.os.LocaleList
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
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
    val locale = Locale.forLanguageTags(lang)
    val config = Configuration(context.resources.configuration)
    config.setLocale(locale)
    return context.createConfigurationContext(config)
}
