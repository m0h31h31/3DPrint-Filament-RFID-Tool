package com.m0h31h31.bamburfidreader.nfc

import android.nfc.NdefRecord
import java.nio.ByteBuffer

private const val WSC_MIME_TYPE = "application/vnd.wfa.wsc"
private const val CREDENTIAL = 0x100E
private const val NETWORK_INDEX = 0x1026
private const val SSID = 0x1045
private const val AUTHENTICATION_TYPE = 0x1003
private const val ENCRYPTION_TYPE = 0x100F
private const val NETWORK_KEY = 0x1027
private const val MAC_ADDRESS = 0x1020

enum class WifiNdefSecurity(
    internal val authenticationType: Int,
    internal val encryptionType: Int
) {
    WPA2_PERSONAL(0x0020, 0x0008),
    WPA_PERSONAL(0x0002, 0x0004),
    OPEN(0x0001, 0x0001)
}

internal enum class WifiNdefInputError { SSID, PASSWORD }

private val hexPsk = Regex("[0-9a-fA-F]{64}")

internal fun validateWifiNdefCredentials(
    ssid: String,
    password: String,
    security: WifiNdefSecurity
): WifiNdefInputError? {
    if (ssid.toByteArray(Charsets.UTF_8).size !in 1..32) return WifiNdefInputError.SSID
    if (security == WifiNdefSecurity.OPEN) return null

    val validPassphrase = password.length in 8..63 && password.all { it in ' '..'~' }
    return if (validPassphrase || hexPsk.matches(password)) null else WifiNdefInputError.PASSWORD
}

internal fun createWifiNdefRecord(ssid: String, password: String, security: WifiNdefSecurity): NdefRecord =
    NdefRecord.createMime(WSC_MIME_TYPE, encodeWifiNdefPayload(ssid, password, security))

internal fun encodeWifiNdefPayload(
    ssid: String,
    password: String,
    security: WifiNdefSecurity
): ByteArray {
    require(validateWifiNdefCredentials(ssid, password, security) == null)
    val key = if (security == WifiNdefSecurity.OPEN) ByteArray(0) else password.toByteArray(Charsets.US_ASCII)
    val credential = attribute(NETWORK_INDEX, byteArrayOf(1)) +
        attribute(SSID, ssid.toByteArray(Charsets.UTF_8)) +
        attribute(AUTHENTICATION_TYPE, unsignedShort(security.authenticationType)) +
        attribute(ENCRYPTION_TYPE, unsignedShort(security.encryptionType)) +
        attribute(NETWORK_KEY, key) +
        attribute(MAC_ADDRESS, ByteArray(6) { 0xFF.toByte() })
    return attribute(CREDENTIAL, credential)
}

private fun attribute(type: Int, value: ByteArray): ByteArray =
    ByteBuffer.allocate(4 + value.size)
        .putShort(type.toShort())
        .putShort(value.size.toShort())
        .put(value)
        .array()

private fun unsignedShort(value: Int): ByteArray =
    ByteBuffer.allocate(2).putShort(value.toShort()).array()
