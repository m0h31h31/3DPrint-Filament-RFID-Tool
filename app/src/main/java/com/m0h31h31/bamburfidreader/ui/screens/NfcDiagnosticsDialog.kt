package com.m0h31h31.bamburfidreader.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.m0h31h31.bamburfidreader.R
import com.m0h31h31.bamburfidreader.ui.components.AppAlertDialog
import com.m0h31h31.bamburfidreader.ui.components.AppCircularProgressIndicator

enum class NfcDiagnosticPhase { INTRO, WAITING, READING, RESULT, SENDING, SENT, FAILED }

data class NfcDiagnosticUiState(
    val phase: NfcDiagnosticPhase = NfcDiagnosticPhase.INTRO,
    val advice: String = "",
    val report: String = "",
    val destination: String = ""
)

@Composable
fun NfcDiagnosticsDialog(
    state: NfcDiagnosticUiState,
    onStart: () -> Unit,
    onDismiss: () -> Unit,
    onSubmit: () -> Unit
) {
    val phase = state.phase
    val canSubmit = (phase == NfcDiagnosticPhase.RESULT || phase == NfcDiagnosticPhase.FAILED) &&
        state.report.isNotBlank() && state.destination.isNotBlank()
    // Confirmation only applies to the specific report and destination the user reviewed.
    var confirming by remember(phase, state.report, state.destination) { mutableStateOf(false) }
    if (confirming && canSubmit) {
        AppAlertDialog(
            onDismissRequest = { confirming = false },
            title = { Text(stringResource(R.string.nfc_diag_confirm)) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = stringResource(R.string.nfc_diag_destination, state.destination),
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(stringResource(R.string.nfc_diag_privacy))
                }
            },
            dismissButton = {
                TextButton(onClick = { confirming = false }) { Text(stringResource(R.string.action_cancel)) }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (confirming) {
                        confirming = false
                        onSubmit()
                    }
                }) { Text(stringResource(R.string.nfc_diag_submit)) }
            }
        )
        return
    }

    val scanning = phase == NfcDiagnosticPhase.WAITING || phase == NfcDiagnosticPhase.READING
    AppAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.nfc_diag_title)) },
        text = {
            key(phase) {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    when (phase) {
                        NfcDiagnosticPhase.INTRO -> {
                            Text(stringResource(R.string.nfc_diag_intro))
                            Text(stringResource(R.string.nfc_diag_privacy))
                        }
                        NfcDiagnosticPhase.WAITING -> DiagnosticProgress(stringResource(R.string.nfc_diag_waiting))
                        NfcDiagnosticPhase.READING -> DiagnosticProgress(stringResource(R.string.nfc_diag_reading))
                        NfcDiagnosticPhase.SENDING -> DiagnosticProgress(stringResource(R.string.nfc_diag_sending))
                        NfcDiagnosticPhase.SENT -> Text(
                            stringResource(R.string.nfc_diag_sent),
                            color = MaterialTheme.colorScheme.primary
                        )
                        NfcDiagnosticPhase.FAILED -> Text(
                            stringResource(R.string.nfc_diag_failed),
                            color = MaterialTheme.colorScheme.error
                        )
                        NfcDiagnosticPhase.RESULT -> Unit
                    }
                    if (state.advice.isNotBlank()) Text(state.advice)
                    if (state.report.isNotBlank()) DiagnosticReport(state.report)
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(if (scanning) R.string.action_cancel else R.string.action_close))
            }
        },
        confirmButton = {
            when (phase) {
                NfcDiagnosticPhase.INTRO -> TextButton(onClick = onStart) {
                    Text(stringResource(R.string.nfc_diag_start))
                }
                NfcDiagnosticPhase.RESULT, NfcDiagnosticPhase.SENT, NfcDiagnosticPhase.FAILED -> {
                    TextButton(onClick = onStart) { Text(stringResource(R.string.nfc_diag_retry)) }
                    if (canSubmit) {
                        TextButton(onClick = { confirming = true }) {
                            Text(stringResource(R.string.nfc_diag_submit))
                        }
                    }
                }
                else -> Unit
            }
        }
    )
}

@Composable
private fun DiagnosticProgress(message: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        AppCircularProgressIndicator(modifier = Modifier.size(24.dp))
        Text(message)
    }
}

@Composable
private fun DiagnosticReport(report: String) {
    val context = LocalContext.current
    val title = stringResource(R.string.nfc_diag_report)
    var copyLabel by remember(report) { mutableStateOf(R.string.nfc_diag_copy) }
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(title, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
        TextButton(onClick = {
            copyLabel = try {
                val clipboard = checkNotNull(context.getSystemService(ClipboardManager::class.java))
                clipboard.setPrimaryClip(ClipData.newPlainText(title, report))
                R.string.nfc_diag_copied
            } catch (_: RuntimeException) {
                R.string.nfc_diag_copy_failed
            }
        }) { Text(stringResource(copyLabel)) }
    }
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = MaterialTheme.shapes.medium
    ) {
        SelectionContainer {
            Text(
                text = report,
                modifier = Modifier.padding(12.dp),
                style = MaterialTheme.typography.bodySmall,
                fontFamily = FontFamily.Monospace
            )
        }
    }
}
