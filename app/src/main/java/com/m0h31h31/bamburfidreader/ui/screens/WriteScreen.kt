package com.m0h31h31.bamburfidreader.ui.screens

import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.m0h31h31.bamburfidreader.R
import com.m0h31h31.bamburfidreader.nfc.NdefMusicPlatform
import com.m0h31h31.bamburfidreader.nfc.WifiNdefSecurity
import com.m0h31h31.bamburfidreader.ui.components.AppCircularProgressIndicator
import com.m0h31h31.bamburfidreader.ui.components.AppIcons
import com.m0h31h31.bamburfidreader.ui.components.NeuButton
import com.m0h31h31.bamburfidreader.ui.components.NeuPanel
import com.m0h31h31.bamburfidreader.ui.components.NeuTextField
import com.m0h31h31.bamburfidreader.ui.components.neuBackground

enum class NdefWriteType(
    @get:StringRes val labelRes: Int,
    @get:StringRes val descriptionRes: Int
) {
    URL(R.string.write_type_url, R.string.write_url_hint),
    PHONE(R.string.write_type_phone, R.string.write_phone_hint),
    WIFI(R.string.write_type_wifi, R.string.write_wifi_hint),
    APP(R.string.write_type_app, R.string.write_app_package_hint),
    DEEP_LINK(R.string.write_type_deep_link, R.string.write_deep_link_hint),
    MUSIC(R.string.write_type_music, R.string.write_music_hint)
}

data class NdefWriteRequest(
    val type: NdefWriteType,
    val url: String = "",
    val phone: String = "",
    val wifiSsid: String = "",
    val wifiPassword: String = "",
    val wifiSecurity: WifiNdefSecurity = WifiNdefSecurity.WPA2_PERSONAL,
    val appPackageName: String = "",
    val deepLink: String = "",
    val musicPlatform: NdefMusicPlatform = NdefMusicPlatform.NETEASE,
    val musicInput: String = ""
)

