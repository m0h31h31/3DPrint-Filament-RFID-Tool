package com.m0h31h31.bamburfidreader

import android.content.Context
import com.m0h31h31.bamburfidreader.R
import com.m0h31h31.bamburfidreader.data.findBambuFilamentMatch
import com.m0h31h31.bamburfidreader.data.normalizeBambuColorCode
import com.m0h31h31.bamburfidreader.data.FilamentDbHelper
import com.m0h31h31.bamburfidreader.model.DisplayData
import com.m0h31h31.bamburfidreader.model.FilamentColorEntry
import com.m0h31h31.bamburfidreader.model.ParsedBlockData
import com.m0h31h31.bamburfidreader.model.ParsedField
import com.m0h31h31.bamburfidreader.util.normalizeColorValue
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Locale

data class ProcessedTagData(
    val blockHexes: List<String>,
    val parsedFields: List<ParsedField>,
    val displayData: DisplayData,
    val materialId: String = "",
    val rawColorCode: String = "",
    val trayUidHex: String,
    val remainingPercent: Float,
    val remainingGrams: Int,
    val totalWeightGrams: Int
)

/**
 * 数据处理模块：
 * - 输入：RawTagReadData（读卡层原始数据）
 * - 输出：ProcessedTagData（可直接用于 UI 的结构化数据）
 * - 副作用：按规则写入库存相关数据库字段
 */
object NfcTagProcessor {
    /**
     * 仅解析，不写入数据库。
     * 用于从 share 目录文件做预览展示。
     */
    fun parseForPreview(
        context: Context,
        rawBlocks: List<ByteArray?>,
        dbHelper: FilamentDbHelper?,
        filamentCache: HashMap<String, List<FilamentColorEntry>>? = null,
        logger: (String) -> Unit
    ): ProcessedTagData {
        val blocksForParsing = listOf(
            rawBlocks.getOrNull(0),
            rawBlocks.getOrNull(1),
            rawBlocks.getOrNull(2),
            rawBlocks.getOrNull(3),
            rawBlocks.getOrNull(4),
            rawBlocks.getOrNull(5),
            rawBlocks.getOrNull(6),
            rawBlocks.getOrNull(7)
        )
        val block12 = rawBlocks.getOrNull(12)
        val block16 = rawBlocks.getOrNull(16)

        val parsedBlockData = parseBlocks(blocksForParsing, block12, block16, logger, context)
        val displayData = buildDisplayData(parsedBlockData, dbHelper, logger, context, filamentCache = filamentCache)
        val totalWeightGrams = extractWeightGrams(parsedBlockData.fields)
        val trayUidHex = rawBlocks.getOrNull(9)?.toHex().orEmpty()

        return ProcessedTagData(
            blockHexes = blocksForParsing.map { it?.toHex().orEmpty() },
            parsedFields = parsedBlockData.fields,
            displayData = displayData,
            materialId = parsedBlockData.materialId,
            rawColorCode = parsedBlockData.colorCode,
            trayUidHex = trayUidHex,
            remainingPercent = 0f,
            remainingGrams = 0,
            totalWeightGrams = totalWeightGrams
        )
    }

