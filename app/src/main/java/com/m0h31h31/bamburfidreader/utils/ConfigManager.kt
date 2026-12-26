package com.m0h31h31.bamburfidreader.utils

import android.content.Context
import com.m0h31h31.bamburfidreader.AppLanguage
import com.m0h31h31.bamburfidreader.data.CatalogNames
import com.m0h31h31.bamburfidreader.R
import com.m0h31h31.bamburfidreader.data.FilamentDbHelper
import com.m0h31h31.bamburfidreader.data.syncCrealityMaterialDatabase
import com.m0h31h31.bamburfidreader.data.syncFilamentDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONException
import org.json.JSONObject
import org.json.JSONTokener
import java.io.File
import java.io.IOException
import java.util.Locale

object ConfigManager {
    data class AppLinkConfig(
        val type: String,
        val value: String
    ) {
        val isUsable: Boolean get() = value.isNotBlank()
    }

    private const val DEFAULT_BOOST_LINK =
        "bambulab://bbl/design/model/detail?design_id=2020787&instance_id=2253290&appSharePlatform=copy"
    private const val DEFAULT_USER_COUNT_ENDPOINT = "https://brr.jacki.cn/events"
    private const val DEFAULT_TAG_SHARE_ENDPOINT = "https://brr.jacki.cn/api/tags"
    private const val DEFAULT_TAG_DOWNLOAD_ENDPOINT = "https://brr.jacki.cn/api/public/tags/download/v2"
    private const val DEFAULT_TAG_CAN_DOWNLOAD_ENDPOINT = "https://brr.jacki.cn/api/public/tags/can-download"
    private const val DEFAULT_ANOMALY_REPORT_ENDPOINT = "https://brr.jacki.cn/api/anomaly"
    private const val DEFAULT_ANOMALY_UIDS_ENDPOINT = "https://brr.jacki.cn/api/anomaly/uids"
    private const val DEFAULT_NICKNAME_ENDPOINT = "https://brr.jacki.cn/api/nickname"
    private const val DEFAULT_UPDATE_ENDPOINT = "https://brr.jacki.cn/api/update/latest"
    private const val DEFAULT_UID_COPY_ENDPOINT = "https://brr.jacki.cn/api/uid-copy"
    private const val DEFAULT_UID_COPY_COUNT_ENDPOINT = "https://brr.jacki.cn/api/uid-copy"

    // 文件路径
    private const val FILAMENTS_COLOR_CODES_FILE = "filaments_color_codes.json"
    private const val APP_CONFIG_FILE = "AppConfig.json"
    private const val FILAMENTS_TYPE_MAPPING_FILE = "filaments_type_mapping.json"
    
    // 网络地址
    private const val FILAMENTS_COLOR_CODES_PRIMARY = "https://gitee.com/JackMoHeiHei/BambuRfidReader/raw/master/app/src/main/assets/filaments_color_codes.json"
    private const val FILAMENTS_COLOR_CODES_BACKUP = "https://raw.githubusercontent.com/m0h31h31/BambuRfidReader/refs/heads/master/app/src/main/assets/filaments_color_codes.json"
    
    private const val APP_CONFIG_PRIMARY = "https://gitee.com/JackMoHeiHei/BambuRfidReader/raw/master/app/src/main/assets/AppConfig.json"
    private const val APP_CONFIG_BACKUP = "https://raw.githubusercontent.com/m0h31h31/BambuRfidReader/refs/heads/master/app/src/main/assets/AppConfig.json"
    
    private const val FILAMENTS_TYPE_MAPPING_PRIMARY = "https://gitee.com/JackMoHeiHei/BambuRfidReader/raw/master/app/src/main/assets/filaments_type_mapping.json"
    private const val FILAMENTS_TYPE_MAPPING_BACKUP = "https://raw.githubusercontent.com/m0h31h31/BambuRfidReader/refs/heads/master/app/src/main/assets/filaments_type_mapping.json"

