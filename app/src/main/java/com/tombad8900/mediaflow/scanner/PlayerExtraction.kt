package com.tombad8900.mediaflow.scanner

import okhttp3.HttpUrl.Companion.toHttpUrl
import org.json.JSONArray
import org.json.JSONTokener
import org.jsoup.Jsoup
import java.util.Locale

/** Result of one headless player-extraction attempt for a single title page. */
data class PlayerExtractionResult(
    val candidates: List<PlayerCandidate>,
    /**
     * "http" when plain HTTP/HTML inspection found playable media,
     * "http-partial" when HTTP found only player-page references,
     * "http-empty"/"http-error" when HTTP found nothing usable,
     * "webview-hidden" when the hidden WebView fallback produced the result,
     * "webview-timeout"/"webview-error" when the fallback failed.
     */
    val method: String,
    /** Short machine-readable diagnostic detail for the central log. */
    val detail: String
)

internal val MEDIA_URL_REGEX = Regex(
    """https?://[^\s"'<>\\]+?\.(?:m3u8|mpd|mp4|m4v|webm)(?:\?[^\s"'<>\\]*)?""",
    RegexOption.IGNORE_CASE
)

internal fun hostOf(url: String): String =
    runCatching { java.net.URI(url).host?.lowercase(Locale.ROOT).orEmpty() }.getOrDefault("")

internal fun sameSite(candidateHost: String, rootHost: String): Boolean {
    fun canonical(host: String) = host.lowercase(Locale.ROOT).removePrefix("www.")
    val candidate = canonical(candidateHost)
    val root = canonical(rootHost)
    return root.isNotBlank() && (candidate == root || candidate.endsWith(".$root"))
}

/** Parses the JSON payload returned by WebView.evaluateJavascript(EXTRACT_SCRIPT). */
internal fun parseScriptCandidates(raw: String?): List<PlayerCandidate> {
    if (raw.isNullOrBlank() || raw == "null") return emptyList()
    return runCatching {
        val decoded = JSONTokener(raw).nextValue() as? String ?: return@runCatching emptyList()
        val array = JSONArray(decoded)
        buildList {
            for (index in 0 until array.length()) {
                val item = array.optJSONObject(index) ?: continue
                val url = item.optString("url").takeIf { it.startsWith("https://") || it.startsWith("http://") }
                    ?: continue
                val kind = item.optString("kind").takeIf { it == "media" || it == "player_page" }
                    ?: continue
                add(PlayerCandidate(url, kind))
            }
        }.distinctBy { "${it.kind}|${it.url}" }.take(20)
    }.getOrDefault(emptyList())
}

internal const val EXTRACT_SCRIPT = """
(function() {
  const found = [];
  const add = (value, kind) => {
    try {
      const url = new URL(value, location.href);
      if (url.protocol === 'http:' || url.protocol === 'https:') {
        found.push({url: url.href, kind: kind});
      }
    } catch (_) {}
  };
  document.querySelectorAll('iframe[src], iframe[data-src], video[src], video source[src], source[src], embed[src], object[data]').forEach((element) => {
    const value = element.getAttribute('src') || element.getAttribute('data-src') || element.getAttribute('data') || '';
    const tag = element.tagName.toLowerCase();
    add(value, tag === 'video' || tag === 'source' ? 'media' : 'player_page');
  });
  document.querySelectorAll('video').forEach((video) => add(video.currentSrc || video.src, 'media'));
  document.querySelectorAll('a[href]').forEach((anchor) => {
    try {
      const url = new URL(anchor.href, location.href);
      if (/(player|embed|watch|play|stream|vod)/i.test(url.pathname)) { add(url.href, 'player_page'); return; }
      if (url.search && url.pathname === location.pathname && url.search !== location.search) add(url.href, 'player_page');
    } catch (_) {}
  });
  performance.getEntriesByType('resource').forEach((entry) => {
    if (/\.(m3u8|mp4|m4v|mpd|webm)(?:$|[?#])/i.test(entry.name) || /(manifest|playlist|stream)/i.test(entry.name)) add(entry.name, 'media');
  });
  return JSON.stringify(found);
})()
"""

/**
 * HTTP-first player extraction: fetches the title page (and at most one embedded
 * player page) over plain HTTP and reads the HTML without executing JavaScript.
 * Fully generic: no site-specific selectors, no forms, no clicks.
 */
