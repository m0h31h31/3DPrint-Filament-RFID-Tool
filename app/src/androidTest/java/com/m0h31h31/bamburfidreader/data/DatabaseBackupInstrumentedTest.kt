package com.m0h31h31.bamburfidreader.data

import android.database.DatabaseUtils
import android.database.sqlite.SQLiteDatabase
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class DatabaseBackupInstrumentedTest {
    /** Never restore over the installed database or export its contents outside app-private storage. */
    @Test
    fun roundTripInstalledDataIntoPrivateScratchDatabase() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        assumeTrue(context.getDatabasePath(FILAMENT_DB_NAME).exists())
        val backup = File.createTempFile("audit_backup_", ".db", context.cacheDir)
        val scratch = File.createTempFile("audit_restore_", ".db", context.cacheDir)
        try {
            FilamentDbHelper(context).use { helper ->
                val live = helper.readableDatabase
                DatabaseBackup.export(helper, backup)
                SQLiteDatabase.openDatabase(backup.path, null, SQLiteDatabase.OPEN_READONLY).use { db ->
                    assertTrue(db.isDatabaseIntegrityOk)
                    assertEquals(0L, DatabaseUtils.queryNumEntries(db, SHARE_TAGS_TABLE))
                    assertEquals(0L, DatabaseUtils.queryNumEntries(db, SNAPMAKER_SHARE_TAGS_TABLE))
                }
                SQLiteDatabase.openOrCreateDatabase(scratch, null).use { target ->
                    helper.onCreate(target)
                    target.version = live.version
                    assertTrue(DatabaseUtils.queryNumEntries(target, FILAMENT_TABLE) > 0)
                    // Use existing data to verify that an omitted library is left untouched.
                    live.query(SHARE_TAGS_TABLE, null, null, null, null, null, null, "1").use { cursor ->
                        if (cursor.moveToFirst()) {
                            val values = android.content.ContentValues()
                            DatabaseUtils.cursorRowToContentValues(cursor, values)
                            target.insertOrThrow(SHARE_TAGS_TABLE, null, values)
                        }
                    }
                    val retained = DatabaseUtils.queryNumEntries(target, SHARE_TAGS_TABLE)
                    DatabaseBackup.restore(helper, backup, target)
                    assertTrue(target.isDatabaseIntegrityOk)
                    assertEquals(retained, DatabaseUtils.queryNumEntries(target, SHARE_TAGS_TABLE))
                    for (table in listOf(TRAY_UID_TABLE, FILAMENT_TABLE, FILAMENT_TYPE_MAPPING_TABLE,
                        PRINT_TASK_TABLE, PRINT_ORDER_TABLE, MATERIAL_PRICE_TABLE, COST_CONFIG_TABLE,
                        CREALITY_MATERIAL_TABLE, "meta_v2", "anomaly_uids")) {
                        assertEquals(table, DatabaseUtils.queryNumEntries(live, table), DatabaseUtils.queryNumEntries(target, table))
                    }
                    // Simulate interrupted media by truncating only the just-exported private copy.
                    java.io.RandomAccessFile(backup, "rw").use { it.setLength(100) }
                    val failed = runCatching { DatabaseBackup.restore(helper, backup, target) }
                    assertTrue(failed.isFailure)
                    assertTrue(target.isDatabaseIntegrityOk)
                    assertEquals(DatabaseUtils.queryNumEntries(live, TRAY_UID_TABLE), DatabaseUtils.queryNumEntries(target, TRAY_UID_TABLE))
                }
            }
        } finally {
            SQLiteDatabase.deleteDatabase(backup)
            SQLiteDatabase.deleteDatabase(scratch)
        }
    }
}
