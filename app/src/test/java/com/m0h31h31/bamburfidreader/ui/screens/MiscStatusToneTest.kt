package com.m0h31h31.bamburfidreader.ui.screens

import com.m0h31h31.bamburfidreader.R
import org.junit.Assert.assertEquals
import org.junit.Test

class MiscStatusToneTest {
    private fun label(id: Int) = when (id) {
        R.string.nfc_compat_success_format -> "NFC 兼容性测试成功，推荐并已应用：%1\$s。%2\$s"
        R.string.nfc_compat_write_no_reliable_mode_format -> "NFC 写入兼容性测试未找到可靠写入模式；只读可用。%1\$s"
        else -> ""
    }

    @Test
    fun nfcCompatibilityWriteSuccessUsesSuccessTone() {
        val message = "NFC 兼容性测试成功，推荐并已应用：稳定。快速:读OK/写OK 120ms"

        assertEquals(StatusTone.SUCCESS, resolveStatusTone(message, ::label))
    }

    @Test
    fun nfcCompatibilityWriteFailureDoesNotUseSuccessTone() {
        val message = "NFC 写入兼容性测试未找到可靠写入模式；只读可用。快速:读OK/写失败 120ms"

        assertEquals(StatusTone.ERROR, resolveStatusTone(message, ::label))
    }

    @Test
    fun japaneseSuccessMayContainAnIndividualFailure() {
        val tone = resolveStatusTone("推奨モードは安定です。高速モードで失敗") {
            if (it == R.string.nfc_compat_success_format) "推奨モードは%1\$sです。%2\$s" else ""
        }
        assertEquals(StatusTone.SUCCESS, tone)
    }

    @Test
    fun arbitraryMessagesAreNotClassifiedByKeywords() {
        assertEquals(StatusTone.INFO, resolveStatusTone("error-success-完成.txt", ::label))
    }
}
