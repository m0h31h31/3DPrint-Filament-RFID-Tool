package com.m0h31h31.bamburfidreader.nfc

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.nfc.NdefMessage
import android.nfc.NdefRecord
import android.nfc.NfcAdapter
import android.os.Bundle
import android.widget.Toast
import androidx.core.content.IntentCompat
import com.m0h31h31.bamburfidreader.BuildConfig
import com.m0h31h31.bamburfidreader.R
import com.m0h31h31.bamburfidreader.withAppLanguage
import java.net.URI
import java.net.URISyntaxException
import java.nio.charset.CharacterCodingException

private const val RECORD_NAME = "deep-link"
private val recordType = "${BuildConfig.APPLICATION_ID}:$RECORD_NAME".toByteArray(Charsets.US_ASCII)
private val deepLinkTagUri = "vnd.android.nfc://ext/${BuildConfig.APPLICATION_ID}:$RECORD_NAME"
private val schemePattern = Regex("[A-Za-z][A-Za-z0-9+.-]*")
private val reservedSchemes = setOf(
    "http", "https", "intent", "android-app", "android.resource", "vnd.android.nfc",
    "javascript", "data", "file", "content", "about", "blob", "view-source", "jar"
)

internal fun normalizeNdefDeepLink(input: String): String? {
    val value = input.trim()
    val scheme = value.substringBefore(':', "")
    if (!schemePattern.matches(scheme)) return null
    val normalizedScheme = scheme.lowercase()
    if (normalizedScheme in reservedSchemes) return null
    if (value.any { it.isWhitespace() || it.isISOControl() }) return null

    val normalized = normalizedScheme + value.substring(scheme.length)
    // Some apps accept a bare scheme:// as their home-screen link.
    if (normalized == "$normalizedScheme://") return normalized
    return try {
        URI(normalized)
        normalized
    } catch (_: URISyntaxException) {
        null
    }
}

internal fun createNdefDeepLinkMessage(input: String): NdefMessage {
    val link = requireNotNull(normalizeNdefDeepLink(input))
    val record = NdefRecord.createExternal(BuildConfig.APPLICATION_ID, RECORD_NAME, link.encodeToByteArray())
    return NdefMessage(record, createNdefAppRecord(BuildConfig.APPLICATION_ID))
}

internal fun readNdefDeepLink(message: NdefMessage): String? {
    val record = message.records.firstOrNull() ?: return null
    if (record.tnf != NdefRecord.TNF_EXTERNAL_TYPE || !record.type.contentEquals(recordType)) return null
    val link = try {
        record.payload.decodeToString(throwOnInvalidSequence = true)
    } catch (_: CharacterCodingException) {
        return null
    }
    return normalizeNdefDeepLink(link)
}

class DeepLinkTagActivity : Activity() {
    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(newBase.withAppLanguage())
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        try {
            if (intent.action != NfcAdapter.ACTION_NDEF_DISCOVERED || intent.dataString != deepLinkTagUri) return
            val messages = IntentCompat.getParcelableArrayExtra(
                intent, NfcAdapter.EXTRA_NDEF_MESSAGES, NdefMessage::class.java
            )
            val link = messages?.filterIsInstance<NdefMessage>()?.firstNotNullOfOrNull(::readNdefDeepLink) ?: return
            val openLink = Intent(Intent.ACTION_VIEW, Uri.parse(link)).addCategory(Intent.CATEGORY_BROWSABLE)
            try {
                startActivity(openLink)
            } catch (_: ActivityNotFoundException) {
                showOpenFailed()
            } catch (_: SecurityException) {
                showOpenFailed()
            }
        } finally {
            finish()
        }
    }

    private fun showOpenFailed() {
        Toast.makeText(this, R.string.ndef_deep_link_open_failed, Toast.LENGTH_SHORT).show()
    }
}
