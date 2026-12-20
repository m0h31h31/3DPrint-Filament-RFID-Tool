package com.m0h31h31.bamburfidreader

import android.content.res.Configuration
import android.view.View
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.SdkSuppress
import androidx.test.platform.app.InstrumentationRegistry
import com.m0h31h31.bamburfidreader.data.CatalogNames
import com.m0h31h31.bamburfidreader.utils.ConfigManager
import com.m0h31h31.bamburfidreader.ui.screens.StatusTone
import com.m0h31h31.bamburfidreader.ui.screens.resolveStatusTone
import com.m0h31h31.bamburfidreader.ui.screens.snapmakerMainTypeName
import com.m0h31h31.bamburfidreader.ui.screens.snapmakerSubTypeName
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.util.Locale

@RunWith(AndroidJUnit4::class)
class AppLanguageInstrumentedTest {
    @Test
    fun packagedResourcesMatchRegionsAndFallbackToEnglish() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val labels = mapOf(
            "zh-Hant-TW" to "應用程式語言",
            "zh-Hant-HK" to "應用程式語言",
            "zh-Hant-MO" to "應用程式語言",
            "zh-Hant" to "應用程式語言",
            "zh-Hans-CN" to "应用语言",
            "zh-Hans-SG" to "应用语言",
            "en-AU" to "App language",
            "et-EE" to "App language",
            "ja-JP" to "アプリの言語",
            "ko-KR" to "앱 언어",
            "de-AT" to "App-Sprache",
            "fr-CA" to "Langue de l’application",
            "es-MX" to "Idioma de la app"
        )
        for ((tag, label) in labels) {
            val config = Configuration().apply { setLocale(Locale.forLanguageTag(tag)) }
            val local = context.createConfigurationContext(config)
            assertEquals(tag, label, local.getString(R.string.app_language))
        }
    }

    @Test
    @SdkSuppress(minSdkVersion = 33)
    fun restoringSystemLocaleAlsoRestoresItsLayoutDirection() {
        val root = InstrumentationRegistry.getInstrumentation().targetContext
        for ((tag, previous) in listOf("ar-EG" to "en", "he-IL" to "pt-BR", "it-IT" to "ar")) {
            val locale = Locale.forLanguageTag(tag)
            val config = Configuration().apply {
                setLocale(locale)
                setLayoutDirection(Locale.forLanguageTag(previous))
            }
            val restored = root.createConfigurationContext(config).withAppLanguage().resources.configuration
            assertEquals(tag, locale, restored.locales[0])
            assertEquals(tag, android.text.TextUtils.getLayoutDirectionFromLocale(locale), restored.layoutDirection)
        }
    }

    @Test
    fun allSelectableLocalesLoadTheirOwnStringsAndLayoutDirection() {
        val root = InstrumentationRegistry.getInstrumentation().targetContext
        fun local(locale: Locale) = root.createConfigurationContext(Configuration().apply { setLocale(locale) })
        val english = local(Locale.ENGLISH)
        for (language in AppLanguage.entries.filter { it != AppLanguage.SYSTEM }) {
            val context = local(Locale.forLanguageTag(language.tag))
            val rtl = language == AppLanguage.ARABIC || language == AppLanguage.HEBREW
            assertEquals(
                language.tag,
                if (rtl) View.LAYOUT_DIRECTION_RTL else View.LAYOUT_DIRECTION_LTR,
                context.resources.configuration.layoutDirection
            )
            if (language != AppLanguage.ENGLISH) {
                for (id in listOf(R.string.app_language_system, R.string.user_agreement_content)) {
                    assertTrue(language.tag, context.getString(id) != english.getString(id))
                }
            }
        }
        for (tag in listOf("in-ID", "iw-IL", "tl-PH", "no-NO", "sr-Latn-RS", "ar-SA", "ar-AE", "ar-EG")) {
            val locale = Locale.forLanguageTag(tag)
            val manual = local(Locale.forLanguageTag(requireNotNull(AppLanguage.forLocale(locale)).tag))
            val automatic = local(AppLanguage.resolve(listOf(locale)))
            assertEquals(tag, manual.getString(R.string.user_agreement_content), automatic.getString(R.string.user_agreement_content))
        }
    }

    @Test
    fun traditionalCatalogNamesUseTraditionalCharacters() {
        assertEquals("淺藍色", CatalogNames.traditional("浅蓝色"))
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        assertEquals(
            "程式預設開啟自動分享標籤，點選圖示線上下載軟體",
            ConfigManager.traditionalNotice(context, "程序默认开启自动共享标签，点击图标在线下载软件")
        )
    }

    @Test
    fun previewAndStatusUseLocalResourcesEvenWithoutADatabase() {
        val root = InstrumentationRegistry.getInstrumentation().targetContext
        val blocks = MutableList<ByteArray?>(17) { null }
        blocks[5] = java.nio.ByteBuffer.allocate(16).order(java.nio.ByteOrder.LITTLE_ENDIAN)
            .putShort(4, 750.toShort()).putFloat(8, 1.75f).array()
        blocks[6] = ByteArray(16).apply { this[0] = 55; this[2] = 6 }
        for (lang in AppLanguage.entries.filter { it != AppLanguage.SYSTEM }) {
            val locale = Locale.forLanguageTag(lang.tag)
            val local = root.createConfigurationContext(Configuration().apply { setLocale(locale) })
            val result = NfcTagProcessor.parseForPreview(local, blocks, null) {}
            val fields = result.displayData.secondaryFields.associate { it.label to it.value }
            assertEquals(750, result.totalWeightGrams)
            assertEquals("750 " + local.getString(R.string.unit_grams), fields[local.getString(R.string.field_spool_weight)])
            assertEquals("6 " + local.getString(R.string.unit_hours), fields[local.getString(R.string.field_drying_time)])
            assertEquals(local.getString(R.string.reader_temperature_value, 55), fields[local.getString(R.string.field_drying_temp)])
            assertEquals(local.getString(R.string.color_type_gradient), localizeColorType("渐变色", local))
            assertEquals(local.getString(R.string.color_type_multi), localizeColorType("多拼色", local))
            assertEquals(local.getString(R.string.snapmaker_type_reserved), local.snapmakerMainTypeName(0))
            assertEquals(local.getString(R.string.snapmaker_type_unknown, 56), local.snapmakerSubTypeName(56))
            val detail = local.getString(R.string.nfc_compat_read_failed)
            val success = local.getString(R.string.nfc_compat_success_format, "A", detail)
            val failure = local.getString(R.string.nfc_compat_write_no_reliable_mode_format, detail)
            assertEquals(StatusTone.SUCCESS, resolveStatusTone(success, local::getString))
            assertEquals(StatusTone.ERROR, resolveStatusTone(failure, local::getString))
            if (locale.language in setOf("en", "de", "fr", "es")) {
                assertTrue(local.getString(R.string.tts_separator).endsWith(" "))
                assertTrue(local.getString(R.string.nfc_compat_summary_separator).endsWith(" "))
            }
        }
    }

    @Test
    fun everyPackagedFormatCanBeRenderedInEachAppLanguage() {
        val root = InstrumentationRegistry.getInstrumentation().targetContext
        val token = Regex("""%(?:(\d+)\$)?[\d.]*([sdf])""")
        // Use default resources for argument types, including reordered translations.
        val english = root.createConfigurationContext(Configuration().apply { setLocale(Locale.ENGLISH) })
        val locales = AppLanguage.entries.filter { it != AppLanguage.SYSTEM }.map { language ->
            root.createConfigurationContext(Configuration().apply { setLocale(Locale.forLanguageTag(language.tag)) })
        }
        var checked = 0
        for (field in R.string::class.java.declaredFields) {
            if (field.type != Int::class.javaPrimitiveType || !java.lang.reflect.Modifier.isStatic(field.modifiers)) continue
            val id = field.getInt(null)
            val args = mutableMapOf<Int, Any>()
            var implicit = 0
            for (match in token.findAll(english.getString(id))) {
                val position = match.groupValues[1].toIntOrNull() ?: ++implicit
                args[position] = when (match.groupValues[2]) {
                    "d" -> 12
                    "f" -> 1.75
                    else -> "ABC"
                }
            }
            if (args.isEmpty()) continue
            val parameters = Array(args.keys.max()) { args.getValue(it + 1) }
            for (context in locales) {
                val label = "${context.resources.configuration.locales[0]}/${field.name}"
                val rendered = runCatching { context.getString(id, *parameters) }
                    .getOrElse { throw AssertionError(label, it) }
                assertTrue(label, rendered.isNotBlank())
            }
            checked++
        }
        assertTrue("Unexpectedly few templates: $checked", checked > 200)
    }
}