class HttpPlayerExtractor(
    private val maxDocumentBytes: Long = 1_500_000L,
    private val maxCandidates: Int = 20
) {
    private val client = SharedHttp.client()

    fun extract(pageUrl: String): PlayerExtractionResult {
        // Warm the session on the site root first: several sources only serve
        // full markup (watch sections, player scripts) after a session cookie
        // from the home page exists.
        runCatching {
            val root = java.net.URI(pageUrl)
            fetch("${root.scheme}://${root.rawAuthority}/")
        }
        val firstPage = fetch(pageUrl)
            ?: return PlayerExtractionResult(emptyList(), "http-error", "fetch failed for title page")
        val collected = linkedMapOf<String, PlayerCandidate>()
        parseCandidates(firstPage.html, firstPage.finalUrl).forEach { collected.putIfAbsent("${it.kind}|${it.url}", it) }
        if (collected.values.any { it.kind == "media" }) {
            return PlayerExtractionResult(withSizes(collected.values.take(maxCandidates), firstPage.finalUrl), "http", "page=${firstPage.finalUrl}; candidates=${collected.size}")
        }
        // Try up to three player-page/watch-variant hops until playable media appears.
        val hops = collected.values.filter { it.kind == "player_page" && it.url != pageUrl }.take(3)
        var referer = firstPage.finalUrl
        val tried = mutableListOf<String>()
        for (hop in hops) {
            val page = fetch(hop.url, referer = referer) ?: continue
            tried.add(page.finalUrl)
            referer = page.finalUrl
            parseCandidates(page.html, page.finalUrl).forEach { collected.putIfAbsent("${it.kind}|${it.url}", it) }
            if (collected.values.any { it.kind == "media" }) {
                return PlayerExtractionResult(
                    withSizes(collected.values.take(maxCandidates), page.finalUrl), "http",
                    "hops=${tried.size}; lastHop=${page.finalUrl}; candidates=${collected.size}"
                )
            }
        }
        return PlayerExtractionResult(
            collected.values.take(maxCandidates),
            if (collected.isEmpty()) "http-empty" else "http-partial",
            "no media after ${tried.size} hops; candidates=${collected.size}"
        )
    }

    /** HEAD-probes up to 5 direct media files for their Content-Length. */
    private fun withSizes(candidates: List<PlayerCandidate>, referer: String?): List<PlayerCandidate> {
        var probed = 0
        return candidates.map { candidate ->
            if (candidate.kind != "media" || candidate.sizeBytes != null || probed >= 5) candidate
            else {
                probed++
                candidate.copy(sizeBytes = probeSize(candidate.url, referer))
            }
        }
    }

    private fun probeSize(url: String, referer: String?): Long? = runCatching {
        val httpUrl = url.toHttpUrl()
        val request = SharedHttp.browserRequest(httpUrl, referer).newBuilder().head().build()
        client.newCall(request).execute().use { response ->
            if (response.isSuccessful) response.header("Content-Length")?.toLongOrNull() else null
        }
    }.getOrNull()

    /** Pure HTML candidate extraction; also covered by JVM unit tests. */
    fun parseCandidates(html: String, baseUrl: String): List<PlayerCandidate> {
        val found = LinkedHashMap<String, PlayerCandidate>()
        fun add(raw: String?, kind: String) {
            if (raw.isNullOrBlank()) return
            val resolved = runCatching { java.net.URI(baseUrl).resolve(raw.trim()).toASCIIString() }.getOrNull()
                ?: return
            if (!resolved.startsWith("http://") && !resolved.startsWith("https://")) return
            found.putIfAbsent("$kind|$resolved", PlayerCandidate(resolved, kind))
        }

        val document = Jsoup.parse(html, baseUrl)
        document.select("iframe[src], iframe[data-src], video[src], video source[src], source[src], embed[src], object[data]").forEach { element ->
            val tag = element.tagName().lowercase(Locale.ROOT)
            val value = element.attr("src").ifBlank { element.attr("data-src").ifBlank { element.attr("data") } }
            add(value, if (tag == "video" || tag == "source") "media" else "player_page")
        }
        val baseUri = runCatching { java.net.URI(baseUrl) }.getOrNull()
        document.select("a[href]").forEach { anchor ->
            val href = anchor.absUrl("href")
            if (href.isBlank()) return@forEach
            val uri = runCatching { java.net.URI(href) }.getOrNull() ?: return@forEach
            val path = uri.path.orEmpty()
            if (Regex("(player|embed|watch|play|stream|vod)", RegexOption.IGNORE_CASE).containsMatchIn(path)) {
                add(href, "player_page")
                return@forEach
            }
            // Watch variant: same page path with an added or changed query
            // (e.g. ?vod=1080p) - many sites expose the player only there.
            if (baseUri != null && !uri.rawQuery.isNullOrBlank() &&
                path == baseUri.path.orEmpty() && uri.rawQuery != baseUri.rawQuery
            ) {
                add(href, "player_page")
            }
        }
        MEDIA_URL_REGEX.findAll(html.replace("\\/", "/")).forEach { match ->
            add(match.value, "media")
        }
        return found.values.toList()
    }

    private data class FetchedPage(val html: String, val finalUrl: String)

    private fun fetch(url: String, referer: String? = null): FetchedPage? {
        val httpUrl = runCatching { url.toHttpUrl() }.getOrNull() ?: return null
        val request = SharedHttp.browserRequest(httpUrl, referer)
        return runCatching {
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@use null
                val body = response.body ?: return@use null
                val contentType = body.contentType()?.toString().orEmpty()
                if (contentType.isNotBlank() && !contentType.contains("html", true)) return@use null
                val buffer = okio.Buffer()
                val source = body.source()
                while (buffer.size <= maxDocumentBytes) {
                    val read = source.read(buffer, minOf(8192L, maxDocumentBytes + 1 - buffer.size))
                    if (read == -1L) break
                }
                if (buffer.size > maxDocumentBytes) return@use null
                val charset = body.contentType()?.charset(Charsets.UTF_8) ?: Charsets.UTF_8
                FetchedPage(String(buffer.readByteArray(), charset), response.request.url.toString())
            }
        }.getOrNull()
    }
}