    private const val CREALITY_MATERIAL_FILE = "creality_material_list.json"
    private const val CREALITY_MATERIAL_PRIMARY = "https://gitee.com/JackMoHeiHei/BambuRfidReader/raw/master/app/src/main/assets/creality_material_list.json"
    private const val CREALITY_MATERIAL_BACKUP = "https://raw.githubusercontent.com/m0h31h31/BambuRfidReader/refs/heads/master/app/src/main/assets/creality_material_list.json"

    // 远端配置的 ETag / Last-Modified 缓存，用于条件请求避免重复下载未变化的文件
    private const val HTTP_CACHE_PREFS = "config_http_cache"

    private class RemoteConfigContent(
        val url: String,
        val data: ByteArray,
        val etag: String?,
        val lastModified: String?
    )

    private sealed class RemoteConfigFetch {
        object NotModified : RemoteConfigFetch()
        class Changed(val content: RemoteConfigContent) : RemoteConfigFetch()
    }

    /**
     * 远端配置必须能解析成 JSON 对象。内容损坏时不落盘，
     * 避免一次错误的远端提交覆盖掉本地可用配置。
     */
    private fun isValidJsonConfig(url: String, data: ByteArray): Boolean {
        return try {
            val root = JSONObject(data.toString(Charsets.UTF_8))
            when (url.substringAfterLast('/').substringAfterLast(File.separatorChar)) {
                FILAMENTS_COLOR_CODES_FILE -> {
                    val items = root.getJSONArray("data")
                    (0 until items.length()).any {
                        val entry = items.optJSONObject(it)
                        !entry?.optString("fila_id").isNullOrBlank() && entry.optString("color_code").isNotBlank()
                    }
                }
                FILAMENTS_TYPE_MAPPING_FILE -> root.keys().asSequence().any { key ->
                    val group = root.optJSONArray(key) ?: return@any false
                    (0 until group.length()).any { group.optString(it).isNotBlank() }
                }
                CREALITY_MATERIAL_FILE -> {
                    val items = root.getJSONArray("materials")
                    items.length() > 0 && (0 until items.length()).all {
                        !items.optJSONObject(it)?.optString("id").isNullOrBlank()
                    }
                }
                else -> root.length() > 0
            }
        } catch (e: Exception) {
            com.m0h31h31.bamburfidreader.logging.logDebug(
                "Remote config from $url is not valid JSON, ignored: ${e.message}"
            )
            false
        }
    }

    /**
     * 依次尝试主/备地址，带条件请求头。远端未变化时返回 NotModified，
     * 全部地址失败（或内容不是合法 JSON）时返回 null。
     */
    private suspend fun fetchConfigIfChanged(
        context: Context,
        primaryUrl: String,
        backupUrl: String
    ): RemoteConfigFetch? {
        val prefs = context.getSharedPreferences(HTTP_CACHE_PREFS, Context.MODE_PRIVATE)
        for (url in listOf(primaryUrl, backupUrl)) {
            val result = NetworkUtils.fetchFileConditional(
                url,
                etag = prefs.getString("etag:$url", null),
                lastModified = prefs.getString("lastmod:$url", null)
            ) ?: continue
            when (result) {
                is NetworkUtils.ConditionalFetchResult.NotModified -> return RemoteConfigFetch.NotModified
                is NetworkUtils.ConditionalFetchResult.Success -> {
                    // 内容损坏时继续尝试备用地址，而不是把坏文件写进本地
                    if (!isValidJsonConfig(url, result.data)) continue
                    return RemoteConfigFetch.Changed(
                        RemoteConfigContent(url, result.data, result.etag, result.lastModified)
                    )
                }
            }
        }
        return null
    }

    /**
     * 记录已应用内容对应的校验头。只有在内容真正落盘后才调用，
     * 保证未应用的更新在下次启动时仍会重新提示。
     */
    private fun persistConfigValidators(context: Context, content: RemoteConfigContent) {
        if (content.etag.isNullOrBlank() && content.lastModified.isNullOrBlank()) return
        context.getSharedPreferences(HTTP_CACHE_PREFS, Context.MODE_PRIVATE).edit()
            .putString("etag:${content.url}", content.etag)
            .putString("lastmod:${content.url}", content.lastModified)
            .apply()
    }

