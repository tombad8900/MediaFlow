package com.tombad8900.mediaflow.scanner

import org.jsoup.Jsoup
import org.jsoup.nodes.Element
import java.net.URI
import java.util.Locale

/**
 * One place a page points at something playable.
 *
 * Layer 1 of the capture model: a generic page reader. Given the HTML of a page it
 * lists every source the markup itself points at, with no site-specific rules.
 */
data class PageSource(
    val url: String,
    /**
     * [KIND_MEDIA] for a direct media resource (m3u8/mpd/mp4/...),
     * [KIND_EMBED] for an embedded player document (iframe/embed/object/player URL),
     * [KIND_PLAYER_PAGE] for the player variant of this same page (same path, other query).
     */
    val kind: String,
    /** Where it was found, e.g. `iframe[data-embed-url]`, `script:inline`, `meta[og:video]`. */
    val origin: String,
    /** Server name when the markup provides one (iframe title, data-server, link text). */
    val label: String? = null,
    val host: String = ""
) {
    companion object {
        const val KIND_MEDIA = "media"
        const val KIND_EMBED = "embed"
        const val KIND_PLAYER_PAGE = "player_page"
    }
}

/**
 * What one page carries.
 *
 * [sources] are the servers of the content on this page, playable first: what a
 * server list shows. [relatedPlayerLinks] are navigation to *other* content
 * (other episodes, other titles); they are not servers of this page and must never
 * be saved as one.
 */
data class PageReadResult(
    val pageUrl: String,
    val sources: List<PageSource>,
    val relatedPlayerLinks: List<PageSource> = emptyList()
) {
    val media: List<PageSource> get() = sources.filter { it.kind == PageSource.KIND_MEDIA }
    val embeds: List<PageSource> get() = sources.filter { it.kind == PageSource.KIND_EMBED }
    val playerPages: List<PageSource> get() = sources.filter { it.kind == PageSource.KIND_PLAYER_PAGE }

    val summary: String
        get() = "sources=${sources.size}; media=${media.size}; embed=${embeds.size}; " +
            "playerPages=${playerPages.size}; related=${relatedPlayerLinks.size}"

    /** Compact preview for the diagnostic log: `host(kind)` of the first [limit] sources. */
    fun preview(limit: Int = 6): String =
        sources.take(limit).joinToString(", ") { "${it.host.ifBlank { "?" }}(${it.kind})" }
}

/**
 * Generic page reader: parses HTML (no JavaScript execution, no network) and returns
 * every candidate source the page carries. Pure JVM code so it is unit-testable;
 * fetching stays with the caller (HttpPlayerExtractor / the hidden WebView).
 *
 * What it reads:
 * - elements: `iframe`/`embed`/`object`/`video`/`source`/`audio`, plus any element
 *   carrying a `data-embed-url`, `data-player`, `data-video`, `data-file`,
 *   `data-stream`, `data-iframe`, `data-url`, `data-src` or `data-href` attribute,
 *   and any other `data-*` attribute whose name says what it holds (watch, play,
 *   embed, server, video, file, stream, src, url, link, media, iframe, vid, mirror,
 *   download) and whose value is an absolute URL;
 * - metadata: `og:video*`, `twitter:player*`, `embedUrl`, `contentUrl`;
 * - inline scripts: absolute media URLs (including JSON-escaped ones) and quoted URLs
 *   that follow an embed/player/video/file/src/url/stream key;
 * - the player variant of this same page (same path, different query, e.g. `?vod=1080p`).
 */
object PageReader {

    private const val MAX_SOURCES = 80
    private const val MAX_RELATED = 12

