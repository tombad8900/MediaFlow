package com.tombad8900.mediaflow.scanner

import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element
import java.net.URI
import java.net.URLDecoder
import java.util.Locale

/** One server a work page lists: the label the site shows, and the address behind it. */
data class WorkServer(
    val label: String,
    val url: String
)

/**
 * What a work page carries: its own servers, or, when it is a series page, the
 * episodes that lead to them.
 */
data class WorkPageScan(
    val title: String,
    val servers: List<WorkServer>,
    val episodes: List<WorkServer>,
    /** True when the page lists episodes instead of servers, which is how this site marks a series. */
    val isSeries: Boolean
) {
    val summary: String
        get() = "title=${title.take(60)}; servers=${servers.size}; episodes=${episodes.size}"
}

/**
 * Reads a single work page: the server list the page itself carries, and the
 * episode links of a series page.
 *
 * Layer 1 of the capture model for the direct route: one page in, its own
 * servers out. Pure JVM code with no network and no JavaScript, so the rule is
 * unit-tested against the markup of a real page.
 *
 * On this family of sites the servers are not anchors: they are
 * `<li data-watch="https://...">Vidsharing</li>` items inside
 * `div#WatchList`, and the site's own script opens one when its label is
 * clicked. A link nobody clicks is never requested, which is why a server can
 * only be found in the markup, never in the network capture.
 */
object ServerListReader {

    private const val MAX_SERVERS = 20
    private const val MAX_EPISODES = 300

    /** Attribute names a server address is stored under, best first. */
    private val SERVER_ATTRIBUTES = listOf(
        "data-watch", "data-server", "data-mirror", "data-embed", "data-player", "data-url", "data-src"
    )

    private val EPISODE_HINTS = listOf("episode", "الحلقة", "حلقة", "حلقات")

    fun read(html: String, pageUrl: String): WorkPageScan {
        val document = Jsoup.parse(html, pageUrl)
        val title = pageTitle(document, pageUrl)
        val servers = readServers(document, pageUrl)
        val episodes = if (servers.isEmpty()) readEpisodes(document, pageUrl) else emptyList()
        return WorkPageScan(
            title = title,
            servers = servers,
            episodes = episodes,
            isSeries = servers.isEmpty() && episodes.isNotEmpty()
        )
    }

    /**
     * The server list, in the order the page shows it: the primary server first.
     * Scoped to the watch block when the page has one, so a random `data-*`
     * attribute elsewhere in the page cannot become a server.
     */
    fun readServers(document: Document, pageUrl: String): List<WorkServer> {
        val scopes = listOf("#WatchList", "#watch", ".WatchServers")
        val elements = mutableListOf<Element>()
        for (scope in scopes) {
            document.select("$scope [data-watch], $scope li[data-server], $scope li[data-mirror]")
                .forEach { elements.add(it) }
        }
        if (elements.isEmpty()) {
            // No watch block: fall back to any element that carries a server address,
            // but only when the value is an absolute http(s) URL.
            document.select("[data-watch], li[data-server], li[data-mirror]").forEach { elements.add(it) }
        }
        return elements
            .mapNotNull { element -> serverOf(element, pageUrl) }
            .distinctBy { it.url }
            .take(MAX_SERVERS)
    }

    private fun serverOf(element: Element, pageUrl: String): WorkServer? {
        val raw = SERVER_ATTRIBUTES
            .map { element.attr(it).trim() }
            .firstOrNull { it.startsWith("http://", true) || it.startsWith("https://", true) || it.startsWith("//") }
            ?: return null
        val url = absolute(raw, pageUrl) ?: return null
        val label = sequenceOf(
            element.text().trim(),
            element.attr("data-server").trim(),
            element.attr("title").trim(),
            element.attr("aria-label").trim()
        ).firstOrNull { it.isNotBlank() && it.length <= 60 && !it.startsWith("http", true) }
            ?: hostOf(url)
        return WorkServer(label = label, url = url)
    }

    /** Episode links a series page carries, in page order. */
    fun readEpisodes(document: Document, pageUrl: String): List<WorkServer> {
        val pageHost = hostOf(pageUrl)
        return document.select("a[href]")
            .mapNotNull { anchor ->
                val href = absolute(anchor.attr("href").trim(), pageUrl) ?: return@mapNotNull null
                if (href == pageUrl) return@mapNotNull null
                if (!sameSite(hostOf(href), pageHost)) return@mapNotNull null
                val path = decodedPath(href)
                if (EPISODE_HINTS.none { path.contains(it, ignoreCase = true) }) return@mapNotNull null
                val label = anchor.text().trim().ifBlank { path.trimEnd('/').substringAfterLast('/') }
                WorkServer(label = label.take(80), url = href)
            }
            .distinctBy { it.url }
            .take(MAX_EPISODES)
    }

    /**
     * Parses the payload of the hidden WebView's server-list script. The script reads
     * the same things as [read], but from the live DOM, after the site's own JavaScript
     * has run. Kept here so the payload is parsed by tested code, not inside a callback.
     */
    fun parseScriptScan(raw: String?): WorkPageScan {
        val empty = WorkPageScan("", emptyList(), emptyList(), false)
        if (raw.isNullOrBlank() || raw == "null") return empty
        return runCatching {
            val decoded = org.json.JSONTokener(raw).nextValue() as? String ?: return@runCatching empty
            val root = org.json.JSONObject(decoded)
            val servers = serversOf(root.optJSONArray("servers"))
            val episodes = serversOf(root.optJSONArray("episodes"))
            WorkPageScan(
                title = root.optString("title").take(120),
                servers = servers,
                episodes = episodes,
                isSeries = servers.isEmpty() && episodes.isNotEmpty()
            )
        }.getOrDefault(empty)
    }

    private fun serversOf(array: org.json.JSONArray?): List<WorkServer> {
        if (array == null) return emptyList()
        return buildList {
            for (index in 0 until array.length()) {
                val item = array.optJSONObject(index) ?: continue
                val url = item.optString("url").trim()
                if (!url.startsWith("http://") && !url.startsWith("https://")) continue
                add(WorkServer(label = item.optString("label").trim().take(80), url = url))
            }
        }.distinctBy { it.url }
    }

    private fun pageTitle(document: Document, pageUrl: String): String = sequenceOf(
        document.selectFirst("h1")?.text()?.trim(),
        document.selectFirst("meta[property=og:title]")?.attr("content")?.trim(),
        document.title().trim()
    ).firstOrNull { !it.isNullOrBlank() } ?: pageUrl

    /**
     * The path with its percent-escapes turned back into characters, always as UTF-8.
     * `URI.path` decodes with the platform charset, which turns an Arabic episode
     * slug into question marks on a machine whose default charset is not UTF-8.
     */
    private fun decodedPath(url: String): String = runCatching {
        URLDecoder.decode(URI(url).rawPath.orEmpty(), "UTF-8")
    }.getOrDefault(url).lowercase(Locale.ROOT)

    private fun absolute(value: String, pageUrl: String): String? = runCatching {
        val resolved = if (value.startsWith("//")) "https:$value" else value
        val base = URI(pageUrl)
        val target = base.resolve(resolved)
        val scheme = target.scheme?.lowercase(Locale.ROOT) ?: return null
        if (scheme != "http" && scheme != "https") null else target.toString()
    }.getOrNull()
}
