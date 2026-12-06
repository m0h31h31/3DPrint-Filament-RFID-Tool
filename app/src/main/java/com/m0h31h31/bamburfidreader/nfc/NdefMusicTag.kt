package com.m0h31h31.bamburfidreader.nfc

import android.content.Intent
import android.net.Uri
import android.nfc.NdefMessage
import android.nfc.NdefRecord
import androidx.annotation.StringRes
import com.m0h31h31.bamburfidreader.BuildConfig
import com.m0h31h31.bamburfidreader.R
import org.json.JSONArray
import org.json.JSONObject
import java.net.URI

enum class NdefMusicPlatform(
    internal val recordId: String,
    @get:StringRes val labelRes: Int,
    internal val packageName: String
) {
    NETEASE("netease", R.string.write_music_platform_netease, "com.netease.cloudmusic"),
    QQ("qq", R.string.write_music_platform_qq, "com.tencent.qqmusic"),
    KUGOU("kugou", R.string.write_music_platform_kugou, "com.kugou.android"),
    QISHUI("qishui", R.string.write_music_platform_qishui, "com.luna.music")
}

internal class NdefMusicTag private constructor(val platform: NdefMusicPlatform, val songKey: String) {
    fun toNdefMessage(): NdefMessage {
        val (type, payload) = if (platform == NdefMusicPlatform.NETEASE) {
            LEGACY_RECORD_NAME to songKey
        } else {
            RECORD_NAME to "${platform.recordId}:$songKey"
        }
        val songRecord = NdefRecord.createExternal(
            BuildConfig.APPLICATION_ID, type, payload.toByteArray(Charsets.US_ASCII)
        )
        // The first record selects the NFC activity. The AAR prioritizes our package.
        return NdefMessage(songRecord, createNdefAppRecord(BuildConfig.APPLICATION_ID))
    }

    fun playbackIntent(): Intent = Intent(Intent.ACTION_VIEW, when (platform) {
        NdefMusicPlatform.NETEASE -> Uri.parse("orpheus://song/$songKey/?autoplay=1")
        NdefMusicPlatform.QQ -> qqPlaybackUri()
        NdefMusicPlatform.KUGOU -> kugouPlaybackUri()
        NdefMusicPlatform.QISHUI -> Uri.parse("luna://luna.com/playing?track_id=$songKey&scene=track")
    }).setPackage(platform.packageName)

    private fun qqPlaybackUri(): Uri {
        val idField = if (songKey.startsWith("id:")) "songid" else "songmid"
        val id = songKey.removePrefix("id:")
        val song = JSONObject().put(idField, id).put("type", "0")
        val request = JSONObject()
            .put("song", JSONArray().put(song))
            .put("action", "play")
            .put("hideLoading", "1")
        val source = "https://i.y.qq.com/v8/playsong.html?$idField=$id&songtype=0"
        return Uri.Builder().scheme("qqmusic").authority("qq.com")
            .appendPath("media").appendPath("playSonglist")
            .appendQueryParameter("p", request.toString())
            .appendQueryParameter("source", source)
            .build()
    }

    private fun kugouPlaybackUri(): Uri {
        val song = JSONObject()
            .put("title", "")
            .put("url", "m.kugou.com/share/song.html?chain=$songKey")
        val request = JSONObject().put("cmd", 303).put("jsonStr", song)
        return Uri.parse("kugou://start.weixin?${Uri.encode(request.toString())}")
    }