    private val MEDIA_EXTENSION = Regex(
        """\.(m3u8|mpd|mp4|m4v|webm|mkv|mov|flv)(?:$|[?#&])""",
        RegexOption.IGNORE_CASE
    )
    /** Images, styles, scripts and documents are never playback sources. */
    private val ASSET_EXTENSION = Regex(
        """\.(jpe?g|png|gif|webp|avif|svg|ico|bmp|css|js|mjs|woff2?|ttf|eot|otf|map|json|xml|pdf)(?:$|[?#&])""",
        RegexOption.IGNORE_CASE
    )
    private val PLAYER_PATH = Regex("""(player|embed|watch|play|stream|vod)""", RegexOption.IGNORE_CASE)
    private val EMBED_PATH = Regex("""(embed|player|watch|play|stream|vod)""", RegexOption.IGNORE_CASE)
    private val QUOTED_URL = Regex("""["'](https?://[^"'<>\s]{8,600})["']""")
    private val ABSOLUTE_MEDIA = Regex(
        """https?://[^\s"'<>\\]{6,600}?\.(?:m3u8|mpd|mp4|m4v|webm|mkv|mov|flv)(?:[?#][^\s"'<>\\]*)?""",
        RegexOption.IGNORE_CASE
    )
    /** `embed_url: "` / `"file":"` / `src="` and friends: a script value that is a player. */
    private val SCRIPT_KEY_HINT = Regex(
        """(embed|player|iframe|video|file|src|url|stream|watch|vod|media|hls|dash)[a-z0-9_]*["']?\s*[:=]\s*["']?\s*$""",
        RegexOption.IGNORE_CASE
    )
    private val NOSCRIPT_OPEN = Regex("""(?is)<noscript\b[^>]*>""")
    private val NOSCRIPT_CLOSE = Regex("""(?is)</noscript\s*>""")

    /** Attributes that carry a URL, in the order they are preferred for one element. */
    private val URL_ATTRS = listOf(
        "src", "data-embed-url", "data-player", "data-video", "data-video-url", "data-file",
        "data-stream", "data-media", "data-iframe", "data-url", "data-src", "data-lazy-src", "data-href"
    )
    private val EMBED_HINT_ATTRS = setOf(
        "data-embed-url", "data-player", "data-video", "data-video-url", "data-iframe",
        "data-stream", "data-media", "data-file"
    )
    private val LABEL_ATTRS = listOf("title", "data-server", "data-server-name", "data-name", "name", "aria-label")
    /** A `data-*` attribute name that says its value is something to play. */
    private val PLAYER_ATTR_NAME = Regex(
        """(watch|play|embed|player|server|video|file|stream|src|url|link|media|iframe|vid|mirror|download)""",
        RegexOption.IGNORE_CASE
    )

