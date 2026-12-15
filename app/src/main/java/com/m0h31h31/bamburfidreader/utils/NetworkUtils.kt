package com.m0h31h31.bamburfidreader.utils

import com.m0h31h31.bamburfidreader.logging.logDebug
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import org.json.JSONObject

object NetworkUtils {
    private const val TIMEOUT_MS = 10000 // 10秒超时

    /**
     * 条件下载的结果：NotModified 表示远端内容自上次下载后未变化。
     */
    sealed class ConditionalFetchResult {
        class Success(
            val data: ByteArray,
            val etag: String?,
            val lastModified: String?
        ) : ConditionalFetchResult()

        object NotModified : ConditionalFetchResult()
    }

    /**
     * 带 ETag / Last-Modified 条件请求的文件下载。
     * 服务端返回 304 时不重复传输内容，节省流量。
     * 网络或 HTTP 错误返回 null。
     */
    suspend fun fetchFileConditional(
        urlString: String,
        etag: String? = null,
        lastModified: String? = null
    ): ConditionalFetchResult? {
        return withContext(Dispatchers.IO) {
            try {
                val connection = (URL(urlString).openConnection() as HttpURLConnection).apply {
                    connectTimeout = TIMEOUT_MS
                    readTimeout = TIMEOUT_MS
                    requestMethod = "GET"
                    if (!etag.isNullOrBlank()) setRequestProperty("If-None-Match", etag)
                    if (!lastModified.isNullOrBlank()) setRequestProperty("If-Modified-Since", lastModified)
                }
                try {
                    val code = connection.responseCode
                    when {
                        code == HttpURLConnection.HTTP_NOT_MODIFIED -> ConditionalFetchResult.NotModified
                        code in 200..299 -> ConditionalFetchResult.Success(
                            data = connection.inputStream.use { readInputStream(it) },
                            etag = connection.getHeaderField("ETag"),
                            lastModified = connection.getHeaderField("Last-Modified")
                        )
                        else -> {
                            com.m0h31h31.bamburfidreader.logging.logDebug("Failed to fetch $urlString → $code")
                            null
                        }
                    }
                } finally {
                    connection.disconnect()
                }
            } catch (e: Exception) {
                com.m0h31h31.bamburfidreader.logging.logDebug("Failed to fetch $urlString, error: ${e.message}")
                null
            }
        }
    }

    /**
     * 读取输入流内容
     */
    internal fun readInputStream(inputStream: InputStream, limit: Int = 8 * 1024 * 1024): ByteArray {
        val buffer = ByteArray(4096)
        val outputStream = ByteArrayOutputStream()
        var bytesRead: Int

        while (inputStream.read(buffer).also { bytesRead = it } != -1) {
            if (outputStream.size() + bytesRead > limit) throw IOException("Response too large")
            outputStream.write(buffer, 0, bytesRead)
        }

        return outputStream.toByteArray()
    }

    /**
     * 计算字节数组的SHA-256哈希值
     */
    fun calculateHash(data: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val hashBytes = digest.digest(data)
        return hashBytes.joinToString("") { "%02x".format(it) }
    }

    /**
     * 计算文件的SHA-256哈希值
     */
    fun calculateFileHash(filePath: String): String? {
        return try {
            val digest = MessageDigest.getInstance("SHA-256")
            java.io.File(filePath).inputStream().use { input ->
                val buffer = ByteArray(8192)
                while (true) {
                    val count = input.read(buffer)
                    if (count < 0) break
                    digest.update(buffer, 0, count)
                }
            }
            digest.digest().joinToString("") { "%02x".format(it) }
        } catch (e: Exception) {
            com.m0h31h31.bamburfidreader.logging.logDebug("Failed to calculate file hash: ${e.message}")
            null
        }
    }

