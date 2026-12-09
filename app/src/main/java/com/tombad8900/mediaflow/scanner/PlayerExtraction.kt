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
  document.querySelectorAll('*').forEach((element) => {
    Array.from(element.attributes || []).forEach((attribute) => {
      const name = attribute.name.toLowerCase();
      if (name.indexOf('data-') !== 0) return;
      const value = String(attribute.value || '').trim();
      if (value.length < 12 || value.indexOf('http') !== 0) return;
      if (/\.(jpe?g|png|gif|webp|avif|svg|ico|bmp|css|js|mjs|woff2?|ttf|otf|map|json|xml|pdf)(?:$|[?#])/i.test(value)) return;
      if (/\.(m3u8|mpd|mp4|m4v|webm|mkv|mov|flv)(?:$|[?#])/i.test(value)) { add(value, 'media'); return; }
      if (/(watch|play|embed|player|server|video|file|stream|src|url|link|media|iframe|vid|mirror|download)/i.test(name.slice(5))) add(value, 'player_page');
    });
  });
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
        val firstFetch = fetch(pageUrl)
        if (firstFetch is FetchResult.Failed) {
            return PlayerExtractionResult(emptyList(), "http-error", "title page: ${firstFetch.reason}")
        }
        val firstPage = (firstFetch as FetchResult.Ok).page
        val collected = linkedMapOf<String, PlayerCandidate>()
        // Layer 1: the generic page reader lists every source this page carries.
        val firstRead = PageReader.read(firstPage.html, firstPage.finalUrl)
        firstRead.sources.forEach {
            collected.putIfAbsent("${it.kind}|${it.url}", PlayerCandidate(it.url, candidateKind(it.kind)))
        }
        if (collected.values.any { it.kind == "media" }) {
            return PlayerExtractionResult(
                withSizes(collected.values.take(maxCandidates), firstPage.finalUrl), "http",
                "page=${firstPage.finalUrl}; candidates=${collected.size}; reader=${firstRead.summary}; top=${firstRead.preview()}"
            )
        }
        // Try up to three player-page/watch-variant hops until playable media appears.
        val hops = collected.values.filter { it.kind == "player_page" && it.url != pageUrl }.take(3)
        var referer = firstPage.finalUrl
        val tried = mutableListOf<String>()
        val hopFailures = mutableListOf<String>()
        var hopSummary = ""
        for (hop in hops) {
            val hopFetch = fetch(hop.url, referer = referer)
            if (hopFetch !is FetchResult.Ok) {
                hopFailures += "${hostOf(hop.url)}:${(hopFetch as FetchResult.Failed).reason}"
                continue
            }
            val page = hopFetch.page
            tried.add(page.finalUrl)
            referer = page.finalUrl
            val read = PageReader.read(page.html, page.finalUrl)
            hopSummary = read.summary
            read.sources.forEach {
                collected.putIfAbsent("${it.kind}|${it.url}", PlayerCandidate(it.url, candidateKind(it.kind)))
            }
            if (collected.values.any { it.kind == "media" }) {
                return PlayerExtractionResult(
                    withSizes(collected.values.take(maxCandidates), page.finalUrl), "http",
                    "hops=${tried.size}; lastHop=${page.finalUrl}; candidates=${collected.size}; reader=$hopSummary"
                )
            }
        }
        return PlayerExtractionResult(
            collected.values.take(maxCandidates),
            if (collected.isEmpty()) "http-empty" else "http-partial",
            "no media after ${tried.size} hops; candidates=${collected.size}; " +
                (if (hopFailures.isEmpty()) "" else "hopFailures=${hopFailures.joinToString(",").take(160)}; ") +
                "reader=${hopSummary.ifBlank { firstRead.summary }}; top=${firstRead.preview()}"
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

    /**
     * Pure HTML candidate extraction; also covered by JVM unit tests.
     *
     * Delegates to [PageReader] (layer 1, the generic page reader) and maps its three
     * kinds onto the app's two candidate kinds: a direct media resource, or a page that
     * may carry media. Navigation links to other titles are deliberately left out: they
     * are not servers of this page.
     */
    fun parseCandidates(html: String, baseUrl: String): List<PlayerCandidate> =
        PageReader.read(html, baseUrl).sources.map { source ->
            PlayerCandidate(source.url, candidateKind(source.kind))
        }

    private fun candidateKind(kind: String): String =
        if (kind == PageSource.KIND_MEDIA) "media" else "player_page"

    private data class FetchedPage(val html: String, val finalUrl: String)

    /** One fetch either brings a page or says exactly why it did not. */
    private sealed class FetchResult {
        data class Ok(val page: FetchedPage) : FetchResult()
        data class Failed(val reason: String) : FetchResult()
    }

    private fun fetch(url: String, referer: String? = null): FetchResult {
        val httpUrl = runCatching { url.toHttpUrl() }.getOrNull()
            ?: return FetchResult.Failed("unparseable url")
        val request = SharedHttp.browserRequest(httpUrl, referer)
        return runCatching {
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return@use FetchResult.Failed("status=${response.code}")
                }
                val body = response.body ?: return@use FetchResult.Failed("empty body")
                val contentType = body.contentType()?.toString().orEmpty()
                if (contentType.isNotBlank() && !contentType.contains("html", true)) {
                    return@use FetchResult.Failed("contentType=${contentType.take(60)}")
                }
                val buffer = okio.Buffer()
                val source = body.source()
                while (buffer.size <= maxDocumentBytes) {
                    val read = source.read(buffer, minOf(8192L, maxDocumentBytes + 1 - buffer.size))
                    if (read == -1L) break
                }
                if (buffer.size > maxDocumentBytes) {
                    return@use FetchResult.Failed("body>maxDocumentBytes($maxDocumentBytes)")
                }
                val charset = body.contentType()?.charset(Charsets.UTF_8) ?: Charsets.UTF_8
                FetchResult.Ok(
                    FetchedPage(String(buffer.readByteArray(), charset), response.request.url.toString())
                )
            }
        }.getOrElse {
            FetchResult.Failed("${it::class.java.simpleName}: ${it.message?.take(120).orEmpty()}")
        }
    }
}
