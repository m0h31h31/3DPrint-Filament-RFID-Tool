package com.m0h31h31.bamburfidreader

import android.app.Activity
import android.app.LocaleManager
import android.content.Context
import android.content.res.Configuration
import android.os.Build
import android.os.LocaleList
import android.text.TextUtils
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
    SPANISH("es", R.string.app_language_es),
    ITALIAN("it", R.string.app_language_it),
    RUSSIAN("ru", R.string.app_language_ru),
    BRAZILIAN_PORTUGUESE("pt-BR", R.string.app_language_pt_br),
    EUROPEAN_PORTUGUESE("pt-PT", R.string.app_language_pt_pt),
    DUTCH("nl", R.string.app_language_nl),
    POLISH("pl", R.string.app_language_pl),
    CZECH("cs", R.string.app_language_cs),
    TURKISH("tr", R.string.app_language_tr),
    THAI("th", R.string.app_language_th),
    VIETNAMESE("vi", R.string.app_language_vi),
    INDONESIAN("id", R.string.app_language_id),
    MALAY("ms", R.string.app_language_ms),
    HINDI("hi", R.string.app_language_hi),
    UKRAINIAN("uk", R.string.app_language_uk),
    SWEDISH("sv", R.string.app_language_sv),
    DANISH("da", R.string.app_language_da),
    NORWEGIAN_BOKMAL("nb", R.string.app_language_nb),
    FINNISH("fi", R.string.app_language_fi),
    GREEK("el", R.string.app_language_el),
    HUNGARIAN("hu", R.string.app_language_hu),
    ROMANIAN("ro", R.string.app_language_ro),
    SLOVAK("sk", R.string.app_language_sk),
    HEBREW("he", R.string.app_language_he),
    ARABIC("ar", R.string.app_language_ar),
    FILIPINO("fil", R.string.app_language_fil),
    BULGARIAN("bg", R.string.app_language_bg),
    CROATIAN("hr", R.string.app_language_hr),
    SERBIAN("sr", R.string.app_language_sr);

    companion object {
        private val byTag = entries.filterNot { it == SYSTEM }.associateBy { it.tag }

        fun forLocale(locale: Locale): AppLanguage? = when (locale.language) {
            "zh" -> when (locale.script) {
                "Hant" -> TRADITIONAL_CHINESE
                "Hans" -> SIMPLIFIED_CHINESE
                else -> if (locale.country in listOf("TW", "HK", "MO")) TRADITIONAL_CHINESE else SIMPLIFIED_CHINESE
            }
            "pt" -> when (locale.country) {
                "", "BR" -> BRAZILIAN_PORTUGUESE
                else -> EUROPEAN_PORTUGUESE
            }
            // Android versions differ in whether Locale.language exposes the historical code.
            "in" -> INDONESIAN
            "iw" -> HEBREW
            "no" -> NORWEGIAN_BOKMAL
            "tl" -> FILIPINO
            else -> byTag[locale.language]
        }

        internal fun fromPreference(tag: String?): AppLanguage = byTag[tag] ?: SYSTEM

        internal fun resolve(locales: List<Locale>, selected: AppLanguage = SYSTEM): Locale {
            if (selected != SYSTEM) return Locale.forLanguageTag(selected.tag)
            for (locale in locales) {
                val language = forLocale(locale) ?: continue
                // Retain the user's regional number/date conventions wherever resources match.
                return when (locale.language) {
                    "no", "tl" -> Locale.Builder().setLocale(locale).setLanguage(language.tag).build()
                    "pt" -> if (locale.country in listOf("BR", "PT")) locale else Locale.forLanguageTag(language.tag)
                    // Only the Cyrillic translation is bundled. A Latin script request would miss it.
                    "sr" -> Locale.Builder().setLocale(locale).setScript("Cyrl").build()
                    else -> locale
                }
            }
            return Locale.ENGLISH
        }
    }
}

private const val LANGUAGE_KEY = "app_language"

internal fun Context.selectedLanguage(): AppLanguage {
    if (Build.VERSION.SDK_INT >= 33) {
        val locales = getSystemService(LocaleManager::class.java).applicationLocales
        return locales[0]?.let(AppLanguage::forLocale) ?: AppLanguage.SYSTEM
    }
    val tag = getSharedPreferences(UI_PREFS_NAME, Context.MODE_PRIVATE).getString(LANGUAGE_KEY, null)
    return AppLanguage.fromPreference(tag)
}

// On Android 13+ the framework already prefixes the app's locales to the system list.
// On older versions scope the override to the activity, leaving system preferences intact.
internal fun Context.withAppLanguage(): Context {
    val locales = resources.configuration.locales
    val override = if (Build.VERSION.SDK_INT < 33) selectedLanguage() else AppLanguage.SYSTEM
    val locale = AppLanguage.resolve(List(locales.size()) { locales[it] }, override)
    // Clearing a per-app language can leave the previous layout direction on the
    // recreated activity even after Android has restored the system locale.
    if (locale == locales[0] &&
        resources.configuration.layoutDirection == TextUtils.getLayoutDirectionFromLocale(locale)
    ) return this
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
