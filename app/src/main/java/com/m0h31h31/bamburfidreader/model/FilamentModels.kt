package com.m0h31h31.bamburfidreader.model

import com.m0h31h31.bamburfidreader.data.CatalogNames

data class FilamentColorEntry(
    val filaColorCode: String,
    val colorCode: String,
    val filaId: String,
    val colorType: String,
    val filaType: String,
    val filaDetailedType: String = "",
    val colorNameZh: String,
    val colorNameEn: String = "",
    val colorValues: List<String>,
    val colorCount: Int
) {
    fun resolvedColorName(): String = CatalogNames.color(filaId, colorCode, colorNameZh, colorNameEn)
}

data class InventoryItem(
    val trayUid: String,
    val materialType: String,
    val materialDetailedType: String = "",
    val colorName: String,
    val colorNameEn: String = "",
    val filaColorCode: String = "",
    val colorCode: String,
    val colorType: String,
    val colorValues: List<String>,
    val remainingPercent: Float,
    val remainingGrams: Int? = null,
    val productionDate: String = "",
    val originalMaterial: String = "",
    val notes: String = "",
    val materialId: String = "",
    val totalWeightGrams: Int? = null
) {
    fun resolvedColorName(): String = CatalogNames.color(materialId, colorCode, colorName, colorNameEn)
}

data class ShareTagDbMeta(
    val id: Long = -1L,
    val copyCount: Int = 0,
    val verified: Boolean = false
)

data class ShareTagItem(
    val relativePath: String,
    val fileName: String,
    val sourceUid: String,
    val trayUid: String,
    val materialId: String,
    val materialType: String,
    val materialDetailedType: String = "",
    val colorUid: String,
    val filaColorCode: String = "",
    val colorName: String,
    val colorNameEn: String = "",
    val colorType: String,
    val colorValues: List<String>,
    val dbId: Long = -1L,
    val copyCount: Int = 0,
    val verified: Boolean = false,
    val productionDate: String = ""
) {
    fun resolvedColorName(): String = CatalogNames.color(materialId, colorUid, colorName, colorNameEn)
}

data class CModifyRecoveryInfo(
    val originalUid: String,
    val targetUid: String,
    val originalKeysA: List<String>,
    val originalKeysB: List<String>,
    val targetKeysA: List<String>,
    val targetKeysB: List<String>
)
