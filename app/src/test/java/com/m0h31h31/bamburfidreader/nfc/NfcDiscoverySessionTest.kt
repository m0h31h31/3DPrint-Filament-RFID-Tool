package com.m0h31h31.bamburfidreader.nfc

import com.m0h31h31.bamburfidreader.nfc.NfcDelivery.FOREGROUND_DISPATCH
import com.m0h31h31.bamburfidreader.nfc.NfcDelivery.READER
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NfcDiscoverySessionTest {
    private val session = NfcDiscoverySession()

    @Test
    fun switchingPreferenceStopsReaderBeforeAcquiringForegroundDispatch() {
        val driver = FakeDriver()
        val initial = session.restart(preferForegroundDispatch = false) { driver }
        assertEquals(NfcDiscoveryStatus.READY, initial)
        assertTrue(initial.available)

        val switched = session.restart(preferForegroundDispatch = true) {
            assertEquals(listOf("enable READER", "disable READER"), driver.calls)
            driver
        }
        assertEquals(NfcDiscoveryStatus.READY, switched)
        session.stop()
        assertEquals(
            listOf("enable READER", "disable READER", "enable FOREGROUND_DISPATCH", "disable FOREGROUND_DISPATCH"),
            driver.calls
        )
    }

    @Test
    fun readerFailureCleansUpBeforeDispatchAndRetriesReaderOnNextResume() {
        val first = FakeDriver(failEnable = setOf(READER))
        val fallback = session.restart(preferForegroundDispatch = false) { first }
        assertEquals(NfcDiscoveryStatus.FALLBACK_DISPATCH, fallback)
        assertTrue(fallback.available)
        assertEquals(listOf("enable READER", "disable READER", "enable FOREGROUND_DISPATCH"), first.calls)

        val recovered = FakeDriver()
        val resumed = session.restart(preferForegroundDispatch = false) { recovered }
        assertEquals(NfcDiscoveryStatus.READY, resumed)
        assertEquals("disable FOREGROUND_DISPATCH", first.calls.last())
        assertEquals(listOf("enable READER"), recovered.calls)
    }

    @Test
    fun dispatchFailureFallsBackToReaderEvenIfCleanupThrows() {
        val driver = FakeDriver(failEnable = setOf(FOREGROUND_DISPATCH), failDisable = true)
        val result = session.restart(preferForegroundDispatch = true) { driver }
        assertEquals(NfcDiscoveryStatus.FALLBACK_READER, result)
        assertTrue(result.available)
        session.stop()
        assertEquals(
            listOf("enable FOREGROUND_DISPATCH", "disable FOREGROUND_DISPATCH", "enable READER", "disable READER"),
            driver.calls
        )
    }

    @Test
    fun bothFailuresCleanUpEachAttemptAndLeaveNothingActive() {
        val driver = FakeDriver(failEnable = setOf(READER, FOREGROUND_DISPATCH))
        val result = session.restart(preferForegroundDispatch = false) { driver }
        assertEquals(NfcDiscoveryStatus.UNAVAILABLE, result)
        assertFalse(result.available)
        session.stop()
        assertEquals(
            listOf("enable READER", "disable READER", "enable FOREGROUND_DISPATCH", "disable FOREGROUND_DISPATCH"),
            driver.calls
        )
    }

    @Test
    fun stopIsIdempotentEvenWhenTheServiceFailsDuringDisable() {
        val driver = FakeDriver(failDisable = true)
        session.stop()
        session.restart(preferForegroundDispatch = false) { driver }
        session.stop()
        session.stop()
        assertEquals(listOf("enable READER", "disable READER"), driver.calls)
    }

    @Test
    fun missingAdapterReleasesPreviousRegistration() {
        val driver = FakeDriver()
        session.restart(preferForegroundDispatch = true) { driver }
        val result = session.restart(preferForegroundDispatch = true) { null }
        assertEquals(NfcDiscoveryStatus.NO_ADAPTER, result)
        assertFalse(result.available)
        session.stop()
        assertEquals(listOf("enable FOREGROUND_DISPATCH", "disable FOREGROUND_DISPATCH"), driver.calls)
    }

    @Test
    fun disabledAdapterDoesNotRegisterEitherMode() {
        val driver = FakeDriver(enabledCheck = { false })
        val result = session.restart(preferForegroundDispatch = false) { driver }
        assertEquals(NfcDiscoveryStatus.DISABLED, result)
        assertFalse(result.available)
        assertTrue(driver.calls.isEmpty())
    }

    @Test
    fun acquisitionExceptionIsTemporaryAndDoesNotChangePreference() {
        val result = session.restart(preferForegroundDispatch = true) { error("service down") }
        assertEquals(NfcDiscoveryStatus.UNAVAILABLE, result)
        val driver = FakeDriver()
        val resumed = session.restart(preferForegroundDispatch = true) { driver }
        assertEquals(NfcDiscoveryStatus.READY, resumed)
        assertEquals(listOf("enable FOREGROUND_DISPATCH"), driver.calls)
    }

    @Test
    fun enabledCheckExceptionReportsUnavailableWithoutRegistering() {
        val driver = FakeDriver(enabledCheck = { error("service down") })
        val result = session.restart(preferForegroundDispatch = false) { driver }
        assertEquals(NfcDiscoveryStatus.UNAVAILABLE, result)
        assertTrue(driver.calls.isEmpty())
    }

    private class FakeDriver(
        private val failEnable: Set<NfcDelivery> = emptySet(),
        private val failDisable: Boolean = false,
        private val enabledCheck: () -> Boolean = { true }
    ) : NfcDiscoveryDriver {
        val calls = mutableListOf<String>()
        override val enabled: Boolean get() = enabledCheck()

        override fun enable(delivery: NfcDelivery) {
            calls += "enable $delivery"
            check(delivery !in failEnable)
        }

        override fun disable(delivery: NfcDelivery) {
            calls += "disable $delivery"
            check(!failDisable)
        }
    }
}
