package com.tombad8900.mediaflow.ui.sources

import java.net.URI
import java.util.Locale

internal data class CapturedMediaGroup(
    val master: CapturedMediaRequest,
    val variants: List<CapturedMediaRequest>,
    val segments: List<CapturedMediaRequest> = emptyList()
)
internal data class CapturedMediaCounts(val mediaCount: Int, val qualityCount: Int, val segmentCount: Int = 0)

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

    private fun sameFrame(first: CapturedMediaRequest, second: CapturedMediaRequest): Boolean {
        val firstId = first.frameId?.takeIf(String::isNotBlank)
        val secondId = second.frameId?.takeIf(String::isNotBlank)
        if (firstId != null && secondId != null) return firstId == secondId
        val firstPage = normalizedUrl(first.frameUrl ?: first.referer) ?: return false
        val secondPage = normalizedUrl(second.frameUrl ?: second.referer) ?: return false
        return firstPage == secondPage
    }

    private fun isDashMp4Fragment(item: CapturedMediaRequest): Boolean {
        val path = runCatching { URI(item.url).path.orEmpty() }.getOrDefault("").substringAfterLast('/')
        val templateSegment = path.contains("\$Number\$", ignoreCase = true) ||
            path.contains("\$Time\$", ignoreCase = true) ||
            path.contains("%24number%24", ignoreCase = true) ||
            path.contains("%24time%24", ignoreCase = true)
        val namedFragment = templateSegment || Regex(
            """(?i)(?:^|[/_.-])(?:init|initialization|segment|chunk|fragment|media|dash)(?:[/_.-]|\d|\$|$)"""
        ).containsMatchIn(path) ||
            Regex("""(?i)^\d+(?:[-_.]\d+)*\.mp4$""").matches(path)
        val hasByteRange = item.customHeaders.entries.any { (name, value) ->
            name.equals("Range", ignoreCase = true) && value.isNotBlank()
        }
        return namedFragment || hasByteRange
    }

    private fun isChildOfManifest(item: CapturedMediaRequest, manifest: CapturedMediaRequest): Boolean {
        if (item === manifest || !sameFrame(item, manifest)) return false
        if (manifest.type !in setOf("m3u8", "mpd")) return false
        val itemReferer = normalizedUrl(item.referer)
        val manifestUrl = normalizedUrl(manifest.url)
        val manifestPage = normalizedUrl(manifest.frameUrl ?: manifest.referer)
        val itemPage = normalizedUrl(item.frameUrl ?: item.referer)
        val directManifestReferer = itemReferer != null && itemReferer == manifestUrl
        val samePageContext = manifestPage != null &&
            (itemPage == manifestPage || itemReferer == manifestPage)
        return when (item.type) {
            "segment", "audio" -> directManifestReferer || samePageContext
            "mp4" -> directManifestReferer ||
                (manifest.type == "mpd" && samePageContext && isDashMp4Fragment(item))
            else -> false
        }
    }

    internal fun parentManifestFor(
        item: CapturedMediaRequest,
        manifests: List<CapturedMediaRequest>
    ): CapturedMediaRequest? {
        val candidates = manifests.filter { isChildOfManifest(item, it) }
        if (candidates.isEmpty()) return null
        val itemReferer = normalizedUrl(item.referer)
        candidates.firstOrNull { normalizedUrl(it.url) == itemReferer }?.let { return it }
        val path = runCatching { URI(item.url).path.orEmpty().lowercase(Locale.ROOT) }.getOrDefault("")
        return when {
            item.type == "mp4" -> candidates.firstOrNull { it.type == "mpd" } ?: candidates.firstOrNull { it.type == "m3u8" }
            path.endsWith(".ts") || path.endsWith(".aac") ->
                candidates.firstOrNull { it.type == "m3u8" }
            path.endsWith(".m4s") ->
                candidates.firstOrNull { it.type == "mpd" } ?: candidates.firstOrNull { it.type == "m3u8" }
            else -> candidates.singleOrNull() ?: candidates.lastOrNull()
        }
    }

    fun groups(items: List<CapturedMediaRequest>): List<CapturedMediaGroup> {
        fun id(item: CapturedMediaRequest) = identity(item.frameId, item.frameUrl ?: item.referer, item.url)
        // Collapse rotating-token/fragment duplicates within each frame before grouping.
        val uniqueItems = items.distinctBy(::id)
        val manifests = uniqueItems.filter { it.type == "m3u8" || it.type == "mpd" }
        val variantParentIds = uniqueItems.filter { child ->
            child.type == "m3u8" && child.playlistParentUrl != null && uniqueItems.any { master ->
                master !== child && master.type == "m3u8" && sameFrame(master, child) &&
                    normalizedUrl(master.url) == normalizedUrl(child.playlistParentUrl)
            }
        }.map(::id).toSet()
        val segmentParentIds = uniqueItems.filter { child ->
            child.type == "segment" || child.type == "audio" ||
                parentManifestFor(child, manifests) != null
        }.map(::id).toSet()
        val hiddenIds = variantParentIds + segmentParentIds
        return uniqueItems.filterNot { id(it) in hiddenIds }.map { master ->
            val variants = uniqueItems.filter { child ->
                child !== master && child.type == "m3u8" && sameFrame(child, master) &&
                    child.playlistParentUrl?.let(::normalizedUrl) == normalizedUrl(master.url)
            }.distinctBy(::id)
            val segments = uniqueItems.filter { child ->
                parentManifestFor(child, manifests) === master
            }.distinctBy(::id)
            CapturedMediaGroup(master, variants, segments)
        }.sortedBy { group ->
            if (group.master.type == "m3u8" && group.master.playlistRole == HlsPlaylistRole.MEDIA &&
                group.master.playlistParentUrl == null) 1 else 0
        }
    }

    fun counts(
        groups: List<CapturedMediaGroup>,
        segmentCount: Int = groups.sumOf { group -> group.segments.distinctBy(::idForCount).size }
    ): CapturedMediaCounts =
        CapturedMediaCounts(
            mediaCount = groups.size,
            qualityCount = groups.sumOf { group -> group.variants.distinctBy(::idForCount).size },
            segmentCount = segmentCount
        )

    private fun idForCount(item: CapturedMediaRequest): String =
        identity(item.frameId, item.frameUrl ?: item.referer, item.url)

    fun displayName(url: String): String = runCatching {
        URI(url).path.orEmpty().substringAfterLast('/').ifBlank { URI(url).host.orEmpty() }
    }.getOrDefault(url).ifBlank { url }

    fun playlistLabel(url: String): String = runCatching<String> {
        URI(url).path.orEmpty().substringAfterLast('/').ifBlank { url }
    }.getOrDefault(url)

    fun isListable(type: String): Boolean = type !in setOf("segment", "audio")

    fun playlistParentUrl(frameId: String?, referer: String, captured: List<CapturedMediaRequest>): String? {
        val key = normalizedUrl(referer) ?: return null
        return captured.lastOrNull { it.frameId == frameId && it.type == "m3u8" && normalizedUrl(it.url) == key }?.url
    }
}

