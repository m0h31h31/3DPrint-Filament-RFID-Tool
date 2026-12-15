package com.m0h31h31.bamburfidreader.ui.screens

import com.m0h31h31.bamburfidreader.ui.components.AppDialog
import com.m0h31h31.bamburfidreader.ui.components.AppAlertDialog
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.annotation.StringRes
import com.m0h31h31.bamburfidreader.model.CModifyRecoveryInfo
import com.m0h31h31.bamburfidreader.model.ShareTagItem
import com.m0h31h31.bamburfidreader.R
import com.m0h31h31.bamburfidreader.localizeColorType
import com.m0h31h31.bamburfidreader.ui.components.AppCircularProgressIndicator
import com.m0h31h31.bamburfidreader.ui.components.AppIcons
import com.m0h31h31.bamburfidreader.ui.components.AppSearchBar
import com.m0h31h31.bamburfidreader.ui.components.ColorSwatch
import com.m0h31h31.bamburfidreader.ui.components.NeuButton
import com.m0h31h31.bamburfidreader.ui.components.NeuPanel
import com.m0h31h31.bamburfidreader.ui.components.neuBackground
import com.m0h31h31.bamburfidreader.ui.theme.AppUiStyle
import com.m0h31h31.bamburfidreader.ui.theme.LocalAppUiStyle
import com.m0h31h31.bamburfidreader.util.parseColorValue
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState

private val tagItemShape = RoundedCornerShape(24.dp)

// A failed operation stays pending for a retry. Only actual progress should show a spinner.
@Composable
internal fun matchesSectorProgress(message: String, @StringRes formatId: Int): Boolean {
    val format = stringResource(formatId)
    val pattern = remember(format) {
        Regex(format.split("%1\$d", "%2\$d").joinToString("\\p{Nd}+") { Regex.escape(it) })
    }
    return pattern.matches(message)
}

private fun rgbDistance(r1: Int, g1: Int, b1: Int, r2: Int, g2: Int, b2: Int): Double {
    val dr = (r1 - r2).toDouble()
    val dg = (g1 - g2).toDouble()
    val db = (b1 - b2).toDouble()
    return Math.sqrt(dr * dr + dg * dg + db * db)
}

private fun swatchTextColor(colorValues: List<String>, colorUid: String): Color {
    val first = colorValues.firstOrNull()?.trim()?.let { parseColorValue(it) }
        ?: parseColorValue(colorUid.trim())
    if (first != null) {
        if (first.alpha <= 0.5f) return Color.Black
        val brightness = 0.2126f * first.red + 0.7152f * first.green + 0.0722f * first.blue
        return if (brightness < 0.5f) Color.White else Color.Black
    }
    return Color.Black
}

private fun tokenizeSearchQuery(input: String): List<String> {
    val tokens = mutableListOf<String>()
    val buffer = StringBuilder()

    fun charType(c: Char): Int = when {
        c.isWhitespace() -> 0
        c.isLetterOrDigit() && c.code < 128 -> 1
        c.isLetterOrDigit() -> 2
        else -> 0
    }

    var lastType = -1
    for (c in input.trim()) {
        val type = charType(c)
        if (type == 0) {
            if (buffer.isNotEmpty()) { tokens += buffer.toString(); buffer.clear() }
            lastType = -1
            continue
        }
        if (lastType != -1 && type != lastType && buffer.isNotEmpty()) {
            tokens += buffer.toString(); buffer.clear()
        }
        buffer.append(c)
        lastType = type
    }
    if (buffer.isNotEmpty()) tokens += buffer.toString()
    return tokens.map { it.lowercase() }.filter { it.isNotBlank() }
}

private fun Context.matchesQuery(item: ShareTagItem, tokens: List<String>): Boolean =
    tokens.all { token ->
        item.materialId.contains(token, ignoreCase = true) ||
            item.materialType.contains(token, ignoreCase = true) ||
            item.materialDetailedType.contains(token, ignoreCase = true) ||
            item.colorName.contains(token, ignoreCase = true) ||
            item.colorNameEn.contains(token, ignoreCase = true) ||
            item.colorUid.contains(token, ignoreCase = true) ||
            item.filaColorCode.contains(token, ignoreCase = true) ||
            item.sourceUid.contains(token, ignoreCase = true) ||
            item.resolvedColorName().contains(token, ignoreCase = true) ||
            localizeColorType(item.colorType, this).contains(token, ignoreCase = true)
    }

private data class ColorGroup(
    val colorUid: String,
    val filaColorCode: String,
    val materialId: String,
    val colorName: String,
    val colorType: String,
    val colorValues: List<String>,
    val items: List<ShareTagItem>
)

private data class CategoryGroup(val materialType: String, val colorGroups: List<ColorGroup>)

private class TagSearchResult(
    val rows: List<ShareTagItem>,
    val categories: List<CategoryGroup> = emptyList()
)

