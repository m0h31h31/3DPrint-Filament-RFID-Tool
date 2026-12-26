package com.m0h31h31.bamburfidreader.nfc

import org.json.JSONArray
import org.json.JSONObject

internal enum class NfcDiagnosis {
    NO_ADAPTER, DISABLED, UNAVAILABLE, NO_TAG, NO_UID, NO_MIFARE,
    TAG_LOST, CONNECT_FAILED, AUTH_FAILED, READ_FAILED, IO_ERROR, PARTIAL, OK
}

internal data class NfcDiagnosticDevice(
    val manufacturer: String,
    val model: String,
    val sdk: Int,
    val appVersion: String
)

internal data class NfcDiagnosticAttempt(
    val mode: NfcCompatibilityMode,
    val result: NfcDiagnosis,
    val durationMs: Long
) {
    companion object {
        // 不传递原始消息、异常文本或标签对象，避免它们进入报告与分享内容。
        fun from(test: NfcCompatibilityTestResult): NfcDiagnosticAttempt {
            val result = when {
                test.staleTag -> NfcDiagnosis.TAG_LOST
                test.readOk -> NfcDiagnosis.OK
                test.failureStage == NfcReadFailureStage.CONNECT -> NfcDiagnosis.CONNECT_FAILED
                test.failureStage == NfcReadFailureStage.AUTH -> NfcDiagnosis.AUTH_FAILED
                test.failureStage == NfcReadFailureStage.READ -> NfcDiagnosis.READ_FAILED
                else -> NfcDiagnosis.IO_ERROR
            }
            return NfcDiagnosticAttempt(test.mode, result, test.durationMs)
        }
    }
}

internal data class NfcDiagnosticTag(
    val nfcA: Boolean,
    val mifareClassic: Boolean,
    val hasUid: Boolean
)

/** 一次主动只读诊断，不复用应用日志、设备标识、共享标签或安装统计的数据结构。 */
internal class NfcDiagnosticReport(
    private val device: NfcDiagnosticDevice,
    private val discovery: NfcDiscoveryStatus,
    val delivery: NfcDelivery?,
    private val durationMs: Long,
    private val tag: NfcDiagnosticTag? = null,
    attempts: List<NfcDiagnosticAttempt> = emptyList(),
    error: NfcDiagnosis? = null
) {
    private val modes = attempts.toList()
    private val passed = modes.filter { it.result == NfcDiagnosis.OK }
    val outcome: NfcDiagnosis = when {
        discovery == NfcDiscoveryStatus.NO_ADAPTER -> NfcDiagnosis.NO_ADAPTER
        discovery == NfcDiscoveryStatus.DISABLED -> NfcDiagnosis.DISABLED
        discovery == NfcDiscoveryStatus.UNAVAILABLE -> NfcDiagnosis.UNAVAILABLE
        tag == null -> NfcDiagnosis.NO_TAG
        error != null -> error
        !tag.mifareClassic -> NfcDiagnosis.NO_MIFARE
        !tag.hasUid -> NfcDiagnosis.NO_UID
        modes.any { it.result == NfcDiagnosis.TAG_LOST } -> NfcDiagnosis.TAG_LOST
        passed.size == NfcCompatibilityMode.values().size -> NfcDiagnosis.OK
        passed.isNotEmpty() -> NfcDiagnosis.PARTIAL
        modes.any { it.result == NfcDiagnosis.READ_FAILED } -> NfcDiagnosis.READ_FAILED
        modes.any { it.result == NfcDiagnosis.AUTH_FAILED } -> NfcDiagnosis.AUTH_FAILED
        modes.any { it.result == NfcDiagnosis.CONNECT_FAILED } -> NfcDiagnosis.CONNECT_FAILED
        else -> NfcDiagnosis.IO_ERROR
    }

    val suggestedMode: NfcCompatibilityMode? =
        if (outcome == NfcDiagnosis.PARTIAL) passed.minByOrNull { it.durationMs }?.mode else null

    // 预览、复制和确认提交使用同一份白名单结构。不附加时间戳或可关联多次测试的 ID。
    fun toJson(): JSONObject = JSONObject().apply {
        put("schema_version", 1)
        put("manufacturer", safeLabel(device.manufacturer, 64))
        put("model", safeLabel(device.model, 64))
        put("sdk_int", device.sdk)
        put("app_version", safeLabel(device.appVersion, 32))
        put("delivery", delivery?.name ?: "NONE")
        put("discovery", discovery.name)
        put("tag_seen", tag != null)
        put("nfc_a", tag?.nfcA == true)
        put("mifare_classic", tag?.mifareClassic == true)
        put("outcome", outcome.name)
        put("duration_ms", durationMs.coerceIn(0L, 600_000L))
        put("modes", JSONArray().apply {
            for (attempt in modes) {
                put(JSONObject().apply {
                    put("mode", attempt.mode.name)
                    put("result", attempt.result.name)
                    put("duration_ms", attempt.durationMs.coerceIn(0L, 600_000L))
                })
            }
        })
    }

    private fun safeLabel(value: String, limit: Int): String = value
        .filter { it.isLetterOrDigit() || it in " _.()+-" }
        .take(limit).trim().ifBlank { "Unknown" }
}

internal fun NfcDiscoveryStatus.activeDelivery(preferDispatch: Boolean): NfcDelivery? = when (this) {
    NfcDiscoveryStatus.READY -> if (preferDispatch) NfcDelivery.FOREGROUND_DISPATCH else NfcDelivery.READER
    NfcDiscoveryStatus.FALLBACK_READER -> NfcDelivery.READER
    NfcDiscoveryStatus.FALLBACK_DISPATCH -> NfcDelivery.FOREGROUND_DISPATCH
    else -> null
}
