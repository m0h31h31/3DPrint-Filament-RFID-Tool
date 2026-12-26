package com.m0h31h31.bamburfidreader.nfc

import com.m0h31h31.bamburfidreader.utils.ConfigManager
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

class NfcDiagnosticUploaderTest {
    private val endpoint = "https://brr.jacki.cn/api/nfc/diagnostics"
    private val payload = JSONObject().put("test", "合成诊断")

    @Test
    fun destinationRequiresExplicitUrlInDownloadedConfig() {
        fun destination(content: String) =
            NfcDiagnosticUploader.destination(ConfigManager.parseNfcDiagnosticsEndpoint(content))

        assertEquals("brr.jacki.cn", destination("""{"nfcDiagnosticsEndpoint":"$endpoint"}"""))
        assertEquals("brr.jacki.cn", destination("""{"nfcDiagnosticsEndpoint":{"type":"url","value":"$endpoint"}}"""))
        for (config in listOf(
            "", "{", "{}", """{"nfcDiagnosticsEndpoint":null}""",
            """{"nfcDiagnosticsEndpoint":"$endpoint"} extra""",
            """{"nfcDiagnosticsEndpoint":{"type":"scheme","value":"$endpoint"}}""",
            """{"tagShareEndpoint":"$endpoint"}"""
        )) {
            assertEquals("", destination(config))
        }
    }

    @Test
    fun invalidEndpointNeverOpensConnection() {
        for (url in listOf(
            "", "http://brr.jacki.cn/api/nfc/diagnostics", "https://brr.jacki.cn.example.org/api/nfc/diagnostics",
            "https://brr.jacki.cn@invalid.example/api/nfc/diagnostics", "https://brr.jacki.cn/api/tags",
            "$endpoint/", "$endpoint?x=1", "$endpoint#fragment", "$endpoint "
        )) {
            assertEquals("", NfcDiagnosticUploader.destination(url))
            assertFalse(NfcDiagnosticUploader.post(url, payload, emptyMap()) { error("Unexpected request") })
        }
    }

    @Test
    fun postsOnlyThePreviewedJsonAndOmitsBlankApiKey() {
        val connection = FakeConnection(201, """{"ok":true}""")
        assertTrue(NfcDiagnosticUploader.post(endpoint, payload, mapOf("X-API-Key" to " ")) {
            assertEquals(endpoint, it.toString())
            connection
        })
        assertEquals("POST", connection.requestMethod)
        assertFalse(connection.instanceFollowRedirects)
        assertNull(connection.getRequestProperty("X-API-Key"))
        assertEquals(payload.toString(), connection.sent.toString("UTF-8"))
        assertTrue(connection.disconnected)
    }

    @Test
    fun redirectsErrorsAndNonBooleanAcknowledgmentsFailWithoutRetry() {
        for ((status, response) in listOf(
            307 to """{"ok":true}""", 500 to """{"ok":true}""", 204 to "",
            200 to """{"ok":"true"}""", 200 to """{"ok":false}""", 200 to "{}",
            200 to """{"ok":true} extra""", 200 to "invalid"
        )) {
            var requests = 0
            val connection = FakeConnection(status, response)
            assertFalse(NfcDiagnosticUploader.post(endpoint, payload, mapOf("X-API-Key" to "test")) {
                requests++
                connection
            })
            assertEquals(1, requests)
            assertTrue(connection.disconnected)
            assertEquals("test", connection.getRequestProperty("X-API-Key"))
        }
        assertFalse(NfcDiagnosticUploader.post(endpoint, payload, emptyMap()) { throw IOException() })
    }

    private inner class FakeConnection(private val status: Int, private val body: String) :
        HttpURLConnection(URL(endpoint)) {
        val sent = ByteArrayOutputStream()
        var disconnected = false
        override fun connect() = Unit
        override fun disconnect() { disconnected = true }
        override fun usingProxy() = false
        override fun getOutputStream() = sent
        override fun getResponseCode() = status
        override fun getInputStream() = body.byteInputStream()
    }
}