    /**
     * 检查并更新配置文件
     */
    suspend fun checkAndUpdateConfig(context: Context, onUpdateAvailable: (String, () -> Unit) -> Unit) {
        withContext(Dispatchers.IO) {
            // 检查AppConfig
            checkAppConfig(context)
            
            // 检查颜色配置文件
            checkFilamentsColorCodes(context, onUpdateAvailable)
            
            // 检查耗材类型映射文件
            checkFilamentsTypeMapping(context, onUpdateAvailable)

            // 检查创想三维耗材列表
            checkCrealityMaterialList(context, onUpdateAvailable)
        }
    }
    
    /**
     * 检查并更新本地 AppConfig（仅同步远程配置，版本检查由后端 /api/update/latest 负责）
     */
    private suspend fun checkAppConfig(context: Context) {
        try {
            when (val fetch = fetchConfigIfChanged(context, APP_CONFIG_PRIMARY, APP_CONFIG_BACKUP)) {
                null -> com.m0h31h31.bamburfidreader.logging.logDebug("Failed to fetch AppConfig")
                is RemoteConfigFetch.NotModified -> Unit
                is RemoteConfigFetch.Changed -> {
                    if (saveFile(context, APP_CONFIG_FILE, fetch.content.data)) {
                        persistConfigValidators(context, fetch.content)
                    }
                }
            }
        } catch (e: Exception) {
            com.m0h31h31.bamburfidreader.logging.logDebug("Error checking AppConfig: ${e.message}")
        }
    }
    
    /**
     * 检查颜色配置文件
     */
    private suspend fun checkFilamentsColorCodes(context: Context, onUpdateAvailable: (String, () -> Unit) -> Unit) {
        try {
            val fetch = fetchConfigIfChanged(context, FILAMENTS_COLOR_CODES_PRIMARY, FILAMENTS_COLOR_CODES_BACKUP)
            if (fetch == null) {
                com.m0h31h31.bamburfidreader.logging.logDebug("Failed to fetch filaments_color_codes.json")
                return
            }
            if (fetch !is RemoteConfigFetch.Changed) return
            val content = fetch.content
            val remoteHash = NetworkUtils.calculateHash(content.data)
            val localHash = getLocalFileHash(context, FILAMENTS_COLOR_CODES_FILE)

            if (remoteHash != localHash) {
                withContext(Dispatchers.Main) {
                    onUpdateAvailable(context.getString(R.string.config_update_filaments_color)) {
                        applyCatalog(context, FILAMENTS_COLOR_CODES_FILE, content)
                    }
                }
            } else {
                // 本地已是最新内容，记录校验头，后续启动可走 304
                persistConfigValidators(context, content)
            }
        } catch (e: Exception) {
            com.m0h31h31.bamburfidreader.logging.logDebug("Error checking filaments_color_codes.json: ${e.message}")
        }
    }
    
    /**
     * 获取本地文件的哈希值
     */
    private fun getLocalFileHash(context: Context, fileName: String): String? {
        val file = File(context.getExternalFilesDir(null) ?: context.filesDir, fileName)
        if (file.exists()) return NetworkUtils.calculateFileHash(file.path)
        return bundledConfig(context, fileName)?.let { NetworkUtils.calculateHash(it.toByteArray()) }
    }

    private fun saveFile(context: Context, fileName: String, content: ByteArray): Boolean {
        val dir = context.getExternalFilesDir(null) ?: context.filesDir
        return try {
            val tmp = File.createTempFile("config_", ".tmp", dir)
            try {
                tmp.writeBytes(content)
                if (!tmp.renameTo(File(dir, fileName))) throw IOException("Cannot publish $fileName")
                true
            } finally {
                tmp.delete()
            }
        } catch (e: Exception) {
            com.m0h31h31.bamburfidreader.logging.logDebug("Error saving $fileName: ${e.message}")
            false
        }
    }