/**
 * Counts observed HLS/DASH segment requests without retaining segment URLs.
 * Only manifest requests are kept so lookups stay independent of segment volume.
 */
internal class CapturedMediaSegmentCounter {
    private val manifests = LinkedHashMap<String, CapturedMediaRequest>()
    private val countsByManifest = LinkedHashMap<String, Int>()

    fun registerManifest(item: CapturedMediaRequest) {
        if (item.type != "m3u8" && item.type != "mpd") return
        val id = BrowserCapturedMediaPolicy.identity(item.frameId, item.frameUrl ?: item.referer, item.url)
        manifests[id] = item
        countsByManifest.getOrPut(id) { 0 }
    }

    /** Returns true when the request must not become an independent Play row. */
    fun record(item: CapturedMediaRequest): Boolean {
        val segmentType = item.type == "segment" || item.type == "audio"
        if (!segmentType && item.type != "mp4") return false
        val parent = BrowserCapturedMediaPolicy.parentManifestFor(item, manifests.values.toList())
        if (parent != null) {
            val id = BrowserCapturedMediaPolicy.identity(parent.frameId, parent.frameUrl ?: parent.referer, parent.url)
            countsByManifest[id] = (countsByManifest[id] ?: 0) + 1
            return true
        }
        // HLS/DASH segment types stay hidden even if their manifest was not observed.
        return segmentType
    }

    fun totalCount(): Int = countsByManifest.values.sum()

    fun clear() {
        manifests.clear()
        countsByManifest.clear()
    }

    internal fun countFor(manifest: CapturedMediaRequest): Int {
        val id = BrowserCapturedMediaPolicy.identity(manifest.frameId, manifest.frameUrl ?: manifest.referer, manifest.url)
        return countsByManifest[id] ?: 0
    }

    internal fun retainedManifestCount(): Int = manifests.size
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


internal enum class HlsPlaylistRole { MASTER, MEDIA, CHILD }

internal data class HlsVariant(val url: String, val label: String)
internal data class HlsManifestInfo(val isMaster: Boolean, val children: List<HlsVariant>)

internal object BrowserHlsManifestParser {
    fun parse(masterUrl: String, manifest: String): List<HlsVariant> = parseManifest(masterUrl, manifest).children

