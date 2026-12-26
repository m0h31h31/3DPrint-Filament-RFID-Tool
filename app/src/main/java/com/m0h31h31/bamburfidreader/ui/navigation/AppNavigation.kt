package com.m0h31h31.bamburfidreader.ui.navigation

import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.tooling.preview.Preview
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.m0h31h31.bamburfidreader.model.NfcUiState
import com.m0h31h31.bamburfidreader.AppLanguage
import com.m0h31h31.bamburfidreader.R
import com.m0h31h31.bamburfidreader.data.FilamentDbHelper
import com.m0h31h31.bamburfidreader.model.ShareTagItem
import com.m0h31h31.bamburfidreader.ui.components.NeuPanel
import com.m0h31h31.bamburfidreader.ui.components.ModernCard
import com.m0h31h31.bamburfidreader.ui.components.ModernWorkbenchTokens
import com.m0h31h31.bamburfidreader.ui.components.neuBackground
import com.m0h31h31.bamburfidreader.ui.screens.InventoryScreen
import com.m0h31h31.bamburfidreader.ui.screens.ReaderScreen
import com.m0h31h31.bamburfidreader.ui.screens.TagScreen
import com.m0h31h31.bamburfidreader.ui.screens.CloudConnectScreen
import com.m0h31h31.bamburfidreader.ui.screens.CostScreen
import com.m0h31h31.bamburfidreader.ui.screens.MiscScreen
import com.m0h31h31.bamburfidreader.ui.screens.DataScreen
import com.m0h31h31.bamburfidreader.ui.screens.NdefWriteRequest
import com.m0h31h31.bamburfidreader.ui.screens.WriteScreen
import com.m0h31h31.bamburfidreader.ui.screens.CrealityScreen
import com.m0h31h31.bamburfidreader.ui.screens.SnapmakerTagScreen
import com.m0h31h31.bamburfidreader.model.SnapmakerShareTagItem
import com.m0h31h31.bamburfidreader.model.CrealityMaterial
import com.m0h31h31.bamburfidreader.model.CrealityTagData
import com.m0h31h31.bamburfidreader.model.ReaderBrand
import com.m0h31h31.bamburfidreader.model.SnapmakerTagData
import com.m0h31h31.bamburfidreader.nfc.NfcCompatibilityMode
import com.m0h31h31.bamburfidreader.ui.theme.AppUiStyle
import com.m0h31h31.bamburfidreader.ui.theme.ColorPalette
import com.m0h31h31.bamburfidreader.ui.theme.LocalAppUiStyle
import com.m0h31h31.bamburfidreader.ui.theme.ThemeMode
import com.m0h31h31.bamburfidreader.utils.ConfigManager
import top.yukonga.miuix.kmp.basic.NavigationBar as MiuixNavigationBar
import top.yukonga.miuix.kmp.basic.NavigationBarItem as MiuixNavigationBarItem

private val NavigationLabelSize = TextAutoSize.StepBased(minFontSize = 9.sp, maxFontSize = 11.sp)

private data class TopDestination(
    val route: String,
    @param:StringRes val labelRes: Int,
    val iconRes: Int
)

internal const val NDEF_WRITE_ROUTE = "write"

private val topDestinations = listOf(
    TopDestination("reader", R.string.tab_reader, R.drawable.shibie),
    TopDestination("inventory", R.string.tab_inventory, R.drawable.kucun),
    TopDestination("data", R.string.tab_data, R.drawable.shuju),
    TopDestination("tag", R.string.tab_tag, R.drawable.bambu),
    TopDestination("snapmaker", R.string.tab_snapmaker, R.drawable.snapmaker),
    TopDestination("creality", R.string.tab_creality, R.drawable.chuangxiang),
    TopDestination("connect", R.string.tab_connect, R.drawable.lianjie),
    TopDestination("cost", R.string.tab_cost, R.drawable.ic_coin),
    TopDestination(NDEF_WRITE_ROUTE, R.string.tab_write, R.drawable.ic_write),
    TopDestination("misc", R.string.tab_misc, R.drawable.zaxiang)
)