    // Apply one confirmed change at a time. A failed sync must remain eligible for retry.
    private val catalogLock = Any()
    private fun applyCatalog(context: Context, fileName: String, content: RemoteConfigContent) {
        synchronized(catalogLock) {
            val file = File(context.getExternalFilesDir(null) ?: context.filesDir, fileName)
            val previous = if (file.isFile) file.readBytes() else null
            check(saveFile(context, fileName, content.data))
            try {
                FilamentDbHelper(context.applicationContext).use { helper ->
                    if (fileName == CREALITY_MATERIAL_FILE) syncCrealityMaterialDatabase(context, helper)
                    else syncFilamentDatabase(context, helper)
                }
            } catch (e: Exception) {
                if (previous == null) file.delete() else saveFile(context, fileName, previous)
                throw e
            }
            persistConfigValidators(context, content)
        }
    }

    /**
     * 获取本地配置文件内容
     */
    fun getLocalConfig(context: Context, fileName: String): String? {
        val externalDir = context.getExternalFilesDir(null) ?: context.filesDir
        val file = File(externalDir, fileName)
        if (file.exists()) {
            val text = try {
                file.readText()
            } catch (e: Exception) {
                com.m0h31h31.bamburfidreader.logging.logDebug("Error reading local config: $fileName, error: ${e.message}")
                null
            }
            // 已下载的文件内容损坏时回退到内置资源，避免公告/图标等配置整体失效
            if (text != null && isValidJsonConfig(file.absolutePath, text.toByteArray(Charsets.UTF_8))) {
                return text
            }
        }
        return bundledConfig(context, fileName)
    }

    internal fun bundledConfig(context: Context, fileName: String): String? {
        return try {
            context.assets.open(fileName).bufferedReader().use { it.readText() }
        } catch (e: Exception) {
            com.m0h31h31.bamburfidreader.logging.logDebug("Error reading asset config: $fileName, error: ${e.message}")
            null
        }
    }
    
    /**
     * 检查耗材类型映射文件
     */
    private suspend fun checkFilamentsTypeMapping(context: Context, onUpdateAvailable: (String, () -> Unit) -> Unit) {
        try {
            val fetch = fetchConfigIfChanged(context, FILAMENTS_TYPE_MAPPING_PRIMARY, FILAMENTS_TYPE_MAPPING_BACKUP)
            if (fetch == null) {
                com.m0h31h31.bamburfidreader.logging.logDebug("Failed to fetch filaments_type_mapping.json")
                return
            }
            if (fetch !is RemoteConfigFetch.Changed) return
            val content = fetch.content
            val remoteHash = NetworkUtils.calculateHash(content.data)
            val localHash = getLocalFileHash(context, FILAMENTS_TYPE_MAPPING_FILE)

            if (remoteHash != localHash) {
                withContext(Dispatchers.Main) {
                    onUpdateAvailable(context.getString(R.string.config_update_type_mapping)) {
                        applyCatalog(context, FILAMENTS_TYPE_MAPPING_FILE, content)
                    }
                }
            } else {
                persistConfigValidators(context, content)
            }
        } catch (e: Exception) {
            com.m0h31h31.bamburfidreader.logging.logDebug("Error checking filaments_type_mapping.json: ${e.message}")
        }
    }

    private fun isEnglishMode(context: Context): Boolean =
        context.resources.configuration.locales[0].language.lowercase(Locale.US) != "zh"

    fun getAppConfigMessage(context: Context): String = configText(context, "message")

    fun getAppConfigAdMessage(context: Context): String = configText(context, "adMessage")

    private fun configText(context: Context, key: String): String {
        val raw = getLocalConfig(context, APP_CONFIG_FILE) ?: return ""
        val json = runCatching { JSONObject(raw) }.getOrNull() ?: return ""
        val language = AppLanguage.forLocale(context.resources.configuration.locales[0]) ?: AppLanguage.ENGLISH
        return localizedNotice(json, key, language, { traditionalNotice(context, it) }) {
            bundledConfig(context, APP_CONFIG_FILE)?.let { JSONObject(it) }
        }
    }