    /**
     * 从原始块数据中解析业务字段，并同步库存数据。
     *
     * 该函数职责：
     * 1. 从原始块提取需要解析的块；
     * 2. 解析材料、颜色、重量等字段；
     * 3. 结合数据库历史记录计算余量；
     * 4. 持久化库存与显示关联字段；
     * 5. 组装 UI 需要的结果结构。
     */
    fun parseAndPersist(
        context: Context,
        rawData: RawTagReadData,
        dbHelper: FilamentDbHelper?,
        defaultRemainingPercent: Float,
        logger: (String) -> Unit,
        appendLog: (String, String) -> Unit
    ): ProcessedTagData {
        val rawBlocks = rawData.rawBlocks
        // 业务解析当前只依赖 block0..7 + block12 + block16。
        val blocksForParsing = listOf(
            rawBlocks.getOrNull(0),
            rawBlocks.getOrNull(1),
            rawBlocks.getOrNull(2),
            rawBlocks.getOrNull(3),
            rawBlocks.getOrNull(4),
            rawBlocks.getOrNull(5),
            rawBlocks.getOrNull(6),
            rawBlocks.getOrNull(7)
        )
        val block12 = rawBlocks.getOrNull(12)
        val block16 = rawBlocks.getOrNull(16)

        val parsedBlockData = parseBlocks(blocksForParsing, block12, block16, logger, context)

        val totalWeightGrams = extractWeightGrams(parsedBlockData.fields)

        // 托盘 UID 存在于区块9，作为库存表主键。
        val trayUidHex = rawBlocks.getOrNull(9)?.toHex().orEmpty()
        var remainingPercent = defaultRemainingPercent
        var remainingGrams = 0

        // 读取并更新“剩余百分比/克重/总克重”。
        if (trayUidHex.isNotBlank()) {
            val db = dbHelper?.writableDatabase
            if (db != null) {
                val stored = dbHelper.getTrayRemainingPercent(db, trayUidHex)
                val storedGrams = dbHelper.getTrayRemainingGrams(db, trayUidHex)
                remainingPercent = stored ?: defaultRemainingPercent
                remainingGrams = storedGrams ?: 0
                if (remainingGrams == 0 && totalWeightGrams > 0) {
                    remainingGrams = totalWeightGrams
                }
                dbHelper.upsertTrayRemaining(
                    db,
                    trayUidHex,
                    remainingPercent,
                    remainingGrams,
                    totalWeightGrams
                )
            }
            logger("托盘UID(区块9): $trayUidHex, 余量: $remainingPercent%")
            appendLog("I", "托盘UID(区块9): $trayUidHex, 余量: $remainingPercent%")
        } else {
            logger("未在区块9读取到UID")
            appendLog("W", "未在区块9读取到UID")
        }

        // 解析显示字段（类型、颜色名、颜色代码、颜色展示方案）。
        val displayData = buildDisplayData(parsedBlockData, dbHelper, logger, context)
        val productionDate = findFieldValue(parsedBlockData.fields, "Block 12 Production Date")
        // 持久化库存详情，便于库存页与数据页直接查询展示。
        if (trayUidHex.isNotBlank()) {
            val db = dbHelper?.writableDatabase
            if (db != null) {
                val filamentId =
                    dbHelper.getFilamentId(db, parsedBlockData.materialId, displayData.colorCode)
                dbHelper.upsertTrayInventory(
                    db = db,
                    trayUid = trayUidHex,
                    remainingPercent = remainingPercent,
                    remainingGrams = remainingGrams,
                    totalWeightGrams = totalWeightGrams,
                    filamentId = filamentId,
                    materialId = parsedBlockData.materialId,
                    materialType = displayData.type,
                    detailedMaterialType = displayData.detailedType,
                    colorName = displayData.colorName,
                    colorNameEn = displayData.colorNameEn.ifBlank { null },
                    filaColorCode = displayData.filaColorCode.ifBlank { null },
                    colorCode = displayData.colorCode,
                    colorType = displayData.colorType,
                    colorValues = displayData.colorValues.joinToString(separator = ","),
                    productionDate = productionDate.ifBlank { null }
                )
            }
        }

        // 返回给 UI 层使用的聚合数据。
        return ProcessedTagData(
            blockHexes = blocksForParsing.map { it?.toHex().orEmpty() },
            parsedFields = parsedBlockData.fields,
            displayData = displayData,
            materialId = parsedBlockData.materialId,
            rawColorCode = parsedBlockData.colorCode,
            trayUidHex = trayUidHex,
            remainingPercent = remainingPercent,
            remainingGrams = remainingGrams,
            totalWeightGrams = totalWeightGrams
        )
    }
}

/**
 * 解析关键块为结构化字段。
 */
