package com.m0h31h31.bamburfidreader

import android.app.Activity
import android.app.LocaleManager
import android.content.Context
import android.content.res.Configuration
import android.os.Build
import android.os.LocaleList
import androidx.annotation.StringRes
import java.util.Locale

enum class AppLanguage(val tag: String, @get:StringRes val label: Int) {
    SYSTEM("", R.string.app_language_system),
    ENGLISH("en", R.string.app_language_en),
    SIMPLIFIED_CHINESE("zh-CN", R.string.app_language_zh_cn),
    TRADITIONAL_CHINESE("zh-TW", R.string.app_language_zh_tw),
    JAPANESE("ja", R.string.app_language_ja),
    KOREAN("ko", R.string.app_language_ko),
    GERMAN("de", R.string.app_language_de),
    FRENCH("fr", R.string.app_language_fr),
    SPANISH("es", R.string.app_language_es);

    companion object {
        fun forLocale(locale: Locale): AppLanguage? {
            if (locale.language == "zh") {
                val traditional = when (locale.script) {
                    "Hant" -> true
                    "Hans" -> false
                    else -> locale.country in listOf("TW", "HK", "MO")
                }
                return if (traditional) TRADITIONAL_CHINESE else SIMPLIFIED_CHINESE
            }
            return entries.firstOrNull { it != SYSTEM && it.tag == locale.language }
        }

        internal fun resolve(locales: List<Locale>): Locale =
            locales.firstOrNull { forLocale(it) != null } ?: Locale.ENGLISH
    }
}

private const val LANGUAGE_KEY = "app_language"

internal fun Context.selectedLanguage(): AppLanguage {
    if (Build.VERSION.SDK_INT >= 33) {
        val locales = getSystemService(LocaleManager::class.java).applicationLocales
        return locales[0]?.let(AppLanguage::forLocale) ?: AppLanguage.SYSTEM
    }
    val tag = getSharedPreferences(UI_PREFS_NAME, Context.MODE_PRIVATE).getString(LANGUAGE_KEY, null)
    return AppLanguage.entries.firstOrNull { it.tag == tag } ?: AppLanguage.SYSTEM
}

// On Android 13+ the framework already prefixes the app's locales to the system list.
// On older versions scope the override to the activity, leaving system preferences intact.
internal fun Context.withAppLanguage(): Context {
    val locales = resources.configuration.locales
    val override = if (Build.VERSION.SDK_INT < 33) selectedLanguage() else AppLanguage.SYSTEM
    val locale = if (override == AppLanguage.SYSTEM) {
        AppLanguage.resolve(List(locales.size()) { locales[it] })
    } else {
        Locale.forLanguageTag(override.tag)
    }
    if (locale == locales[0]) return this
    return createConfigurationContext(Configuration().apply { setLocale(locale) })
}

internal fun Activity.changeLanguage(language: AppLanguage) {
    if (Build.VERSION.SDK_INT >= 33) {
        getSystemService(LocaleManager::class.java).applicationLocales =
            LocaleList.forLanguageTags(language.tag)
    } else {
        getSharedPreferences(UI_PREFS_NAME, Context.MODE_PRIVATE).edit()
            .putString(LANGUAGE_KEY, language.tag).apply()
        recreate()
    }
}
