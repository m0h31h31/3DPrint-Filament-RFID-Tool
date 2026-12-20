package com.m0h31h31.bamburfidreader.data

import android.content.Context
import android.icu.text.Transliterator
import android.os.Build
import com.m0h31h31.bamburfidreader.AppLanguage
import com.m0h31h31.bamburfidreader.utils.ConfigManager
import org.json.JSONObject
import java.util.Locale

/** Read-only display translations. Changing language never rematches tags or rewrites inventory. */
internal object CatalogNames {
    private const val FILE = "filaments_color_codes.json"
    @Volatile private var names: Map<Pair<String, String>, JSONObject>? = null

    @Synchronized
    fun loadIfNeeded(context: Context) {
        if (names == null) {
            ConfigManager.getLocalConfig(context, FILE)?.let { update(it, context) }
        }
    }

    @Synchronized
    fun update(json: String, context: Context? = null) {
        val current = parse(json) ?: return
        val needsFallback = current.values.any { entry -> displayTags.any { entry.optString(it).isBlank() } }
        val base = if (needsFallback && context != null) {
            ConfigManager.bundledConfig(context, FILE)?.let(::parse)
        } else null
        if (base != null) fillMissingNames(current, base)
        names = current
    }

    // zh and en identify the source color. Only copy translations of that same color.
    private val displayTags = AppLanguage.entries
        .filterNot { it == AppLanguage.SYSTEM || it == AppLanguage.SIMPLIFIED_CHINESE || it == AppLanguage.ENGLISH }
        .map { it.tag }

    // An older external dictionary may lack translations. Never substitute a different color
    // or override a non-empty translation supplied by the user's current dictionary.
    internal fun fillMissingNames(
        current: Map<Pair<String, String>, JSONObject>, base: Map<Pair<String, String>, JSONObject>
    ) {
        for ((key, entry) in current) {
            val local = base[key] ?: continue
            if (entry.optString("zh") != local.optString("zh") || entry.optString("en") != local.optString("en")) continue
            for (tag in displayTags) {
                if (entry.optString(tag).isBlank() && local.optString(tag).isNotBlank()) {
                    entry.put(tag, local.optString(tag))
                }
            }
        }
    }

    private fun parse(json: String): Map<Pair<String, String>, JSONObject>? {
        val data = runCatching { JSONObject(json).optJSONArray("data") }.getOrNull() ?: return null
        return buildMap {
            for (i in 0 until data.length()) {
                val entry = data.optJSONObject(i) ?: continue
                val id = entry.optString("fila_id").trim().uppercase(Locale.ROOT)
                val code = normalizeBambuColorCode(entry.optString("color_code"))
                if (id.isBlank() || code.isBlank()) continue
                val translations = entry.optJSONObject("fila_color_name") ?: continue
                putIfAbsent(id to code, translations)
            }
        }
    }

    fun color(
        materialId: String, colorCode: String, chinese: String, english: String,
        locale: Locale = Locale.getDefault()
    ): String {
        val key = materialId.trim().uppercase(Locale.ROOT) to normalizeBambuColorCode(colorCode)
        val translations = names?.get(key)
        fun name(tag: String) = translations?.optString(tag).orEmpty().trim()
        val en = english.ifBlank { name("en") }
        // Older rows may have cached English in both columns.
        val zh = if (chinese.isBlank() || chinese == en) name("zh").ifBlank { chinese } else chinese
        return when (val language = AppLanguage.forLocale(locale)) {
            AppLanguage.SIMPLIFIED_CHINESE -> zh.ifBlank { en }
            AppLanguage.TRADITIONAL_CHINESE -> name("zh-TW").ifBlank { traditional(zh) }.ifBlank { en }
            AppLanguage.ENGLISH, null -> en.ifBlank { zh }
            // Use the exact catalog key for pt-BR/pt-PT and Android language aliases.
            // Older downloaded dictionaries may only have a shared "pt" entry.
            else -> name(language.tag).ifBlank { name(locale.language) }.ifBlank { en }.ifBlank { zh }
        }
    }

    // Only for dynamic catalog/announcement data. UI strings use the curated resources.
    private val converter by lazy {
        if (Build.VERSION.SDK_INT >= 29) {
            runCatching { Transliterator.getInstance("Hans-Hant") }.getOrNull()
        } else null
    }

    fun traditional(text: String): String {
        if (text.isBlank()) return text
        if (Build.VERSION.SDK_INT >= 29) {
            converter?.let { return synchronized(it) { it.transliterate(text) } }
        }
        return buildString(text.length) {
            for (char in text) append(legacyCharacters[char] ?: char)
        }
    }

    // Android 9 lacks the public ICU transliterator. Cover the bundled Chinese data.
    private val legacyCharacters by lazy {
        val pairs = "万萬与與丛叢丝絲个個为為买買于於云雲从從传傳体體余餘兰蘭关關内內册冊写寫况況冻凍净淨击擊则則动動区區单單双雙" +
            "发發变變号號后後启啟员員咸鹹图圖圣聖块塊备備复復对對将將带帶并並广廣应應开開当當户戶择擇换換据據数數无無时時昵暱" +
            "权權来來极極枪槍柠檸标標桦樺榄欖槟檳樱櫻浅淺渐漸满滿灵靈点點烟煙烬燼砖磚确確离離积積称稱签籤红紅纯純线線绀紺经經" +
            "给給绝絕绸綢绿綠网網罗羅联聯肤膚苍蒼苹蘋荐薦荧熒获獲蓝藍认認议議设設证證诞誕说說请請读讀购購费費赠贈转轉软軟载載" +
            "较較边邊过過还還这這进進连連选選里裡钛鈦钴鈷铁鐵铜銅银銀铺鋪长長页頁马馬鱼魚鸢鳶黄黃龙龍卖賣错錯误誤层層旧舊档檔务務机機实實验驗简簡维維触觸扫掃"
        pairs.chunked(2).associate { it[0] to it[1] }
    }
}