private fun parseBlocks(
    blocks: List<ByteArray?>,
    block12: ByteArray?,
    block16: ByteArray?,
    logger: (String) -> Unit,
    context: Context
): ParsedBlockData {
    val parsed = ArrayList<ParsedField>()
    var materialId = ""
    var colorCode = ""
    var filamentType = ""
    var detailedFilamentType = ""
    val colorValues = ArrayList<String>()

    // block1: 材料变体与材料 ID。
    val block1 = blocks.getOrNull(1)
    if (block1 != null && block1.size >= 16) {
        val variantId = asciiOrHex(block1.copyOfRange(0, 8))
        colorCode = normalizeBambuColorCode(variantId)
        val materialIdBytes = block1.copyOfRange(8, 16)
        materialId = asciiOnly(materialIdBytes)
        val materialDisplay = materialId.ifBlank { materialIdBytes.toHex() }
        if (variantId.isNotBlank()) {
            parsed.add(ParsedField("Block 1 Material Variant ID", variantId))
        }
        if (materialDisplay.isNotBlank()) {
            parsed.add(ParsedField("Block 1 Material ID", materialDisplay))
        }
    }

    // block2: 基础耗材类型（如 PLA、PETG 等）。
    val block2 = blocks.getOrNull(2)
    if (block2 != null && block2.size >= 16) {
        filamentType = asciiOrHex(block2.copyOfRange(0, 16))
        if (filamentType.isNotBlank()) {
            parsed.add(ParsedField("Block 2 Filament Type", filamentType))
        }
    }

    // block4: 更详细的耗材类型。
    val block4 = blocks.getOrNull(4)
    if (block4 != null && block4.size >= 16) {
        detailedFilamentType = asciiOrHex(block4.copyOfRange(0, 16))
        if (detailedFilamentType.isNotBlank()) {
            parsed.add(ParsedField("Block 4 Detailed Filament Type", detailedFilamentType))
        }
    }

    // block5: 颜色 RGBA、卷重、线径。
    val block5 = blocks.getOrNull(5)
    if (block5 != null && block5.size >= 16) {
        val colorRgba = "#" + block5.copyOfRange(0, 4).toHex()
        parsed.add(ParsedField("Block 5 Color RGBA", colorRgba))
        normalizeColorValue(colorRgba).takeIf { it.isNotBlank() }?.let { colorValues.add(it) }

        toUInt16LE(block5, 4)?.let {
            val grams = context.getString(R.string.unit_grams)
            parsed.add(ParsedField("Block 5 Spool Weight", "$it $grams"))
        }
        parseDiameter(block5, context).takeIf { it.isNotBlank() }?.let {
            parsed.add(ParsedField("Block 5 Filament Diameter", it))
        }
    }

    // block6: 烘干温度/时长、床温、喷嘴温度等工艺参数。
    val block6 = blocks.getOrNull(6)
    if (block6 != null && block6.size >= 16) {
        toUInt16LE(block6, 0)?.let {
            parsed.add(
                ParsedField(
                    "Block 6 Drying Temperature",
                    context.getString(R.string.reader_temperature_value, it)
                )
            )
        }
        toUInt16LE(block6, 2)?.let {
            val hours = context.getString(R.string.unit_hours)
            parsed.add(ParsedField("Block 6 Drying Time", "$it $hours"))
        }
        toUInt16LE(block6, 4)?.let {
            parsed.add(
                ParsedField(
                    "Block 6 Bed Temperature Type",
                    "$it"
                )
            )
        }
        toUInt16LE(block6, 6)?.let { parsed.add(ParsedField("Block 6 Bed Temperature", context.getString(R.string.reader_temperature_value, it))) }
        toUInt16LE(block6, 8)?.let {
            parsed.add(
                ParsedField(
                    "Block 6 Max Hotend Temperature",
                    context.getString(R.string.reader_temperature_value, it)
                )
            )
        }
        toUInt16LE(block6, 10)?.let {
            parsed.add(
                ParsedField(
                    "Block 6 Min Hotend Temperature",
                    context.getString(R.string.reader_temperature_value, it)
                )
            )
        }
    }

    // block12: 生产时间。
    if (block12 != null && block12.size >= 16) {
        formatProductionDate(asciiOrHex(block12.copyOfRange(0, 16)))
            .takeIf { it.isNotBlank() }
            ?.let { parsed.add(ParsedField("Block 12 Production Date", it)) }
    }

    // block16: 多色扩展信息（例如拼色、渐变）。
    colorValues.addAll(parseAdditionalColors(block16, logger))

    logger("解析到的颜色值: ${colorValues.joinToString(", ")}")

    return ParsedBlockData(
        fields = parsed,
        materialId = materialId,
        colorCode = colorCode,
        filamentType = filamentType,
        detailedFilamentType = detailedFilamentType,
        colorValues = colorValues
    )
}

/**
 * 解析 block16 的扩展颜色列表。
 *
 * 协议约束：
 * - offset 0..1 为 marker，必须是 0x0002；
 * - offset 2..3 为颜色数量；
 * - 后续每 4 字节一个 RGBA。
 */
