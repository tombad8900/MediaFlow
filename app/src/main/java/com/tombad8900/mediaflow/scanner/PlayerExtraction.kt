package com.tombad8900.mediaflow.scanner

import okhttp3.HttpUrl.Companion.toHttpUrl
import org.json.JSONArray
import org.json.JSONTokener
import org.jsoup.Jsoup
import java.util.Locale

/** Result of one headless player-extraction attempt for a single title page. */
data class PlayerExtractionResult(
    val candidates: List<PlayerCandidate>,
    val method: String,
    val detail: String
)

internal val MEDIA_URL_REGEX = Regex(
    """https?://[^\s"'<>\\\\]+?\.(?:m3u8|mpd|mp4|m4v|webm)(?:\?[^\s"'<>\\\\]*)?""",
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
                add(PlayerCandidate(
                    url = url,
                    kind = kind,
                    status = if (kind == "media") ExtractionStatus.UNPLAYABLE else ExtractionStatus.PLAYER_PAGE,
                    failureReason = if (kind == "media") "not_verified" else null
                ))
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
 * HTTP-first player extraction: fetches title HTML and follows at most three
 * observed player-page references. It never executes site scripts or clicks.
 */
class HttpPlayerExtractor(
    private val maxDocumentBytes: Long = 1_500_000L,
    private val maxCandidates: Int = 20
) {
    private val client = SharedHttp.client()

    fun extract(pageUrl: String): PlayerExtractionResult {
        runCatching {
            val root = java.net.URI(pageUrl)
            fetch("${root.scheme}://${root.rawAuthority}/")
        }
        val firstPage = fetch(pageUrl)
            ?: return PlayerExtractionResult(emptyList(), "http-error", "fetch failed for title page")
        val collected = linkedMapOf<String, PlayerCandidate>()
        parseCandidates(firstPage.html, firstPage.finalUrl).forEach { collected.putIfAbsent("${it.kind}|${it.url}", it) }
        val initialMedia = verifyCandidates(collected.values.filter { it.kind == "media" }.take(maxCandidates), firstPage.finalUrl)
        initialMedia.forEach { collected["${it.kind}|${it.url}"] = it }
        if (initialMedia.any { it.status == ExtractionStatus.DIRECT_MEDIA }) {
            return PlayerExtractionResult(collected.values.take(maxCandidates).toList(), "http", "verifiedMedia=${initialMedia.count { it.status == ExtractionStatus.DIRECT_MEDIA }}")
        }
        val hops = collected.values.filter { it.kind == "player_page" && it.url != pageUrl }.take(3)
        var referer = firstPage.finalUrl
        val tried = mutableListOf<String>()
        for (hop in hops) {
            val page = fetch(hop.url, referer) ?: continue
            tried.add(page.finalUrl)
            referer = page.finalUrl
            parseCandidates(page.html, page.finalUrl).forEach { collected.putIfAbsent("${it.kind}|${it.url}", it) }
            val mediaCandidates = collected.values.filter { it.kind == "media" }.take(maxCandidates)
            val verified = verifyCandidates(mediaCandidates, page.finalUrl)
            verified.forEach { collected["${it.kind}|${it.url}"] = it }
            if (verified.any { it.status == ExtractionStatus.DIRECT_MEDIA }) {
                return PlayerExtractionResult(collected.values.take(maxCandidates).toList(), "http", "hops=${tried.size}; verifiedMedia=${verified.count { it.status == ExtractionStatus.DIRECT_MEDIA }}")
            }
        }
        val output = collected.values.take(maxCandidates).map { candidate ->
            when {
                candidate.kind == "player_page" -> candidate.copy(status = ExtractionStatus.PLAYER_PAGE)
                candidate.status == ExtractionStatus.UNPLAYABLE && candidate.failureReason == "not_verified" -> candidate.copy(failureReason = "verification_failed")
                else -> candidate
            }
        }
        return PlayerExtractionResult(output, if (output.isEmpty()) "http-empty" else "http-partial", "no validated media after ${tried.size} hops; candidates=${output.size}")
    }

    fun verifyCandidates(candidates: List<PlayerCandidate>, referer: String?): List<PlayerCandidate> {
        val verifier = MediaSourceVerifier(client)
        return candidates.map { candidate ->
            if (candidate.kind != "media") candidate.copy(status = ExtractionStatus.PLAYER_PAGE)
            else verifier.verify(candidate, referer).first
        }
    }

    fun parseCandidates(html: String, baseUrl: String): List<PlayerCandidate> {
        val found = LinkedHashMap<String, PlayerCandidate>()
        fun add(raw: String?, kind: String) {
            if (raw.isNullOrBlank()) return
            val resolved = runCatching { java.net.URI(baseUrl).resolve(raw.trim()).toASCIIString() }.getOrNull() ?: return
            if (!resolved.startsWith("http://") && !resolved.startsWith("https://")) return
            val initialStatus = if (kind == "media") ExtractionStatus.UNPLAYABLE else ExtractionStatus.PLAYER_PAGE
            val reason = if (kind == "media") "not_verified" else null
            found.putIfAbsent("$kind|$resolved", PlayerCandidate(resolved, kind, status = initialStatus, failureReason = reason))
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
            if (baseUri != null && !uri.rawQuery.isNullOrBlank() && path == baseUri.path.orEmpty() && uri.rawQuery != baseUri.rawQuery) add(href, "player_page")
        }
        MEDIA_URL_REGEX.findAll(html.replace("\\/", "/")).forEach { add(it.value, "media") }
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
