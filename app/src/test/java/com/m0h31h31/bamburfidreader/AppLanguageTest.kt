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
        assertEquals(Locale.ENGLISH, resolve("it-IT", "pl-PL"))
        assertEquals("es-MX", resolve("it", "es-MX", "en").toLanguageTag())
        assertEquals("fr-CA", resolve("fr-CA", "de-DE").toLanguageTag())
        assertEquals(AppLanguage.KOREAN, AppLanguage.forLocale(resolve("ko-KR")))
        assertEquals(AppLanguage.JAPANESE, AppLanguage.forLocale(resolve("ja-JP")))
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
        assertEquals(supported.toSet(), elements("xml/locales_config.xml", "locale")
            .map { it.getAttribute("android:name") }.toSet())
        val english = strings("values-en")
        assertEquals(english, strings("values"))
        val format = Regex("""%(?:[0-9]+\$)?[0-9.]*[sdf%]""")
        fun args(text: String) = format.findAll(text).map { it.value }.sorted().toList()
        val han = Regex("""\p{IsHan}""")
        for ((key, text) in english) assertFalse("Unexpected Chinese in $key", han.containsMatchIn(text))
        val nonCjk = setOf("values-de", "values-fr", "values-es", "values-ko")
        val directories = supported.map { "values-" + it.replace("-", "-r") } +
            listOf("values-zh", "values-zh-rSG", "values-zh-rHK", "values-zh-rMO")
        for (directory in directories) {
            val localized = strings(directory)
            assertEquals(directory, english.keys, localized.keys)
            for ((key, value) in localized) {
                assertTrue("$directory/$key", value.isNotBlank())
                if (directory in nonCjk) assertFalse("$directory/$key", han.containsMatchIn(value))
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
                    AppLanguage.TRADITIONAL_CHINESE -> "ZhTW"
                    else -> tag.replaceFirstChar { it.uppercaseChar() }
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
            "ja" to "jpn", "ko" to "kor", "it" to "eng"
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