private fun parseAdditionalColors(block16: ByteArray?, logger: (String) -> Unit): List<String> {
    if (block16 == null || block16.size < 8) return emptyList()

    val hex = block16.joinToString(" ") { "%02X".format(it) }

    logger("block16 HEX: $hex")
    val markerLe = toUInt16LE(block16, 0) ?: return emptyList()
    val markerBe = toUInt16BE(block16, 0) ?: return emptyList()
    if (markerLe != 0x0002 && markerBe != 0x0002) return emptyList()

    val countLe = toUInt16LE(block16, 2) ?: 0
    val countBe = toUInt16BE(block16, 2) ?: 0
    val slots = (block16.size - 4) / 4

    // 兼容两种协议语义：
    // 1) count = 总颜色数（包含主色）-> 需要减 1 得到附加色个数
    // 2) count = 附加色个数（不包含主色）-> 直接使用 count
    val candidateCounts = linkedSetOf(
        countLe,
        countLe - 1,
        countBe,
        countBe - 1
    ).filter { it > 0 }

    fun parseByLimit(limit: Int): List<String> {
        val actual = minOf(limit, slots)
        val colors = ArrayList<String>(actual)
        for (i in 0 until actual) {
            val start = 4 + i * 4
            val colorBytes = block16.copyOfRange(start, start + 4)
            if (colorBytes.all { it == 0.toByte() }) continue
            val normalized = normalizeColorValue("#" + colorBytes.reversedArray().toHex())
            if (normalized.isNotBlank()) colors.add(normalized)
        }
        return colors
    }

    val best = candidateCounts
        .map { candidate -> candidate to parseByLimit(candidate) }
        .maxByOrNull { (_, colors) -> colors.size }
        ?.second
        .orEmpty()

    if (best.isNotEmpty()) {
        logger(
            "区块16多色数据: 标识LE=0x%04X 标识BE=0x%04X 计数LE=%d 计数BE=%d 颜色=%s".format(
                markerLe,
                markerBe,
                countLe,
                countBe,
                best.joinToString(",")
            )
        )
    }
    return best
}

/**
 * 构建 UI 展示数据。
 *
 * 优先级：
 * 1. 优先使用数据库配置匹配结果；
 * 2. 匹配失败时回落到标签字段内容。
 */
private fun buildDisplayData(
    parsedBlockData: ParsedBlockData,
    dbHelper: FilamentDbHelper?,
    logger: (String) -> Unit,
    context: Context,
    filamentCache: HashMap<String, List<FilamentColorEntry>>? = null
): DisplayData {
    var type = ""
    var detailedType = ""
    var colorName = ""
    var colorNameEn = ""
    var filaColorCode = ""
    var colorCode = parsedBlockData.colorCode
    var colorType = ""
    var colorValues = parsedBlockData.colorValues

    if (dbHelper != null && parsedBlockData.materialId.isNotBlank()) {
        val entries = queryFilamentEntries(
            dbHelper,
            parsedBlockData.materialId,
            parsedBlockData.colorCode,
            logger = logger,
            filamentCache = filamentCache
        )
        val entry = findBambuFilamentMatch(entries, parsedBlockData.materialId, parsedBlockData.colorCode)
        if (entry != null) {
            type = entry.filaType
            detailedType = entry.filaDetailedType
            colorName = entry.colorNameZh.ifBlank { entry.colorNameEn }
            colorNameEn = entry.colorNameEn
            filaColorCode = entry.filaColorCode
            colorCode = entry.colorCode
            colorType = entry.colorType
            if (entry.colorValues.isNotEmpty()) colorValues = entry.colorValues
        }
    }

    if (type.isBlank()) {
        type = findFieldValue(
            parsedBlockData.fields,
            "Block 2 Filament Type"
        )
        if (isLikelyHex(type)) type = ""
    }
    if (detailedType.isBlank()) {
        detailedType = findFieldValue(
            parsedBlockData.fields,
            "Block 4 Detailed Filament Type"
        )
        if (isLikelyHex(detailedType)) detailedType = ""
    }

    val secondaryFields = buildSecondaryFields(parsedBlockData.fields, context).toMutableList()
    if (colorType.isNotBlank()) {
        val colorTypeLabel = context.getString(R.string.field_color_type)
        val colorTypeDisplay = localizeColorType(colorType, context)
        secondaryFields.add(0, ParsedField(colorTypeLabel, colorTypeDisplay))
    }

    return DisplayData(
        type = type,
        detailedType = detailedType,
        colorName = colorName,
        colorNameEn = colorNameEn,
        filaColorCode = filaColorCode,
        colorCode = colorCode,
        colorType = colorType,
        colorValues = colorValues,
        secondaryFields = secondaryFields
    )
}

