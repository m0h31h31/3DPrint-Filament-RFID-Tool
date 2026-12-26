package com.m0h31h31.bamburfidreader.ui.screens

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.m0h31h31.bamburfidreader.R
import com.m0h31h31.bamburfidreader.ui.theme.BambuRfidReaderTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class NfcDiagnosticsDialogTest {
    @get:Rule val compose = createComposeRule()
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val state = mutableStateOf(NfcDiagnosticUiState())
    private val report = """{"result":"test"}"""
    private val destination = "feedback.example"
    private var starts = 0
    private var submissions = 0

    private fun show(initial: NfcDiagnosticUiState) {
        state.value = initial
        compose.setContent {
            BambuRfidReaderTheme {
                NfcDiagnosticsDialog(
                    state = state.value,
                    onStart = { starts++ },
                    onDismiss = {},
                    onSubmit = {
                        submissions++
                        // 与控制器同步切换到发送状态的行为保持一致。
                        state.value = state.value.copy(phase = NfcDiagnosticPhase.SENDING)
                    }
                )
            }
        }
    }

    private fun text(id: Int) = compose.onNodeWithText(context.getString(id))

    @Test
    fun startAndReviewWithoutDestinationNeverOffersSubmission() {
        show(NfcDiagnosticUiState())
        text(R.string.nfc_diag_privacy).assertExists()
        text(R.string.nfc_diag_start).performClick()
        compose.runOnIdle {
            assertEquals(1, starts)
            state.value = NfcDiagnosticUiState(NfcDiagnosticPhase.RESULT, report = report)
        }
        compose.onNodeWithText(report).assertIsDisplayed()
        text(R.string.nfc_diag_copy).assertExists()
        text(R.string.nfc_diag_submit).assertDoesNotExist()
        compose.runOnIdle { assertEquals(0, submissions) }
    }

    @Test
    fun cancelReturnsToPreviewAndOnlyConfirmationSubmitsOnce() {
        show(NfcDiagnosticUiState(NfcDiagnosticPhase.RESULT, report = report, destination = destination))
        text(R.string.nfc_diag_submit).performClick()
        text(R.string.nfc_diag_confirm).assertIsDisplayed()
        compose.onNodeWithText(context.getString(R.string.nfc_diag_destination, destination)).assertIsDisplayed()
        text(R.string.action_cancel).performClick()
        compose.onNodeWithText(report).assertIsDisplayed()
        compose.runOnIdle { assertEquals(0, submissions) }

        text(R.string.nfc_diag_submit).performClick()
        text(R.string.nfc_diag_confirm).assertIsDisplayed()
        compose.runOnIdle { assertEquals(0, submissions) }
        text(R.string.nfc_diag_submit).performClick()
        text(R.string.nfc_diag_confirm).assertDoesNotExist()
        text(R.string.nfc_diag_sending).assertExists()
        text(R.string.nfc_diag_submit).assertDoesNotExist()
        compose.runOnIdle {
            assertEquals(1, submissions)
            state.value = state.value.copy(phase = NfcDiagnosticPhase.SENT)
        }
        text(R.string.nfc_diag_sent).assertExists()
        text(R.string.nfc_diag_submit).assertDoesNotExist()
    }

    @Test
    fun failureRequiresExplicitConfirmationToRetry() {
        show(NfcDiagnosticUiState(NfcDiagnosticPhase.FAILED, report = report, destination = destination))
        text(R.string.nfc_diag_failed).assertExists()
        text(R.string.nfc_diag_submit).performClick()
        text(R.string.nfc_diag_confirm).assertIsDisplayed()
        compose.runOnIdle { assertEquals(0, submissions) }
        text(R.string.action_cancel).performClick()
        text(R.string.nfc_diag_confirm).assertDoesNotExist()
        compose.runOnIdle { assertEquals(0, submissions) }
    }

    @Test
    fun changedReportRequiresAnotherReview() {
        show(NfcDiagnosticUiState(NfcDiagnosticPhase.RESULT, report = report, destination = destination))
        text(R.string.nfc_diag_submit).performClick()
        text(R.string.nfc_diag_confirm).assertIsDisplayed()
        val replacement = """{"result":"updated"}"""
        compose.runOnIdle { state.value = state.value.copy(report = replacement) }
        text(R.string.nfc_diag_confirm).assertDoesNotExist()
        compose.onNodeWithText(replacement).assertIsDisplayed()
        compose.runOnIdle { assertEquals(0, submissions) }
    }
}
