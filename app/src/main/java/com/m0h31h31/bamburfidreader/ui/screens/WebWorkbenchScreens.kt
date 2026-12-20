package com.m0h31h31.bamburfidreader.ui.screens

import android.annotation.SuppressLint
import android.content.res.Resources
import android.webkit.JavascriptInterface
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.viewinterop.AndroidView
import com.m0h31h31.bamburfidreader.R
import com.m0h31h31.bamburfidreader.localizeColorType
import com.m0h31h31.bamburfidreader.model.InventoryItem
import com.m0h31h31.bamburfidreader.model.NfcUiState
import com.m0h31h31.bamburfidreader.model.ReaderBrand
import com.m0h31h31.bamburfidreader.nfc.NfcCompatibilityMode
import com.m0h31h31.bamburfidreader.ui.theme.AppUiStyle
import com.m0h31h31.bamburfidreader.ui.theme.ThemeMode
import kotlin.math.roundToInt

private const val WEB_ORANGE = "#ff6a1a"

private class WorkbenchBridge(
    private val onAction: (String) -> Unit
) {
    @JavascriptInterface
    fun action(name: String) {
        onAction(name)
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun WorkbenchWebView(
    html: String,
    modifier: Modifier = Modifier,
    onAction: (String) -> Unit = {}
) {
    val currentOnAction = rememberUpdatedState(onAction)
    AndroidView(
        modifier = modifier,
        factory = { context ->
            WebView(context).apply {
                setBackgroundColor(android.graphics.Color.TRANSPARENT)
                webViewClient = WebViewClient()
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                settings.defaultTextEncodingName = "UTF-8"
                addJavascriptInterface(WorkbenchBridge { currentOnAction.value(it) }, "Workbench")
            }
        },
        update = { view ->
            view.loadDataWithBaseURL("https://app.local/", html, "text/html", "UTF-8", null)
        }
    )
}

@Composable
fun WebWorkbenchReaderScreen(
    state: NfcUiState,
    voiceStatus: String,
    readerBrand: ReaderBrand,
    onBrandChange: (ReaderBrand) -> Unit,
    onTrayOutbound: (String) -> Unit,
    onReportAnomaly: ((String) -> Unit)?,
    onMore: () -> Unit,
    modifier: Modifier = Modifier
) {
    WorkbenchWebView(
        html = LocalResources.current.buildReaderHtml(
            state, voiceStatus, readerBrand, localizeColorType(state.displayColorType, LocalContext.current)
        ),
        modifier = modifier,
        onAction = { action ->
            when (action) {
                "outbound" -> if (state.trayUidHex.isNotBlank()) onTrayOutbound(state.trayUidHex)
                "anomaly" -> if (state.uidHex.isNotBlank()) onReportAnomaly?.invoke(state.uidHex)
                "more" -> onMore()
                "brand:bambu" -> onBrandChange(ReaderBrand.BAMBU)
                "brand:creality" -> onBrandChange(ReaderBrand.CREALITY)
                "brand:snapmaker" -> onBrandChange(ReaderBrand.SNAPMAKER)
            }
        }
    )
}

@Composable
fun WebWorkbenchDataScreen(
    groups: Map<String, List<InventoryItem>>,
    mergeEnabled: Boolean,
    onToggleMerge: () -> Unit,
    modifier: Modifier = Modifier
) {
    WorkbenchWebView(
        html = LocalResources.current.buildDataHtml(groups, mergeEnabled),
        modifier = modifier,
        onAction = { action ->
            if (action == "toggleMerge") onToggleMerge()
        }
    )
}

@Composable
fun WebWorkbenchMiscScreen(
    statusText: String,
    uiStyle: AppUiStyle,
    onUiStyleChange: (AppUiStyle) -> Unit,
    themeMode: ThemeMode,
    onThemeModeChange: (ThemeMode) -> Unit,
    readAllSectors: Boolean,
    onReadAllSectorsChange: (Boolean) -> Unit,
    saveKeysToFile: Boolean,
    onSaveKeysToFileChange: (Boolean) -> Unit,
    nfcCompatibilityMode: NfcCompatibilityMode,
    onNfcCompatibilityModeChange: (NfcCompatibilityMode) -> Unit,
    bambuTagEnabled: Boolean,
    onBambuTagEnabledChange: (Boolean) -> Unit,
    crealityEnabled: Boolean,
    onCrealityEnabledChange: (Boolean) -> Unit,
    snapmakerTagEnabled: Boolean,
    onSnapmakerTagEnabledChange: (Boolean) -> Unit,
    inventoryEnabled: Boolean,
    onInventoryEnabledChange: (Boolean) -> Unit,
    autoDetectBrand: Boolean,
    onAutoDetectBrandChange: (Boolean) -> Unit,
    onClearFuid: () -> Unit,
    onBackupDatabase: () -> Unit,
    onImportDatabase: () -> Unit,
    onSelectImportTagPackage: () -> Unit,
    modifier: Modifier = Modifier
) {
    WorkbenchWebView(
        html = LocalResources.current.buildMiscHtml(
            statusText = statusText,
            uiStyle = uiStyle,
            themeMode = themeMode,
            readAllSectors = readAllSectors,
            saveKeysToFile = saveKeysToFile,
            nfcCompatibilityMode = nfcCompatibilityMode,
            bambuTagEnabled = bambuTagEnabled,
            crealityEnabled = crealityEnabled,
            snapmakerTagEnabled = snapmakerTagEnabled,
            inventoryEnabled = inventoryEnabled,
            autoDetectBrand = autoDetectBrand
        ),
        modifier = modifier,
        onAction = { action ->
            when (action) {
                "style:web" -> onUiStyleChange(AppUiStyle.MODERN_WORKBENCH)
                "style:compose" -> onUiStyleChange(AppUiStyle.MODERN_WORKBENCH_COMPOSE)
                "style:neumorphic" -> onUiStyleChange(AppUiStyle.NEUMORPHIC)
                "theme:system" -> onThemeModeChange(ThemeMode.SYSTEM)
                "theme:light" -> onThemeModeChange(ThemeMode.LIGHT)
                "theme:dark" -> onThemeModeChange(ThemeMode.DARK)
                "readAll" -> onReadAllSectorsChange(!readAllSectors)
                "saveKeys" -> onSaveKeysToFileChange(!saveKeysToFile)
                "nfc:fast" -> onNfcCompatibilityModeChange(NfcCompatibilityMode.FAST)
                "nfc:balanced" -> onNfcCompatibilityModeChange(NfcCompatibilityMode.BALANCED)
                "nfc:stable" -> onNfcCompatibilityModeChange(NfcCompatibilityMode.STABLE)
                "feature:bambu" -> onBambuTagEnabledChange(!bambuTagEnabled)
                "feature:creality" -> onCrealityEnabledChange(!crealityEnabled)
                "feature:snapmaker" -> onSnapmakerTagEnabledChange(!snapmakerTagEnabled)
                "feature:inventory" -> onInventoryEnabledChange(!inventoryEnabled)
                "feature:autoDetect" -> onAutoDetectBrandChange(!autoDetectBrand)
                "format" -> onClearFuid()
                "backup" -> onBackupDatabase()
                "importDb" -> onImportDatabase()
                "importPackage" -> onSelectImportTagPackage()
            }
        }
    )
}

private fun Resources.htmlText(@StringRes id: Int, vararg args: Any): String =
    (if (args.isEmpty()) getString(id) else getString(id, *args)).esc()

private fun Resources.buildReaderHtml(
    state: NfcUiState,
    voiceStatus: String,
    readerBrand: ReaderBrand,
    colorType: String
): String {
    val title = state.displayDetailedType.ifBlank { state.displayType }.ifBlank { getString(R.string.web_sample_pla_basic) }
    val subtitle = listOf(
        state.displayColorName.ifBlank { getString(R.string.web_sample_jade_white) },
        state.displayFilaColorCode.ifBlank { state.displayColorCode }
    ).filter { it.isNotBlank() }.joinToString(" - ")
    val uid = state.uidHex.ifBlank { getString(R.string.web_sample_card_uid) }
    val total = state.totalWeightGrams.takeIf { it > 0 } ?: 1000
    val grams = state.remainingGrams.takeIf { it > 0 }
        ?: (total * state.remainingPercent.coerceIn(0f, 100f) / 100f).roundToInt().takeIf { it > 0 }
        ?: total
    val percent = if (total > 0) grams * 100f / total else state.remainingPercent
    val color = state.displayColors.firstOrNull()?.toCssColor() ?: "#f8f7f2"
    val brandTabs = listOf(
        Triple("brand:bambu", "▥ ${getString(R.string.format_brand_bambu)}", ReaderBrand.BAMBU),
        Triple("brand:creality", "△ ${getString(R.string.format_brand_creality)}", ReaderBrand.CREALITY),
        Triple("brand:snapmaker", getString(R.string.config_snapmaker_feature), ReaderBrand.SNAPMAKER)
    )
    // NfcTagProcessor uses the same resource IDs for labels and localizes the color type.
    fun detail(icon: String, @StringRes labelId: Int, fallback: String): String {
        val label = getString(labelId)
        val value = state.secondaryFields.firstOrNull { it.label == label }?.value.orEmpty().ifBlank { fallback }
        return """<div class="row"><span class="ico">$icon</span><span>${label.esc()}</span><b>${value.esc()}</b></div>"""
    }
    return page(
        body = """
        <main class="screen reader">
          <section class="topline">
            <div class="status"><span class="check">✓</span><b>${state.status.ifBlank { getString(R.string.status_read_success) }.esc()}</b></div>
            <button class="voice">${voiceStatus.esc()}</button>
          </section>
          <section class="card hero-card">
            <div class="hero-top">
              <div class="swatch" style="background:$color"></div>
              <div class="material">
                <h1>${title.esc()}</h1>
                <p>${subtitle.esc()}</p>
                <span class="uid">▣ ${htmlText(R.string.reader_card_uid)} ${uid.esc()}</span>
              </div>
              <button class="mini" onclick="Workbench.action('outbound')">⇧ ${htmlText(R.string.reader_outbound)}</button>
            </div>
            <div class="dash"></div>
            <div class="remaining">
              <div><span>${htmlText(R.string.label_remaining)}</span><strong>${htmlText(R.string.format_percent_decimal, percent)}</strong></div>
              <p>${htmlText(R.string.cloud_filament_weight, grams, total)}</p>
            </div>
            <div class="bar"><i style="width:${percent.coerceIn(0f, 100f)}%"></i></div>
            <div class="stepper"><button>−</button><b>$grams</b><span>${htmlText(R.string.unit_grams)}</span><button class="plus">+</button></div>
          </section>
          <section class="actions">
            <button class="primary" onclick="Workbench.action('outbound')">⇲ ${htmlText(R.string.reader_outbound)}</button>
            <button class="danger" onclick="Workbench.action('anomaly')">⚠ ${htmlText(R.string.anomaly_report_button)}</button>
            <button onclick="Workbench.action('more')">⊙ ${htmlText(R.string.action_more)}</button>
          </section>
          <section class="segments">
            ${brandTabs.joinToString("") { (action, label, brand) ->
                """<button class="${if (readerBrand == brand) "active" else ""}" data-action="${action.esc()}" onclick="Workbench.action(this.dataset.action)">${label.esc()}</button>"""
            }}
          </section>
          <section class="card details">
            <header><h2>${htmlText(R.string.reader_filament_detail_title)}</h2><button>▣ ${htmlText(R.string.reader_action_copy)}</button></header>
            ${detail("⌑", R.string.reader_card_uid, uid)}
            ${detail("◌", R.string.field_color_type, colorType.ifBlank { getString(R.string.color_type_single) })}
            ${detail("▣", R.string.field_spool_weight, getString(R.string.data_remaining_grams_format, total))}
            ${detail("◉", R.string.field_filament_diameter, getString(R.string.cloud_filament_diameter))}
            ${detail("≋", R.string.field_drying_temp, getString(R.string.cloud_ams_temp, 55.toString()))}
            ${detail("⊥", R.string.field_max_hotend_temp, getString(R.string.cloud_ams_temp, 230.toString()))}
            ${detail("□", R.string.field_production_date, getString(R.string.web_sample_production_date))}
          </section>
        </main>
        """
    )
}

private fun Resources.buildDataHtml(groups: Map<String, List<InventoryItem>>, mergeEnabled: Boolean): String {
    val allItems = groups.values.flatten()
    val firstGroupName = groups.keys.firstOrNull() ?: getString(R.string.web_sample_pla_basic)
    val items = groups[firstGroupName].orEmpty().ifEmpty { allItems }
    val cards = items.take(35).mapIndexed { index, item ->
        val color = item.colorValues.firstOrNull()?.toCssColor() ?: item.colorCode.toCssColor()
        val badge = if (mergeEnabled) (index * 17 % 320 + 5).toString() else ""
        """
        <article class="color-card">
          <div class="color" style="background:$color"></div>
          ${if (badge.isNotBlank()) """<em>$badge</em>""" else ""}
          <strong>${item.resolvedColorName().ifBlank { getString(R.string.reader_label_color) }.esc()}</strong>
          <span>${item.filaColorCode.ifBlank { item.colorCode }.esc()}</span>
          <small>${item.trayUid.takeLast(2).ifBlank { getString(R.string.web_sample_tray_suffix) }.esc()}</small>
        </article>
        """
    }.joinToString("")
    return page(
        body = """
        <main class="screen data">
          <section class="search"><span>⌕</span><input placeholder="${htmlText(R.string.data_search_placeholder)}"/><button>☰</button></section>
          <section class="stats"><b>▨ ${htmlText(R.string.data_total_count)} <i>${allItems.size}</i></b><span></span><b>▽ ${htmlText(R.string.data_current_filter)} <i>${items.size}</i></b></section>
          <section class="chips">
            <button class="active">${htmlText(R.string.web_sample_pla_basic)}</button>
            <button>${htmlText(R.string.web_sample_pla_matte)}</button>
            <button>${htmlText(R.string.web_sample_petg_hf)}</button>
            <button>${htmlText(R.string.web_sample_abs)}</button>
          </section>
          <section class="card palette">
            <header><h1>▨ ${htmlText(R.string.data_group_title_format, firstGroupName, items.size)}</h1><b>⌃</b></header>
            <div class="grid">$cards</div>
          </section>
          <section class="notice">
            <h2>⚠ ${htmlText(R.string.tag_write_notice_title)}</h2>
            <p>${htmlText(R.string.tag_write_notice_1)}</p>
            <p>${htmlText(R.string.tag_write_notice_2)}</p>
            <p>${htmlText(R.string.tag_write_notice_3)}</p>
            <p><b>${htmlText(R.string.tag_write_notice_4)}</b></p>
          </section>
          <section class="bottom-actions">
            <button>▭ ${htmlText(R.string.tag_start_write)}</button>
            <button class="primary">✎ ${htmlText(R.string.tag_cuid_change)}</button>
          </section>
        </main>
        """
    )
}

private fun Resources.buildMiscHtml(
    statusText: String,
    uiStyle: AppUiStyle,
    themeMode: ThemeMode,
    readAllSectors: Boolean,
    saveKeysToFile: Boolean,
    nfcCompatibilityMode: NfcCompatibilityMode,
    bambuTagEnabled: Boolean,
    crealityEnabled: Boolean,
    snapmakerTagEnabled: Boolean,
    inventoryEnabled: Boolean,
    autoDetectBrand: Boolean
): String {
    fun switch(on: Boolean, action: String) =
        """<button class="switch ${if (on) "on" else ""}" data-action="${action.esc()}" onclick="Workbench.action(this.dataset.action)"><i></i></button>"""
    fun seg(action: String, @StringRes label: Int, selected: Boolean) =
        """<button class="${if (selected) "active" else ""}" data-action="${action.esc()}" onclick="Workbench.action(this.dataset.action)">${htmlText(label)}</button>"""
    fun feature(@StringRes title: Int, @StringRes subtitle: Int, on: Boolean, action: String) =
        """<div class="setting"><div><b>${htmlText(title)}</b><span>${htmlText(subtitle)}</span></div>${switch(on, action)}</div>"""
    val selectedTheme = when (themeMode) {
        ThemeMode.SYSTEM -> R.string.misc_theme_mode_system
        ThemeMode.LIGHT -> R.string.misc_theme_mode_light
        ThemeMode.DARK -> R.string.misc_theme_mode_dark
    }
    return page(
        body = """
        <main class="screen misc">
          <header class="misc-head"><div><h1>${htmlText(R.string.tab_misc)}</h1><p>${htmlText(R.string.misc_modern_subtitle)}</p></div><b>⚙</b></header>
          <section class="status-banner"><span></span><b>${statusText.ifBlank { getString(R.string.misc_status_idle) }.esc()}</b><i>◉</i></section>
          <section class="card config"><h2>◉ ${htmlText(R.string.misc_modern_section_appearance)}</h2>
            <div class="setting">
              <div><b>${htmlText(R.string.misc_ui_style)}</b><span>${htmlText(R.string.misc_modern_style_hint)}</span></div>
              <div class="seg">
                ${seg("style:web", R.string.web_style_web, uiStyle == AppUiStyle.MODERN_WORKBENCH)}
                ${seg("style:compose", R.string.misc_ui_style_modern_compose, uiStyle == AppUiStyle.MODERN_WORKBENCH_COMPOSE)}
                ${seg("style:neumorphic", R.string.misc_ui_style_neumorphism, uiStyle == AppUiStyle.NEUMORPHIC)}
              </div>
            </div>
            <div class="setting">
              <div><b>${htmlText(R.string.misc_theme_mode)}</b><span>${htmlText(selectedTheme)}</span></div>
              <div class="seg">
                ${seg("theme:system", R.string.misc_theme_mode_system, themeMode == ThemeMode.SYSTEM)}
                ${seg("theme:light", R.string.misc_theme_mode_light, themeMode == ThemeMode.LIGHT)}
                ${seg("theme:dark", R.string.misc_theme_mode_dark, themeMode == ThemeMode.DARK)}
              </div>
            </div>
            <div class="setting"><div><b>${htmlText(R.string.misc_color_palette)}</b><span>${htmlText(R.string.palette_orange)}</span></div><span class="orange-dot"></span></div>
          </section>
          <section class="card config"><h2>)) ${htmlText(R.string.misc_modern_section_nfc)}</h2>
            ${feature(R.string.misc_read_all_sectors, R.string.misc_read_all_sectors_desc, readAllSectors, "readAll")}
            ${feature(R.string.misc_save_keys, R.string.misc_save_keys_desc, saveKeysToFile, "saveKeys")}
            <div class="setting">
              <div><b>${htmlText(R.string.nfc_compat_mode_title)}</b><span>${htmlText(R.string.nfc_compat_mode_short_desc)}</span></div>
              <div class="seg">
                ${seg("nfc:fast", R.string.nfc_compat_mode_fast, nfcCompatibilityMode == NfcCompatibilityMode.FAST)}
                ${seg("nfc:balanced", R.string.nfc_compat_mode_balanced, nfcCompatibilityMode == NfcCompatibilityMode.BALANCED)}
                ${seg("nfc:stable", R.string.nfc_compat_mode_stable, nfcCompatibilityMode == NfcCompatibilityMode.STABLE)}
              </div>
            </div>
          </section>
          <section class="card config"><h2>▦ ${htmlText(R.string.misc_modern_section_features)}</h2>
            ${feature(R.string.config_bambu_feature, R.string.config_bambu_feature_desc, bambuTagEnabled, "feature:bambu")}
            ${feature(R.string.config_creality_feature, R.string.config_creality_feature_desc, crealityEnabled, "feature:creality")}
            ${feature(R.string.config_snapmaker_feature, R.string.config_snapmaker_feature_desc, snapmakerTagEnabled, "feature:snapmaker")}
            ${feature(R.string.config_inventory_feature, R.string.config_inventory_feature_desc, inventoryEnabled, "feature:inventory")}
            ${feature(R.string.config_auto_detect_brand, R.string.config_auto_detect_brand_desc, autoDetectBrand, "feature:autoDetect")}
          </section>
          <section class="card config maintenance"><h2>◎ ${htmlText(R.string.misc_modern_section_data)}</h2>
            <button onclick="Workbench.action('format')">◇<b>${htmlText(R.string.misc_format_tag)}</b><span>${htmlText(R.string.misc_format_tag_desc)}</span></button>
            <button onclick="Workbench.action('importPackage')">⇩<b>${htmlText(R.string.misc_import_tag_package)}</b><span>${htmlText(R.string.misc_import_tag_package_desc)}</span></button>
            <button onclick="Workbench.action('backup')">◎<b>${htmlText(R.string.action_backup_db)}</b><span>${htmlText(R.string.action_backup_db_desc)}</span></button>
            <button onclick="Workbench.action('importDb')">⇧<b>${htmlText(R.string.action_import_db)}</b><span>${htmlText(R.string.action_import_db_desc)}</span></button>
          </section>
        </main>
        """
    )
}

private fun Resources.page(body: String): String = """
<!doctype html>
<html lang="${configuration.locales[0].toLanguageTag().esc()}" dir="${if (configuration.layoutDirection == android.view.View.LAYOUT_DIRECTION_RTL) "rtl" else "ltr"}">
<head>
<meta charset="utf-8"/>
<meta name="viewport" content="width=device-width,initial-scale=1,maximum-scale=1,user-scalable=no"/>
<style>
*{box-sizing:border-box;-webkit-tap-highlight-color:transparent} body{margin:0;background:#fbfaf9;color:#172033;font-family:-apple-system,BlinkMacSystemFont,"Segoe UI","Noto Sans SC",sans-serif}.screen{padding:18px 16px 24px}.card{background:white;border:1px solid #e4e7ec;border-radius:18px;box-shadow:0 8px 24px rgba(20,25,35,.07)}button{font:inherit;border:0;background:white;color:#172033}.topline{display:flex;align-items:center;justify-content:space-between;margin:8px 6px 18px}.status{display:flex;align-items:center;gap:12px;font-size:22px}.check{display:grid;place-items:center;width:24px;height:24px;border-radius:50%;background:#16a34a;color:white;font-weight:800}.voice{border:1px solid #d9dee7;border-radius:999px;padding:10px 16px;font-weight:700}.hero-card{padding:20px 18px}.hero-top{display:flex;gap:18px;align-items:flex-start}.swatch{width:82px;height:82px;border-radius:14px;border:1px solid #dedede}.material{flex:1}.material h1{margin:6px 0 8px;font-size:28px;line-height:1;font-weight:800}.material p{margin:0 0 12px;font-size:19px;color:#475569}.uid{display:inline-block;border:1px solid #e1e5ea;border-radius:8px;padding:6px 10px;color:#697386;background:#fafafa}.mini{color:$WEB_ORANGE;background:#fff1ea;border-radius:12px;padding:9px 12px;font-weight:800}.dash{border-top:1px dashed #d8dde5;margin:22px 0}.remaining{display:flex;justify-content:space-between;align-items:flex-end}.remaining span{display:block;color:#697386;margin-bottom:4px}.remaining strong{font-size:34px;color:$WEB_ORANGE}.remaining small{font-size:20px}.remaining p{color:#697386}.bar{height:8px;background:#e9edf3;border-radius:999px;overflow:hidden}.bar i{display:block;height:100%;background:$WEB_ORANGE;border-radius:999px}.stepper{display:grid;grid-template-columns:50px 1fr 50px 50px;align-items:center;border:1px solid #dde3ea;border-radius:14px;margin-top:22px;height:58px;text-align:center}.stepper button{margin:8px;border:1px solid #d8dee8;border-radius:10px;height:42px;font-size:28px}.stepper b{font-size:24px}.stepper .plus{color:$WEB_ORANGE;border-color:$WEB_ORANGE}.actions,.segments,.bottom-actions{display:grid;grid-template-columns:repeat(3,1fr);gap:10px;margin-top:14px}.actions button,.segments button,.bottom-actions button{height:54px;border:1px solid #dfe4ea;border-radius:12px;font-weight:800;font-size:17px}.actions .primary,.bottom-actions .primary{background:$WEB_ORANGE;color:white;border-color:$WEB_ORANGE}.actions .danger{color:#ef342c}.segments{border:1px solid #dfe4ea;border-radius:14px;padding:4px;gap:4px}.segments button{height:46px;border-color:transparent;color:#5f6875}.segments .active{background:#fff1ea;color:$WEB_ORANGE;border-color:$WEB_ORANGE}.details{margin-top:18px;padding:16px}.details header,.palette header{display:flex;justify-content:space-between;align-items:center}.details h2,.palette h1{margin:0;font-size:20px}.details header button{color:$WEB_ORANGE;font-weight:800}.row{display:grid;grid-template-columns:34px 1fr auto;gap:8px;align-items:center;padding:15px 0;border-top:1px solid #e6e9ee}.row:first-of-type{border-top:0}.row span{color:#697386}.row b{font-size:17px}.search{display:grid;grid-template-columns:1fr 42px;gap:14px;align-items:center}.search>span{position:absolute;margin-left:16px;font-size:24px}.search input{height:54px;border:1px solid #dfe4ea;border-radius:16px;padding:0 18px 0 48px;font-size:19px;background:white}.search button{font-size:24px}.stats{display:flex;justify-content:center;gap:30px;padding:22px 0 18px}.stats span{width:1px;background:#d4d8df}.stats i{color:$WEB_ORANGE;font-style:normal;margin-left:8px}.chips{display:grid;grid-template-columns:repeat(4,1fr);gap:12px;margin-bottom:14px}.chips button{height:46px;border:1px solid #dfe4ea;border-radius:999px;font-size:17px}.chips .active{border-color:$WEB_ORANGE;color:$WEB_ORANGE}.palette{padding:16px}.grid{display:grid;grid-template-columns:repeat(5,1fr);gap:14px;margin-top:14px}.color-card{position:relative;height:112px;border:1px solid #e5e8ef;border-radius:10px;overflow:hidden;text-align:center;background:white}.color-card .color{height:58px}.color-card em{position:absolute;right:3px;top:3px;background:rgba(20,25,35,.82);color:white;border-radius:999px;min-width:26px;padding:2px 5px;font-style:normal}.color-card strong{display:block;margin-top:5px;font-size:14px}.color-card span,.color-card small{display:block;font-size:12px}.notice{margin-top:14px;border:1px solid #e4e7ec;border-radius:14px;background:white;padding:13px 18px}.notice h2{color:$WEB_ORANGE;font-size:18px}.notice p{margin:7px 0}.notice b{color:$WEB_ORANGE}.bottom-actions{grid-template-columns:1fr 1fr}.misc-head{display:flex;justify-content:space-between;align-items:flex-start;margin:6px 10px 22px}.misc-head h1{font-size:34px;margin:0}.misc-head p{margin:6px 0;color:#697386;font-size:17px}.misc-head>b{color:$WEB_ORANGE;font-size:32px}.status-banner{display:flex;align-items:center;gap:12px;border:1px solid #ffd2bf;background:#fff9f5;border-radius:15px;padding:14px 16px;color:$WEB_ORANGE}.status-banner span,.orange-dot{width:18px;height:18px;border-radius:50%;background:$WEB_ORANGE;display:inline-block}.status-banner b{flex:1}.config{padding:14px;margin-top:14px}.config h2{font-size:20px;margin:0 0 12px}.setting{display:flex;align-items:center;justify-content:space-between;gap:12px;border-top:1px solid #f0e3dc;padding:12px 2px}.setting:first-of-type{border-top:0}.setting b{display:block;font-size:17px}.setting span{display:block;color:#697386}.seg{display:flex;border:1px solid #dde3ea;border-radius:10px;overflow:hidden}.seg button{padding:9px 14px;border-left:1px solid #dde3ea;color:#697386}.seg button:first-child{border-left:0}.seg .active{background:$WEB_ORANGE;color:white}.switch{width:46px;height:26px;border-radius:999px;background:#e5e7eb;padding:3px}.switch i{display:block;width:20px;height:20px;background:white;border-radius:50%}.switch.on{background:$WEB_ORANGE}.switch.on i{margin-left:20px}.maintenance{display:grid;grid-template-columns:1fr 1fr;gap:10px}.maintenance h2{grid-column:1/-1}.maintenance button{height:78px;border:1px solid #ffe0d2;border-radius:12px;color:$WEB_ORANGE;display:grid;grid-template-columns:38px 1fr;grid-template-rows:1fr 1fr;text-align:left;align-items:center;padding:12px}.maintenance button>b{color:#172033}.maintenance button>span{color:#697386}
body{overflow-wrap:anywhere}.hero-top,.setting,.seg{flex-wrap:wrap}.setting>div:first-child{flex:1 1 12em}.switch,.orange-dot{flex-shrink:0}.search input{min-width:0}.actions button,.bottom-actions button,.segments button,.chips button,.maintenance button,.color-card{height:auto;min-height:46px}.maintenance button>span{grid-column:1/-1}.maintenance button{grid-template-rows:auto auto}.color-card{min-height:112px}
[dir=rtl] .search>span{margin:0 16px 0 0}
[dir=rtl] .search input{padding:0 48px 0 18px}
[dir=rtl] .stats i{margin:0 8px 0 0}
[dir=rtl] .switch.on i{margin:0 20px 0 0}
[dir=rtl] .maintenance button{text-align:right}
[dir=rtl] .seg button{border-left:0}
[dir=rtl] .seg button+button{border-right:1px solid #dde3ea}
.uid{direction:ltr;unicode-bidi:isolate}
</style>
</head>
<body>$body</body>
</html>
"""

private fun String.esc(): String = replace("&", "&amp;")
    .replace("<", "&lt;")
    .replace(">", "&gt;")
    .replace("\"", "&quot;")
    .replace("'", "&#39;")

private fun String.toCssColor(): String {
    val raw = trim().removePrefix("#")
    if ((raw.length !in 3..4 && raw.length != 6 && raw.length != 8) || raw.any { it !in "0123456789ABCDEFabcdef" }) return "#f8f7f2"
    return "#" + raw.take(6)
}
