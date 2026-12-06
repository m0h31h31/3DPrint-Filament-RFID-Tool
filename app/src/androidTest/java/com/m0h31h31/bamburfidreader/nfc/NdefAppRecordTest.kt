package com.m0h31h31.bamburfidreader.nfc

import android.nfc.NdefMessage
import android.nfc.NdefRecord
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class NdefAppRecordTest {
    @Test
    fun writesTheTrimmedPackageAsAnAndroidApplicationRecord() {
        val record = createNdefAppRecord(" com.android.settings ")
        val decoded = NdefMessage(NdefMessage(record).toByteArray()).records.single()

        assertEquals(NdefRecord.TNF_EXTERNAL_TYPE, decoded.tnf)
        assertEquals("android.com:pkg", decoded.type.toString(Charsets.US_ASCII))
        assertEquals("com.android.settings", decoded.payload.toString(Charsets.UTF_8))
    }
}
