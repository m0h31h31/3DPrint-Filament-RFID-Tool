package com.m0h31h31.bamburfidreader.ui.screens

import androidx.activity.ComponentActivity
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.m0h31h31.bamburfidreader.R
import com.m0h31h31.bamburfidreader.nfc.NfcDiscoveryStatus
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class NfcDiagnosticControllerTest {
    @Test
    fun unavailableNfcIsReportedImmediatelyAndCloseDiscardsPreview() {
        ActivityScenario.launch(ComponentActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val controller = NfcDiagnosticController(activity, { it.name })
                controller.open()
                controller.start(NfcDiscoveryStatus.NO_ADAPTER, false)
                val state = requireNotNull(controller.state)
                assertEquals(NfcDiagnosticPhase.RESULT, state.phase)
                assertEquals(activity.getString(R.string.status_device_no_nfc), state.advice)
                assertEquals("NO_ADAPTER", JSONObject(state.report).getString("outcome"))
                assertEquals("", state.destination)
                controller.close()
                assertNull(controller.state)
            }
        }
    }

    @Test
    fun noCallbackAndInterruptionProduceDifferentResults() {
        ActivityScenario.launch(ComponentActivity::class.java).use { scenario ->
            lateinit var waiting: NfcDiagnosticController
            lateinit var cancelled: NfcDiagnosticController
            scenario.onActivity { activity ->
                waiting = NfcDiagnosticController(activity, { it.name }, waitMillis = 100)
                cancelled = NfcDiagnosticController(activity, { it.name }, waitMillis = 100)
                for (controller in listOf(waiting, cancelled)) {
                    controller.open()
                    controller.start(NfcDiscoveryStatus.FALLBACK_DISPATCH, false)
                    assertEquals(NfcDiagnosticPhase.WAITING, controller.state?.phase)
                }
                cancelled.onStop()
            }
            // 主线程异步等待，测试线程轮询结果，调度慢的模拟器也有充足时间。
            val deadline = android.os.SystemClock.elapsedRealtime() + 5_000
            do {
                var finished = false
                scenario.onActivity { finished = waiting.state?.phase == NfcDiagnosticPhase.RESULT }
                if (finished) break
                Thread.sleep(50)
            } while (android.os.SystemClock.elapsedRealtime() < deadline)
            scenario.onActivity { activity ->
                val state = requireNotNull(waiting.state)
                val json = JSONObject(state.report)
                assertEquals("NO_TAG", json.getString("outcome"))
                assertEquals("FOREGROUND_DISPATCH", json.getString("delivery"))
                assertFalse(json.getBoolean("tag_seen"))
                assertEquals(activity.getString(R.string.nfc_diag_no_tag_dispatch), state.advice)
                assertEquals(NfcDiagnosticPhase.INTRO, cancelled.state?.phase)
                assertEquals("", cancelled.state?.report)
                waiting.close()
                cancelled.close()
            }
        }
    }
}