    // Configuration can change at runtime. Include URL parsing and setup in the
    // failure boundary, and never log JSON bodies containing device IDs or raw tag data.
    private suspend fun <T> request(
        url: String,
        headers: Map<String, String>,
        payload: JSONObject? = null,
        download: Boolean = false,
        handle: suspend (HttpURLConnection, Int) -> T?
    ): T? = withContext(Dispatchers.IO) {
        try {
            val connection = URL(url).openConnection() as HttpURLConnection
            try {
                connection.connectTimeout = TIMEOUT_MS
                connection.readTimeout = if (download) 120_000 else TIMEOUT_MS
                connection.requestMethod = if (payload == null) "GET" else "POST"
                if (!download) connection.setRequestProperty("Accept", "application/json")
                headers.forEach { (key, value) -> if (value.isNotBlank()) connection.setRequestProperty(key, value) }
                if (payload != null) {
                    connection.doOutput = true
                    connection.setRequestProperty("Content-Type", "application/json")
                    connection.outputStream.use { it.write(payload.toString().toByteArray()) }
                }
                val code = connection.responseCode
                if (code !in 200..299) logDebug("HTTP ${connection.requestMethod} ${connection.url.host} → $code")
                handle(connection, code)
            } finally {
                connection.disconnect()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logDebug("HTTP request failed: ${e.javaClass.simpleName}")
            null
        }
    }

    private suspend fun <T> requestJson(
        url: String,
        headers: Map<String, String>,
        payload: JSONObject?,
        parse: (String) -> T
    ): T? = request(url, headers, payload) { connection, code ->
        if (code in 200..299) {
            parse(connection.inputStream.use { readInputStream(it) }.toString(Charsets.UTF_8))
        } else null
    }

    suspend fun getJson(
        urlString: String,
        headers: Map<String, String> = emptyMap()
    ): JSONObject? = requestJson(urlString, headers, null, ::JSONObject)

    /**
     * GET，返回 JSONObject。网络或解析失败返回 null。
     */
    suspend fun getJson(
        urlString: String,
        params: Map<String, String> = emptyMap(),
        headers: Map<String, String> = emptyMap()
    ): JSONObject? {
        val query = params.entries.joinToString("&") { "${it.key}=${java.net.URLEncoder.encode(it.value, "UTF-8")}" }
        val fullUrl = if (query.isBlank()) urlString else "$urlString?$query"
        return getJson(fullUrl, headers)
    }

    /**
     * POST JSON，带下载进度回调，流式写入目标文件。
     * 成功返回 (200-299, null)，业务错误返回 (4xx/5xx, errorBodyBytes)，网络异常返回 null。
     * onProgress(0..100) 在 IO 线程回调，调用方自行 post 到主线程。
     */
    suspend fun postJsonDownloadToFile(
        urlString: String,
        payload: JSONObject,
        destFile: java.io.File,
        headers: Map<String, String> = emptyMap(),
        onProgress: ((Int) -> Unit)? = null
    ): Pair<Int, ByteArray?>? = request(urlString, headers, payload, download = true) { connection, code ->
        if (code !in 200..299) {
            return@request code to connection.errorStream?.use { readInputStream(it, 64 * 1024) }
        }
        val total = connection.contentLengthLong
        var downloaded = 0L
        var lastProgress = 0
        val buffer = ByteArray(64 * 1024)
        destFile.outputStream().use { out ->
            connection.inputStream.use { input ->
                while (true) {
                    currentCoroutineContext().ensureActive()
                    val read = input.read(buffer)
                    if (read < 0) break
                    out.write(buffer, 0, read)
                    downloaded += read
                    val progress = if (total > 0) (downloaded * 100 / total).toInt().coerceIn(1, 99) else 1
                    if (progress != lastProgress) {
                        onProgress?.invoke(progress)
                        lastProgress = progress
                    }
                }
            }
        }
        if (downloaded == 0L || (total >= 0 && downloaded != total)) throw IOException("Incomplete download")
        onProgress?.invoke(100)
        logDebug("NetworkUtils POST(download) → $code size=${downloaded}B")
        code to null
    }

    suspend fun postJsonGetResponseArray(
        urlString: String,
        payload: JSONObject,
        headers: Map<String, String> = emptyMap()
    ): org.json.JSONArray? = requestJson(urlString, headers, payload) { org.json.JSONArray(it) }

    suspend fun postJsonGetResponse(
        urlString: String,
        payload: JSONObject,
        headers: Map<String, String> = emptyMap()
    ): JSONObject? = requestJson(urlString, headers, payload, ::JSONObject)

    suspend fun postJson(
        urlString: String,
        payload: JSONObject,
        headers: Map<String, String> = emptyMap()
    ): Boolean = request(urlString, headers, payload) { _, code -> code in 200..299 } ?: false
}