// 将内部解析字段映射为 UI 二级信息展示。
private fun buildSecondaryFields(fields: List<ParsedField>, context: Context): List<ParsedField> {
    val labelMap = linkedMapOf(
        "Block 5 Spool Weight"          to context.getString(R.string.field_spool_weight),
        "Block 5 Filament Diameter"     to context.getString(R.string.field_filament_diameter),
        "Block 6 Drying Temperature"    to context.getString(R.string.field_drying_temp),
        "Block 6 Drying Time"           to context.getString(R.string.field_drying_time),
        "Block 6 Max Hotend Temperature" to context.getString(R.string.field_max_hotend_temp),
        "Block 6 Min Hotend Temperature" to context.getString(R.string.field_min_hotend_temp),
        "Block 12 Production Date"      to context.getString(R.string.field_production_date)
    )
    val result = ArrayList<ParsedField>()
    for ((label, displayLabel) in labelMap) {
        val value = fields.firstOrNull { it.label == label }?.value.orEmpty()
        if (value.isNotBlank() && !isLikelyHex(value)) {
            result.add(ParsedField(displayLabel, value))
        }
    }
    return result
}

// 将数据库中存储的中文颜色类型映射为本地化显示文本。
internal fun localizeColorType(raw: String, context: Context): String {
    // These are catalog keys from the imported dictionary, independent of the display language.
    val label = when (raw.trim().lowercase(Locale.ROOT)) {
        "单色", "單色", "single", "solid" -> R.string.color_type_single
        "多色", "多拼色", "多色拼接", "multi", "multicolor" -> R.string.color_type_multi
        "渐变色", "漸變色", "漸層色", "gradient" -> R.string.color_type_gradient
        else -> return raw
    }
    return context.getString(label)
}

// 查询 filaments 表，按 materialId + 颜色数量（可选）定位候选项。
// filamentCache：批量导入时传入，按 "filaId:colorCount" 缓存结果，避免重复查询。
private fun queryFilamentEntries(
    dbHelper: FilamentDbHelper,
    filaId: String,
    rawColorCode: String,
    logger: (String) -> Unit,
    filamentCache: HashMap<String, List<FilamentColorEntry>>? = null
): List<FilamentColorEntry> {
    val db = dbHelper.readableDatabase
    val colorCode = normalizeBambuColorCode(rawColorCode)
    logger("Query filament by fila_id=$filaId color_code=$colorCode")

    fun queryBy(selection: String, selectionArgs: Array<String>, cacheKey: String): List<FilamentColorEntry> {
        filamentCache?.get(cacheKey)?.let { return it }
        val entries = ArrayList<FilamentColorEntry>()
        val cursor = db.query(
            "filaments",
            arrayOf(
                "fila_color_code",
                "color_code",
                "fila_id",
                "fila_color_type",
                "fila_type",
                "fila_detailed_type",
                "color_name_zh",
                "color_name_en",
                "color_values",
                "color_count"
            ),
            selection,
            selectionArgs,
            null,
            null,
            "fila_color_code ASC"
        )
        cursor.use {
            while (it.moveToNext()) {
                val colorValues = it.getString(8)
                    ?.split(',')
                    ?.map { value -> normalizeColorValue(value.trim()) }
                    ?.filter { value -> value.isNotEmpty() }
                    ?: emptyList()
                entries.add(
                    FilamentColorEntry(
                        filaColorCode = it.getString(0).orEmpty(),
                        colorCode = it.getString(1).orEmpty(),
                        filaId = it.getString(2).orEmpty(),
                        colorType = it.getString(3).orEmpty(),
                        filaType = it.getString(4).orEmpty(),
                        filaDetailedType = it.getString(5).orEmpty(),
                        colorNameZh = it.getString(6).orEmpty(),
                        colorNameEn = it.getString(7).orEmpty(),
                        colorValues = colorValues,
                        colorCount = it.getInt(9)
                    )
                )
            }
        }
        filamentCache?.set(cacheKey, entries)
        return entries
    }

    if (filaId.isBlank() || colorCode.isBlank()) return emptyList()
    return queryBy(
        selection = "fila_id = ? AND color_code = ?",
        selectionArgs = arrayOf(filaId, colorCode),
        cacheKey = "$filaId:$colorCode"
    )
}

// 从“Block 5 Spool Weight”字段中提取数字克重。
private fun extractWeightGrams(fields: List<ParsedField>): Int {
    val field = fields.firstOrNull { it.label == "Block 5 Spool Weight" } ?: return 0
    val digits = field.value.filter { it.isDigit() }
    return digits.toIntOrNull() ?: 0
}

