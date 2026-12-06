package com.m0h31h31.bamburfidreader.nfc

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.URI

class NeteaseSongInputTest {
    @Test
    fun normalizesOnlyPositiveAsciiIdsInLongRange() {
        assertEquals("123", normalizeNeteaseSongId(" 00123 "))
        assertEquals("9223372036854775807", normalizeNeteaseSongId("9223372036854775807"))
        for (value in listOf("0", "-1", "+1", "\uFF11\uFF12\uFF13", "9223372036854775808", "00000000000000000001")) {
            assertNull(value, normalizeNeteaseSongId(value))
        }
    }

    @Test
    fun extractsSongIdFromOfficialSingleSongLinks() {
        assertEquals(NeteaseSongInput.Song("1995353958"), parseNeteaseSongInput(" 1995353958 "))
        assertEquals(
            NeteaseSongInput.Song("1995353958"),
            parseNeteaseSongInput("\u5206\u4EAB\u6B4C\u66F2\uFF1Ahttps://y.music.163.com/m/song?app_version=9.4.50&id=1995353958&userid=123\u3002")
        )
        assertEquals(
            NeteaseSongInput.Song("34"),
            parseNeteaseSongInput("http://music.163.com/song?id=34&userid=12")
        )
        assertEquals(NeteaseSongInput.Song("34"), parseNeteaseSongInput("https://music.163.com/#/song?id=34"))
        assertEquals(NeteaseSongInput.Song("56"), parseNeteaseSongInput("https://music.163.com/m/song/56/"))
    }

    @Test
    fun rejectsForeignHostsAndLinksThatAreNotUnambiguousSongs() {
        val invalid = listOf(
            "https://music.163.com.example.org/song?id=34",
            "https://example.org/?next=https://music.163.com/song?id=34",
            "https://music.163.com@evil.example/song?id=34",
            "https://reader@music.163.com/song?id=34",
            "https://music.163.com:8080/song?id=34",
            "https://music.163.com/playlist?id=34",
            "https://music.163.com/song?id=34&id=12",
            "https://music.163.com/song?userid=34",
            "http://163cn.tv/ZQogimY"
        )
        for (value in invalid) {
            assertNull(value, parseNeteaseSongInput(value))
        }
    }

    @Test
    fun resolvesShortLinkByReadingOnlyAllowlistedRedirects() {
        val shortUri = URI("https://163cn.tv/ZQogimY")
        val link = NeteaseSongInput.ShortLink(shortUri)
        assertEquals(link, parseNeteaseSongInput("Share: https://163cn.tv/ZQogimY"))
        val fetched = mutableListOf<URI>()

        val id = resolveNeteaseShortSongLink(link) { uri ->
            fetched += uri
            "https://y.music.163.com/m/song?app_version=9.4.50&id=1995353958&userid=123"
        }

        assertEquals("1995353958", id)
        assertEquals(listOf(shortUri), fetched)
    }

    @Test
    fun neverFetchesUntrustedRedirectsOrAnInvalidShortLink() {
        val start = NeteaseSongInput.ShortLink(URI("https://163cn.tv/ZQogimY"))
        for (location in listOf(
            "http://y.music.163.com/m/song?id=1",
            "https://music.163.com.evil.example/song?id=1",
            "https://reader@music.163.com/song?id=1",
            "//127.0.0.1/song?id=1",
            "orpheus://song/1"
        )) {
            val fetched = mutableListOf<URI>()
            assertNull(location, resolveNeteaseShortSongLink(start) { fetched.add(it); location })
            assertEquals(listOf(start.uri), fetched)
        }
        assertNull(resolveNeteaseShortSongLink(NeteaseSongInput.ShortLink(URI("https://example.org/id"))) {
            error("unexpected network request")
        })
    }

    @Test
    fun doesNotFollowAnUnboundedRedirectChain() {
        val start = NeteaseSongInput.ShortLink(URI("https://163cn.tv/ZQogimY"))
        var fetchCount = 0
        assertNull(resolveNeteaseShortSongLink(start) { "/hop${++fetchCount}" })
        assertTrue(fetchCount in 1..5)
    }
}

