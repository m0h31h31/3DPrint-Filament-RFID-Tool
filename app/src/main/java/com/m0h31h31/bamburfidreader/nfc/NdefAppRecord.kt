package com.m0h31h31.bamburfidreader.nfc

import android.nfc.NdefRecord

private val appPackageNamePattern = Regex("""[A-Za-z][A-Za-z0-9_]*(?:\.[A-Za-z][A-Za-z0-9_]*)+""")

internal fun normalizeNdefAppPackageName(packageName: String): String? {
    val normalized = packageName.trim()
    return normalized.takeIf(appPackageNamePattern::matches)
}

internal fun createNdefAppRecord(packageName: String): NdefRecord =
    NdefRecord.createApplicationRecord(requireNotNull(normalizeNdefAppPackageName(packageName)))