// 按优先顺序取第一个非空字段值。
private fun findFieldValue(fields: List<ParsedField>, vararg labels: String): String {
    for (label in labels) {
        val value = fields.firstOrNull { it.label == label }?.value.orEmpty()
        if (value.isNotBlank()) return value
    }
    return ""
}

// 粗略判断字符串是否更像原始十六进制数据而非可读文本。
private fun isLikelyHex(value: String): Boolean {
    val cleaned = value.replace(" ", "")
    if (cleaned.length < 8) return false
    return cleaned.all { it in '0'..'9' || it in 'A'..'F' || it in 'a'..'f' }
}

// 优先返回可打印 ASCII，否则回落为 HEX。
private fun asciiOrHex(bytes: ByteArray): String {
    val trimmed = trimPadding(bytes)
    if (trimmed.isEmpty()) return ""
    val printable = trimmed.all { it in 0x20..0x7E }
    return if (printable) String(trimmed, Charsets.US_ASCII) else trimmed.toHex()
}

// 仅接受可打印 ASCII，不可打印时返回空字符串。
private fun asciiOnly(bytes: ByteArray): String {
    val trimmed = trimPadding(bytes)
    if (trimmed.isEmpty()) return ""
    val printable = trimmed.all { it in 0x20..0x7E }
    return if (printable) String(trimmed, Charsets.US_ASCII) else ""
}

// 去除尾部 0x00 / 0xFF 填充字节。
private fun trimPadding(bytes: ByteArray): ByteArray {
    var end = bytes.size
    while (end > 0) {
        val value = bytes[end - 1]
        if (value != 0x00.toByte() && value != 0xFF.toByte()) break
        end--
    }
    return bytes.copyOf(end)
}

// 解析耗材直径，兼容 float32 / float64 两种编码方式。
private fun parseDiameter(block5: ByteArray, context: Context): String {
    if (block5.size < 12) return ""
    val trailingZeros = block5.copyOfRange(12, 16).all { it == 0.toByte() }
    val diameter = if (trailingZeros) {
        toFloat32LE(block5, 8)?.toDouble() ?: return ""
    } else {
        toFloat64LE(block5, 8) ?: return ""
    }
    return context.getString(R.string.filament_diameter_precise, diameter, context.getString(R.string.unit_mm))
}

// 规范化生产日期格式：YYYY_MM_DD_HH_MM -> YYYY-MM-DD HH:MM。
private fun formatProductionDate(value: String): String {
    val raw = value.trim()
    val parts = raw.split('_')
    if (parts.size < 5) return raw
    val year = parts[0]
    val month = parts[1].padStart(2, '0')
    val day = parts[2].padStart(2, '0')
    val hour = parts[3].padStart(2, '0')
    val minute = parts[4].padStart(2, '0')
    val numeric = listOf(year, month, day, hour, minute).all { it.all(Char::isDigit) }
    if (!numeric) return raw
    return "$year-$month-$day $hour:$minute"
}

// 读取 little-endian 16 位无符号整型。
private fun toUInt16LE(bytes: ByteArray, offset: Int): Int? {
    if (offset + 1 >= bytes.size) return null
    val low = bytes[offset].toInt() and 0xFF
    val high = bytes[offset + 1].toInt() and 0xFF
    return low or (high shl 8)
}

// 读取 big-endian 16 位无符号整型（用于兼容部分标签/固件写法）。
private fun toUInt16BE(bytes: ByteArray, offset: Int): Int? {
    if (offset + 1 >= bytes.size) return null
    val high = bytes[offset].toInt() and 0xFF
    val low = bytes[offset + 1].toInt() and 0xFF
    return (high shl 8) or low
}

// 读取 little-endian 32 位浮点数。
private fun toFloat32LE(bytes: ByteArray, offset: Int): Float? {
    if (offset + 3 >= bytes.size) return null
    return ByteBuffer.wrap(bytes, offset, 4).order(ByteOrder.LITTLE_ENDIAN).float
}

// 读取 little-endian 64 位浮点数。
private fun toFloat64LE(bytes: ByteArray, offset: Int): Double? {
    if (offset + 7 >= bytes.size) return null
    return ByteBuffer.wrap(bytes, offset, 8).order(ByteOrder.LITTLE_ENDIAN).double
}

// ByteArray 转 HEX。
private fun ByteArray.toHex(): String =
    joinToString(separator = "") { "%02X".format(Locale.US, it) }
