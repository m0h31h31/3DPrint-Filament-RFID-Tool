package com.m0h31h31.bamburfidreader.nfc

import android.content.Context
import androidx.core.content.edit

object NfcCompatibilityPreferences {
    private const val PREFS_NAME = "nfc_compatibility_prefs"
    private const val KEY_MODE = "mode"
    private const val KEY_FOREGROUND_DISPATCH = "prefer_foreground_dispatch"

    fun prefersForegroundDispatch(context: Context): Boolean =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_FOREGROUND_DISPATCH, false)

    fun saveForegroundDispatch(context: Context, preferred: Boolean) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit {
            putBoolean(KEY_FOREGROUND_DISPATCH, preferred)
        }
    }

    fun load(context: Context): NfcCompatibilityConfig {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val mode = runCatching {
            NfcCompatibilityMode.valueOf(
                prefs.getString(KEY_MODE, NfcCompatibilityMode.BALANCED.name).orEmpty()
            )
        }.getOrDefault(NfcCompatibilityMode.BALANCED)
        return NfcCompatibilityConfig.forMode(mode)
    }

    fun saveMode(context: Context, mode: NfcCompatibilityMode): NfcCompatibilityConfig {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit {
            putString(KEY_MODE, mode.name)
        }
        return NfcCompatibilityConfig.forMode(mode)
    }
}