    fun parseManifest(masterUrl: String, manifest: String): HlsManifestInfo {
        val base = runCatching { URI(masterUrl) }.getOrNull() ?: return HlsManifestInfo(false, emptyList())
        val lines = manifest.lineSequence().map(String::trim).toList()
        val isMaster = lines.any { it.startsWith("#EXT-X-STREAM-INF:", true) }
        val children = mutableListOf<HlsVariant>()
        var streamAttributes: String? = null

        fun attribute(attributes: String, name: String): String? {
            val match = Regex("""(?:^|,)\s*${Regex.escape(name)}=(?:"([^"]*)"|([^,]*))""", RegexOption.IGNORE_CASE)
                .find(attributes) ?: return null
            return match.groups[1]?.value ?: match.groups[2]?.value?.trim()
        }
        fun addReference(reference: String, label: String) {
            val resolved = runCatching { base.resolve(reference).toASCIIString() }.getOrNull() ?: return
            children += HlsVariant(resolved, label)
        }
        for (line in lines) {
            when {
                line.startsWith("#EXT-X-STREAM-INF:", true) -> streamAttributes = line.substringAfter(':')
                line.startsWith("#EXT-X-MEDIA:", true) -> {
                    val attributes = line.substringAfter(':')
                    val uri = attribute(attributes, "URI")
                    if (uri != null) {
                        val type = attribute(attributes, "TYPE").orEmpty()
                        val name = attribute(attributes, "NAME")
                        val label = when (type.uppercase(Locale.ROOT)) {
                            "AUDIO" -> "Audio: ${name ?: "Rendition"}"
                            "VIDEO" -> "Video: ${name ?: "Rendition"}"
                            "SUBTITLES" -> "Subtitles: ${name ?: "Rendition"}"
                            else -> name ?: type.ifBlank { "HLS" }
                        }
                        addReference(uri, label)
                    }
                }
                line.isNotEmpty() && !line.startsWith("#") && streamAttributes != null -> {
                    val info = streamAttributes.orEmpty()
                    val resolution = Regex("""RESOLUTION=\d+x(\d+)""", RegexOption.IGNORE_CASE)
                        .find(info)?.groupValues?.get(1)?.let { "${it}p" }
                    val name = attribute(info, "NAME")?.takeUnless { it.matches(Regex("""\d+""")) }
                    val bandwidth = Regex("""(?:AVERAGE-)?BANDWIDTH=(\d+)""", RegexOption.IGNORE_CASE)
                        .find(info)?.groupValues?.get(1)?.toLongOrNull()?.let { "${it / 1000} kbps" }
                    addReference(line, resolution ?: name ?: bandwidth ?: "HLS")
                    streamAttributes = null
                }
            }
        }
        return HlsManifestInfo(isMaster, children.distinctBy { it.url }.take(20))
    }
}

internal object BrowserHlsManifestLoader {
    fun fetch(media: CapturedMediaRequest): String? {
        val connection = runCatching { java.net.URL(media.url).openConnection() as? java.net.HttpURLConnection }.getOrNull() ?: return null
        return try {
            connection.connectTimeout = 6000
            connection.readTimeout = 6000
            connection.instanceFollowRedirects = true
            media.referer.takeIf(String::isNotBlank)?.let { connection.setRequestProperty("Referer", it) }
            media.origin.takeIf(String::isNotBlank)?.let { connection.setRequestProperty("Origin", it) }
            media.userAgent.takeIf(String::isNotBlank)?.let { connection.setRequestProperty("User-Agent", it) }
            media.cookies.takeIf(String::isNotBlank)?.let { connection.setRequestProperty("Cookie", it) }
            media.customHeaders.forEach { (name, value) -> connection.setRequestProperty(name, value) }
            if (connection.responseCode !in 200..299) return null
            connection.inputStream.use { input ->
                val out = StringBuilder()
                val buffer = ByteArray(8192)
                var total = 0
                while (total < 512 * 1024) {
                    val count = input.read(buffer, 0, minOf(buffer.size, 512 * 1024 - total))
                    if (count < 0) break
                    out.append(String(buffer, 0, count, Charsets.UTF_8))
                    total += count
                }
                out.toString()
            }
        } catch (_: Exception) { null } finally { connection.disconnect() }
    }
}

internal object BrowserNavigationPolicy {
    private val multiLabelSuffixes = setOf("co.uk", "org.uk", "gov.uk", "ac.uk", "com.au", "net.au", "org.au", "co.nz", "com.br", "com.mx", "co.jp", "co.kr", "com.sg", "co.in")
    fun normalizeUrl(value: String): String? = WebsiteUrlNormalizer.normalize(value)
    fun registrableDomain(value: String): String? {
        val host = runCatching { URI(value).host?.lowercase(Locale.ROOT)?.trimEnd('.') }.getOrNull() ?: return null
        if (host.isBlank()) return null
        if (host.matches(Regex("""\d{1,3}(\.\d{1,3}){3}""")) || ':' in host || host == "localhost") return host
        val labels = host.split('.').filter(String::isNotBlank)
        if (labels.size < 2) return host
        val suffix = labels.takeLast(2).joinToString(".")
        return labels.takeLast(if (suffix in multiLabelSuffixes) minOf(3, labels.size) else 2).joinToString(".")
    }
    fun shouldClearCapturedMedia(currentSite: String?, targetSite: String?): Boolean =
        currentSite != null && targetSite != null && currentSite != targetSite

    fun shouldBlockMainFrameNavigation(currentUrl: String, targetUrl: String, hasGesture: Boolean): Boolean {
        if (hasGesture) return false
        val current = registrableDomain(currentUrl) ?: return false
        val target = registrableDomain(targetUrl) ?: return true
        return current != target
    }
}
