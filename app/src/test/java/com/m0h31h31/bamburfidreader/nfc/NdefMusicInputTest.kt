package com.m0h31h31.bamburfidreader.nfc

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.net.URI

class NdefMusicInputTest {
    @Test
    fun extractsSongKeysFromTheSelectedPlatformsShareText() {
        assertEquals("1995353958", NdefMusicTag.parseInput(
            NdefMusicPlatform.NETEASE, "分享歌曲 https://music.163.com/song?id=1995353958"
        )?.songKey)
        assertEquals("004AeogM0Q3XKc", NdefMusicTag.parseInput(
            NdefMusicPlatform.QQ, "分享歌曲 https://y.qq.com/n/ryqq/songDetail/004AeogM0Q3XKc"
        )?.songKey)
        assertEquals("id:447252", NdefMusicTag.parseInput(
            NdefMusicPlatform.QQ, "https://i.y.qq.com/n2/m/musiclite/playsong/index.html?songid=447252&songtype=0"
        )?.songKey)
        assertEquals("7512772704484722704", NdefMusicTag.parseInput(
            NdefMusicPlatform.QISHUI, "https://music.douyin.com/qishui/share/track?track_id=7512772704484722704"
        )?.songKey)
        assertEquals("7sHJH47G6V2", NdefMusicTag.parseInput(
            NdefMusicPlatform.KUGOU, "https://m.kugou.com/share/song.html?chain=7sHJH47G6V2"
        )?.songKey)
    }

    @Test
    fun rejectsOtherPlatformsLookalikeHostsAndPlaylistLinks() {
        assertNull(NdefMusicTag.parseInput(
            NdefMusicPlatform.QQ, "https://music.163.com/song?id=1995353958"
        ))
        assertNull(NdefMusicTag.parseInput(
            NdefMusicPlatform.QISHUI, "https://music.douyin.com.evil.example/qishui/share/track?track_id=1"
        ))
        assertNull(NdefMusicTag.parseInput(
            NdefMusicPlatform.QISHUI, "https://music.douyin.com/qishui/share/playlist?track_id=1"
        ))
        assertNull(NdefMusicTag.parseInput(
            NdefMusicPlatform.KUGOU, "https://m.kugou.com/share/playlist.html?chain=7sHJH47G6V2"
        ))
    }

    @Test
    fun resolvesQqAndQishuiShareLinksOnlyToSupportedSongs() {
        val qq = URI("https://c6.y.qq.com/base/fcgi-bin/u?__=CuU2m4lL02Xv")
        val qishui = URI("https://qishui.douyin.com/s/iQfNnBfJ/")
        assertEquals(qq, NdefMusicTag.findShortLink(NdefMusicPlatform.QQ, "分享 $qq"))
        assertEquals(qishui, NdefMusicTag.findShortLink(NdefMusicPlatform.QISHUI, "分享 $qishui"))
        assertEquals("id:102065756", NdefMusicTag.resolveShortLink(NdefMusicPlatform.QQ, qq) {
            "https://y.qq.com/n/ryqq/songDetail/102065756"
        }?.songKey)
        assertEquals("7512772704484722704", NdefMusicTag.resolveShortLink(NdefMusicPlatform.QISHUI, qishui) {
            "https://music.douyin.com/qishui/share/track?track_id=7512772704484722704"
        }?.songKey)
        val requests = mutableListOf<URI>()
        assertNull(NdefMusicTag.resolveShortLink(NdefMusicPlatform.QISHUI, qishui) {
            requests += it
            "https://music.douyin.com.evil.example/qishui/share/track?track_id=1"
        })
        assertEquals(listOf(qishui), requests)
    }

    @Test
    fun checksKugouShortLinkKindBeforeUsingItsChainAsTheSongKey() {
        val song = URI("https://t1.kugou.com/7sHJH47G6V2")
        val playlist = URI("https://t1.kugou.com/311Fhf2G1V2")
        assertNull(NdefMusicTag.parseInput(NdefMusicPlatform.KUGOU, "$playlist"))
        assertEquals(song, NdefMusicTag.findShortLink(NdefMusicPlatform.KUGOU, "分享 $song"))
        assertEquals("7sHJH47G6V2", NdefMusicTag.resolveShortLink(NdefMusicPlatform.KUGOU, song) {
            "https://m.kugou.com/weibo/?action=single&filename=%u5f90&hash=cb395f45a39716cabe439f4464eb644d"
        }?.songKey)
        assertNull(NdefMusicTag.resolveShortLink(NdefMusicPlatform.KUGOU, playlist) {
            "https://m.kugou.com/share/zlist.html?chain=311Fhf2G1V2&listid=2"
        })
    }
}
