package com.m0h31h31.bamburfidreader.nfc

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NdefWifiPayloadTest {
    @Test
    fun encodesWpa2CredentialsAsBigEndianWscAttributes() {
        val payload = encodeWifiNdefPayload("Lab", " Pass123 ", WifiNdefSecurity.WPA2_PERSONAL)

        assertArrayEquals(
            hex("100E002F 1026000101 104500034C6162 100300020020 100F00020008 " +
                "10270009205061737331323320 10200006FFFFFFFFFFFF"),
            payload
        )
    }

    @Test
    fun encodesOpenNetworkWithoutReusingThePassword() {
        val payload = encodeWifiNdefPayload("\u8bbf\u5ba2", "old-password", WifiNdefSecurity.OPEN)

        assertArrayEquals(
            hex("100E0029 1026000101 10450006E8AEBFE5AEA2 100300020001 100F00020001 " +
                "10270000 10200006FFFFFFFFFFFF"),
            payload
        )
    }

    @Test
    fun validatesSsidBytesAndWpaKeyLengthsBeforeWriting() {
        val wpa = WifiNdefSecurity.WPA_PERSONAL
        assertEquals(WifiNdefInputError.SSID, validateWifiNdefCredentials("", "Pass1234", wpa))
        assertEquals(WifiNdefInputError.SSID, validateWifiNdefCredentials("\u7f51".repeat(11), "Pass1234", wpa))
        assertEquals(WifiNdefInputError.PASSWORD, validateWifiNdefCredentials("Lab", "short", wpa))
        assertEquals(WifiNdefInputError.PASSWORD, validateWifiNdefCredentials("Lab", "z".repeat(64), wpa))
        assertNull(validateWifiNdefCredentials("\u7f51".repeat(10), "a".repeat(64), wpa))
    }

    private fun hex(value: String): ByteArray =
        value.replace(" ", "").chunked(2).map { it.toInt(16).toByte() }.toByteArray()
}