    companion object {
        private const val LEGACY_RECORD_NAME = "netease-song"
        private const val RECORD_NAME = "music-song-v1"
        private const val MAX_PAYLOAD_BYTES = 80
        private val qqSongMid = Regex("[0-9A-Za-z]{14}")
        private val qqDetailsPath = Regex("/(?:n/(?:ryqq|yqq)/songDetail|a/song)/([0-9A-Za-z]{1,19})/?")
        private val qqOldDetailsPath = Regex("/n/yqq/song/([0-9A-Za-z]{14})\\.html")
        private val shareCode = Regex("[A-Za-z0-9_-]{1,128}")
        private val kugouChain = Regex("[A-Za-z0-9]{8,32}")
        private val kugouSongHash = Regex("[A-Fa-f0-9]{32}")

        fun parseInput(platform: NdefMusicPlatform, input: String): NdefMusicTag? {
            if (platform == NdefMusicPlatform.NETEASE) {
                val song = parseNeteaseSongInput(input) as? NeteaseSongInput.Song ?: return null
                return NdefMusicTag(platform, song.id)
            }
            return sharedMusicUris(input).firstNotNullOfOrNull { fromShareUri(platform, it) }
        }

        fun findShortLink(platform: NdefMusicPlatform, input: String): URI? {
            if (platform == NdefMusicPlatform.NETEASE) {
                return (parseNeteaseSongInput(input) as? NeteaseSongInput.ShortLink)?.uri
            }
            return sharedMusicUris(input).firstOrNull { isShortLink(platform, it) }
        }

        fun resolveShortLink(
            platform: NdefMusicPlatform,
            link: URI,
            readRedirect: (URI) -> String? = ::readMusicShareRedirect
        ): NdefMusicTag? {
            if (platform == NdefMusicPlatform.NETEASE) {
                return resolveNeteaseShortSongLink(NeteaseSongInput.ShortLink(link), readRedirect)?.let {
                    NdefMusicTag(platform, it)
                }
            }
            if (!isShortLink(platform, link)) return null
            return followMusicShareRedirects(
                link,
                allowRequest = { isShortLink(platform, it) },
                readSong = { target ->
                    if (platform == NdefMusicPlatform.KUGOU && isKugouSongRedirect(target)) {
                        fromKey(platform, kugouShortLinkCode(link))
                    } else {
                        fromShareUri(platform, target)
                    }
                },
                readRedirect = readRedirect
            )
        }

        private fun fromKey(platform: NdefMusicPlatform, value: String): NdefMusicTag? {
            val key = when (platform) {
                NdefMusicPlatform.NETEASE, NdefMusicPlatform.QISHUI -> normalizeNeteaseSongId(value)
                NdefMusicPlatform.QQ -> if (value.startsWith("id:")) {
                    normalizeNeteaseSongId(value.removePrefix("id:"))?.let { "id:$it" }
                } else {
                    value.takeIf(qqSongMid::matches)
                }
                NdefMusicPlatform.KUGOU -> value.takeIf(kugouChain::matches)
            } ?: return null
            return NdefMusicTag(platform, key)
        }

        fun fromNdefMessage(message: NdefMessage): NdefMusicTag? {
            val record = message.records.firstOrNull() ?: return null
            if (record.tnf != NdefRecord.TNF_EXTERNAL_TYPE) return null
            val payload = record.payload
            if (payload.size !in 1..MAX_PAYLOAD_BYTES || payload.any { it !in 0x21..0x7E }) return null
            val key = payload.toString(Charsets.US_ASCII)
            return when (record.type.toString(Charsets.US_ASCII)) {
                "${BuildConfig.APPLICATION_ID}:$LEGACY_RECORD_NAME" -> fromKey(NdefMusicPlatform.NETEASE, key)
                "${BuildConfig.APPLICATION_ID}:$RECORD_NAME" -> {
                    val platform = NdefMusicPlatform.entries.firstOrNull { it.recordId == key.substringBefore(':') }
                        ?: return null
                    fromKey(platform, key.substringAfter(':', ""))
                }
                else -> null
            }
        }

        private fun fromShareUri(platform: NdefMusicPlatform, uri: URI): NdefMusicTag? {
            if (!hasValidWebAuthority(uri)) return null
            val key = when (platform) {
                NdefMusicPlatform.NETEASE -> return null
                NdefMusicPlatform.QQ -> qqShareSongKey(uri)
                NdefMusicPlatform.KUGOU -> kugouShareSongKey(uri)
                NdefMusicPlatform.QISHUI -> qishuiShareSongKey(uri)
            } ?: return null
            return fromKey(platform, key)
        }

        private fun isShortLink(platform: NdefMusicPlatform, uri: URI): Boolean {
            if (!uri.scheme.equals("https", ignoreCase = true) || !hasValidWebAuthority(uri)) return false
            val host = uri.host?.lowercase()
            val path = uri.path.orEmpty()
            return when (platform) {
                NdefMusicPlatform.NETEASE -> false
                NdefMusicPlatform.QQ -> host == "c6.y.qq.com" && path == "/base/fcgi-bin/u" &&
                    shareCode.matches(uri.queryValue("__").orEmpty())
                NdefMusicPlatform.KUGOU -> host == "t1.kugou.com" && kugouChain.matches(kugouShortLinkCode(uri))
                NdefMusicPlatform.QISHUI -> host == "qishui.douyin.com" && path.startsWith("/s/") &&
                    shareCode.matches(path.removePrefix("/s/").removeSuffix("/"))
            }
        }

        private fun qqShareSongKey(uri: URI): String? {
            if (uri.host?.lowercase() !in setOf("y.qq.com", "i.y.qq.com", "i2.y.qq.com")) return null
            val path = uri.path.orEmpty()
            qqDetailsPath.matchEntire(path)?.let {
                val id = it.groupValues[1]
                if (path.startsWith("/a/song/")) return id.takeIf(qqSongMid::matches)
                return normalizeNeteaseSongId(id)?.let { songId -> "id:$songId" } ?: id
            }
            qqOldDetailsPath.matchEntire(path)?.let { return it.groupValues[1] }
            if (path !in setOf(
                    "/v8/playsong.html", "/n2/m/share/details/song.html", "/n2/m/musiclite/playsong/index.html",
                    "/n3/other/pages/playsong/index.html"
                )
            ) return null
            val mid = uri.queryValue("songmid") ?: uri.queryValue("songMid")
            if (mid != null) return mid.takeIf(qqSongMid::matches)
            val id = uri.queryValue("songid") ?: uri.queryValue("songId")
            return id?.let(::normalizeNeteaseSongId)?.let { "id:$it" }
        }

        private fun kugouShareSongKey(uri: URI): String? {
            if (!uri.host.equals("m.kugou.com", ignoreCase = true) || uri.path != "/share/song.html") return null
            return uri.queryValue("chain")
        }

        private fun kugouShortLinkCode(uri: URI): String = uri.path.orEmpty().removePrefix("/").removeSuffix("/")

        private fun isKugouSongRedirect(uri: URI): Boolean =
            uri.host.equals("m.kugou.com", ignoreCase = true) && uri.path?.trimEnd('/') == "/weibo" &&
                uri.queryValue("action") == "single" && kugouSongHash.matches(uri.queryValue("hash").orEmpty())

        private fun qishuiShareSongKey(uri: URI): String? {
            if (uri.host?.lowercase() !in setOf("music.douyin.com", "qishui.douyin.com")) return null
            if (uri.path?.trimEnd('/') != "/qishui/share/track") return null
            return uri.queryValue("track_id")
        }
    }
}

private fun URI.queryValue(name: String): String? = rawQuery.orEmpty().split('&')
    .filter { it.substringBefore('=') == name }
    .singleOrNull()
    ?.substringAfter('=', "")
