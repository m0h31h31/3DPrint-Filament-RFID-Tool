package com.m0h31h31.bamburfidreader

import com.m0h31h31.bamburfidreader.data.CatalogNames
import com.m0h31h31.bamburfidreader.ui.screens.geetestLanguage
import com.m0h31h31.bamburfidreader.utils.ConfigManager
import com.m0h31h31.bamburfidreader.utils.tagDownloadFailure
import org.json.JSONObject
import java.io.File
import java.util.Locale
import javax.xml.parsers.DocumentBuilderFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element

class AppLanguageTest {
    @Test
    fun usesFirstSupportedSystemLanguageAndDefaultsToEnglish() {
        fun resolve(vararg tags: String) = AppLanguage.resolve(tags.map(Locale::forLanguageTag))
        assertEquals(Locale.ENGLISH, resolve())
        assertEquals(Locale.ENGLISH, resolve("et-EE", "is-IS"))
        assertEquals("es-MX", resolve("et", "es-MX", "en").toLanguageTag())
        assertEquals("it-IT", resolve("it-IT", "pl-PL").toLanguageTag())
        assertEquals("fr-CA", resolve("fr-CA", "de-DE").toLanguageTag())
        assertEquals(AppLanguage.KOREAN, AppLanguage.forLocale(resolve("ko-KR")))
        assertEquals(AppLanguage.JAPANESE, AppLanguage.forLocale(resolve("ja-JP")))
    }

    @Test
    fun followsSystemInAllThirtyAdditionalCountries() {
        val locales = listOf(
            "it-IT", "ru-RU", "pt-BR", "pt-PT", "nl-NL", "pl-PL", "cs-CZ", "tr-TR", "th-TH",
            "vi-VN", "id-ID", "ms-MY", "hi-IN", "uk-UA", "sv-SE", "da-DK", "nb-NO", "fi-FI",
            "el-GR", "hu-HU", "ro-RO", "sk-SK", "he-IL", "ar-SA", "ar-AE", "ar-EG", "fil-PH",
            "bg-BG", "hr-HR", "sr-RS"
        )
        for (tag in locales) {
            val system = listOf(Locale.ROOT, Locale.forLanguageTag(tag), Locale.ENGLISH)
            val expected = if (tag.startsWith("pt-")) tag else tag.substringBefore('-')
            assertEquals(tag, expected, AppLanguage.forLocale(AppLanguage.resolve(system))?.tag)
        }
    }

    @Test
    fun aliasesAndRegionalVariantsUseBundledResources() {
        for ((tag, expected) in mapOf(
            "in-ID" to "id", "iw-IL" to "he", "tl-PH" to "fil", "no-NO" to "nb",
            "pt" to "pt-BR", "pt-Latn-BR" to "pt-BR", "pt-Latn-PT" to "pt-PT", "pt-AO" to "pt-PT"
        )) {
            val locale = Locale.forLanguageTag(tag)
            assertEquals(tag, expected, AppLanguage.forLocale(locale)?.tag)
            val resolved = AppLanguage.resolve(listOf(locale))
            assertEquals(tag, expected, AppLanguage.forLocale(resolved)?.tag)
        }
        assertEquals("sr-Cyrl-RS", AppLanguage.resolve(listOf(Locale.forLanguageTag("sr-Latn-RS"))).toLanguageTag())
    }

    @Test
    fun manualChoiceSurvivesRestoringPreferencesAndSwitchingBackToSystem() {
        val system = listOf(Locale.forLanguageTag("fr-CA"))
        for (language in AppLanguage.entries.filterNot { it == AppLanguage.SYSTEM }) {
            val selected = AppLanguage.fromPreference(language.tag)
            assertEquals(language, selected)
            val applied = AppLanguage.resolve(system, selected)
            assertEquals(language.tag, applied.toLanguageTag())
            assertEquals(language, AppLanguage.forLocale(applied))
        }
        for (tag in listOf(null, AppLanguage.SYSTEM.tag, "unknown")) {
            assertEquals(system.first(), AppLanguage.resolve(system, AppLanguage.fromPreference(tag)))
        }
    }

