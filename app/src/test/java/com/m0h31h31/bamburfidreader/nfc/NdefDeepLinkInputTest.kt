package com.m0h31h31.bamburfidreader.nfc

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NdefDeepLinkInputTest {
    @Test
    fun normalizesOnlyTheSchemeAndKeepsTheAppSpecificArguments() {
        assertEquals(
            "orpheus://song/1995353958/?autoplay=1#NowPlaying",
            normalizeNdefDeepLink("  Orpheus://song/1995353958/?autoplay=1#NowPlaying\n")
        )
        assertEquals("geo:39.9,116.4?q=天安门", normalizeNdefDeepLink("geo:39.9,116.4?q=天安门"))
        assertEquals("weixin://", normalizeNdefDeepLink("weixin://"))
        assertEquals("example.app+action://open/A%20B", normalizeNdefDeepLink("example.app+action://open/A%20B"))
    }

    @Test
    fun rejectsMalformedAndReservedUriTypes() {
        for (input in listOf(
            "", "example.com/path", "foo:", "7app://open", "foo://x/hello world",
            "foo://x/%2", "foo://x\\path", "foo://x/line\nbreak",
            "https://example.com", "INTENT://open/#Intent;end", "android-app://com.example",
            "javascript:alert(1)", "data:text/plain,Hello", "file:///tmp/file", "content://example/item",
            "vnd.android.nfc://ext/com.example:record"
        )) {
            assertNull(input, normalizeNdefDeepLink(input))
        }
    }
}