    fun read(html: String, pageUrl: String): PageReadResult {
        val prepared = NOSCRIPT_CLOSE.replace(NOSCRIPT_OPEN.replace(html, "<div>"), "</div>")
        val document = runCatching { Jsoup.parse(prepared, pageUrl) }.getOrNull()
            ?: return PageReadResult(pageUrl, emptyList())
        val base = document.baseUri().ifBlank { pageUrl }
        val sources = LinkedHashMap<String, PageSource>()
        val related = LinkedHashMap<String, PageSource>()

        fun add(raw: String?, kind: String?, origin: String, label: String?, navigation: Boolean = false) {
            if (raw.isNullOrBlank()) return
            val value = raw.trim()
            val lowered = value.lowercase(Locale.ROOT)
            if (lowered.startsWith("javascript:") || lowered.startsWith("mailto:") ||
                lowered.startsWith("data:") || lowered.startsWith("#") || lowered == "about:blank"
            ) return
            val resolved = resolveUrl(value, base) ?: return
            if (resolved == pageUrl) return
            if (ASSET_EXTENSION.containsMatchIn(resolved)) return
            // A site root is never a player, and some pages point their own
            // data attributes at it.
            val path = pathOf(resolved)
            if ((path.isEmpty() || path == "/") && queryOf(resolved).isEmpty()) return
            val actualKind = kind ?: if (MEDIA_EXTENSION.containsMatchIn(resolved)) PageSource.KIND_MEDIA else null
            if (actualKind == null) return
            val bucket = if (navigation) related else sources
            val limit = if (navigation) MAX_RELATED else MAX_SOURCES
            val key = "$actualKind|$resolved"
            if (bucket.containsKey(key) || bucket.size >= limit) return
            bucket[key] = PageSource(
                url = resolved,
                kind = actualKind,
                origin = origin,
                label = label?.trim()?.take(60)?.takeIf { it.isNotBlank() },
                host = hostOfUrl(resolved)
            )
        }

        // 1. Elements: player containers, media tags and any element with a URL attribute.
        document.getAllElements().forEach { element ->
            val tag = element.tagName().lowercase(Locale.ROOT)
            val label = labelOf(element)
                ?: element.ownText().trim().takeIf { it.isNotEmpty() && it.length <= 40 }
            URL_ATTRS.forEach { attr ->
                if (!element.hasAttr(attr)) return@forEach
                val value = element.attr(attr)
                if (value.isBlank()) return@forEach
                val kind = when {
                    MEDIA_EXTENSION.containsMatchIn(value) -> PageSource.KIND_MEDIA
                    tag == "video" || tag == "source" || tag == "audio" -> PageSource.KIND_MEDIA
                    tag == "iframe" || tag == "embed" || tag == "object" -> PageSource.KIND_EMBED
                    EMBED_HINT_ATTRS.contains(attr) -> PageSource.KIND_EMBED
                    EMBED_PATH.containsMatchIn(value) -> PageSource.KIND_EMBED
                    else -> null
                }
                add(value, kind, "$tag[$attr]", label)
            }
            // A server list is often plain elements carrying the URL in a data
            // attribute: <li data-watch="https://host/play/...">Server name</li>.
            // No anchor, no iframe, no metadata anywhere on the page.
            element.attributes().forEach { attribute ->
                val name = attribute.key.lowercase(Locale.ROOT)
                if (!name.startsWith("data-") || URL_ATTRS.contains(name)) return@forEach
                val value = attribute.value.trim()
                if (value.length < 12 || !value.startsWith("http")) return@forEach
                if (ASSET_EXTENSION.containsMatchIn(value)) return@forEach
                val kind = when {
                    MEDIA_EXTENSION.containsMatchIn(value) -> PageSource.KIND_MEDIA
                    PLAYER_ATTR_NAME.containsMatchIn(name.removePrefix("data-")) -> PageSource.KIND_EMBED
                    else -> null
                }
                add(value, kind, "$tag[$name]", label)
            }
            if (tag == "a" && element.hasAttr("href")) {
                val href = element.attr("href")
                val resolved = resolveUrl(href, base)
                if (resolved != null && resolved != pageUrl && !ASSET_EXTENSION.containsMatchIn(resolved)) {
                    val path = pathOf(resolved)
                    when {
                        MEDIA_EXTENSION.containsMatchIn(resolved) -> add(
                            href, PageSource.KIND_MEDIA, "a[href]",
                            element.text().trim().ifBlank { null }
                        )
                        isWatchVariant(resolved, pageUrl) -> add(
                            href, PageSource.KIND_PLAYER_PAGE, "a[href:variant]",
                            element.text().trim().ifBlank { null }
                        )
                        PLAYER_PATH.containsMatchIn(path) -> add(
                            href, PageSource.KIND_PLAYER_PAGE, "a[href]",
                            element.text().trim().ifBlank { null }, navigation = true
                        )
                    }
                }
            }
        }

        // 2. Metadata that declares a player or a video.
        document.select("meta[content]").forEach { meta ->
            val property = meta.attr("property").lowercase(Locale.ROOT).trim()
            val name = meta.attr("name").lowercase(Locale.ROOT).trim()
            val itemprop = meta.attr("itemprop").lowercase(Locale.ROOT).trim()
            val origin = when {
                property == "og:video" || property == "og:video:url" ||
                    property == "og:video:secure_url" -> "meta[$property]"
                name == "twitter:player" || name == "twitter:player:stream" -> "meta[$name]"
                itemprop == "embedurl" -> "meta[embedUrl]"
                itemprop == "contenturl" -> "meta[contentUrl]"
                else -> return@forEach
            }
            val value = meta.attr("content")
            val kind = if (MEDIA_EXTENSION.containsMatchIn(value)) PageSource.KIND_MEDIA else PageSource.KIND_EMBED
            add(value, kind, origin, null)
        }

        // 3. Inline scripts: JSON-escaped media URLs and quoted player URLs under a player key.
        document.select("script").forEach { script ->
            val body = script.data().ifBlank { script.html() }
            if (body.isBlank()) return@forEach
            val decoded = unescapeSlashes(body)
            ABSOLUTE_MEDIA.findAll(decoded).forEach { match ->
                add(match.value, PageSource.KIND_MEDIA, "script:inline", null)
            }
            QUOTED_URL.findAll(decoded).forEach { match ->
                val candidate = match.groupValues[1]
                val keyContext = decoded.substring(0, match.range.first).takeLast(64)
                // A player key alone is not enough: a policy or help URL sits under a
                // *url key too. The value must also look like a player: a player-ish
                // path, or another host than the page.
                val looksLikePlayer = PLAYER_PATH.containsMatchIn(pathOf(candidate)) ||
                    hostOfUrl(candidate) != hostOfUrl(pageUrl)
                val kind = when {
                    MEDIA_EXTENSION.containsMatchIn(candidate) -> PageSource.KIND_MEDIA
                    SCRIPT_KEY_HINT.containsMatchIn(keyContext) && looksLikePlayer -> PageSource.KIND_EMBED
                    else -> null
                }
                add(candidate, kind, "script:inline", null)
            }
        }

        // 4. Last pass over the whole document: media URLs the steps above miss
        //    (noscript blocks, unusual data attributes, inline JSON in attributes).
        ABSOLUTE_MEDIA.findAll(unescapeSlashes(document.html())).forEach { match ->
            add(match.value, PageSource.KIND_MEDIA, "html", null)
        }

        return PageReadResult(
            pageUrl = pageUrl,
            sources = sources.values.sortedBy { rank(it.kind) },
            relatedPlayerLinks = related.values.toList()
        )
    }

