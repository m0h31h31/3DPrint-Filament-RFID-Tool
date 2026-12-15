package com.m0h31h31.bamburfidreader.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.m0h31h31.bamburfidreader.AppLanguage
import com.m0h31h31.bamburfidreader.R
import com.m0h31h31.bamburfidreader.ui.components.AppAlertDialog
import com.m0h31h31.bamburfidreader.ui.components.AppIcons
import com.m0h31h31.bamburfidreader.ui.components.ModernSettingRow

@Composable
internal fun LanguageSetting(
    selected: AppLanguage,
    onSelect: (AppLanguage) -> Unit,
    modern: Boolean
) {
    var open by remember { mutableStateOf(false) }
    val title = stringResource(R.string.app_language)
    val summary = if (selected == AppLanguage.SYSTEM) {
        val active = AppLanguage.forLocale(LocalConfiguration.current.locales[0]) ?: AppLanguage.ENGLISH
        stringResource(R.string.app_language_automatic, stringResource(active.label))
    } else {
        stringResource(selected.label)
    }
    val action = Modifier.clickable(role = Role.Button) { open = true }
    if (modern) {
        ModernSettingRow(title, summary, action) {
            Icon(AppIcons.ChevronRight, contentDescription = null)
        }
    } else {
        Row(
            modifier = action.fillMaxWidth().heightIn(min = 48.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(title)
                Text(summary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
            }
            Icon(AppIcons.ChevronRight, contentDescription = null)
        }
    }
    if (open) {
        AppAlertDialog(
            onDismissRequest = { open = false },
            title = { Text(title) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()).selectableGroup()) {
                    AppLanguage.entries.forEach { language ->
                        Row(
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                                .selectable(
                                    selected = selected == language,
                                    role = Role.RadioButton,
                                    onClick = {
                                        open = false
                                        if (language != selected) onSelect(language)
                                    }
                                ),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(selected = selected == language, onClick = null)
                            Text(stringResource(language.label))
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { open = false }) { Text(stringResource(R.string.action_cancel)) }
            }
        )
    }
}
