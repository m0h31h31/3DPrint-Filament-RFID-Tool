package com.m0h31h31.bamburfidreader.nfc

import java.io.IOException
import java.net.HttpURLConnection
import java.net.URI
import java.net.URISyntaxException

internal sealed interface NeteaseSongInput {
    data class Song(val id: String) : NeteaseSongInput
    data class ShortLink(val uri: URI) : NeteaseSongInput
}

private const val SHORT_LINK_HOST = "163cn.tv"
private const val SHORT_LINK_TIMEOUT_MS = 4_500
private const val MAX_SHORT_LINK_REQUESTS = 4
private const val MOBILE_SHARE_USER_AGENT = "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 " +
    "(KHTML, like Gecko) Chrome/145.0.0.0 Mobile Safari/537.36"
private val songHosts = setOf("music.163.com", "y.music.163.com")
private val bareSongId = Regex("[0-9]{1,19}")
private val songPathWithId = Regex("/(?:m/)?song/([0-9]{1,19})/?")
private val shortLinkPath = Regex("/[A-Za-z0-9_-]{1,128}/?")
private val legacyPercentEscape = Regex("%(?=u[0-9A-Fa-f]{4})")
private val sharedWebUrl = Regex(
    """(?<![A-Za-z0-9+.-])https?://[^\s<>"'\u3000\u3001\u3002\u300C-\u300F\u3010\u3011\u2026\uFF01\uFF08\uFF09\uFF0C\uFF1A\uFF1B\uFF1F]+""",
    RegexOption.IGNORE_CASE
)

internal fun normalizeNeteaseSongId(value: String): String? {
    val candidate = value.trim()
    if (!bareSongId.matches(candidate)) return null
    return candidate.toLongOrNull()?.takeIf { it > 0 }?.toString()
}

internal fun parseNeteaseSongInput(value: String): NeteaseSongInput? {
    normalizeNeteaseSongId(value)?.let { return NeteaseSongInput.Song(it) }
    for (uri in sharedMusicUris(value)) {
        parseSongUri(uri)?.let { return NeteaseSongInput.Song(it) }
        if (isShortLink(uri)) return NeteaseSongInput.ShortLink(uri)
    }
    return null
}

internal fun resolveNeteaseShortSongLink(
    link: NeteaseSongInput.ShortLink,
    readRedirect: (URI) -> String?
): String? {
    if (!isShortLink(link.uri)) return null
    return followMusicShareRedirects(link.uri, ::isAllowedHttpsTarget, ::parseSongUri, readRedirect)
}

internal fun sharedMusicUris(input: String): Sequence<URI> = sharedWebUrl.findAll(input).mapNotNull {
    parseUri(it.value.trimEnd('.', ',', ';', '!', '?', ')', ']', '}'))
}

internal fun <T> followMusicShareRedirects(
    link: URI,
    allowRequest: (URI) -> Boolean,
    readSong: (URI) -> T?,
    readRedirect: (URI) -> String? = ::readMusicShareRedirect
): T? {
    var current = link
    val visited = mutableSetOf<URI>()

    repeat(MAX_SHORT_LINK_REQUESTS) {
        if (!allowRequest(current) || !visited.add(current)) return null
        // Some Kugou redirects use legacy %uNNNN escapes in the song title.
        val location = readRedirect(current)?.trim()?.replace(legacyPercentEscape, "%25")?.let(::parseUri) ?: return null
        val target = current.resolve(location)
        if (!target.scheme.equals("https", ignoreCase = true) || !hasValidWebAuthority(target)) return null
        readSong(target)?.let { return it }
        current = target
    }
    return null
}

private fun isShortLink(uri: URI): Boolean =
    uri.host.equals(SHORT_LINK_HOST, ignoreCase = true) &&
        isAllowedHttpsTarget(uri) &&
        shortLinkPath.matches(uri.rawPath.orEmpty())

private fun parseSongUri(uri: URI): String? {
    if (uri.host?.lowercase() !in songHosts || !hasValidWebAuthority(uri)) return null

    val path = uri.rawPath.orEmpty()
    if (path.isEmpty() || path == "/") {
        val fragment = uri.rawFragment ?: return null
        return parseSongRoute(fragment.substringBefore('?'), fragment.substringAfter('?', ""))
    }
    return parseSongRoute(path, uri.rawQuery.orEmpty())
}

private fun parseSongRoute(path: String, rawQuery: String): String? {
    songPathWithId.matchEntire(path)?.groupValues?.get(1)?.let { return normalizeNeteaseSongId(it) }
    if (path.trimEnd('/') != "/song" && path.trimEnd('/') != "/m/song") return null

    val id = rawQuery.split('&')
        .filter { it.substringBefore('=') == "id" }
        .singleOrNull()
        ?.substringAfter('=', "")
        ?: return null
    return normalizeNeteaseSongId(id)
}

internal fun hasValidWebAuthority(uri: URI): Boolean {
    if (uri.host == null || uri.rawUserInfo != null) return false
    return when (uri.scheme?.lowercase()) {
        "https" -> uri.port == -1 || uri.port == 443
        "http" -> uri.port == -1 || uri.port == 80
        else -> false
    }
}

private fun isAllowedHttpsTarget(uri: URI): Boolean =
    uri.scheme.equals("https", ignoreCase = true) &&
        hasValidWebAuthority(uri) &&
        (uri.host.equals(SHORT_LINK_HOST, ignoreCase = true) || uri.host?.lowercase() in songHosts)

private fun parseUri(value: String): URI? = try {
    URI(value)
} catch (_: URISyntaxException) {
    null
}

internal fun readMusicShareRedirect(uri: URI): String? {
    return try {
        val connection = uri.toURL().openConnection() as HttpURLConnection
        try {
            connection.instanceFollowRedirects = false
            connection.connectTimeout = SHORT_LINK_TIMEOUT_MS
            connection.readTimeout = SHORT_LINK_TIMEOUT_MS
            if (uri.host.equals("t1.kugou.com", ignoreCase = true)) {
                connection.setRequestProperty("User-Agent", MOBILE_SHARE_USER_AGENT)
            }
            when (connection.responseCode) {
                301, 302, 303, 307, 308 -> connection.getHeaderField("Location")
                else -> null
            }
        } finally {
            connection.disconnect()
        }
    } catch (_: IOException) {
        null
    }
}

