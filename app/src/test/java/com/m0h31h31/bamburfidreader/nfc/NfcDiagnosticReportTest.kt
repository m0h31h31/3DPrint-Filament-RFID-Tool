package com.m0h31h31.bamburfidreader.nfc

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NfcDiagnosticReportTest {
    private val device = NfcDiagnosticDevice("Test", "Demo 1", 35, "3.2.3")
    private val tag = NfcDiagnosticTag(nfcA = true, mifareClassic = true, hasUid = true)

    private fun report(vararg results: NfcDiagnosis) = NfcDiagnosticReport(
        device, NfcDiscoveryStatus.READY, NfcDelivery.READER, 10, tag,
        results.mapIndexed { i, result -> NfcDiagnosticAttempt(NfcCompatibilityMode.values()[i], result, 50L - i) }
    )

    @Test
    fun timeoutDoesNotMisdiagnoseUnsupportedHardware() {
        for ((state, expected) in listOf(
            NfcDiscoveryStatus.READY to NfcDiagnosis.NO_TAG,
            NfcDiscoveryStatus.FALLBACK_READER to NfcDiagnosis.NO_TAG,
            NfcDiscoveryStatus.FALLBACK_DISPATCH to NfcDiagnosis.NO_TAG,
            NfcDiscoveryStatus.NO_ADAPTER to NfcDiagnosis.NO_ADAPTER,
            NfcDiscoveryStatus.DISABLED to NfcDiagnosis.DISABLED,
            NfcDiscoveryStatus.UNAVAILABLE to NfcDiagnosis.UNAVAILABLE
        )) {
            val report = NfcDiagnosticReport(device, state, state.activeDelivery(false), 20_000)
            assertEquals(expected, report.outcome)
            assertFalse(report.toJson().getBoolean("tag_seen"))
            if (!state.available) assertEquals("NONE", report.toJson().getString("delivery"))
        }
        assertEquals(NfcDelivery.READER, NfcDiscoveryStatus.FALLBACK_READER.activeDelivery(true))
        assertEquals(NfcDelivery.FOREGROUND_DISPATCH, NfcDiscoveryStatus.FALLBACK_DISPATCH.activeDelivery(false))
    }

    @Test
    fun nfcAIsNotProofOfClassicSupport() {
        val report = NfcDiagnosticReport(
            device, NfcDiscoveryStatus.READY, NfcDelivery.FOREGROUND_DISPATCH, 150, tag.copy(mifareClassic = false)
        )
        assertEquals(NfcDiagnosis.NO_MIFARE, report.outcome)
        assertTrue(report.toJson().getBoolean("nfc_a"))
        assertTrue(report.toJson().getBoolean("tag_seen"))
        assertFalse(report.toJson().getBoolean("mifare_classic"))
        assertNull(report.suggestedMode)
    }

    @Test
    fun lostTagOverridesPreviousSuccessAndNeverSuggestsChangingModes() {
        val report = report(NfcDiagnosis.OK, NfcDiagnosis.TAG_LOST)
        assertEquals(NfcDiagnosis.TAG_LOST, report.outcome)
        assertNull(report.suggestedMode)
    }

    @Test
    fun distinguishesPartialReadFromSuccessfulReadAndReportsFurthestStage() {
        val partial = report(NfcDiagnosis.AUTH_FAILED, NfcDiagnosis.OK, NfcDiagnosis.OK)
        assertEquals(NfcDiagnosis.PARTIAL, partial.outcome)
        assertEquals(NfcCompatibilityMode.STABLE, partial.suggestedMode)
        assertEquals(NfcDiagnosis.OK, report(NfcDiagnosis.OK, NfcDiagnosis.OK, NfcDiagnosis.OK).outcome)
        assertEquals(
            NfcDiagnosis.READ_FAILED,
            report(NfcDiagnosis.READ_FAILED, NfcDiagnosis.AUTH_FAILED, NfcDiagnosis.CONNECT_FAILED).outcome
        )
    }

    @Test
    fun reportContainsOnlyAllowedFieldsAndNoRawErrorOrIdentifier() {
        val test = NfcCompatibilityTestResult(
            NfcCompatibilityMode.FAST, false, false, 71,
            message = "sensitive synthetic exception with UID and KeyA",
            failureStage = NfcReadFailureStage.AUTH
        )
        val json = NfcDiagnosticReport(
            device, NfcDiscoveryStatus.READY, NfcDelivery.READER, 700_000, tag,
            listOf(NfcDiagnosticAttempt.from(test))
        ).toJson()
        assertEquals(setOf(
            "schema_version", "manufacturer", "model", "sdk_int", "app_version", "delivery", "discovery",
            "tag_seen", "nfc_a", "mifare_classic", "outcome", "duration_ms", "modes"
        ), json.keys().asSequence().toSet())
        val attempt = json.getJSONArray("modes").getJSONObject(0)
        assertEquals(setOf("mode", "result", "duration_ms"), attempt.keys().asSequence().toSet())
        assertEquals("AUTH_FAILED", attempt.getString("result"))
        assertEquals(600_000L, json.getLong("duration_ms"))
        assertFalse(json.toString().contains("sensitive"))
        assertFalse(json.toString().contains("KeyA"))
    }
}