    // Legacy notices can have only a Simplified Chinese source. Keep editorial translations
    // intact, and apply Taiwanese terms only to the automatically converted fallback.
    internal fun traditionalNotice(context: Context, text: String): String {
        val converted = CatalogNames.traditional(text)
        return context.resources.getStringArray(R.array.traditional_notice_terms).fold(converted) { value, pair ->
            value.replace(pair.substringBefore('|'), pair.substringAfter('|'))
        }
    }

    // A downloaded config can predate the translations shipped with the APK. Only reuse a
    // bundled translation if its source still matches. A newer announcement takes priority.
    internal fun localizedNotice(
        json: JSONObject, key: String, language: AppLanguage,
        traditionalFallback: (String) -> String = CatalogNames::traditional,
        bundled: () -> JSONObject?
    ): String {
        val chinese = json.optString(key)
        val english = json.optString(key + "En")
        val traditional = language == AppLanguage.TRADITIONAL_CHINESE
        if (language == AppLanguage.SIMPLIFIED_CHINESE) return chinese.ifBlank { english }
        if (language == AppLanguage.ENGLISH || language == AppLanguage.SYSTEM) return english.ifBlank { chinese }
        // Keep regional notices distinct (messageZhTW, messagePtBR, messagePtPT).
        val field = key + language.tag.replace("-", "").replaceFirstChar { it.uppercaseChar() }
        json.optString(field).takeIf { it.isNotBlank() }?.let { return it }
        val source = if (traditional) key else key + "En"
        val current = json.optString(source)
        if (current.isNotBlank()) {
            val local = bundled()
            if (local?.optString(source) == current) {
                local.optString(field).takeIf { it.isNotBlank() }?.let { return it }
            }
        }
        return if (traditional) traditionalFallback(chinese).ifBlank { english }
        else english.ifBlank { chinese }
    }

    fun getAppConfigBoostLink(context: Context): AppLinkConfig {
        val configContent = getLocalConfig(context, APP_CONFIG_FILE)
        val defaultValue = AppLinkConfig(type = "scheme", value = DEFAULT_BOOST_LINK)
        if (configContent != null) {
            try {
                val json = JSONObject(configContent)
                val key = if (isEnglishMode(context)) "boostLinkEn" else "boostLink"
                return (parseLinkConfig(json, key, null)
                    ?: parseLinkConfig(json, "boostLink", defaultValue))
                    ?: defaultValue
            } catch (e: Exception) {
                com.m0h31h31.bamburfidreader.logging.logDebug("Error parsing AppConfig boostLink: ${e.message}")
            }
        }
        return defaultValue
    }