    /**
     * True when [candidate] is the same page path with the current query kept and
     * something added or overridden (wsflix's `?vod=1080p`). A different value for an
     * existing key is a different piece of content (mycima's `watch.php?vid=...`), not
     * a variant of this page.
     */
    internal fun isWatchVariant(candidate: String, pageUrl: String): Boolean {
        if (pathOf(candidate) != pathOf(pageUrl)) return false
        val candidateQuery = queryOf(candidate)
        if (candidateQuery.isBlank() || candidateQuery == queryOf(pageUrl)) return false
        val pagePairs = parseQuery(queryOf(pageUrl))
        if (pagePairs.isEmpty()) return true
        val candidatePairs = parseQuery(candidateQuery)
        return pagePairs.all { (key, value) -> candidatePairs[key] == value }
    }

    private fun parseQuery(query: String): Map<String, String> =
        query.split('&')
            .filter { it.isNotBlank() }
            .associate { pair ->
                val separator = pair.indexOf('=')
                if (separator < 0) pair to "" else pair.substring(0, separator) to pair.substring(separator + 1)
            }

    /** Order used everywhere a list of sources is shown: playable first. */
    fun rank(kind: String): Int = when (kind) {
        PageSource.KIND_MEDIA -> 0
        PageSource.KIND_EMBED -> 1
        else -> 2
    }

    private fun labelOf(element: Element): String? =
        LABEL_ATTRS.firstNotNullOfOrNull { attr -> element.attr(attr).trim().ifBlank { null } }

    private fun unescapeSlashes(value: String): String =
        value.replace("\\/", "/").replace("\\u002F", "/").replace("\\u002f", "/")

    /** Resolves one raw value against the page base, strips the fragment, keeps the query. */
    internal fun resolveUrl(raw: String, base: String): String? {
        val value = raw.trim()
        if (value.isEmpty()) return null
        val resolved = runCatching { URI(base).resolve(value).toASCIIString() }.getOrNull()
            ?: runCatching { URI(base).resolve(value.replace(" ", "%20")).toASCIIString() }.getOrNull()
            ?: return null
        val withoutFragment = resolved.substringBefore('#')
        if (!withoutFragment.startsWith("http://") && !withoutFragment.startsWith("https://")) return null
        return withoutFragment
    }

    private fun pathOf(url: String): String = runCatching { URI(url).path.orEmpty() }.getOrDefault("")

    private fun queryOf(url: String): String = runCatching { URI(url).rawQuery.orEmpty() }.getOrDefault("")

    private fun hostOfUrl(url: String): String =
        runCatching { URI(url).host?.lowercase(Locale.ROOT).orEmpty() }.getOrDefault("")
}
