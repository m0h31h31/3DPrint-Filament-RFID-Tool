package com.m0h31h31.bamburfidreader.nfc

import android.nfc.NdefMessage
import android.nfc.NdefRecord
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class NdefWifiRecordTest {
    @Test
    fun wifiCredentialsRoundTripAsSystemWifiMimeRecord() {
        val record = createWifiNdefRecord("Lab", "Pass1234", WifiNdefSecurity.WPA2_PERSONAL)
        val decoded = NdefMessage(NdefMessage(record).toByteArray()).records.single()

        assertEquals(NdefRecord.TNF_MIME_MEDIA, decoded.tnf)
        assertEquals("application/vnd.wfa.wsc", decoded.type.toString(Charsets.US_ASCII))
        assertArrayEquals(encodeWifiNdefPayload("Lab", "Pass1234", WifiNdefSecurity.WPA2_PERSONAL), decoded.payload)
    }
}
