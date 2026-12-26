package com.m0h31h31.bamburfidreader.nfc

enum class NfcCompatibilityMode {
    FAST,
    BALANCED,
    STABLE
}

data class NfcCompatibilityConfig(
    val mode: NfcCompatibilityMode,
    val presenceCheckDelayMs: Int,
    val mifareTimeoutMs: Int,
    val postConnectDelayMs: Long,
    val postKeyDerivationDelayMs: Long,
    val reconnectDelayMs: Long,
    val authRetryCount: Int,
    val reconnectAfterFailedAuth: Boolean,
    val blockRetryCount: Int,
    val readInterBlockDelayMs: Long,
    val writeInterBlockDelayMs: Long,
    val writeVerificationDelayMs: Long,
    val forceNfcAOnly: Boolean,
    val verifyEachWriteBlock: Boolean
) {
    val interBlockDelayMs: Long
        get() = writeInterBlockDelayMs

    companion object {
        fun default(): NfcCompatibilityConfig = forMode(NfcCompatibilityMode.BALANCED)

        /**
         * 识别页专用的高速读取配置：去掉认证/块读重试与失败重连，
         * 并把各阶段延时压到最低（仅保留极小的稳定缓冲），最大化读卡速度。
         * 读卡一旦失败立即返回（不再循环重连重试），让用户尽快重新贴卡。
         * 仅用于读取，不影响写入/校验/格式化所用的用户档位配置。
         */
        fun fastRead(): NfcCompatibilityConfig = NfcCompatibilityConfig(
            mode = NfcCompatibilityMode.FAST,
            presenceCheckDelayMs = 125,
            mifareTimeoutMs = 600,
            postConnectDelayMs = 0L,
            postKeyDerivationDelayMs = 10L,
            reconnectDelayMs = 0L,
            authRetryCount = 0,
            reconnectAfterFailedAuth = false,
            blockRetryCount = 0,
            readInterBlockDelayMs = 0L,
            writeInterBlockDelayMs = 0L,
            writeVerificationDelayMs = 0L,
            forceNfcAOnly = true,
            verifyEachWriteBlock = false
        )

        fun forMode(mode: NfcCompatibilityMode): NfcCompatibilityConfig {
            return when (mode) {
                NfcCompatibilityMode.FAST -> NfcCompatibilityConfig(
                    mode = mode,
                    presenceCheckDelayMs = 125,
                    mifareTimeoutMs = 600,
                    postConnectDelayMs = 10L,
                    postKeyDerivationDelayMs = 15L,
                    reconnectDelayMs = 35L,
                    authRetryCount = 1,
                    reconnectAfterFailedAuth = true,
                    blockRetryCount = 0,
                    readInterBlockDelayMs = 0L,
                    writeInterBlockDelayMs = 0L,
                    writeVerificationDelayMs = 0L,
                    forceNfcAOnly = true,
                    verifyEachWriteBlock = false
                )

                NfcCompatibilityMode.BALANCED -> NfcCompatibilityConfig(
                    mode = mode,
                    presenceCheckDelayMs = 180,
                    mifareTimeoutMs = 1000,
                    postConnectDelayMs = 40L,
                    postKeyDerivationDelayMs = 90L,
                    reconnectDelayMs = 75L,
                    authRetryCount = 3,
                    reconnectAfterFailedAuth = true,
                    blockRetryCount = 1,
                    readInterBlockDelayMs = 0L,
                    writeInterBlockDelayMs = 100L,
                    writeVerificationDelayMs = 20L,
                    forceNfcAOnly = true,
                    verifyEachWriteBlock = true
                )

                NfcCompatibilityMode.STABLE -> NfcCompatibilityConfig(
                    mode = mode,
                    presenceCheckDelayMs = 250,
                    mifareTimeoutMs = 1500,
                    postConnectDelayMs = 100L,
                    postKeyDerivationDelayMs = 180L,
                    reconnectDelayMs = 150L,
                    authRetryCount = 5,
                    reconnectAfterFailedAuth = false,
                    blockRetryCount = 3,
                    readInterBlockDelayMs = 0L,
                    writeInterBlockDelayMs = 200L,
                    writeVerificationDelayMs = 50L,
                    forceNfcAOnly = true,
                    verifyEachWriteBlock = true
                )
            }
        }
    }
}

enum class NfcReadFailureStage { CONNECT, AUTH, READ }

data class NfcCompatibilityTestResult(
    val mode: NfcCompatibilityMode,
    val readOk: Boolean,
    val writeOk: Boolean,
    val durationMs: Long,
    val message: String = "",
    val staleTag: Boolean = false,
    val failureStage: NfcReadFailureStage? = null
) {
    val score: Int
        get() {
            var value = 0
            if (readOk) value += 1000
            if (writeOk) value += 800
            value -= (durationMs / 25L).toInt().coerceAtMost(250)
            return value
        }
}

internal class NfcCompatibilityReport private constructor(
    val results: List<NfcCompatibilityTestResult>,
    val recommended: NfcCompatibilityMode?
) {
    val staleTag: Boolean get() = results.lastOrNull()?.staleTag == true

    companion object {
        /** 标签失效或测试取消后，不能再操作旧标签，也不能凭部分测试结果改写用户偏好。 */
        fun run(
            includeWrite: Boolean,
            test: (NfcCompatibilityConfig) -> NfcCompatibilityTestResult?
        ): NfcCompatibilityReport? {
            val results = mutableListOf<NfcCompatibilityTestResult>()
            for (mode in NfcCompatibilityMode.values()) {
                val result = test(NfcCompatibilityConfig.forMode(mode)) ?: return null
                results += result
                if (result.staleTag) return NfcCompatibilityReport(results, null)
            }
            val best = results.filter { it.readOk && (!includeWrite || it.writeOk) }.maxByOrNull { it.score }
            return NfcCompatibilityReport(results, best?.mode)
        }
    }
}
