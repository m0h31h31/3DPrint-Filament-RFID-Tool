package com.m0h31h31.bamburfidreader.cloud

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import com.m0h31h31.bamburfidreader.data.CatalogNames
import com.m0h31h31.bamburfidreader.data.FILAMENT_TABLE
import com.m0h31h31.bamburfidreader.data.FilamentDbHelper
import com.m0h31h31.bamburfidreader.data.normalizeBambuColorCode
import java.util.Locale

data class BambuCloudFilamentCatalogInfo(
    val colorName: String,
    val filamentNumber: String
)

object BambuCloudFilamentCatalog {
    fun lookupAll(
        context: Context,
        filaments: List<BambuCloudFilament>,
        locale: Locale
    ): Map<Long, BambuCloudFilamentCatalogInfo> {
        if (filaments.isEmpty()) return emptyMap()
        return FilamentDbHelper(context.applicationContext).use { helper ->
            val db = helper.readableDatabase
            buildMap {
                for (filament in filaments) {
                    val colorCode = normalizeTrayColorCode(filament.trayIdName)
                    val filaId = filament.filamentId.trim().uppercase(Locale.US)
                    // Many material families reuse a color code. A code alone is ambiguous.
                    if (filaId.isBlank() || colorCode.isBlank()) continue
                    val info = queryCatalogInfo(db, filaId, colorCode, locale) ?: continue
                    put(filament.id, info)
                }
            }
        }
    }

    internal fun normalizeTrayColorCode(trayIdName: String): String = normalizeBambuColorCode(trayIdName)

    private fun queryCatalogInfo(
        db: SQLiteDatabase,
        filaId: String,
        colorCode: String,
        locale: Locale
    ): BambuCloudFilamentCatalogInfo? {
        val cursor = db.query(
            FILAMENT_TABLE,
            arrayOf("color_name_zh", "color_name_en", "fila_color_code", "fila_id", "color_code"),
            "fila_id = ? AND color_code = ?",
            arrayOf(filaId, colorCode),
            null,
            null,
            null,
            "1"
        )
        cursor.use {
            if (!it.moveToFirst()) return null
            val zh = it.getString(0).orEmpty()
            val en = it.getString(1).orEmpty()
            val colorName = CatalogNames.color(it.getString(3).orEmpty(), it.getString(4).orEmpty(), zh, en, locale)
            return BambuCloudFilamentCatalogInfo(
                colorName = colorName,
                filamentNumber = it.getString(2).orEmpty()
            )
        }
    }
}