    @Test
    fun explicitChineseScriptTakesPriorityOverRegion() {
        for (tag in listOf("zh-TW", "zh-HK", "zh-MO", "zh-Hant", "zh-Hant-CN")) {
            assertEquals(tag, AppLanguage.TRADITIONAL_CHINESE, AppLanguage.forLocale(Locale.forLanguageTag(tag)))
        }
        for (tag in listOf("zh", "zh-SG", "zh-CN", "zh-Hans", "zh-Hans-HK")) {
            assertEquals(tag, AppLanguage.SIMPLIFIED_CHINESE, AppLanguage.forLocale(Locale.forLanguageTag(tag)))
        }
    }

    private fun elements(path: String, tag: String): List<Element> {
        val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(File("src/main/res/$path"))
        val items = doc.getElementsByTagName(tag)
        return List(items.length) { items.item(it) as Element }
    }

    private fun strings(directory: String): Map<String, String> {
        val values = elements("$directory/strings.xml", "string")
            .filterNot { it.getAttribute("translatable") == "false" }
        val result = values.associate { it.getAttribute("name") to it.textContent }
        assertEquals("Duplicate string in $directory", values.size, result.size)
        return result
    }

    @Test
    fun allSelectableLanguagesAreCompleteAndKeepFormatArguments() {
        val supported = AppLanguage.entries.filterNot { it == AppLanguage.SYSTEM }.map { it.tag }
        assertEquals(supported.distinct(), elements("xml/locales_config.xml", "locale")
            .map { it.getAttribute("android:name") })
        val english = strings("values-en")
        assertEquals(english, strings("values"))
        val format = Regex("""%(?:[0-9]+\$)?[0-9.]*[sdf%]""")
        fun args(text: String) = format.findAll(text).map { it.value }.sorted().toList()
        val han = Regex("""\p{IsHan}""")
        for ((key, text) in english) assertFalse("Unexpected Chinese in $key", han.containsMatchIn(text))
        val directories = supported.map {
            when (it) {
                "id" -> "values-in"
                "he" -> "values-iw"
                "fil" -> "values-b+fil"
                else -> "values-" + it.replace("-", "-r")
            }
        } + listOf("values-zh", "values-zh-rSG", "values-zh-rHK", "values-zh-rMO")
        for (directory in directories) {
            val localized = strings(directory)
            assertEquals(directory, english.keys, localized.keys)
            if (directory != "values-en") {
                for (key in listOf("app_language", "app_language_system", "user_agreement_content")) {
                    assertFalse("Untranslated $directory/$key", localized[key] == english[key])
                }
            }
            val allowHan = directory.startsWith("values-zh") || directory == "values-ja"
            for ((key, value) in localized) {
                assertTrue("$directory/$key", value.isNotBlank())
                if (!allowHan) assertFalse("$directory/$key", han.containsMatchIn(value))
                assertEquals("Use escaped spaces for $directory/$key", value.trim(), value)
                assertEquals("$directory/$key", args(english.getValue(key)), args(value))
            }
        }
    }

    @Test
    fun traditionalChineseIncludesSettingsAndTheCompleteAgreement() {
        val simplifiedOnly = Regex("[应软设语库数读标签写页账户确认载传线请启关统选间录测归复盘]")
        for (region in listOf("TW", "HK", "MO")) {
            val values = strings("values-zh-r$region")
            assertEquals("跟隨系統", values["app_language_system"])
            assertTrue(values.getValue("user_agreement_content").contains("軟體"))
            for ((key, text) in values) {
                assertFalse("$region/$key", simplifiedOnly.containsMatchIn(text))
            }
        }
    }

    @Test
    fun packagedNoticesAndColorNamesCoverEveryLanguage() {
        val assets = File("src/main/assets")
        val dictionary = JSONObject(File(assets, "filaments_color_codes.json").readText()).getJSONArray("data")
        val config = JSONObject(File(assets, "AppConfig.json").readText())
        for (language in AppLanguage.entries.filter { it != AppLanguage.SYSTEM }) {
            val tag = if (language == AppLanguage.SIMPLIFIED_CHINESE) "zh" else language.tag
            for (i in 0 until dictionary.length()) {
                val names = dictionary.getJSONObject(i).getJSONObject("fila_color_name")
                assertTrue("$tag at row $i", names.getString(tag).isNotBlank())
            }
            for (key in listOf("message", "adMessage")) {
                val suffix = when (language) {
                    AppLanguage.SIMPLIFIED_CHINESE -> ""
                    else -> tag.replace("-", "").replaceFirstChar { it.uppercaseChar() }
                }
                assertEquals(config.getString(key + suffix), ConfigManager.localizedNotice(config, key, language) { null })
            }
        }
    }

