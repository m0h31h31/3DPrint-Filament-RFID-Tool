package com.m0h31h31.bamburfidreader.nfc

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NdefAppPackageNameTest {
    @Test
    fun acceptsApplicationIdsAndTrimsSurroundingWhitespace() {
        assertEquals("com.android.settings", normalizeNdefAppPackageName(" com.android.settings "))
        assertEquals("org.example_42.Client2026", normalizeNdefAppPackageName("org.example_42.Client2026"))
    }

    @Test
    fun rejectsBlankNamesLinksAndInvalidPackageSegments() {
        val invalidNames = listOf("", " ", "settings", "com..example", "com.1example",
            "com.example-app", "com.example. name", "https://example.com", "com.example/.MainActivity")
        for (name in invalidNames) {
            assertNull(name, normalizeNdefAppPackageName(name))
        }
    }
}
