package com.tombad8900.mediaflow.ui.sources

import java.net.URI
import java.util.Locale

internal data class CapturedMediaGroup(val master: CapturedMediaRequest, val variants: List<CapturedMediaRequest>)

internal object BrowserCapturedMediaPolicy {
    private val transientQueryNames = setOf("token", "access_token", "auth", "signature", "sig", "expires", "expiry", "timestamp", "ts", "cache", "cachebuster", "cb")

    fun normalizedUrl(value: String): String? = runCatching {
        val uri = URI(value)
        val scheme = uri.scheme?.lowercase(Locale.ROOT) ?: return@runCatching null
        val host = uri.host?.lowercase(Locale.ROOT) ?: return@runCatching null
        val port = when {
            uri.port == -1 -> -1
            scheme == "https" && uri.port == 443 -> -1
            scheme == "http" && uri.port == 80 -> -1
            else -> uri.port
        }
        val query = uri.rawQuery.orEmpty().split('&')
            .filter(String::isNotBlank)
            .filterNot { it.substringBefore('=').lowercase(Locale.ROOT) in transientQueryNames }
            .sorted().joinToString("&").ifBlank { null }
        URI(scheme, uri.userInfo, host, port, uri.path.ifBlank { "/" }, query, null).toASCIIString()
    }.getOrNull()

    fun identity(frameId: String?, frameUrl: String?, url: String): String =
        (frameId?.takeIf(String::isNotBlank) ?: frameUrl?.takeIf(String::isNotBlank) ?: "unknown-frame") +
            "|" + (normalizedUrl(url) ?: url.substringBefore('#'))

    fun groups(items: List<CapturedMediaRequest>): List<CapturedMediaGroup> {
        fun id(item: CapturedMediaRequest) = identity(item.frameId, item.frameUrl ?: item.referer, item.url)
        val groupedChildIds = items.filter { child ->
            child.type == "m3u8" && child.playlistParentUrl != null && items.any { master ->
                master !== child && master.type == "m3u8" && master.frameId == child.frameId &&
                    normalizedUrl(master.url) == normalizedUrl(child.playlistParentUrl)
            }
        }.map(::id).toSet()
        return items.filterNot { id(it) in groupedChildIds }.map { master ->
            CapturedMediaGroup(master, items.filter { child ->
                child !== master && child.type == "m3u8" && child.frameId == master.frameId &&
                    child.playlistParentUrl?.let(::normalizedUrl) == normalizedUrl(master.url)
            })
        }
    }

    fun playlistLabel(url: String): String = runCatching<String> {
        URI(url).path.orEmpty().substringAfterLast('/').ifBlank { url }
    }.getOrDefault(url)

    fun isListable(type: String): Boolean = type !in setOf("segment", "audio")

    fun playlistParentUrl(frameId: String?, referer: String, captured: List<CapturedMediaRequest>): String? {
        val key = normalizedUrl(referer) ?: return null
        return captured.lastOrNull { it.frameId == frameId && it.type == "m3u8" && normalizedUrl(it.url) == key }?.url
    }
}

internal object CapturedMediaExportFormatter {
    fun format(media: CapturedMediaRequest): String {
        val headers = buildList {
            media.referer.takeIf(String::isNotBlank)?.let { add("Referer" to it) }
            media.origin.takeIf(String::isNotBlank)?.let { add("Origin" to it) }
            media.userAgent.takeIf(String::isNotBlank)?.let { add("User-Agent" to it) }
            media.cookies.takeIf(String::isNotBlank)?.let { add("Cookie" to it) }
            media.customHeaders.forEach { (name, value) ->
                if (none { existing -> existing.first.equals(name, true) }) add(name to value)
            }
        }
        val headerLines = headers.joinToString(separator = "\r\n", postfix = if (headers.isEmpty()) "" else "\r\n") {
            it.first + ": " + it.second
        }
        return buildString {
            append("URL: ").append(media.url).append('\n')
            append("Playback headers:\n")
            headers.forEach { pair -> append(pair.first).append(": ").append(pair.second).append('\n') }
            append("ffplay command:\n")
            append("ffplay -headers ").append(shellAnsiQuote(headerLines)).append(' ').append(shellQuote(media.url)).append('\n')
            append("External players vary in their support for custom HTTP headers.")
        }
    }

    private fun shellQuote(value: String): String = "'" + value.replace("'", "'\\''") + "'"
    private fun shellAnsiQuote(value: String): String =
        "$'" + value.replace("\\", "\\\\").replace("'", "\\'").replace("\r", "\\r").replace("\n", "\\n").replace("\t", "\\t") + "'"
}
