package com.m0h31h31.bamburfidreader.nfc

import android.app.Activity
import android.app.Instrumentation
import android.content.Intent
import android.content.pm.PackageManager
import android.nfc.NdefMessage
import android.nfc.NdefRecord
import android.nfc.NfcAdapter
import android.os.Parcelable
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit

@RunWith(AndroidJUnit4::class)
class NdefMusicTagTest {
    private val songs = listOf(
        Triple(NdefMusicPlatform.NETEASE, "1995353958", "com.netease.cloudmusic"),
        Triple(NdefMusicPlatform.QQ, "https://y.qq.com/n/ryqq/songDetail/004AeogM0Q3XKc", "com.tencent.qqmusic"),
        Triple(NdefMusicPlatform.KUGOU, "https://m.kugou.com/share/song.html?chain=7sHJH47G6V2", "com.kugou.android"),
        Triple(
            NdefMusicPlatform.QISHUI,
            "https://music.douyin.com/qishui/share/track?track_id=7512772704484722704",
            "com.luna.music"
        )
    )

    @Test
    fun everyPlatformRoundTripsAndResolvesTheNfcReceiver() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        for ((platform, input) in songs) {
            val song = requireNotNull(NdefMusicTag.parseInput(platform, input))
            val decoded = NdefMessage(song.toNdefMessage().toByteArray())
            assertEquals(2, decoded.records.size)
            val (songRecord, appRecord) = decoded.records
            assertEquals(NdefRecord.TNF_EXTERNAL_TYPE, songRecord.tnf)
            assertEquals(platform, NdefMusicTag.fromNdefMessage(decoded)?.platform)
            assertEquals(song.songKey, NdefMusicTag.fromNdefMessage(decoded)?.songKey)
            assertEquals(NdefRecord.TNF_EXTERNAL_TYPE, appRecord.tnf)
            assertEquals("android.com:pkg", appRecord.type.toString(Charsets.US_ASCII))
            assertEquals(context.packageName, appRecord.payload.toString(Charsets.UTF_8))

            val dispatch = Intent(NfcAdapter.ACTION_NDEF_DISCOVERED, songRecord.toUri())
                .setPackage(context.packageName)
            val receiver = context.packageManager.resolveActivity(dispatch, PackageManager.MATCH_DEFAULT_ONLY)
            assertEquals(MusicTagActivity::class.java.name, receiver?.activityInfo?.name)
        }
    }

    @Test
    fun dispatchesTargetedPlaybackRequestsWithTheSelectedSong() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val launches = LinkedBlockingQueue<Intent>()
        val targetPackages = songs.map { it.third }.toSet()
        val monitor = object : Instrumentation.ActivityMonitor() {
            override fun onStartActivity(intent: Intent): Instrumentation.ActivityResult? {
                if (intent.`package` !in targetPackages) return null
                launches.add(Intent(intent))
                return Instrumentation.ActivityResult(Activity.RESULT_CANCELED, null)
            }
        }
        instrumentation.addMonitor(monitor)
        try {
            for ((platform, input, packageName) in songs) {
                val message = requireNotNull(NdefMusicTag.parseInput(platform, input)).toNdefMessage()
                val scan = Intent(NfcAdapter.ACTION_NDEF_DISCOVERED, message.records.first().toUri())
                    .setPackage(context.packageName)
                    .putExtra(NfcAdapter.EXTRA_NDEF_MESSAGES, arrayOf<Parcelable>(message))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

                instrumentation.runOnMainSync { context.startActivity(scan) }

                val playback = requireNotNull(launches.poll(5, TimeUnit.SECONDS)) { "No launch for $platform" }
                assertEquals(Intent.ACTION_VIEW, playback.action)
                assertEquals(packageName, playback.`package`)
                val uri = requireNotNull(playback.data)
                when (platform) {
                    NdefMusicPlatform.NETEASE ->
                        assertEquals("orpheus://song/1995353958/?autoplay=1", uri.toString())
                    NdefMusicPlatform.QQ -> {
                        assertEquals("qqmusic://qq.com/media/playSonglist", uri.toString().substringBefore('?'))
                        val params = JSONObject(requireNotNull(uri.getQueryParameter("p")))
                        assertEquals("play", params.getString("action"))
                        assertEquals("004AeogM0Q3XKc", params.getJSONArray("song").getJSONObject(0).getString("songmid"))
                    }
                    NdefMusicPlatform.KUGOU -> {
                        assertEquals("kugou://start.weixin", uri.toString().substringBefore('?'))
                        val params = JSONObject(requireNotNull(uri.query))
                        assertEquals(303, params.getInt("cmd"))
                        assertEquals("m.kugou.com/share/song.html?chain=7sHJH47G6V2", params.getJSONObject("jsonStr").getString("url"))
                    }
                    NdefMusicPlatform.QISHUI ->
                        assertEquals("luna://luna.com/playing?track_id=7512772704484722704&scene=track", uri.toString())
                }
            }
        } finally {
            instrumentation.removeMonitor(monitor)
        }
    }

    @Test
    fun stillReadsLegacyNeteaseTagsWithoutTheApplicationRecord() {
        val legacy = externalRecord("netease-song", "1995353958")
        val song = NdefMusicTag.fromNdefMessage(legacy)
        assertEquals(NdefMusicPlatform.NETEASE, song?.platform)
        assertEquals("1995353958", song?.songKey)
        assertTrue(song?.toNdefMessage()?.records?.first()?.type?.toString(Charsets.US_ASCII)?.endsWith(":netease-song") == true)
    }

    @Test
    fun rejectsUntrustedUrlsAndUnknownPlatformsInTheTagPayload() {
        assertNull(NdefMusicTag.fromNdefMessage(externalRecord("netease-song", "https://example.org")))
        assertNull(NdefMusicTag.fromNdefMessage(externalRecord("music-song-v1", "qq:intent://evil")))
        assertNull(NdefMusicTag.fromNdefMessage(externalRecord("music-song-v1", "other:123")))
    }

    private fun externalRecord(type: String, payload: String): NdefMessage = NdefMessage(
        NdefRecord.createExternal(
            InstrumentationRegistry.getInstrumentation().targetContext.packageName,
            type,
            payload.toByteArray(Charsets.US_ASCII)
        )
    )
}
