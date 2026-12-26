package com.m0h31h31.bamburfidreader.ui.screens

import android.nfc.Tag
import android.nfc.tech.MifareClassic
import android.nfc.tech.NfcA
import android.os.Build
import android.os.SystemClock
import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.lifecycleScope
import com.m0h31h31.bamburfidreader.BuildConfig
import com.m0h31h31.bamburfidreader.R
import com.m0h31h31.bamburfidreader.nfc.MifareClassicSession
import com.m0h31h31.bamburfidreader.nfc.NfcCompatibilityConfig
import com.m0h31h31.bamburfidreader.nfc.NfcCompatibilityMode
import com.m0h31h31.bamburfidreader.nfc.NfcCompatibilityTestResult
import com.m0h31h31.bamburfidreader.nfc.NfcDelivery
import com.m0h31h31.bamburfidreader.nfc.NfcDiagnosis
import com.m0h31h31.bamburfidreader.nfc.NfcDiagnosticAttempt
import com.m0h31h31.bamburfidreader.nfc.NfcDiagnosticDevice
import com.m0h31h31.bamburfidreader.nfc.NfcDiagnosticReport
import com.m0h31h31.bamburfidreader.nfc.NfcDiagnosticTag
import com.m0h31h31.bamburfidreader.nfc.NfcDiagnosticUploader
import com.m0h31h31.bamburfidreader.nfc.NfcDiscoveryStatus
import com.m0h31h31.bamburfidreader.nfc.activeDelivery
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** 一次会话只接受一张卡。关闭后丢弃内存中的报告，绝不放入自动共享队列。 */
internal class NfcDiagnosticController(
    private val activity: ComponentActivity,
    private val modeLabel: (NfcCompatibilityMode) -> String,
    private val waitMillis: Long = 20_000
) {
    var state by mutableStateOf<NfcDiagnosticUiState?>(null)
        private set

    private val device = NfcDiagnosticDevice(Build.MANUFACTURER, Build.MODEL, Build.VERSION.SDK_INT, BuildConfig.VERSION_NAME)
    private var report: NfcDiagnosticReport? = null
    private var timeout: Job? = null
    private var startedAt = 0L
    private var discovery = NfcDiscoveryStatus.UNAVAILABLE
    private var delivery: NfcDelivery? = null

    fun open() {
        if (state == null) state = NfcDiagnosticUiState()
    }

    fun close() {
        timeout?.cancel()
        timeout = null
        state = null
        report = null
    }

    // 前台分发会短暂 onPause，再 onNewIntent。仅在真正离开页面时中断等待和测试。
    fun onStop() {
        when (state?.phase) {
            NfcDiagnosticPhase.WAITING, NfcDiagnosticPhase.READING -> {
                close()
                open()
            }
            else -> Unit
        }
    }

    fun start(status: NfcDiscoveryStatus, preferDispatch: Boolean) {
        when (state?.phase) {
            null, NfcDiagnosticPhase.WAITING, NfcDiagnosticPhase.READING, NfcDiagnosticPhase.SENDING -> return
            else -> Unit
        }
        report = null
        startedAt = SystemClock.elapsedRealtime()
        state = NfcDiagnosticUiState(NfcDiagnosticPhase.WAITING)
        onDiscoveryChanged(status, preferDispatch)
        if (!status.available) return
        timeout = activity.lifecycleScope.launch {
            delay(waitMillis)
            if (state?.phase == NfcDiagnosticPhase.WAITING) finish()
        }
    }

    fun onDiscoveryChanged(status: NfcDiscoveryStatus, preferDispatch: Boolean) {
        if (state?.phase != NfcDiagnosticPhase.WAITING) return
        discovery = status
        delivery = status.activeDelivery(preferDispatch)
        if (!status.available) finish()
    }

    suspend fun read(
        tag: Tag,
        source: NfcDelivery,
        checkMode: (Tag, ByteArray, NfcCompatibilityConfig) -> NfcCompatibilityTestResult
    ) {
        if (state?.phase != NfcDiagnosticPhase.WAITING) return
        timeout?.cancel()
        delivery = source
        val reading = NfcDiagnosticUiState(NfcDiagnosticPhase.READING)
        state = reading
        val attempts = mutableListOf<NfcDiagnosticAttempt>()
        var features = NfcDiagnosticTag(nfcA = false, mifareClassic = false, hasUid = false)
        var error: NfcDiagnosis? = null
        try {
            val uid = tag.id
            features = NfcDiagnosticTag(
                nfcA = NfcA::class.java.name in tag.techList,
                mifareClassic = MifareClassic.get(tag) != null,
                hasUid = uid != null && uid.isNotEmpty()
            )
            if (features.mifareClassic && features.hasUid) {
                for (mode in NfcCompatibilityMode.values()) {
                    if (state !== reading) return
                    val started = SystemClock.elapsedRealtime()
                    val attempt = try {
                        withContext(Dispatchers.IO) {
                            NfcDiagnosticAttempt.from(checkMode(tag, uid, NfcCompatibilityConfig.forMode(mode)))
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        attempts += NfcDiagnosticAttempt(mode, classify(e), SystemClock.elapsedRealtime() - started)
                        break
                    }
                    attempts += attempt
                    if (attempt.result == NfcDiagnosis.TAG_LOST) break
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            error = classify(e)
        }
        if (state === reading) finish(features, attempts, error)
    }

    private fun classify(e: Exception) =
        if (MifareClassicSession.isStaleTagException(e)) NfcDiagnosis.TAG_LOST else NfcDiagnosis.IO_ERROR

    private fun finish(
        tag: NfcDiagnosticTag? = null,
        attempts: List<NfcDiagnosticAttempt> = emptyList(),
        error: NfcDiagnosis? = null
    ) {
        timeout?.cancel()
        timeout = null
        val result = NfcDiagnosticReport(
            device, discovery, delivery, SystemClock.elapsedRealtime() - startedAt, tag, attempts, error
        )
        report = result
        state = NfcDiagnosticUiState(
            phase = NfcDiagnosticPhase.RESULT,
            advice = advice(result),
            report = result.toJson().toString(2)
        )
        activity.lifecycleScope.launch {
            val destination = withContext(Dispatchers.IO) {
                NfcDiagnosticUploader.destination(activity.applicationContext)
            }
            if (report === result) state = state?.copy(destination = destination)
        }
    }

    fun submit() {
        val preview = state ?: return
        val result = report ?: return
        if (preview.phase != NfcDiagnosticPhase.RESULT && preview.phase != NfcDiagnosticPhase.FAILED) return
        if (preview.destination.isEmpty()) return
        state = preview.copy(phase = NfcDiagnosticPhase.SENDING)
        activity.lifecycleScope.launch {
            val ok = try {
                NfcDiagnosticUploader.submit(activity.applicationContext, result)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                false
            }
            if (report === result) {
                state = preview.copy(phase = if (ok) NfcDiagnosticPhase.SENT else NfcDiagnosticPhase.FAILED)
            }
        }
    }

    private fun advice(result: NfcDiagnosticReport): String {
        val message = when (result.outcome) {
            NfcDiagnosis.NO_ADAPTER -> R.string.status_device_no_nfc
            NfcDiagnosis.DISABLED -> R.string.status_nfc_disabled
            NfcDiagnosis.UNAVAILABLE -> R.string.status_nfc_service_unavailable
            NfcDiagnosis.NO_TAG -> if (result.delivery == NfcDelivery.FOREGROUND_DISPATCH) {
                R.string.nfc_diag_no_tag_dispatch
            } else R.string.nfc_diag_no_tag_reader
            NfcDiagnosis.NO_UID -> R.string.nfc_diag_no_uid
            NfcDiagnosis.NO_MIFARE -> R.string.nfc_diag_no_mifare
            NfcDiagnosis.TAG_LOST -> R.string.nfc_diag_tag_lost
            NfcDiagnosis.CONNECT_FAILED -> R.string.nfc_diag_connect
            NfcDiagnosis.AUTH_FAILED -> R.string.nfc_diag_auth
            NfcDiagnosis.READ_FAILED -> R.string.nfc_diag_read
            NfcDiagnosis.IO_ERROR -> R.string.nfc_diag_io
            NfcDiagnosis.PARTIAL -> return activity.getString(
                R.string.nfc_diag_partial, modeLabel(requireNotNull(result.suggestedMode))
            )
            NfcDiagnosis.OK -> R.string.nfc_diag_ok
        }
        return activity.getString(message)
    }
}