    @Test
    fun downloadedContentKeepsPriorityAndOnlyMatchingTranslationsAreReused() {
        val packaged = JSONObject("""{"messageEn":"One","messageDe":"Eins"}""")
        val remote = JSONObject("""{"messageEn":"One"}""")
        fun display() = ConfigManager.localizedNotice(remote, "message", AppLanguage.GERMAN) { packaged }
        assertEquals("Eins", display())
        remote.put("messageEn", "Two")
        assertEquals("Two", display())
        remote.put("messageDe", "Zwei")
        assertEquals("Zwei", display())
        val key = "ABC" to "A0"
        val color = JSONObject("""{"zh":"红","en":"Red","de":"Rot","ja":"赤"}""")
        val active = JSONObject("""{"zh":"红","en":"Red","de":"Rot 1"}""")
        CatalogNames.fillMissingNames(mapOf(key to active), mapOf(key to color))
        assertEquals("Rot 1", active.getString("de"))
        assertEquals("赤", active.getString("ja"))
        active.remove("ja")
        active.put("en", "Dark Red")
        CatalogNames.fillMissingNames(mapOf(key to active), mapOf(key to color))
        assertFalse(active.has("ja"))
    }

    @Test
    fun captchaLocaleMatchesAppLanguageIncludingChineseScripts() {
        for ((tag, expected) in mapOf(
            "zh-CN" to "zho", "zh-Hant-HK" to "zho-hk", "zh-TW" to "zho-tw",
            "en-US" to "eng", "es" to "spa", "fr" to "fra", "de" to "deu",
            "ja" to "jpn", "ko" to "kor", "it" to "eng",
            "ru-RU" to "rus", "id-ID" to "ind", "ar-EG" to "ara",
            "pt-BR" to "pon", "pt-PT" to "por"
        )) assertEquals(expected, geetestLanguage(Locale.forLanguageTag(tag)))
    }

    @Test
    fun legacyBilingualDownloadResponsesResolveToResourceIds() {
        val message = "请先开启自动共享\nPlease enable Auto Share and scan at least three labels."
        assertEquals(R.string.tag_download_share_first, tagDownloadFailure(200, message, true))
        assertEquals(R.string.tag_download_share_first, tagDownloadFailure(403, message, false))
        assertEquals(R.string.tag_download_permission_denied, tagDownloadFailure(403, "No permission.", false))
        assertEquals(R.string.cloud_error_service, tagDownloadFailure(200, "下载功能未配置\nNot allowed", true))
        assertEquals(R.string.cloud_error_too_many, tagDownloadFailure(429, "", false))
        assertEquals(R.string.tag_download_no_tags, tagDownloadFailure(404, "", false))
        assertEquals(R.string.download_tag_package_failed, tagDownloadFailure(400, "bad response", false))
    }

    @Test
    fun uiHasNoInlineChineseText() {
        val root = File("src/main/java/com/m0h31h31/bamburfidreader/ui")
        val inlineText = Regex("""\"[^\"\n]*\p{IsHan}[^\"\n]*\"""")
        val violations = mutableListOf<String>()
        assertTrue(root.isDirectory)
        for (source in root.walkTopDown().filter { it.extension == "kt" }) {
            source.readLines().forEachIndexed { index, line ->
                val code = line.trimStart().substringBefore("//").substringBefore("logDebug(")
                if (!code.startsWith("*") && !code.startsWith("/*") && inlineText.containsMatchIn(code)) {
                    violations.add("${source.name}:${index + 1}")
                }
            }
        }
        assertTrue("Move inline text to resources: $violations", violations.isEmpty())
    }
}