// Keep the whole operation off the UI thread. Only build the currently visible
// representation, and cancel obsolete searches when input or the catalog changes.
private suspend fun Context.searchTags(
    items: List<ShareTagItem>,
    hideCopied: Boolean,
    copyThreshold: Int,
    query: String,
    colorHex: String?,
    categoryMode: Boolean,
    unknownLabel: String
): TagSearchResult = withContext(Dispatchers.Default) {
    val tokens = tokenizeSearchQuery(query)
    val filtered = if (!hideCopied && tokens.isEmpty()) items else items.filter { item ->
        ensureActive()
        (!hideCopied || item.copyCount < copyThreshold) && matchesQuery(item, tokens)
    }
    ensureActive()
    val rows = if (colorHex != null && colorHex.length == 6) {
        val red = colorHex.substring(0, 2).toIntOrNull(16) ?: 0
        val green = colorHex.substring(2, 4).toIntOrNull(16) ?: 0
        val blue = colorHex.substring(4, 6).toIntOrNull(16) ?: 0
        filtered.mapNotNull { item ->
            ensureActive()
            val raw = item.colorValues.firstOrNull()?.takeIf { it.isNotBlank() } ?: item.colorUid
            val color = parseColorValue(raw) ?: return@mapNotNull null
            val distance = rgbDistance(
                red, green, blue, (color.red * 255).toInt(), (color.green * 255).toInt(), (color.blue * 255).toInt()
            )
            if (distance <= 100.0) item to distance else null
        }.sortedBy { it.second }.map { it.first }
    } else {
        val byMaterial = compareBy<ShareTagItem> { it.materialType.ifBlank { "\uFFFF" } }
            .thenBy { it.materialDetailedType.ifBlank { "\uFFFF" } }
            .thenByDescending { it.productionDate.ifBlank { "" } }
        if (categoryMode) filtered.sortedWith(byMaterial) else {
            val counts = filtered.groupingBy { it.materialType.ifBlank { "\uFFFF" } }.eachCount()
            filtered.sortedWith(
                compareByDescending<ShareTagItem> { counts[it.materialType.ifBlank { "\uFFFF" }] ?: 0 }
                    .then(byMaterial)
            )
        }
    }
    ensureActive()
    if (categoryMode) TagSearchResult(rows, buildCategoryGroups(rows, unknownLabel)) else TagSearchResult(rows)
}

private fun buildCategoryGroups(items: List<ShareTagItem>, unknownLabel: String): List<CategoryGroup> {
    return items
        .groupBy { it.materialDetailedType.ifBlank { it.materialType }.ifBlank { unknownLabel } }
        .entries
        // 按类下标签数降序(数量相同再按名称),用户拖拽的自定义顺序在 CategoryView 中优先
        .sortedWith(compareByDescending<Map.Entry<String, List<ShareTagItem>>> { it.value.size }.thenBy { it.key })
        .map { (material, matItems) ->
            val colorGroups = matItems
                .groupBy { "${it.colorUid}|${it.filaColorCode}|${it.colorName}" }
                .entries
                .sortedWith(compareByDescending<Map.Entry<String, List<ShareTagItem>>> { it.value.size }.thenBy { it.key })
                .map { (_, groupItems) ->
                    val first = groupItems.first()
                    ColorGroup(
                        colorUid = first.colorUid,
                        filaColorCode = first.filaColorCode,
                        materialId = first.materialId,
                        colorName = first.resolvedColorName(),
                        colorType = first.colorType,
                        colorValues = first.colorValues,
                        items = groupItems
                    )
                }
            CategoryGroup(materialType = material, colorGroups = colorGroups)
        }
}

@Composable
private fun TagListItem(
    item: ShareTagItem,
    selected: Boolean,
    onSelect: () -> Unit,
    onDeleteRequest: () -> Unit,
    unknownText: String,
    unknownColorText: String,
    unknownColorIdText: String,
    uiStyle: AppUiStyle,
    isAnomalous: Boolean = false
) {
    val selectedFillColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.10f)
    val selectedBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.26f)
    val titleColor = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
    val subtitleColor = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.82f) else MaterialTheme.colorScheme.onSurfaceVariant

    @Suppress("DEPRECATION")
    val dismissState = rememberSwipeToDismissBoxState(
        confirmValueChange = { value ->
            if (value == SwipeToDismissBoxValue.EndToStart) onDeleteRequest()
            false
        }
    )
    SwipeToDismissBox(
        state = dismissState,
        backgroundContent = {
            val deleteColor = if (uiStyle == AppUiStyle.MIUIX) MaterialTheme.colorScheme.errorContainer else Color(0xFFE54D4D)
            val deleteTextColor = if (uiStyle == AppUiStyle.MIUIX) MaterialTheme.colorScheme.onErrorContainer else Color.White
            Box(
                modifier = Modifier.fillMaxSize().padding(vertical = 3.dp)
                    .clip(tagItemShape).background(deleteColor).padding(horizontal = 16.dp),
                contentAlignment = Alignment.CenterEnd
            ) {
                Text(stringResource(R.string.action_delete), style = MaterialTheme.typography.bodyMedium,
                    color = deleteTextColor, fontWeight = FontWeight.SemiBold)
            }
        }
    ) {
        NeuPanel(
            modifier = Modifier.fillMaxWidth().clickable { onSelect() },
            shape = tagItemShape,
            contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp)
        ) {
            val anomalyBorderColor = Color(0xFFD32F2F)
            Row(
                modifier = Modifier.fillMaxWidth().clip(tagItemShape)
                    .background(if (selected) selectedFillColor else Color.Transparent)
                    .border(
                        width = when { isAnomalous -> 2.dp; selected -> 1.dp; else -> 0.dp },
                        color = when { isAnomalous -> anomalyBorderColor; selected -> selectedBorderColor; else -> Color.Transparent },
                        shape = tagItemShape
                    )
                    .padding(horizontal = 10.dp, vertical = 7.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(modifier = Modifier.width(4.dp).height(36.dp).clip(RoundedCornerShape(999.dp))
                    .background(if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.12f)))
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            item.materialDetailedType.ifBlank { item.materialType }.ifBlank { unknownText },
                            style = MaterialTheme.typography.bodyMedium,
                            color = titleColor
                        )
                        if (item.productionDate.isNotBlank()) {
                            Text(item.productionDate, fontSize = 10.sp, color = subtitleColor)
                        }
                    }
                    Text(
                        text = listOf(
                            item.sourceUid.ifBlank { unknownText },
                            item.filaColorCode.ifBlank { unknownColorIdText },
                            item.colorUid.ifBlank { unknownColorIdText }
                        ).joinToString(" \u00B7 "),
                        fontSize = 12.sp, color = subtitleColor
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(item.resolvedColorName().ifBlank { unknownColorText }, fontSize = 12.sp, color = titleColor)
                    ColorSwatch(colorValues = item.colorValues, colorType = item.colorType, modifier = Modifier.width(42.dp).height(28.dp))
                }
            }
        }
    }
}