@OptIn(ExperimentalLayoutApi::class)
@Preview
@Composable
fun WriteScreen(
    statusMessage: String = "",
    writePending: Boolean = false,
    onStartNdefWrite: (NdefWriteRequest) -> Unit = {}
) {
    var selectedType by remember { mutableStateOf(NdefWriteType.URL) }
    var url by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var wifiSsid by remember { mutableStateOf("") }
    var wifiPassword by remember { mutableStateOf("") }
    var wifiSecurity by remember { mutableStateOf(WifiNdefSecurity.WPA2_PERSONAL) }
    var appPackageName by remember { mutableStateOf("") }
    var deepLink by remember { mutableStateOf("") }
    var musicPlatform by remember { mutableStateOf(NdefMusicPlatform.NETEASE) }
    var musicInput by remember { mutableStateOf("") }

    fun buildRequest(): NdefWriteRequest {
        return NdefWriteRequest(
            type = selectedType,
            url = url,
            phone = phone,
            wifiSsid = wifiSsid,
            wifiPassword = if (wifiSecurity == WifiNdefSecurity.OPEN) "" else wifiPassword,
            wifiSecurity = wifiSecurity,
            appPackageName = appPackageName,
            deepLink = deepLink,
            musicPlatform = musicPlatform,
            musicInput = musicInput
        )
    }

    Surface(
        modifier = Modifier.fillMaxSize().neuBackground(),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            NeuPanel(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(14.dp)
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(AppIcons.Nfc, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text(
                        text = stringResource(R.string.write_intro),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.write_type), style = MaterialTheme.typography.titleMedium)
                WriteTypeGrid(selectedType, enabled = !writePending, onSelect = { selectedType = it })
            }

            NeuPanel(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(16.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(stringResource(selectedType.labelRes), style = MaterialTheme.typography.titleLarge)
                        Text(
                            text = stringResource(selectedType.descriptionRes),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    when (selectedType) {
                        NdefWriteType.URL -> NeuTextField(
                            value = url,
                            onValueChange = { url = it },
                            modifier = Modifier.fillMaxWidth(),
                            enabled = !writePending,
                            label = stringResource(R.string.write_url_label)
                        )

                        NdefWriteType.PHONE -> NeuTextField(
                            value = phone,
                            onValueChange = { phone = it },
                            modifier = Modifier.fillMaxWidth(),
                            enabled = !writePending,
                            label = stringResource(R.string.write_phone_label)
                        )

                        NdefWriteType.APP -> {
                            NeuTextField(
                                value = appPackageName,
                                onValueChange = { appPackageName = it },
                                modifier = Modifier.fillMaxWidth(),
                                enabled = !writePending,
                                label = stringResource(R.string.write_app_package_label)
                            )
                            AppPackageGuide()
                        }

                        NdefWriteType.DEEP_LINK -> {
                            NeuTextField(
                                value = deepLink,
                                onValueChange = { deepLink = it },
                                modifier = Modifier.fillMaxWidth(),
                                enabled = !writePending,
                                label = stringResource(R.string.write_deep_link_label)
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    stringResource(R.string.write_deep_link_examples),
                                    style = MaterialTheme.typography.titleSmall
                                )
                                DeepLinkExample(
                                    title = stringResource(R.string.write_deep_link_example_bilibili),
                                    link = stringResource(R.string.write_deep_link_example_bilibili_uri),
                                    enabled = !writePending,
                                    onSelect = { deepLink = it }
                                )
                                DeepLinkExample(
                                    title = stringResource(R.string.write_deep_link_example_douyin),
                                    link = stringResource(R.string.write_deep_link_example_douyin_uri),
                                    enabled = !writePending,
                                    onSelect = { deepLink = it }
                                )
                            }
                        }

                        NdefWriteType.MUSIC -> {
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                NdefMusicPlatform.entries.forEach { platform ->
                                    FilterChip(
                                        selected = musicPlatform == platform,
                                        onClick = { musicPlatform = platform },
                                        label = { Text(stringResource(platform.labelRes)) },
                                        enabled = !writePending
                                    )
                                }
                            }
                            NeuTextField(
                                value = musicInput,
                                onValueChange = { musicInput = it },
                                modifier = Modifier.fillMaxWidth(),
                                singleLine = false,
                                enabled = !writePending,
                                label = stringResource(R.string.write_music_link_label)
                            )
                        }

                        NdefWriteType.WIFI -> {
                            NeuTextField(
                                value = wifiSsid,
                                onValueChange = { wifiSsid = it },
                                modifier = Modifier.fillMaxWidth(),
                                enabled = !writePending,
                                label = stringResource(R.string.write_wifi_ssid)
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = stringResource(R.string.write_wifi_security),
                                    style = MaterialTheme.typography.bodyMedium
                                )
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    WifiNdefSecurity.entries.forEach { security ->
                                        val label = when (security) {
                                            WifiNdefSecurity.WPA2_PERSONAL -> R.string.write_wifi_security_wpa2
                                            WifiNdefSecurity.WPA_PERSONAL -> R.string.write_wifi_security_wpa
                                            WifiNdefSecurity.OPEN -> R.string.write_wifi_security_open
                                        }
                                        FilterChip(
                                            selected = wifiSecurity == security,
                                            onClick = { wifiSecurity = security },
                                            label = { Text(stringResource(label)) },
                                            enabled = !writePending
                                        )
                                    }
                                }
                            }
                            if (wifiSecurity != WifiNdefSecurity.OPEN) {
                                NeuTextField(
                                    value = wifiPassword,
                                    password = true,
                                    onValueChange = { wifiPassword = it },
                                    modifier = Modifier.fillMaxWidth(),
                                    enabled = !writePending,
                                    label = stringResource(R.string.write_wifi_password)
                                )
                            }
                        }
                    }

                    NeuButton(
                        text = stringResource(R.string.write_start),
                        onClick = { onStartNdefWrite(buildRequest()) },
                        enabled = !writePending,
                        modifier = Modifier.fillMaxWidth(),
                        icon = AppIcons.Nfc
                    )

                    if (statusMessage.isNotBlank()) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (writePending) {
                                AppCircularProgressIndicator(modifier = Modifier.size(16.dp))
                            }
                            Text(
                                text = statusMessage,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WriteTypeGrid(
    selectedType: NdefWriteType,
    enabled: Boolean,
    onSelect: (NdefWriteType) -> Unit
) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val columns = if (maxWidth >= 540.dp) 3 else 2
        Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            NdefWriteType.entries.chunked(columns).forEach { types ->
                Row(
                    modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    types.forEach { type ->
                        WriteTypeCard(
                            type = type,
                            selected = selectedType == type,
                            enabled = enabled,
                            onClick = { onSelect(type) },
                            modifier = Modifier.weight(1f).fillMaxHeight()
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WriteTypeCard(
    type: NdefWriteType,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    val accent = if (selected) colors.primary else colors.onSurfaceVariant
    val icon = when (type) {
        NdefWriteType.URL -> AppIcons.Language
        NdefWriteType.PHONE -> AppIcons.Call
        NdefWriteType.WIFI -> AppIcons.Wifi
        NdefWriteType.APP -> AppIcons.GridView
        NdefWriteType.DEEP_LINK -> AppIcons.Link
        NdefWriteType.MUSIC -> AppIcons.MusicNote
    }
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.large,
        color = if (selected) colors.primary.copy(alpha = 0.10f) else colors.surface,
        border = BorderStroke(1.dp, if (selected) colors.primary else colors.outlineVariant)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .heightIn(min = 60.dp)
                .selectable(selected, enabled = enabled, role = Role.RadioButton, onClick = onClick)
                .padding(10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier.size(32.dp).background(accent.copy(alpha = 0.09f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp), tint = accent)
            }
            Text(stringResource(type.labelRes), Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
            if (selected) {
                Icon(AppIcons.Check, contentDescription = null, modifier = Modifier.size(15.dp), tint = accent)
            }
        }
    }
}

@Composable
private fun AppPackageGuide() {
    val colors = MaterialTheme.colorScheme
    val steps = listOf(
        R.string.write_app_package_step_open,
        R.string.write_app_package_step_details,
        R.string.write_app_package_step_copy
    )
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = colors.surfaceVariant.copy(alpha = 0.44f)
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.write_app_package_steps_title), style = MaterialTheme.typography.titleSmall)
            steps.forEachIndexed { index, step ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(
                        modifier = Modifier.size(21.dp).background(colors.primary.copy(alpha = 0.12f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Text((index + 1).toString(), style = MaterialTheme.typography.labelSmall, color = colors.primary)
                    }
                    Text(
                        stringResource(step),
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
            Text(
                stringResource(R.string.write_app_package_steps_note),
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun DeepLinkExample(title: String, link: String, enabled: Boolean, onSelect: (String) -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(
        onClick = { onSelect(link) },
        enabled = enabled,
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = colors.surfaceVariant.copy(alpha = 0.44f)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(title, style = MaterialTheme.typography.labelLarge)
                Text(
                    link,
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = FontFamily.Monospace,
                    color = colors.onSurfaceVariant
                )
            }
            Icon(AppIcons.ArrowUpward, contentDescription = null, modifier = Modifier.size(16.dp), tint = colors.primary)
        }
    }
}
