package com.tombad8900.mediaflow.scanner

import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONTokener
import org.jsoup.Jsoup
import java.util.Locale
import java.util.concurrent.TimeUnit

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
      if (/(player|embed|watch|play|stream)/i.test(url.pathname)) add(url.href, 'player_page');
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
    private val client = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .callTimeout(20, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    fun extract(pageUrl: String): PlayerExtractionResult {
        val firstPage = fetch(pageUrl)
            ?: return PlayerExtractionResult(emptyList(), "http-error", "fetch failed for title page")
        val first = parseCandidates(firstPage.html, firstPage.finalUrl)
        if (first.any { it.kind == "media" }) {
            return PlayerExtractionResult(first.take(maxCandidates), "http", "page=${firstPage.finalUrl}; candidates=${first.size}")
        }
        val playerPage = first.firstOrNull { it.kind == "player_page" && it.url != pageUrl }
        if (playerPage != null) {
            val secondPage = fetch(playerPage.url)
            if (secondPage != null) {
                val second = parseCandidates(secondPage.html, secondPage.finalUrl)
                val combined = (first + second).distinctBy { "${it.kind}|${it.url}" }
                return PlayerExtractionResult(
                    combined.take(maxCandidates),
                    if (combined.any { it.kind == "media" }) "http" else "http-partial",
                    "hop=${secondPage.finalUrl}; candidates=${combined.size}"
                )
            }
        }
        return PlayerExtractionResult(
            first.take(maxCandidates),
            if (first.isEmpty()) "http-empty" else "http-partial",
            "no media in title page; candidates=${first.size}"
        )
    }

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
        document.select("a[href]").forEach { anchor ->
            val href = anchor.absUrl("href")
            if (href.isBlank()) return@forEach
            val path = runCatching { java.net.URI(href).path.orEmpty() }.getOrDefault("")
            if (Regex("(player|embed|watch|play|stream)", RegexOption.IGNORE_CASE).containsMatchIn(path)) {
                add(href, "player_page")
            }
        }
        MEDIA_URL_REGEX.findAll(html.replace("\\/", "/")).forEach { match ->
            add(match.value, "media")
        }
        return found.values.toList()
    }

    private data class FetchedPage(val html: String, val finalUrl: String)

    private fun fetch(url: String): FetchedPage? {
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0 Mobile Safari/537.36")
            .header("Accept", "text/html,application/xhtml+xml;q=0.9,*/*;q=0.1")
            .build()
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
