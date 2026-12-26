package com.m0h31h31.bamburfidreader.nfc

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NfcCompatibilityReportTest {
    @Test
    fun lostTagStopsTestAndDiscardsEarlierSuccess() {
        val attempted = mutableListOf<NfcCompatibilityMode>()
        val report = NfcCompatibilityReport.run(includeWrite = true) {
            attempted += it.mode
            val stale = it.mode == NfcCompatibilityMode.BALANCED
            NfcCompatibilityTestResult(it.mode, true, !stale, 100, staleTag = stale)
        }!!
        assertEquals(listOf(NfcCompatibilityMode.FAST, NfcCompatibilityMode.BALANCED), attempted)
        assertTrue(report.staleTag)
        assertNull(report.recommended)
    }

    @Test
    fun cancellationDoesNotRecommendPartialResults() {
        val report = NfcCompatibilityReport.run(includeWrite = false) {
            if (it.mode == NfcCompatibilityMode.FAST) {
                NfcCompatibilityTestResult(it.mode, true, false, 30)
            } else null
        }
        assertNull(report)
    }

    @Test
    fun requiresVerifiedWriteOnlyForWriteTest() {
        fun test(config: NfcCompatibilityConfig) = NfcCompatibilityTestResult(
            config.mode, true, config.mode == NfcCompatibilityMode.STABLE,
            if (config.mode == NfcCompatibilityMode.FAST) 50 else 200
        )
        val write = NfcCompatibilityReport.run(includeWrite = true, ::test)!!
        assertEquals(NfcCompatibilityMode.STABLE, write.recommended)
        assertFalse(write.staleTag)

        val read = NfcCompatibilityReport.run(includeWrite = false) { test(it).copy(writeOk = false) }!!
        assertEquals(NfcCompatibilityMode.FAST, read.recommended)
        assertEquals(3, read.results.size)
        val unverified = NfcCompatibilityReport.run(includeWrite = true) { test(it).copy(writeOk = false) }!!
        assertNull(unverified.recommended)
    }
}
