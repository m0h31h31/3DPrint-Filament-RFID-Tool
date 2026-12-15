package com.m0h31h31.bamburfidreader.data

import android.database.Cursor
import android.database.DatabaseUtils
import android.database.sqlite.SQLiteDatabase
import androidx.core.database.sqlite.transaction
import java.io.File

/** Copies rows through SQLite, so an open journal or another live helper cannot leave a torn file. */
internal object DatabaseBackup {
    private val tables = listOf(
        FILAMENT_TABLE, FILAMENT_TYPE_MAPPING_TABLE, CREALITY_MATERIAL_TABLE, TRAY_UID_TABLE,
        "meta_v2", "anomaly_uids", PRINT_ORDER_TABLE, PRINT_TASK_TABLE, MATERIAL_PRICE_TABLE, COST_CONFIG_TABLE
    )
    private val libraries = listOf(SHARE_TAGS_TABLE, SNAPMAKER_SHARE_TAGS_TABLE)

    fun export(helper: FilamentDbHelper, file: File) {
        val live = helper.readableDatabase
        SQLiteDatabase.openOrCreateDatabase(file, null).use { backup ->
            backup.transaction {
                helper.createTables(backup)
                live.transaction {
                    backup.version = live.version
                    // Shared libraries are downloadable. Never copy those rows into a public backup.
                    copyTables(live, backup, tables)
                }
            }
            check(backup.isDatabaseIntegrityOk)
        }
    }

    /** Only the private staging copy is migrated. Reject legacy versions whose upgrade drops inventory. */
    fun restore(helper: FilamentDbHelper, file: File, live: SQLiteDatabase) {
        require(file.length() >= 100 && file.inputStream().use { input ->
            val header = ByteArray(16)
            input.read(header) == header.size && String(header, Charsets.US_ASCII) == "SQLite format 3\u0000"
        })
        SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READWRITE).use { backup ->
            require(backup.version in 4..live.version && backup.isDatabaseIntegrityOk)
            if (backup.version < live.version) {
                backup.transaction {
                    helper.onUpgrade(backup, backup.version, live.version)
                    backup.version = live.version
                }
            }
            val available = backup.rawQuery("SELECT name FROM sqlite_master WHERE type='table'", null).use {
                buildSet { while (it.moveToNext()) add(it.getString(0)) }
            }
            require(available.containsAll(tables + libraries))
            // Normal backups deliberately omit shared tags. Legacy full databases can still supply them.
            val included = tables + libraries.filter { DatabaseUtils.queryNumEntries(backup, it) > 0 }
            live.transaction { copyTables(backup, live, included) }
        }
    }

    fun reset(helper: FilamentDbHelper) {
        val live = helper.writableDatabase
        live.transaction {
            for (table in (tables + libraries).asReversed()) live.delete(table, null, null)
            syncFilamentDatabase(helper.context, helper)
            syncCrealityMaterialDatabase(helper.context, helper)
        }
    }

    private fun copyTables(source: SQLiteDatabase, target: SQLiteDatabase, included: List<String>) {
        for (table in included.asReversed()) target.delete(table, null, null)
        for (table in included) {
            // A migrated DB and a clean install can have different physical column orders.
            val columns = target.rawQuery("SELECT * FROM $table LIMIT 0", null).use { it.columnNames }
            val names = columns.joinToString(",")
            val params = columns.joinToString(",") { "?" }
            source.query(table, columns, null, null, null, null, null).use { rows ->
                target.compileStatement("INSERT INTO $table ($names) VALUES ($params)").use { insert ->
                    while (rows.moveToNext()) {
                        for (i in columns.indices) {
                            when (rows.getType(i)) {
                                Cursor.FIELD_TYPE_NULL -> insert.bindNull(i + 1)
                                Cursor.FIELD_TYPE_INTEGER -> insert.bindLong(i + 1, rows.getLong(i))
                                Cursor.FIELD_TYPE_FLOAT -> insert.bindDouble(i + 1, rows.getDouble(i))
                                Cursor.FIELD_TYPE_BLOB -> insert.bindBlob(i + 1, rows.getBlob(i))
                                else -> insert.bindString(i + 1, rows.getString(i))
                            }
                        }
                        insert.executeInsert()
                    }
                }
            }
        }
    }
}
