package com.m0h31h31.bamburfidreader.nfc

import com.m0h31h31.bamburfidreader.NfcTagReader
import com.m0h31h31.bamburfidreader.RawTagReadFailureReason
import com.m0h31h31.bamburfidreader.RawTagReadResult
import com.m0h31h31.bamburfidreader.nfc.MifareClassicSession.NfcErrorKind
import com.m0h31h31.bamburfidreader.nfc.MifareClassicSession.successOrThrowIfStale
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class BambuMifareOperatorTest {
    @Test
    fun booleanAuthCallerOnlyRetriesOrdinaryFailure() {
        assertFalse(MifareClassicSession.AuthResult.Failure().successOrThrowIfStale())
        for (kind in listOf(NfcErrorKind.TAG_LOST, NfcErrorKind.TAG_OUT_OF_DATE)) {
            val error = runCatching {
                MifareClassicSession.AuthResult.StaleTag(kind).successOrThrowIfStale()
            }.exceptionOrNull()
            assertTrue(error is IOException)
            assertEquals(kind, MifareClassicSession.classifyError(requireNotNull(error)))
        }
    }

    @Test
    fun formatTrailerStagesUseDerivedKeyBThenResetToDefaultFf() {
        val derivedA = byteArrayOf(0x01, 0x02, 0x03, 0x04, 0x05, 0x06)
        val derivedB = byteArrayOf(0x0A, 0x0B, 0x0C, 0x0D, 0x0E, 0x0F)

        val stages = BambuFormatPlanner.trailerResetStages(derivedA, derivedB)

        assertArrayEquals(derivedB, stages[0].requiredKeyB)
        assertArrayEquals(
            byteArrayOf(
                0x01, 0x02, 0x03, 0x04, 0x05, 0x06,
                0xFF.toByte(), 0x07, 0x80.toByte(), 0x69,
                0x0A, 0x0B, 0x0C, 0x0D, 0x0E, 0x0F
            ),
            stages[0].trailer
        )
        assertArrayEquals(derivedB, stages[1].requiredKeyB)
        assertArrayEquals(BambuFormatPlanner.defaultFfTrailer(), stages[1].trailer)
    }

    @Test
    fun keyAAuthCannotResetBambuTrailer() {
        val keyAResult = MifareClassicSession.AuthResult.Success(
            keyType = MifareClassicSession.AuthKeyType.KEY_A,
            keyIndex = 0,
            attempt = 0
        )
        val keyBResult = MifareClassicSession.AuthResult.Success(
            keyType = MifareClassicSession.AuthKeyType.KEY_B,
            keyIndex = 0,
            attempt = 0
        )

        assertFalse(BambuFormatPlanner.canResetTrailer(keyAResult))
        assertTrue(BambuFormatPlanner.canResetTrailer(keyBResult))
    }

    @Test
    fun staleTagExceptionIsDetected() {
        val stale = SecurityException("Permission Denial: Tag (ID: 5A 34 EE 3B) is out of date")
        val unrelated = SecurityException("Permission Denial: missing permission")

        assertTrue(MifareClassicSession.isStaleTagException(stale))
        assertFalse(MifareClassicSession.isStaleTagException(unrelated))
    }

    @Test
    fun wrappedStaleTagKeepsTheOriginalCauseEvenWhenOuterErrorIsTransportRelated() {
        val expired = IOException("Transceive failed", SecurityException("Tag is out of date"))
        val lost = IllegalStateException("NFC operation failed", IOException("Tag was lost"))

        assertEquals(NfcErrorKind.TAG_OUT_OF_DATE, MifareClassicSession.classifyError(expired))
        assertEquals(NfcErrorKind.TAG_LOST, MifareClassicSession.classifyError(lost))
        assertTrue(MifareClassicSession.isStaleTagException(expired))
        assertTrue(MifareClassicSession.isStaleTagException(lost))
    }

    @Test
    fun transportErrorsAndUnrelatedSecurityErrorsDoNotRequireRetap() {
        val transceive = IOException("NFC failed", IOException("Transceive failed"))
        val timeout = IllegalStateException("NFC failed", IOException("timeout"))
        val denied = SecurityException("NFC tag service is out of date")

        assertEquals(NfcErrorKind.TRANSCEIVE_FAILED, MifareClassicSession.classifyError(transceive))
        assertEquals(NfcErrorKind.IO_ERROR, MifareClassicSession.classifyError(timeout))
        assertEquals(NfcErrorKind.OTHER, MifareClassicSession.classifyError(denied))
        listOf(transceive, timeout, denied).forEach {
            assertFalse(MifareClassicSession.isStaleTagException(it))
        }
    }

    @Test
    fun cyclicCausesDoNotHangNfcErrorClassification() {
        val error = IOException("timeout")
        error.initCause(IllegalStateException("wrapper", error))

        assertEquals(NfcErrorKind.IO_ERROR, MifareClassicSession.classifyError(error))
    }

    @Test
    fun rawReadPreservesStaleFlagAndKeepsUnsupportedSeparate() {
        val expired = NfcTagReader.toRawResult(
            BambuNfcResult.Failure("retap", staleTag = true)
        ) as RawTagReadResult.Failure
        val unsupported = NfcTagReader.toRawResult(
            BambuNfcResult.Failure("unsupported", BambuNfcFailureReason.MIFARE_UNSUPPORTED)
        ) as RawTagReadResult.Failure

        assertEquals(RawTagReadFailureReason.EXCEPTION, expired.reason)
        assertTrue(expired.staleTag)
        assertEquals("retap", expired.message)
        assertEquals(RawTagReadFailureReason.MIFARE_UNSUPPORTED, unsupported.reason)
        assertFalse(unsupported.staleTag)
    }
}
