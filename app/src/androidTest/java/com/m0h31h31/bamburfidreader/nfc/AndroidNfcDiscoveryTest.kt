package com.m0h31h31.bamburfidreader.nfc

import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.FeatureInfo
import android.content.pm.PackageManager
import android.nfc.NfcAdapter
import androidx.activity.ComponentActivity
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeFalse
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AndroidNfcDiscoveryTest {
    private val app = InstrumentationRegistry.getInstrumentation().targetContext

    @Test
    @Suppress("DEPRECATION")
    fun packagedAppDeclaresNfcAsOptional() {
        val info = app.packageManager.getPackageInfo(app.packageName, PackageManager.GET_CONFIGURATIONS)
        val nfc = info.reqFeatures.orEmpty().single { it.name == PackageManager.FEATURE_NFC }
        assertEquals(0, nfc.flags and FeatureInfo.FLAG_REQUIRED)
    }

    @Test
    fun missingAdapterCanResumeAndPauseWithEitherPreference() {
        assumeFalse(app.packageManager.hasSystemFeature(PackageManager.FEATURE_NFC))
        ActivityScenario.launch(ComponentActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val discovery = AndroidNfcDiscovery(activity, { error("No tag expected") }, {})
                for (preferred in listOf(false, true)) {
                    discovery.watchAdapter()
                    try {
                        val status = discovery.restart(preferred, NfcCompatibilityConfig.default())
                        assertEquals(NfcDiscoveryStatus.NO_ADAPTER, status)
                    } finally {
                        discovery.stop()
                        discovery.stop()
                    }
                }
            }
        }
    }

    @Test
    fun deliveryAndTimingAreSavedIndependently() {
        val testName = "test_nfc_preferences_" + System.nanoTime()
        val context = object : ContextWrapper(app) {
            override fun getSharedPreferences(name: String, mode: Int) = app.getSharedPreferences(testName, mode)
        }
        try {
            with(NfcCompatibilityPreferences) {
                assertFalse(prefersForegroundDispatch(context))
                saveMode(context, NfcCompatibilityMode.STABLE)
                saveForegroundDispatch(context, true)
                assertEquals(NfcCompatibilityMode.STABLE, load(context).mode)
                saveMode(context, NfcCompatibilityMode.FAST)
                assertTrue(prefersForegroundDispatch(context))
                saveForegroundDispatch(context, false)
                assertFalse(prefersForegroundDispatch(context))
                assertEquals(NfcCompatibilityMode.FAST, load(context).mode)
            }
        } finally {
            app.deleteSharedPreferences(testName)
        }
    }

    @Test
    fun ignoresMissingOrMalformedTagExtras() {
        assertNull(Intent(Intent.ACTION_MAIN).consumeNfcTag())
        assertNull(Intent(NfcAdapter.ACTION_TECH_DISCOVERED).consumeNfcTag())
        val malformed = Intent(NfcAdapter.ACTION_TECH_DISCOVERED)
            .putExtra(NfcAdapter.EXTRA_TAG, Intent())
        assertNull(malformed.consumeNfcTag())
    }
}