@Composable
fun AppNavigation(
    state: NfcUiState,
    voiceEnabled: Boolean,
    uiStyle: AppUiStyle,
    readAllSectors: Boolean,
    saveKeysToFile: Boolean,
    formatTagDebugEnabled: Boolean,
    forceOverwriteImport: Boolean,
    nfcCompatibilityMode: NfcCompatibilityMode = NfcCompatibilityMode.BALANCED,
    onNfcCompatibilityModeChange: (NfcCompatibilityMode) -> Unit = {},
    preferNfcForegroundDispatch: Boolean = false,
    onPreferNfcForegroundDispatchChange: (Boolean) -> Unit = {},
    onOpenNfcDiagnostics: () -> Unit = {},
    nfcCompatibilityStatusMessage: String = "",
    nfcCompatibilityTestInProgress: Boolean = false,
    onStartNfcCompatibilityReadTest: () -> String = { "" },
    onStartNfcCompatibilityWriteTest: () -> String = { "" },
    onCancelNfcCompatibilityTest: () -> String = { "" },
    ttsReady: Boolean,
    ttsLanguageReady: Boolean,
    onVoiceEnabledChange: (Boolean) -> Unit,
    onUiStyleChange: (AppUiStyle) -> Unit,
    appLanguage: AppLanguage = AppLanguage.SYSTEM,
    onLanguageChange: (AppLanguage) -> Unit = {},
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    onThemeModeChange: (ThemeMode) -> Unit = {},
    colorPalette: ColorPalette = ColorPalette.OCEAN,
    onColorPaletteChange: (ColorPalette) -> Unit = {},
    onReadAllSectorsChange: (Boolean) -> Unit,
    onSaveKeysToFileChange: (Boolean) -> Unit,
    onFormatTagDebugEnabledChange: (Boolean) -> Unit,
    onForceOverwriteImportChange: (Boolean) -> Unit,
    bambuTagEnabled: Boolean = true,
    onBambuTagEnabledChange: (Boolean) -> Unit = {},
    crealityEnabled: Boolean = false,
    onCrealityEnabledChange: (Boolean) -> Unit = {},
    crealityTagData: CrealityTagData? = null,
    crealityStatusMessage: String = "",
    crealityWriteInProgress: Boolean = false,
    onCrealityPrepareWrite: (String, String, String) -> Unit = { _, _, _ -> },
    onCrealityCancelWrite: () -> Unit = {},
    onCrealityClearTagData: () -> Unit = {},
    inventoryEnabled: Boolean = false,
    onInventoryEnabledChange: (Boolean) -> Unit = {},
    autoDetectBrand: Boolean = false,
    onAutoDetectBrandChange: (Boolean) -> Unit = {},
    globalNfcListenerEnabled: Boolean = true,
    onGlobalNfcListenerEnabledChange: (Boolean) -> Unit = {},
    autoShareTag: Boolean = true,
    onAutoShareTagChange: (Boolean) -> Unit = {},
    onCheckDownloadPermission: suspend () -> String? = { null },
    onDownloadTagPackage: suspend (brand: String, onProgress: (Int) -> Unit, onImportStatus: (String) -> Unit) -> String = { _, _, _ -> "" },
    onLoadMySharedUids: suspend () -> List<String> = { emptyList() },
    hideCopiedTags: Boolean = true,
    onHideCopiedTagsChange: (Boolean) -> Unit = {},
    dualTagMode: Boolean = false,
    onDualTagModeChange: (Boolean) -> Unit = {},
    tagViewMode: String = "list",
    onTagViewModeChange: (String) -> Unit = {},
    onNotesChange: (String, String, String) -> Unit = { _, _, _ -> },
    onTrayOutbound: (String) -> Unit,
    onRemainingChange: (String, Float, Int?) -> Unit,
    dbHelper: FilamentDbHelper?,
    onBackupDatabase: () -> String,
    onImportDatabase: () -> String,
    onClearFuid: () -> String,
    onCancelClearFuid: () -> String,
    onClearSelfTags: () -> String,
    onClearShareTags: () -> String = { "" },
    onEnqueueCuidTest: () -> String = { "" },
    onCancelCuidTest: () -> String = { "" },
    cuidTestInProgress: Boolean = false,
    onResetDatabase: () -> String,
    selfTagCount: Int,
    miscStatusMessage: String,
    onExportTagPackage: () -> String,
    onSelectImportTagPackage: () -> String,
    onSelectImportSnapmakerTagPackage: () -> String = { "" },
    snapmakerTagEnabled: Boolean = false,
    onSnapmakerTagEnabledChange: (Boolean) -> Unit = {},
    cloudConnectEnabled: Boolean = true,
    onCloudConnectEnabledChange: (Boolean) -> Unit = {},
    costEnabled: Boolean = false,
    onCostEnabledChange: (Boolean) -> Unit = {},
    ndefWriteEnabled: Boolean = true,
    onNdefWriteEnabledChange: (Boolean) -> Unit = {},
    uiScale: Float = 1f,
    onUiScaleChange: (Float) -> Unit = {},
    snapmakerShareTagItems: List<SnapmakerShareTagItem> = emptyList(),
    snapmakerShareLoading: Boolean = false,
    snapmakerWriteStatusMessage: String = "",
    snapmakerWriteInProgress: Boolean = false,
    onSnapmakerTagScreenEnter: () -> Unit = {},
    onStartWriteSnapmakerTag: (SnapmakerShareTagItem) -> Unit = {},
    onDeleteSnapmakerTagItem: (SnapmakerShareTagItem) -> String = { "" },
    onCancelSnapmakerWrite: () -> Unit = {},
    navigateToReader: Boolean = false,
    navigateToTag: Boolean = false,
    navigateToMisc: Boolean = false,
    scrollToNotice: Boolean = false,
    onScrollToNoticeDone: () -> Unit = {},
    showRecoveryAction: Boolean = false,
    onAttemptRecovery: () -> Unit,
    shareTagItems: List<ShareTagItem>,
    tagPreselectedFileName: String? = null,
    shareLoading: Boolean,
    writeStatusMessage: String,
    writeToolStatusMessage: String,
    ndefWritePending: Boolean,
    writeInProgress: Boolean,
    formatInProgress: Boolean,
    onTagScreenEnter: () -> Unit,
    onStartWriteTag: (ShareTagItem) -> Unit,
    onDeleteTagItem: (ShareTagItem) -> String,
    onCancelWriteTag: () -> Unit,
    onStartCModifyTag: (ShareTagItem) -> Unit = {},
    cModifyInProgress: Boolean = false,
    cModifyRecoveryInfo: com.m0h31h31.bamburfidreader.model.CModifyRecoveryInfo? = null,
    onDismissCModifyRecovery: () -> Unit = {},
    onStartNdefWrite: (NdefWriteRequest) -> Unit,
    onActiveRouteChange: (String) -> Unit = {},
    readerBrand: ReaderBrand = ReaderBrand.BAMBU,
    onReaderBrandChange: (ReaderBrand) -> Unit = {},
    readerCrealityTagData: CrealityTagData? = null,
    readerCrealityMaterial: CrealityMaterial? = null,
    readerSnapmakerTagData: SnapmakerTagData? = null,
    readerBrandStatus: String = "",
    anomalyUids: Map<String, Int> = emptyMap(),
    onReportAnomaly: (suspend (cardUid: String) -> Boolean)? = null,
    onTagSelected: (String) -> Unit = {},
    selectedTagCopyCount: Int? = null,
    pendingUpdateInfo: com.m0h31h31.bamburfidreader.utils.UpdateInfo? = null,
    isDownloadingUpdate: Boolean = false,
    updateDownloadProgress: Int = 0,
    onStartUpdate: (com.m0h31h31.bamburfidreader.utils.UpdateInfo) -> Unit = {},
    onDismissUpdate: () -> Unit = {},
) {
    val resolvedUiStyle = LocalAppUiStyle.current
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route

    LaunchedEffect(currentRoute) {
        onActiveRouteChange(currentRoute ?: "reader")
    }
    val visibleDestinations = remember(
        inventoryEnabled, crealityEnabled, snapmakerTagEnabled, bambuTagEnabled,
        cloudConnectEnabled, costEnabled, ndefWriteEnabled
    ) {
        topDestinations.filter { dest ->
            when (dest.route) {
                "inventory", "data" -> inventoryEnabled
                "tag" -> bambuTagEnabled
                "creality" -> crealityEnabled
                "snapmaker" -> snapmakerTagEnabled
                "connect" -> cloudConnectEnabled
                "cost" -> costEnabled
                NDEF_WRITE_ROUTE -> ndefWriteEnabled
                else -> true
            }
        }
    }

    LaunchedEffect(currentRoute, ndefWriteEnabled) {
        if (!ndefWriteEnabled && currentRoute == NDEF_WRITE_ROUTE) {
            navController.navigate("reader") {
                popUpTo(navController.graph.findStartDestination().id) { saveState = false }
                launchSingleTop = true
            }
        }
    }

    LaunchedEffect(inventoryEnabled) {
        if (!inventoryEnabled && (currentRoute == "inventory" || currentRoute == "data")) {
            navController.navigate("reader") {
                popUpTo(navController.graph.findStartDestination().id) { saveState = false }
                launchSingleTop = true
            }
        }
    }
    LaunchedEffect(bambuTagEnabled) {
        if (!bambuTagEnabled && currentRoute == "tag") {
            navController.navigate("reader") {
                popUpTo(navController.graph.findStartDestination().id) { saveState = false }
                launchSingleTop = true
            }
        }
    }
    LaunchedEffect(crealityEnabled) {
        if (!crealityEnabled && currentRoute == "creality") {
            navController.navigate("reader") {
                popUpTo(navController.graph.findStartDestination().id) { saveState = false }
                launchSingleTop = true
            }
        }
    }
    LaunchedEffect(snapmakerTagEnabled) {
        if (!snapmakerTagEnabled && currentRoute == "snapmaker") {
            navController.navigate("reader") {
                popUpTo(navController.graph.findStartDestination().id) { saveState = false }
                launchSingleTop = true
            }
        }
    }
    LaunchedEffect(costEnabled) {
        if (!costEnabled && currentRoute == "cost") {
            navController.navigate("reader") {
                popUpTo(navController.graph.findStartDestination().id) { saveState = false }
                launchSingleTop = true
            }
        }
    }
    val appContext = LocalContext.current.applicationContext
    LaunchedEffect(cloudConnectEnabled) {
        if (!cloudConnectEnabled) {
            // 关闭"拓竹云连接"功能时断开实时连接，并离开连接页
            com.m0h31h31.bamburfidreader.ui.screens.BambuCloudController.get(appContext).shutdownRealtime()
            if (currentRoute == "connect") {
                navController.navigate("reader") {
                    popUpTo(navController.graph.findStartDestination().id) { saveState = false }
                    launchSingleTop = true
                }
            }
        }
    }
    LaunchedEffect(currentRoute, crealityWriteInProgress) {
        if (currentRoute != "creality" && crealityWriteInProgress) {
            onCrealityCancelWrite()
        }
    }
    LaunchedEffect(currentRoute, snapmakerWriteInProgress) {
        if (currentRoute != "snapmaker" && snapmakerWriteInProgress) {
            onCancelSnapmakerWrite()
        }
    }
    // Recovery can enqueue a write in the same frame that it opens the tag page.
    LaunchedEffect(currentRoute, writeInProgress) {
        if (currentRoute != "tag" && writeInProgress && !navigateToTag) {
            onCancelWriteTag()
        }
    }
    LaunchedEffect(currentRoute, cModifyInProgress) {
        if (currentRoute != "tag" && cModifyInProgress) {
            onCancelWriteTag()
        }
    }
    LaunchedEffect(currentRoute, formatInProgress) {
        if (currentRoute != "misc" && formatInProgress) {
            onCancelClearFuid()
        }
    }
    LaunchedEffect(currentRoute, cuidTestInProgress) {
        if (currentRoute != "misc" && cuidTestInProgress) {
            onCancelCuidTest()
        }
    }
    LaunchedEffect(currentRoute, nfcCompatibilityTestInProgress) {
        if (currentRoute != "misc" && nfcCompatibilityTestInProgress) {
            onCancelNfcCompatibilityTest()
        }
    }
    
    // Wait until NavHost has attached its graph before consuming an external request.
    val requestedRoute = when {
        navigateToTag -> "tag"
        navigateToReader -> "reader"
        navigateToMisc -> "misc"
        else -> null
    }
    if (requestedRoute != null) {
        SideEffect {
            if (navController.currentDestination?.route != requestedRoute) {
                navController.navigate(requestedRoute) {
                    popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                    launchSingleTop = true
                    restoreState = true
                }
            }
        }
    }

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .neuBackground(),
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            Column {
            // 更新下载进度横幅
            AnimatedVisibility(
                visible = isDownloadingUpdate,
                enter = expandVertically(expandFrom = Alignment.Top),
                exit = shrinkVertically(shrinkTowards = Alignment.Top)
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                        Text(
                            text = "${stringResource(R.string.update_downloading)} ${stringResource(R.string.format_percent, updateDownloadProgress)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        LinearProgressIndicator(
                            progress = { (updateDownloadProgress / 100f).coerceIn(0f, 1f) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 4.dp),
                            color = MaterialTheme.colorScheme.primary,
                            trackColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)
                        )
                    }
                }
            }
            if (resolvedUiStyle == AppUiStyle.MIUIX) {
                key(inventoryEnabled, bambuTagEnabled, crealityEnabled) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                ) {
                    MiuixNavigationBar {
                        visibleDestinations.forEach { destination ->
                            val selected = currentRoute == destination.route
                            val onNavigate = {
                                navController.navigate(destination.route) {
                                    popUpTo(navController.graph.findStartDestination().id) {
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            }
                            val label = stringResource(destination.labelRes)
                            val icon = ImageVector.vectorResource(destination.iconRes)
                            MiuixNavigationBarItem(
                                selected = selected,
                                onClick = onNavigate,
                                icon = icon,
                                label = label
                            )
                        }
                    }
                }
                } // key
            } else if (
                resolvedUiStyle == AppUiStyle.MODERN_WORKBENCH ||
                resolvedUiStyle == AppUiStyle.MODERN_WORKBENCH_COMPOSE
            ) {
                key(inventoryEnabled, bambuTagEnabled, crealityEnabled) {
                    ModernCard(
                        modifier = Modifier
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                            .navigationBarsPadding(),
                        radius = 16.dp
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            visibleDestinations.forEach { destination ->
                                val selected = currentRoute == destination.route
                                val onNavigate = {
                                    navController.navigate(destination.route) {
                                        popUpTo(navController.graph.findStartDestination().id) {
                                            saveState = true
                                        }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                }
                                val label = stringResource(destination.labelRes)
                                val icon = ImageVector.vectorResource(destination.iconRes)
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable(onClick = onNavigate)
                                        .padding(vertical = 4.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(36.dp)
                                            .background(
                                                if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.12f) else Color.Transparent,
                                                RoundedCornerShape(10.dp)
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        androidx.compose.material3.Icon(
                                            imageVector = icon,
                                            contentDescription = label,
                                            modifier = Modifier.size(24.dp),
                                            tint = if (selected) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                ModernWorkbenchTokens.Muted
                                            }
                                        )
                                    }
                                    Text(
                                        text = label,
                                        modifier = Modifier.padding(horizontal = 1.dp),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (selected) MaterialTheme.colorScheme.primary else ModernWorkbenchTokens.Muted,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        autoSize = NavigationLabelSize,
                                        overflow = TextOverflow.Ellipsis,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                key(inventoryEnabled, bambuTagEnabled, crealityEnabled) {
                NeuPanel(
                    modifier = Modifier
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                        .navigationBarsPadding(),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(4.dp)
                ) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        tonalElevation = 0.dp
                    ) {
                        visibleDestinations.forEach { destination ->
                            val selected = currentRoute == destination.route
                            val onNavigate = {
                                navController.navigate(destination.route) {
                                    popUpTo(navController.graph.findStartDestination().id) {
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            }
                            val label = stringResource(destination.labelRes)
                            val icon = ImageVector.vectorResource(destination.iconRes)
                            NavigationBarItem(
                                selected = selected,
                                onClick = onNavigate,
                                icon = {
                                    androidx.compose.material3.Icon(
                                        imageVector = icon,
                                        contentDescription = label,
                                        modifier = Modifier.size(18.dp)
                                    )
                                },
                                label = {
                                    Text(
                                        text = label,
                                        autoSize = NavigationLabelSize,
                                        overflow = TextOverflow.Ellipsis,
                                        maxLines = 1
                                    )
                                },
                                colors = androidx.compose.material3.NavigationBarItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.10f),
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            )
                        }
                    }
                }
                } // key
            }
            } // Column
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = "reader",
            modifier = Modifier.padding(bottom = innerPadding.calculateBottomPadding())
        ) {
            composable("reader") {
                ReaderScreen(
                    state = state,
                    voiceEnabled = voiceEnabled,
                    ttsReady = ttsReady,
                    ttsLanguageReady = ttsLanguageReady,
                    onVoiceEnabledChange = onVoiceEnabledChange,
                    onTrayOutbound = onTrayOutbound,
                    showRecoveryAction = showRecoveryAction,
                    onAttemptRecovery = onAttemptRecovery,
                    onRemainingChange = { trayUid, percent, grams ->
                        onRemainingChange(trayUid, percent, grams)
                    },
                    onNotesChange = onNotesChange,
                    readerBrand = readerBrand,
                    onBrandChange = onReaderBrandChange,
                    readerCrealityTagData = readerCrealityTagData,
                    readerCrealityMaterial = readerCrealityMaterial,
                    readerSnapmakerTagData = readerSnapmakerTagData,
                    readerBrandStatus = readerBrandStatus,
                    onReportAnomaly = onReportAnomaly
                )
            }
            composable("inventory") {
                InventoryScreen(
                    dbHelper = dbHelper
                )
            }
            composable("data") {
                DataScreen(dbHelper = dbHelper)
            }
            composable("tag") {
                LaunchedEffect(shareTagItems.size) {
                    if (shareTagItems.isEmpty()) {
                        onTagScreenEnter()
                    }
                }
                TagScreen(
                    items = shareTagItems,
                    loading = shareLoading,
                    preselectedFileName = tagPreselectedFileName,
                    writeStatusMessage = writeStatusMessage,
                    writeInProgress = writeInProgress,
                    hideCopiedTags = hideCopiedTags,
                    dualTagMode = dualTagMode,
                    tagViewMode = tagViewMode,
                    onStartWrite = onStartWriteTag,
                    onDelete = onDeleteTagItem,
                    onCancelWrite = onCancelWriteTag,
                    onStartCModify = onStartCModifyTag,
                    cModifyInProgress = cModifyInProgress,
                    cModifyRecoveryInfo = cModifyRecoveryInfo,
                    onDismissCModifyRecovery = onDismissCModifyRecovery,
                    onRefresh = onTagScreenEnter,
                    anomalyUids = anomalyUids,
                    onTagSelected = onTagSelected,
                    selectedTagCopyCount = selectedTagCopyCount,
                )
            }
            composable("snapmaker") {
                LaunchedEffect(snapmakerShareTagItems.size) {
                    if (snapmakerShareTagItems.isEmpty()) onSnapmakerTagScreenEnter()
                }
                SnapmakerTagScreen(
                    items = snapmakerShareTagItems,
                    loading = snapmakerShareLoading,
                    writeStatusMessage = snapmakerWriteStatusMessage,
                    writeInProgress = snapmakerWriteInProgress,
                    tagViewMode = tagViewMode,
                    onStartWrite = onStartWriteSnapmakerTag,
                    onDelete = onDeleteSnapmakerTagItem,
                    onCancelWrite = onCancelSnapmakerWrite,
                    onRefresh = onSnapmakerTagScreenEnter
                )
            }
            composable("creality") {
                CrealityScreen(
                    dbHelper = dbHelper,
                    crealityTagData = crealityTagData,
                    crealityStatusMessage = crealityStatusMessage,
                    writeInProgress = crealityWriteInProgress,
                    onPrepareWrite = onCrealityPrepareWrite,
                    onCancelWrite = onCrealityCancelWrite,
                    onClearTagData = onCrealityClearTagData
                )
            }
            composable("connect") {
                CloudConnectScreen()
            }
            composable("cost") {
                CostScreen()
            }
            composable(NDEF_WRITE_ROUTE) {
                WriteScreen(
                    statusMessage = writeToolStatusMessage,
                    writePending = ndefWritePending,
                    onStartNdefWrite = onStartNdefWrite
                )
            }
            composable("misc") {
                            val context = LocalContext.current
                            val appConfigMessage = ConfigManager.getAppConfigMessage(context)
                            val appConfigAdMessage = ConfigManager.getAppConfigAdMessage(context)
                            val appConfigBoostLink = ConfigManager.getAppConfigBoostLink(context)
                            val appConfigLogoLinks = ConfigManager.getAppConfigLogoLinks(context)
                            MiscScreen(
                                bambuTagEnabled = bambuTagEnabled,
                                onBambuTagEnabledChange = onBambuTagEnabledChange,
                                crealityEnabled = crealityEnabled,
                                onCrealityEnabledChange = onCrealityEnabledChange,
                                inventoryEnabled = inventoryEnabled,
                                onInventoryEnabledChange = onInventoryEnabledChange,
                                autoDetectBrand = autoDetectBrand,
                                onAutoDetectBrandChange = onAutoDetectBrandChange,
                                globalNfcListenerEnabled = globalNfcListenerEnabled,
                                onGlobalNfcListenerEnabledChange = onGlobalNfcListenerEnabledChange,
                                autoShareTag = autoShareTag,
                                onAutoShareTagChange = onAutoShareTagChange,
                                onCheckDownloadPermission = onCheckDownloadPermission,
                                onDownloadTagPackage = onDownloadTagPackage,
                                onLoadMySharedUids = onLoadMySharedUids,
                                hideCopiedTags = hideCopiedTags,
                                onHideCopiedTagsChange = onHideCopiedTagsChange,
                                dualTagMode = dualTagMode,
                                onDualTagModeChange = onDualTagModeChange,
                                tagViewMode = tagViewMode,
                                onTagViewModeChange = onTagViewModeChange,
                                onBackupDatabase = onBackupDatabase,
                                onImportDatabase = onImportDatabase,
                                onClearFuid = onClearFuid,
                                onCancelClearFuid = onCancelClearFuid,
                                onClearSelfTags = onClearSelfTags,
                                onClearShareTags = onClearShareTags,
                                onEnqueueCuidTest = onEnqueueCuidTest,
                                onCancelCuidTest = onCancelCuidTest,
                                cuidTestInProgress = cuidTestInProgress,
                                onResetDatabase = onResetDatabase,
                                selfTagCount = selfTagCount,
                                miscStatusMessage = miscStatusMessage,
                                onExportTagPackage = onExportTagPackage,
                                onSelectImportTagPackage = onSelectImportTagPackage,
                            onSelectImportSnapmakerTagPackage = onSelectImportSnapmakerTagPackage,
                            snapmakerTagEnabled = snapmakerTagEnabled,
                            onSnapmakerTagEnabledChange = onSnapmakerTagEnabledChange,
                            cloudConnectEnabled = cloudConnectEnabled,
                            onCloudConnectEnabledChange = onCloudConnectEnabledChange,
                            costEnabled = costEnabled,
                            onCostEnabledChange = onCostEnabledChange,
                            ndefWriteEnabled = ndefWriteEnabled,
                            onNdefWriteEnabledChange = onNdefWriteEnabledChange,
                            uiScale = uiScale,
                            onUiScaleChange = onUiScaleChange,
                                appConfigMessage = appConfigMessage,
                                appConfigAdMessage = appConfigAdMessage,
                                boostLink = appConfigBoostLink,
                                logoLinks = appConfigLogoLinks,
                                uiStyle = uiStyle,
                                onUiStyleChange = onUiStyleChange,
                                appLanguage = appLanguage,
                                onLanguageChange = onLanguageChange,
                                themeMode = themeMode,
                                onThemeModeChange = onThemeModeChange,
                                colorPalette = colorPalette,
                                onColorPaletteChange = onColorPaletteChange,
                                readAllSectors = readAllSectors,
                                onReadAllSectorsChange = onReadAllSectorsChange,
                                saveKeysToFile = saveKeysToFile,
                                onSaveKeysToFileChange = onSaveKeysToFileChange,
                                nfcCompatibilityMode = nfcCompatibilityMode,
                                onNfcCompatibilityModeChange = onNfcCompatibilityModeChange,
                                preferNfcForegroundDispatch = preferNfcForegroundDispatch,
                                onPreferNfcForegroundDispatchChange = onPreferNfcForegroundDispatchChange,
                                onOpenNfcDiagnostics = onOpenNfcDiagnostics,
                                nfcCompatibilityStatusMessage = nfcCompatibilityStatusMessage,
                                nfcCompatibilityTestInProgress = nfcCompatibilityTestInProgress,
                                onStartNfcCompatibilityReadTest = onStartNfcCompatibilityReadTest,
                                onStartNfcCompatibilityWriteTest = onStartNfcCompatibilityWriteTest,
                                onCancelNfcCompatibilityTest = onCancelNfcCompatibilityTest,
                                formatTagDebugEnabled = formatTagDebugEnabled,
                                onFormatTagDebugEnabledChange = onFormatTagDebugEnabledChange,
                                forceOverwriteImport = forceOverwriteImport,
                                onForceOverwriteImportChange = onForceOverwriteImportChange,
                                formatInProgress = formatInProgress,
                                scrollToNotice = scrollToNotice,
                                onScrollToNoticeDone = onScrollToNoticeDone,
                                pendingUpdateInfo = pendingUpdateInfo,
                                isDownloadingUpdate = isDownloadingUpdate,
                                onStartUpdate = onStartUpdate,
                                onDismissUpdate = onDismissUpdate
                            )
                        }
        }
    }
}