/** Single color swatch tile — tap to open UID selection dialog */
@Composable
private fun ColorSwatchTile(
    group: ColorGroup,
    onTap: () -> Unit
) {
    val swatchShape = RoundedCornerShape(10.dp)
    val tileWidth = 60.dp
    val textColor = swatchTextColor(group.colorValues, group.colorUid)

    Box(
        modifier = Modifier
            .width(tileWidth)
            .height(58.dp)
            .clip(swatchShape)
            .clickable { onTap() }
    ) {
        ColorSwatch(
            colorValues = group.colorValues,
            colorType = group.colorType,
            modifier = Modifier.fillMaxSize()
        )
        // Count badge — perfect circle with centered number
        if (group.items.size > 1) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(3.dp)
                    .size(16.dp)
                    .background(Color(0xAA000000), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "${group.items.size}",
                    fontSize = 8.sp,
                    lineHeight = 8.sp,
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.wrapContentSize(Alignment.Center)
                )
            }
        }
        // Color name + ID centered inside swatch
        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .padding(horizontal = 3.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = group.colorName,
                fontSize = 8.sp,
                lineHeight = 9.sp,
                fontWeight = FontWeight.Bold,
                color = textColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
            Text(
                text = group.filaColorCode.ifBlank { group.colorUid },
                fontSize = 8.sp,
                lineHeight = 9.sp,
                color = textColor.copy(alpha = 0.9f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
            Text(
                text = group.colorUid,
                fontSize = 8.sp,
                lineHeight = 9.sp,
                color = textColor.copy(alpha = 0.85f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
        }
    }
}

/** Dialog for UID selection within a color group */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun UidSelectionDialog(
    materialType: String,
    group: ColorGroup,
    selectedUid: String?,
    unknownText: String,
    unknownColorText: String,
    unknownColorIdText: String,
    onSelect: (ShareTagItem) -> Unit,
    onDismiss: () -> Unit,
    anomalyUids: Map<String, Int> = emptyMap()
) {
    AppDialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            tonalElevation = 6.dp,
            color = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Title: swatch + type / name / uid
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(8.dp))
                    ) {
                        ColorSwatch(
                            colorValues = group.colorValues,
                            colorType = group.colorType,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    Column {
                        Text(
                            text = materialType.ifBlank { unknownText },
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = buildString {
                                append(group.colorName.ifBlank { unknownColorText })
                                if (group.colorUid.isNotBlank()) append("  ${group.colorUid}")
                                if (group.filaColorCode.isNotBlank()) append("  ${group.filaColorCode}")
                            },
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // Large groups can contain thousands of UIDs. Compose only the visible rows.
                val sortedItems = remember(group.items) {
                    group.items.sortedByDescending { it.productionDate.ifBlank { "" } }
                }
                var pendingAnomalyItem by remember { mutableStateOf<ShareTagItem?>(null) }
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(84.dp),
                    modifier = Modifier.fillMaxWidth().heightIn(max = 200.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    gridItems(sortedItems, key = { it.sourceUid }) { item ->
                        val selected = item.sourceUid == selectedUid
                        val isItemAnomalous = item.sourceUid.uppercase() in anomalyUids
                        val chipBg = when {
                            selected -> MaterialTheme.colorScheme.primary
                            isItemAnomalous -> Color(0xFFD32F2F).copy(alpha = 0.15f)
                            else -> MaterialTheme.colorScheme.surfaceVariant
                        }
                        val chipText = when {
                            selected -> MaterialTheme.colorScheme.onPrimary
                            isItemAnomalous -> Color(0xFFD32F2F)
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        }
                        val chipBorder = if (isItemAnomalous && !selected)
                            2.dp else 0.dp
                        val chipBorderColor = if (isItemAnomalous && !selected)
                            Color(0xFFD32F2F) else Color.Transparent
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .background(chipBg, RoundedCornerShape(6.dp))
                                .border(chipBorder, chipBorderColor, RoundedCornerShape(6.dp))
                                .clickable {
                                    if (isItemAnomalous) {
                                        pendingAnomalyItem = item
                                    } else {
                                        onSelect(item)
                                        onDismiss()
                                    }
                                }
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = item.sourceUid,
                                    fontSize = 11.sp,
                                    color = chipText,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                    lineHeight = 13.sp
                                )
                                if (item.productionDate.isNotBlank()) {
                                    Text(
                                        text = item.productionDate,
                                        fontSize = 9.sp,
                                        color = chipText.copy(alpha = 0.75f),
                                        lineHeight = 11.sp
                                    )
                                }
                            }
                        }
                    }
                }
                val anomalyPendingTarget = pendingAnomalyItem
                if (anomalyPendingTarget != null) {
                    val anomalyCount = anomalyUids[anomalyPendingTarget.sourceUid.uppercase()]
                        ?: 1
                    AppAlertDialog(
                        onDismissRequest = { pendingAnomalyItem = null },
                        title = { Text(stringResource(R.string.anomaly_copy_warning_title)) },
                        text = { Text(stringResource(R.string.anomaly_copy_warning_message, anomalyCount)) },
                        confirmButton = {
                            TextButton(onClick = {
                                onSelect(anomalyPendingTarget)
                                pendingAnomalyItem = null
                                onDismiss()
                            }) { Text(stringResource(R.string.action_continue)) }
                        },
                        dismissButton = {
                            TextButton(onClick = { pendingAnomalyItem = null }) {
                                Text(stringResource(R.string.action_cancel))
                            }
                        }
                    )
                }

                // Close button
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) {
                        Text(stringResource(R.string.data_close))
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
private fun CategoryView(
    categories: List<CategoryGroup>,
    selectedUid: String?,
    expandedCategoryKeys: List<String>,
    onExpandedCategoryKeysChange: (List<String>) -> Unit,
    categoryOrder: List<String>,
    onCategoryOrderChange: (List<String>) -> Unit,
    onSelect: (ShareTagItem) -> Unit,
    unknownText: String,
    unknownColorText: String,
    unknownColorIdText: String,
    anomalyUids: Map<String, Int> = emptyMap()
) {
    val orderedCategories = remember(categories, categoryOrder) {
        if (categoryOrder.isEmpty()) categories else {
            val rank = categoryOrder.withIndex().associate { it.value to it.index }
            categories.sortedBy { rank[it.materialType] ?: Int.MAX_VALUE }
        }
    }

    // Which color group's dialog is open: pair of (materialType, ColorGroup)
    var openDialog by remember(categories) { mutableStateOf<Pair<String, ColorGroup>?>(null) }

    val lazyListState = rememberLazyListState()
    val reorderState = rememberReorderableLazyListState(lazyListState) { from, to ->
        val newOrder = orderedCategories.map { it.materialType }.toMutableList()
        if (from.index in newOrder.indices && to.index in newOrder.indices) {
            newOrder.add(to.index, newOrder.removeAt(from.index))
            onCategoryOrderChange(newOrder + categoryOrder.filterNot { it in newOrder })
        }
    }

    LazyColumn(
        state = lazyListState,
        modifier = Modifier.fillMaxSize().padding(horizontal = 4.dp, vertical = 2.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        items(orderedCategories, key = { it.materialType }) { category ->
            ReorderableItem(reorderState, key = category.materialType) { _ ->
                val catExpanded = category.materialType in expandedCategoryKeys

                Column {
                    NeuPanel(
                        modifier = Modifier.fillMaxWidth().clickable(
                            onClickLabel = stringResource(if (catExpanded) R.string.cost_collapse else R.string.cost_expand)
                        ) {
                            val updated = if (catExpanded) expandedCategoryKeys - category.materialType
                            else expandedCategoryKeys + category.materialType
                            onExpandedCategoryKeysChange(updated)
                        },
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp, vertical = 8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = category.materialType.ifBlank { unknownText },
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = "(${category.colorGroups.sumOf { it.items.size }})",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = if (catExpanded) "▲" else "▼",
                                fontSize = 10.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    AnimatedVisibility(visible = catExpanded, enter = expandVertically(), exit = shrinkVertically()) {
                        BoxWithConstraints(
                            modifier = Modifier.fillMaxWidth()
                                .padding(start = 6.dp, end = 6.dp, top = 6.dp, bottom = 4.dp)
                        ) {
                            val cellWidth = 60.dp
                            val minGap = 4.dp
                            val columns = ((maxWidth + minGap) / (cellWidth + minGap))
                                .toInt().coerceAtLeast(1)
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                category.colorGroups.chunked(columns).forEach { rowGroups ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        rowGroups.forEach { group ->
                                            Box(modifier = Modifier.width(cellWidth), contentAlignment = Alignment.Center) {
                                                ColorSwatchTile(
                                                    group = group,
                                                    onTap = { openDialog = category.materialType to group }
                                                )
                                            }
                                        }
                                        repeat(columns - rowGroups.size) {
                                            Spacer(modifier = Modifier.width(cellWidth))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // UID selection dialog
    val dialogData = openDialog
    if (dialogData != null) {
        UidSelectionDialog(
            materialType = dialogData.first,
            group = dialogData.second,
            selectedUid = selectedUid,
            unknownText = unknownText,
            unknownColorText = unknownColorText,
            unknownColorIdText = unknownColorIdText,
            onSelect = onSelect,
            onDismiss = { openDialog = null },
            anomalyUids = anomalyUids
        )
    }
}

@Composable
private fun CModifyRecoveryDialog(
    info: CModifyRecoveryInfo,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val ffKey = "FFFFFFFFFFFF"
    val keyListLabel = stringResource(R.string.tag_cuid_key_list_label)

    val strOriginalUidHeader = stringResource(R.string.tag_cuid_keys_original_uid_header, info.originalUid)
    val strTargetUidHeader = stringResource(R.string.tag_cuid_keys_target_uid_header, info.targetUid)
    val strFfFixedHeader = stringResource(R.string.tag_cuid_keys_ff_fixed_header)
    val strKeyEntryAFormat = stringResource(R.string.tag_cuid_key_entry_a)
    val strKeyEntryBFormat = stringResource(R.string.tag_cuid_key_entry_b)

    // 构建可滚动密钥区文字
    val keysText = buildString {
        appendLine(strOriginalUidHeader)
        for (i in info.originalKeysA.indices) {
            appendLine(String.format(strKeyEntryAFormat, i, info.originalKeysA.getOrElse(i) { "" }))
            appendLine(String.format(strKeyEntryBFormat, i, info.originalKeysB.getOrElse(i) { "" }))
        }
        if (info.targetKeysA.isNotEmpty() && info.targetUid != info.originalUid) {
            appendLine()
            appendLine(strTargetUidHeader)
            for (i in info.targetKeysA.indices) {
                appendLine(String.format(strKeyEntryAFormat, i, info.targetKeysA.getOrElse(i) { "" }))
                appendLine(String.format(strKeyEntryBFormat, i, info.targetKeysB.getOrElse(i) { "" }))
            }
        }
        appendLine()
        appendLine(strFfFixedHeader)
        appendLine(ffKey)
    }.trimEnd()

    // MCT 格式一键复制内容（去重后所有密钥）
    val copyText = buildString {
        val all = mutableSetOf<String>()
        info.originalKeysA.forEach { all.add(it) }
        info.originalKeysB.forEach { all.add(it) }
        info.targetKeysA.forEach { all.add(it) }
        info.targetKeysB.forEach { all.add(it) }
        all.add(ffKey)
        all.forEach { appendLine(it) }
    }.trimEnd()

    AppDialog(onDismissRequest = onDismiss) {
        NeuPanel(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(4.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = stringResource(R.string.tag_cuid_fail_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.error,
                    fontWeight = FontWeight.Bold
                )

                // UID信息
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = stringResource(R.string.tag_cuid_original_uid_format, info.originalUid),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = stringResource(R.string.tag_cuid_target_uid_format, info.targetUid),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = stringResource(R.string.tag_cuid_uid_ambiguous),
                        fontSize = 10.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                // 密钥区（固定高度可滚动）
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = keyListLabel,
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 80.dp, max = 200.dp)
                            .background(
                                MaterialTheme.colorScheme.surfaceVariant,
                                RoundedCornerShape(6.dp)
                            )
                            .padding(8.dp)
                    ) {
                        androidx.compose.foundation.text.selection.SelectionContainer {
                            Text(
                                text = keysText,
                                fontSize = 10.sp,
                                lineHeight = 14.sp,
                                fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                                modifier = Modifier.verticalScroll(rememberScrollState())
                            )
                        }
                    }
                }

                // 提示文字
                Text(
                    text = stringResource(R.string.tag_cuid_key_copy_hint),
                    fontSize = 10.sp,
                    lineHeight = 13.sp,
                    color = MaterialTheme.colorScheme.error
                )

                // 按钮行
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    NeuButton(
                        text = stringResource(R.string.tag_cuid_copy_keys),
                        icon = AppIcons.ContentCopy,
                        onClick = {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cm.setPrimaryClip(ClipData.newPlainText(keyListLabel, copyText))
                        },
                        modifier = Modifier.weight(1f)
                    )
                    NeuButton(
                        text = stringResource(R.string.action_close),
                        icon = AppIcons.Close,
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Preview
@Composable
fun TagScreen(
    items: List<ShareTagItem> = emptyList(),
    loading: Boolean = false,
    preselectedFileName: String? = null,
    writeStatusMessage: String = "",
    writeInProgress: Boolean = false,
    hideCopiedTags: Boolean = true,
    dualTagMode: Boolean = false,
    tagViewMode: String = "list",
    onStartWrite: (ShareTagItem) -> Unit = {},
    onDelete: (ShareTagItem) -> String = { "" },
    onCancelWrite: () -> Unit = {},
    onStartCModify: (ShareTagItem) -> Unit = {},
    cModifyInProgress: Boolean = false,
    cModifyRecoveryInfo: com.m0h31h31.bamburfidreader.model.CModifyRecoveryInfo? = null,
    onDismissCModifyRecovery: () -> Unit = {},
    onRefresh: () -> Unit = {},
    anomalyUids: Map<String, Int> = emptyMap(),
    /** 当用户选中某个标签时回调（传入 sourceUid），用于触发后端复制人数查询 */
    onTagSelected: (String) -> Unit = {},
    /** 当前选中标签在后端的复制人数，null 表示尚未查询或查询失败 */
    selectedTagCopyCount: Int? = null,
    /** 复制上限（0 = 不限制）。超过后禁止写入按钮，当前不启用 */
    copyLimit: Int = 0,
    modifier: Modifier = Modifier
) {
    val uiStyle = LocalAppUiStyle.current
    val context = LocalContext.current
    var query by remember { mutableStateOf("") }
    var selectedUid by remember { mutableStateOf<String?>(null) }
    var hintMessage by remember { mutableStateOf("") }
    var pendingDeleteItem by remember { mutableStateOf<ShareTagItem?>(null) }
    var pendingAnomalyWriteItem by remember { mutableStateOf<ShareTagItem?>(null) }
    var colorFilterHex by remember { mutableStateOf<String?>(null) }
    val pickCameraColor = rememberCameraColorPicker { colorFilterHex = it }

    var expandedCategoryKeys by rememberSaveable { mutableStateOf(listOf<String>()) }
    var noticesExpanded by rememberSaveable {
        val saved = context.getSharedPreferences("ui_prefs", android.content.Context.MODE_PRIVATE)
            .getBoolean("tag_notices_expanded", true)
        mutableStateOf(saved)
    }
    var categoryOrder by rememberSaveable {
        val saved = context.getSharedPreferences("ui_prefs", android.content.Context.MODE_PRIVATE)
            .getString("tag_category_order", "") ?: ""
        mutableStateOf(if (saved.isBlank()) listOf() else saved.split("\u001F").filter { it.isNotBlank() })
    }

    val unknownText = stringResource(R.string.label_unknown)
    val unknownColorText = stringResource(R.string.data_unknown_color)
    val unknownColorIdText = stringResource(R.string.tag_unknown_color_id)
    val selectOneFirstText = stringResource(R.string.tag_select_one_first)

    var preselectionApplied by remember(preselectedFileName) { mutableStateOf(false) }
    LaunchedEffect(preselectedFileName, items) {
        val target = preselectedFileName
        if (!preselectionApplied && !target.isNullOrBlank()) {
            items.firstOrNull { it.fileName == target }?.let { matched ->
                selectedUid = matched.sourceUid
                preselectionApplied = true
            }
        }
    }

    val selectedItem = remember(items, selectedUid) {
        selectedUid?.let { uid -> items.firstOrNull { it.sourceUid == uid } }
    }
    LaunchedEffect(selectedItem?.sourceUid) {
        selectedItem?.sourceUid?.takeIf { it.isNotBlank() }?.let(onTagSelected)
    }

    val locales = LocalConfiguration.current.locales
    val queryText = query.trim()
    val colorHex = colorFilterHex
    val copyThreshold = if (dualTagMode) 2 else 1
    var result by remember(items, hideCopiedTags, copyThreshold, locales, tagViewMode) {
        mutableStateOf<TagSearchResult?>(null)
    }
    LaunchedEffect(items, hideCopiedTags, copyThreshold, queryText, colorHex, locales, tagViewMode) {
        if (queryText.isNotEmpty()) delay(120)
        result = context.searchTags(
            items, hideCopiedTags, copyThreshold, queryText, colorHex, tagViewMode == "category", unknownText
        )
    }
    val categories = result?.categories.orEmpty()
    val listItems = result?.rows.orEmpty()

    Surface(modifier = modifier.fillMaxSize().neuBackground(), color = MaterialTheme.colorScheme.background) {
        Column(
            modifier = Modifier.fillMaxSize().statusBarsPadding().padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                AppSearchBar(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = stringResource(R.string.tag_search_placeholder),
                    modifier = Modifier.weight(1f)
                )
                Box {
                    IconButton(onClick = pickCameraColor) {
                        Icon(
                            imageVector = AppIcons.PhotoCamera,
                            contentDescription = stringResource(R.string.creality_btn_camera_color),
                            tint = if (colorFilterHex != null)
                                MaterialTheme.colorScheme.primary
                            else
                                MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (colorFilterHex != null) {
                        val dotColor = try {
                            Color(android.graphics.Color.parseColor("#$colorFilterHex"))
                        } catch (_: Exception) { Color.Gray }
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .align(Alignment.TopEnd)
                                .clip(CircleShape)
                                .background(dotColor)
                                .border(1.dp, MaterialTheme.colorScheme.background, CircleShape)
                        )
                    }
                }
                if (colorFilterHex != null) {
                    IconButton(onClick = { colorFilterHex = null }) {
                        Icon(
                            imageVector = AppIcons.Close,
                            contentDescription = stringResource(R.string.tag_clear_color_filter),
                            modifier = Modifier.size(18.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            if (hintMessage.isNotBlank()) {
                Text(text = hintMessage, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(
                text = stringResource(R.string.tag_summary_format, items.size, listItems.size),
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            NeuPanel(
                modifier = Modifier.fillMaxWidth().weight(1f),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(6.dp)
            ) {
                PullToRefreshBox(
                    isRefreshing = loading,
                    onRefresh = {
                        if (!loading) onRefresh()
                    },
                    modifier = Modifier.fillMaxSize()
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                    if (tagViewMode == "category") {
                        CategoryView(
                            categories = categories,
                            selectedUid = selectedUid,
                            expandedCategoryKeys = expandedCategoryKeys,
                            onExpandedCategoryKeysChange = { expandedCategoryKeys = it },
                            categoryOrder = categoryOrder,
                            onCategoryOrderChange = { newOrder ->
                                categoryOrder = newOrder
                                context.getSharedPreferences("ui_prefs", android.content.Context.MODE_PRIVATE)
                                    .edit().putString("tag_category_order", newOrder.joinToString("\u001F")).apply()
                            },
                            onSelect = { item -> selectedUid = item.sourceUid },
                            unknownText = unknownText,
                            unknownColorText = unknownColorText,
                            unknownColorIdText = unknownColorIdText,
                            anomalyUids = anomalyUids
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize().padding(horizontal = 4.dp, vertical = 2.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            items(listItems, key = { it.sourceUid }) { item ->
                                TagListItem(
                                    item = item,
                                    selected = item.sourceUid == selectedUid,
                                    onSelect = { selectedUid = item.sourceUid },
                                    onDeleteRequest = { pendingDeleteItem = item },
                                    unknownText = unknownText,
                                    unknownColorText = unknownColorText,
                                    unknownColorIdText = unknownColorIdText,
                                    uiStyle = uiStyle,
                                    isAnomalous = item.sourceUid.uppercase() in anomalyUids
                                )
                            }
                        }
                    }
                    if (loading || result == null) {
                        Row(
                            modifier = Modifier.align(Alignment.Center).padding(8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AppCircularProgressIndicator(modifier = Modifier.width(18.dp).height(18.dp))
                            Text(text = stringResource(R.string.tag_loading_shared_data), fontSize = 13.sp)
                        }
                    }
                } // end Box
                } // end PullToRefreshBox
            }

            // Notice panel with show/hide toggle
            NeuPanel(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(9.dp)
            ) {
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth().clickable(
                            onClickLabel = stringResource(if (noticesExpanded) R.string.cost_collapse else R.string.cost_expand)
                        ) {
                        val v = !noticesExpanded
                        noticesExpanded = v
                        context.getSharedPreferences("ui_prefs", android.content.Context.MODE_PRIVATE)
                            .edit().putBoolean("tag_notices_expanded", v).apply()
                    },
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            stringResource(R.string.tag_write_notice_title),
                            color = MaterialTheme.colorScheme.error,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (noticesExpanded) "▲" else "▼",
                            fontSize = 9.sp,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                    AnimatedVisibility(visible = noticesExpanded, enter = expandVertically(), exit = shrinkVertically()) {
                        Column(
                            modifier = Modifier.padding(top = 4.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(stringResource(R.string.tag_write_notice_1), fontSize = 10.sp, lineHeight = 12.sp, fontWeight = FontWeight.Bold)
                            Text(stringResource(R.string.tag_write_notice_2), fontSize = 10.sp, lineHeight = 12.sp, fontWeight = FontWeight.Bold)
                            Text(stringResource(R.string.tag_write_notice_3), fontSize = 10.sp, lineHeight = 12.sp, fontWeight = FontWeight.Bold)
                            Text(stringResource(R.string.tag_write_notice_4), color = MaterialTheme.colorScheme.error, fontSize = 10.sp, lineHeight = 12.sp, fontWeight = FontWeight.Bold)
//                            Text(stringResource(R.string.tag_write_notice_5), color = MaterialTheme.colorScheme.error, fontSize = 10.sp, lineHeight = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            if (selectedItem != null) {
                val copyCount = selectedTagCopyCount
                val limitExceeded = copyLimit > 0 && copyCount != null && copyCount >= copyLimit
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = stringResource(R.string.tag_current_selection, selectedItem.sourceUid),
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (copyCount != null) {
                        Text(
                            text = stringResource(R.string.tag_uid_copy_count, copyCount),
                            fontSize = 12.sp,
                            color = if (limitExceeded) MaterialTheme.colorScheme.error
                                    else MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = if (limitExceeded) FontWeight.Bold else FontWeight.Normal
                        )
                    }
                }
            }

            val deleteTarget = pendingDeleteItem
            if (deleteTarget != null) {
                val deleteSuccessText = stringResource(R.string.share_tag_delete_success_format, deleteTarget.sourceUid)
                AppAlertDialog(
                    onDismissRequest = { pendingDeleteItem = null },
                    title = { Text(stringResource(R.string.tag_delete_confirm_title)) },
                    text = { Text(stringResource(R.string.tag_delete_confirm_message, deleteTarget.sourceUid)) },
                    confirmButton = {
                        TextButton(onClick = {
                            val message = onDelete(deleteTarget)
                            hintMessage = message
                            val deleted = message == deleteSuccessText
                            if (deleted && selectedUid == deleteTarget.sourceUid) selectedUid = null
                            pendingDeleteItem = null
                        }) { Text(stringResource(R.string.action_delete)) }
                    },
                    dismissButton = {
                        TextButton(onClick = { pendingDeleteItem = null }) { Text(stringResource(R.string.action_cancel)) }
                    }
                )
            }
            val anomalyWriteTarget = pendingAnomalyWriteItem
            if (anomalyWriteTarget != null) {
                val anomalyWriteCount = anomalyUids[anomalyWriteTarget.sourceUid.uppercase()]
                    ?: 1
                AppAlertDialog(
                    onDismissRequest = { pendingAnomalyWriteItem = null },
                    title = { Text(stringResource(R.string.anomaly_copy_warning_title)) },
                    text = { Text(stringResource(R.string.anomaly_copy_warning_message, anomalyWriteCount)) },
                    confirmButton = {
                        TextButton(onClick = {
                            onStartWrite(anomalyWriteTarget)
                            pendingAnomalyWriteItem = null
                        }) { Text(stringResource(R.string.tag_continue_write)) }
                    },
                    dismissButton = {
                        TextButton(onClick = { pendingAnomalyWriteItem = null }) {
                            Text(stringResource(R.string.action_cancel))
                        }
                    }
                )
            }

            val limitExceededForWrite = run {
                val cnt = selectedTagCopyCount
                copyLimit > 0 && cnt != null && cnt >= copyLimit
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                NeuButton(
                    text = if (writeInProgress) stringResource(R.string.tag_cancel_write)
                           else stringResource(R.string.tag_start_write),
                    icon = if (writeInProgress) AppIcons.Close else AppIcons.Edit,
                    onClick = {
                        if (writeInProgress) {
                            onCancelWrite()
                        } else {
                            val item = selectedItem
                            if (item != null) {
                                if (item.sourceUid.uppercase() in anomalyUids) {
                                    pendingAnomalyWriteItem = item
                                } else {
                                    onStartWrite(item)
                                }
                            } else {
                                hintMessage = selectOneFirstText
                            }
                        }
                    },
                    enabled = writeInProgress || (!cModifyInProgress && selectedItem != null && !limitExceededForWrite),
                    modifier = Modifier.weight(1f)
                )
                NeuButton(
                    text = if (cModifyInProgress) stringResource(R.string.tag_cancel_c_modify)
                           else stringResource(R.string.tag_cuid_change),
                    icon = if (cModifyInProgress) AppIcons.Close else AppIcons.ContentCopy,
                    onClick = {
                        if (cModifyInProgress) {
                            onCancelWrite()
                        } else {
                            val item = selectedItem
                            if (item != null) onStartCModify(item) else hintMessage = selectOneFirstText
                        }
                    },
                    enabled = cModifyInProgress || (!writeInProgress && selectedItem != null),
                    modifier = Modifier.weight(1f)
                )
            }

            if (writeStatusMessage.isNotBlank()) {
                val recoveryReady = preselectedFileName != null &&
                    writeStatusMessage == stringResource(R.string.copy_recovery_found, preselectedFileName.removeSuffix(".txt"))
                val inProgress = recoveryReady || writeStatusMessage == stringResource(R.string.copy_recovery_searching) ||
                    (writeInProgress || cModifyInProgress) && (
                        writeStatusMessage == stringResource(R.string.copy_write_ready) ||
                        writeStatusMessage == stringResource(R.string.copy_write_in_progress) ||
                        writeStatusMessage == stringResource(R.string.copy_verify_in_progress) ||
                        writeStatusMessage == stringResource(R.string.copy_write_done_verifying) ||
                        writeStatusMessage == stringResource(R.string.tag_c_modify_ready) ||
                        writeStatusMessage == stringResource(R.string.tag_c_modify_in_progress) ||
                        matchesSectorProgress(writeStatusMessage, R.string.bambu_nfc_format_trailer_status_format) ||
                        matchesSectorProgress(writeStatusMessage, R.string.bambu_nfc_format_clearing_status_format) ||
                        matchesSectorProgress(writeStatusMessage, R.string.bambu_nfc_write_sector_status_format)
                    )
                val statusColor = when (writeStatusMessage) {
                    stringResource(R.string.copy_write_verify_success),
                    stringResource(R.string.bambu_nfc_verify_success),
                    stringResource(R.string.bambu_nfc_write_success) -> MaterialTheme.colorScheme.primary
                    stringResource(R.string.copy_write_stopped_leave_page),
                    stringResource(R.string.copy_duplicate_canceled),
                    stringResource(R.string.copy_finish_current_task_first) -> MaterialTheme.colorScheme.onSurfaceVariant
                    else -> if (inProgress) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (inProgress) {
                        AppCircularProgressIndicator(modifier = Modifier.size(15.dp))
                    }
                    Text(text = writeStatusMessage, fontSize = 13.sp, color = statusColor, fontWeight = FontWeight.Bold)
                }
            }
        }

        // CUID 修改失败恢复弹窗
        if (cModifyRecoveryInfo != null) {
            CModifyRecoveryDialog(
                info = cModifyRecoveryInfo,
                onDismiss = onDismissCModifyRecovery
            )
        }
    }
}