    fun getAppConfigLogoLinks(context: Context): Map<String, AppLinkConfig> {
        val configContent = getLocalConfig(context, APP_CONFIG_FILE) ?: return emptyMap()
        return try {
            val json = JSONObject(configContent)
            val logoLinks = json.optJSONObject("logoLinks") ?: return emptyMap()
            val englishMode = isEnglishMode(context)
            buildMap {
                val keys = logoLinks.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    // Skip the *En variant keys — they are resolved below
                    if (key.endsWith("En")) continue
                    val link = parseLinkConfig(logoLinks, key, null) ?: continue
                    if (englishMode) {
                        // Prefer the *En variant when available
                        val enLink = parseLinkConfig(logoLinks, "${key}En", null)
                        put(key.lowercase(), enLink ?: link)
                    } else {
                        put(key.lowercase(), link)
                    }
                }
            }
        } catch (e: Exception) {
            com.m0h31h31.bamburfidreader.logging.logDebug("Error parsing AppConfig logoLinks: ${e.message}")
            emptyMap()
        }
    }

    fun getTagShareEndpoint(context: Context): AppLinkConfig {
        val defaultValue = AppLinkConfig(type = "url", value = DEFAULT_TAG_SHARE_ENDPOINT)
        val configContent = getLocalConfig(context, APP_CONFIG_FILE) ?: return defaultValue
        return (try {
            val json = JSONObject(configContent)
            parseLinkConfig(json, "tagShareEndpoint", null)?.takeIf {
                it.type.equals("url", ignoreCase = true) && it.value.isNotBlank()
            }
        } catch (e: Exception) {
            com.m0h31h31.bamburfidreader.logging.logDebug("Error parsing AppConfig tagShareEndpoint: ${e.message}")
            null
        }) ?: defaultValue
    }

    fun getTagCanDownloadEndpoint(context: Context): String {
        val configContent = getLocalConfig(context, APP_CONFIG_FILE)
        return try {
            configContent?.let {
                val json = JSONObject(it)
                parseLinkConfig(json, "tagCanDownloadEndpoint", null)
                    ?.takeIf { cfg -> cfg.type.equals("url", ignoreCase = true) && cfg.value.isNotBlank() }
                    ?.value
            }
        } catch (e: Exception) { null } ?: DEFAULT_TAG_CAN_DOWNLOAD_ENDPOINT
    }

    fun getTagDownloadEndpoint(context: Context): String {
        val configContent = getLocalConfig(context, APP_CONFIG_FILE)
        return try {
            configContent?.let {
                val json = JSONObject(it)
                parseLinkConfig(json, "tagDownloadEndpoint", null)
                    ?.takeIf { cfg -> cfg.type.equals("url", ignoreCase = true) && cfg.value.isNotBlank() }
                    ?.value
            }
        } catch (e: Exception) {
            null
        } ?: DEFAULT_TAG_DOWNLOAD_ENDPOINT
    }

    fun getAppConfigUserCountEndpoint(context: Context): AppLinkConfig {
        val defaultValue = AppLinkConfig(type = "url", value = DEFAULT_USER_COUNT_ENDPOINT)
        val configContent = getLocalConfig(context, APP_CONFIG_FILE) ?: return defaultValue
        return (try {
            val json = JSONObject(configContent)
            parseLinkConfig(json, "userCountEndpoint", null)?.takeIf {
                it.type.equals("url", ignoreCase = true) && it.value.isNotBlank()
            }
        } catch (e: Exception) {
            com.m0h31h31.bamburfidreader.logging.logDebug("Error parsing AppConfig userCountEndpoint: ${e.message}")
            null
        }) ?: defaultValue
    }

    // 诊断提交须由已下载的 AppConfig 显式开启，缺失或损坏时不回退到内置配置。
    internal fun getNfcDiagnosticsEndpoint(context: Context): String = try {
        val file = File(context.getExternalFilesDir(null) ?: context.filesDir, APP_CONFIG_FILE)
        if (file.isFile) parseNfcDiagnosticsEndpoint(file.readText()) else ""
    } catch (_: Exception) {
        ""
    }

    internal fun parseNfcDiagnosticsEndpoint(content: String): String = try {
        val json = JSONTokener(content)
        parseLinkConfig(JSONObject(json), "nfcDiagnosticsEndpoint", null)
            ?.takeIf { it.type.equals("url", ignoreCase = true) && json.nextClean() == '\u0000' }
            ?.value.orEmpty()
    } catch (_: JSONException) {
        ""
    }

    fun getAnomalyReportEndpoint(context: Context): AppLinkConfig {
        val defaultValue = AppLinkConfig(type = "url", value = DEFAULT_ANOMALY_REPORT_ENDPOINT)
        val configContent = getLocalConfig(context, APP_CONFIG_FILE) ?: return defaultValue
        return (try {
            val json = JSONObject(configContent)
            parseLinkConfig(json, "anomalyReportEndpoint", null)?.takeIf {
                it.type.equals("url", ignoreCase = true) && it.value.isNotBlank()
            }
        } catch (e: Exception) {
            null
        }) ?: defaultValue
    }

    fun getAnomalyUidsEndpoint(context: Context): AppLinkConfig {
        val defaultValue = AppLinkConfig(type = "url", value = DEFAULT_ANOMALY_UIDS_ENDPOINT)
        val configContent = getLocalConfig(context, APP_CONFIG_FILE) ?: return defaultValue
        return (try {
            val json = JSONObject(configContent)
            parseLinkConfig(json, "anomalyUidsEndpoint", null)?.takeIf {
                it.type.equals("url", ignoreCase = true) && it.value.isNotBlank()
            }
        } catch (e: Exception) {
            null
        }) ?: defaultValue
    }

    fun getNicknameEndpoint(context: Context): AppLinkConfig {
        val defaultValue = AppLinkConfig(type = "url", value = DEFAULT_NICKNAME_ENDPOINT)
        val configContent = getLocalConfig(context, APP_CONFIG_FILE) ?: return defaultValue
        return (try {
            val json = JSONObject(configContent)
            parseLinkConfig(json, "nicknameEndpoint", null)?.takeIf {
                it.type.equals("url", ignoreCase = true) && it.value.isNotBlank()
            }
        } catch (e: Exception) {
            null
        }) ?: defaultValue
    }

    /**
     * 检查创想三维耗材列表
     */
    private suspend fun checkCrealityMaterialList(context: Context, onUpdateAvailable: (String, () -> Unit) -> Unit) {
        try {
            val fetch = fetchConfigIfChanged(context, CREALITY_MATERIAL_PRIMARY, CREALITY_MATERIAL_BACKUP)
            if (fetch !is RemoteConfigFetch.Changed) return
            val content = fetch.content
            val remoteHash = NetworkUtils.calculateHash(content.data)
            val localHash = getLocalFileHash(context, CREALITY_MATERIAL_FILE)
            if (remoteHash != localHash) {
                withContext(Dispatchers.Main) {
                    onUpdateAvailable(context.getString(R.string.config_update_creality)) {
                        applyCatalog(context, CREALITY_MATERIAL_FILE, content)
                    }
                }
            } else {
                persistConfigValidators(context, content)
            }
        } catch (e: Exception) {
            com.m0h31h31.bamburfidreader.logging.logDebug("Error checking creality_material_list.json: ${e.message}")
        }
    }

    fun getUidCopyEndpoint(context: Context): AppLinkConfig {
        val defaultValue = AppLinkConfig(type = "url", value = DEFAULT_UID_COPY_ENDPOINT)
        val configContent = getLocalConfig(context, APP_CONFIG_FILE) ?: return defaultValue
        return (try {
            val json = JSONObject(configContent)
            parseLinkConfig(json, "uidCopyEndpoint", null)?.takeIf {
                it.type.equals("url", ignoreCase = true) && it.value.isNotBlank()
            }
        } catch (e: Exception) {
            null
        }) ?: defaultValue
    }

    fun getUpdateEndpoint(context: Context): AppLinkConfig {
        val defaultValue = AppLinkConfig(type = "url", value = DEFAULT_UPDATE_ENDPOINT)
        val configContent = getLocalConfig(context, APP_CONFIG_FILE) ?: return defaultValue
        return (try {
            val json = JSONObject(configContent)
            parseLinkConfig(json, "updateEndpoint", null)?.takeIf {
                it.type.equals("url", ignoreCase = true) && it.value.isNotBlank()
            }
        } catch (e: Exception) {
            null
        }) ?: defaultValue
    }

    private fun parseLinkConfig(
        json: JSONObject,
        key: String,
        defaultValue: AppLinkConfig?
    ): AppLinkConfig? {
        val rawValue = json.opt(key) ?: return defaultValue
        return when (rawValue) {
            is JSONObject -> {
                val type = rawValue.optString("type", defaultValue?.type ?: "url")
                val value = rawValue.optString("value", defaultValue?.value.orEmpty())
                AppLinkConfig(type = type, value = value)
            }

            is String -> {
                if (rawValue.isBlank()) {
                    defaultValue
                } else {
                    val inferredType = if ("://" in rawValue && !rawValue.startsWith("http", ignoreCase = true)) {
                        "scheme"
                    } else {
                        "url"
                    }
                    AppLinkConfig(type = inferredType, value = rawValue)
                }
            }

            else -> defaultValue
        }
    }
}
