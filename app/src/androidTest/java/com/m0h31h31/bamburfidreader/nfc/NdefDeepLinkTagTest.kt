package com.m0h31h31.bamburfidreader.nfc

import android.app.Activity
import android.app.Instrumentation
import android.content.Intent
import android.content.pm.PackageManager
import android.nfc.NdefMessage
import android.nfc.NdefRecord
import android.nfc.NfcAdapter
import android.os.Parcelable
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit

@RunWith(AndroidJUnit4::class)
class NdefDeepLinkTagTest {
    @Test
    fun roundTripsTheLinkAndSelectsTheProtectedNfcReceiver() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val link = "geo:39.9,116.4?q=天安门"
        val message = NdefMessage(createNdefDeepLinkMessage(link).toByteArray())
        assertEquals(2, message.records.size)
        val (linkRecord, appRecord) = message.records
        assertEquals(link, readNdefDeepLink(message))
        assertEquals("android.com:pkg", appRecord.type.toString(Charsets.US_ASCII))
        assertEquals(context.packageName, appRecord.payload.toString(Charsets.UTF_8))

        val dispatch = Intent(NfcAdapter.ACTION_NDEF_DISCOVERED, linkRecord.toUri()).setPackage(context.packageName)
        val receiver = context.packageManager.resolveActivity(dispatch, PackageManager.MATCH_DEFAULT_ONLY)
        assertEquals(DeepLinkTagActivity::class.java.name, receiver?.activityInfo?.name)
        assertEquals("android.permission.DISPATCH_NFC_MESSAGE", receiver?.activityInfo?.permission)
    }

    @Test
    fun dispatchesACleanBrowsableIntentWithTheFullLink() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val link = "orpheus://song/1995353958/?autoplay=1#NowPlaying"
        val launches = LinkedBlockingQueue<Intent>()
        val monitor = object : Instrumentation.ActivityMonitor() {
            override fun onStartActivity(intent: Intent): Instrumentation.ActivityResult? {
                if (intent.action != Intent.ACTION_VIEW) return null
                launches.add(Intent(intent))
                return Instrumentation.ActivityResult(Activity.RESULT_CANCELED, null)
            }
        }
        instrumentation.addMonitor(monitor)
        try {
            val message = createNdefDeepLinkMessage(link)
            val scan = Intent(NfcAdapter.ACTION_NDEF_DISCOVERED, message.records.first().toUri())
                .setPackage(context.packageName)
                .putExtra(NfcAdapter.EXTRA_NDEF_MESSAGES, arrayOf<Parcelable>(message))
                .putExtra(Intent.EXTRA_INTENT, Intent(Intent.ACTION_DELETE))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)

            instrumentation.runOnMainSync { context.startActivity(scan) }

            val launch = requireNotNull(launches.poll(5, TimeUnit.SECONDS)) { "No deep link launch" }
            assertEquals(link, launch.dataString)
            assertEquals(setOf(Intent.CATEGORY_BROWSABLE), launch.categories)
            assertNull(launch.extras)
            assertNull(launch.component)
            assertNull(launch.selector)
            assertEquals(0, launch.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION)
        } finally {
            instrumentation.removeMonitor(monitor)
        }
    }

    @Test
    fun rejectsForgedIntentUrisAndMalformedUtf8FromTagRecords() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val crafted = listOf("intent://open/#Intent;end".encodeToByteArray(), byteArrayOf(0xC3.toByte(), 0x28))
        for (payload in crafted) {
            val record = NdefRecord.createExternal(context.packageName, "deep-link", payload)
            assertNull(readNdefDeepLink(NdefMessage(record)))
        }
        assertNull(readNdefDeepLink(NdefMessage(NdefRecord.createUri("orpheus://song/1995353958/"))))
    }
}
