package com.m0h31h31.bamburfidreader.nfc

import android.content.Context
import com.m0h31h31.bamburfidreader.utils.AnalyticsReporter
import com.m0h31h31.bamburfidreader.utils.ConfigManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONException
import org.json.JSONObject
import org.json.JSONTokener
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import javax.net.ssl.HttpsURLConnection

internal object NfcDiagnosticUploader {
    private const val HOST = "brr.jacki.cn"
    private const val ENDPOINT = "https://$HOST/api/nfc/diagnostics"
    private const val TIMEOUT_MS = 10_000

    /** 从磁盘读取开关，供用户确认前在 IO 线程查询。 */
    fun destination(context: Context): String = destination(ConfigManager.getNfcDiagnosticsEndpoint(context))

    internal fun destination(endpoint: String): String = if (endpoint == ENDPOINT) HOST else ""

    /** 仅由确认提交操作调用。配置可能在预览后更改，发送前再次校验。 */
    suspend fun submit(context: Context, report: NfcDiagnosticReport): Boolean = withContext(Dispatchers.IO) {
        post(ConfigManager.getNfcDiagnosticsEndpoint(context), report.toJson(), AnalyticsReporter.apiKeyHeaders()) {
            it.openConnection() as HttpsURLConnection
        }
    }

    internal fun post(
        endpoint: String,
        payload: JSONObject,
        headers: Map<String, String>,
        open: (URL) -> HttpURLConnection
    ): Boolean {
        if (destination(endpoint).isEmpty()) return false
        return try {
            val body = payload.toString().toByteArray(Charsets.UTF_8)
            val connection = open(URL(ENDPOINT))
            try {
                connection.apply {
                    instanceFollowRedirects = false
                    connectTimeout = TIMEOUT_MS
                    readTimeout = TIMEOUT_MS
                    requestMethod = "POST"
                    doOutput = true
                    setFixedLengthStreamingMode(body.size)
                    setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                    headers.forEach { (key, value) -> if (value.isNotBlank()) setRequestProperty(key, value) }
                }
                connection.outputStream.use { it.write(body) }
                if (connection.responseCode !in 200..299) return false
                val response = connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                val json = JSONTokener(response)
                JSONObject(json).opt("ok") == true && json.nextClean() == '\u0000'
            } finally {
                connection.disconnect()
            }
        } catch (_: IOException) {
            false
        } catch (_: JSONException) {
            false
        }
    }
}
