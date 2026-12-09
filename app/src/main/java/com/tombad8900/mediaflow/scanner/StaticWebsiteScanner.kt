package com.tombad8900.mediaflow.scanner

import okhttp3.HttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.HttpUrl.Companion.toHttpUrl
import org.jsoup.Jsoup
import java.io.IOException
import java.util.ArrayDeque
import java.util.Locale
import java.util.concurrent.TimeUnit

/**
 * Bounded static HTML crawler. It stays on the configured host (including subdomains),
 * does not submit forms, execute scripts, or attempt to pass access controls.
 */
class StaticWebsiteScanner(
    private val metadataExtractor: MediaMetadataExtractor = DefaultHtmlMetadataExtractor(),
    private val maxPages: Int = 35,
    private val maxDepth: Int = 2,
    private val maxDocumentBytes: Long = 1_500_000L,
    private val politenessDelayMs: Long = 600L
) {
    private val client = SharedHttp.client(callTimeoutSeconds = 18)

    fun scan(startUrl: String): WebsiteScanResult {
        val start = normalizeUrl(startUrl) ?: throw IOException("رابط الموقع غير صالح.")
        val rootHost = start.host.lowercase(Locale.ROOT)
        val queue = ArrayDeque<Pair<HttpUrl, Int>>()
        val queued = mutableSetOf<String>()
        val visited = mutableSetOf<String>()
        val discovered = linkedMapOf<String, DiscoveredMedia>()
        var skipped = 0
        var forbidden = 0
        var linksFound = 0
        var linksQueued = 0
        val pageDiagnostics = mutableListOf<String>()

        queue.add(start to 0)
        queued.add(start.toString())

        while (queue.isNotEmpty() && visited.size < maxPages) {
            val (url, depth) = queue.removeFirst()
            if (!visited.add(url.toString())) continue
            if (visited.size > 1) Thread.sleep(politenessDelayMs)

            // Browser-like headers and the shared session cookies; several test
            // sources reject stateless bot-looking requests with HTTP 403.
            val request = SharedHttp.browserRequest(url, referer = "$start")

            try {
                client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        skipped++
                        if (response.code == 403) forbidden++
                        pageDiagnostics.add("HTTP ${response.code} ${response.message.ifBlank { "بدون وصف" }} عند ${url.encodedPath}")
                        return@use
                    }
                    val body = response.body ?: run {
                        skipped++
                        pageDiagnostics.add("استجابة HTTP ${response.code} بلا محتوى عند ${url.encodedPath}")
                        return@use
                    }
                    val contentType = body.contentType()?.toString().orEmpty()
                    if (contentType.isNotBlank() && !contentType.contains("html", true)) {
                        skipped++
                        pageDiagnostics.add("نوع محتوى غير HTML: ${contentType.take(160)} عند ${url.encodedPath}")
                        return@use
                    }
                    if (body.contentLength() > maxDocumentBytes) {
                        skipped++
                        pageDiagnostics.add("حجم الصفحة المعلن أكبر من الحد: ${body.contentLength()} بايت عند ${url.encodedPath}")
                        return@use
                    }
                    // Read up to the configured limit without requiring the response to fill it.
                    // Okio readByteArray(byteCount) requires exactly byteCount bytes and throws
                    // EOFException when a normal, smaller HTML document ends first.
                    val pageBuffer = okio.Buffer()
                    val pageSource = body.source()
                    while (pageBuffer.size <= maxDocumentBytes) {
                        val remaining = maxDocumentBytes + 1 - pageBuffer.size
                        val read = pageSource.read(pageBuffer, minOf(8192L, remaining))
                        if (read == -1L) break
                    }
                    if (pageBuffer.size > maxDocumentBytes) {
                        skipped++
                        pageDiagnostics.add("حجم الصفحة المقروء تجاوز الحد: أكثر من ${maxDocumentBytes} بايت عند ${url.encodedPath}")
                        return@use
                    }
                    val bytes = pageBuffer.readByteArray()
                    val charset = body.contentType()?.charset(Charsets.UTF_8) ?: Charsets.UTF_8
                    val html = String(bytes, charset)
                    val finalUrl = response.request.url
                    val finalHost = finalUrl.host.lowercase(Locale.ROOT)
                    if (!isSameSite(finalHost, rootHost)) {
                        skipped++
                        pageDiagnostics.add("تحويل خارج نطاق الموقع: ${finalHost}${finalUrl.encodedPath} (HTTP ${response.code})")
                        return@use
                    }

                    val beforeDiscovered = discovered.size
                    metadataExtractor.extract(html, finalUrl.toString())?.let { item ->
                        discovered[item.pageUrl] = item
                    }
                    val document = Jsoup.parse(html, finalUrl.toString())
                    var pageLinksFound = 0

                    if (depth < maxDepth) {
                        document.select("a[href]").forEach { anchor ->
                            val candidate = normalizeUrl(anchor.absUrl("href")) ?: return@forEach
                            linksFound++
                            pageLinksFound++
                            if (!isSameSite(candidate.host, rootHost)) return@forEach
                            if (isExcluded(candidate)) return@forEach
                            val key = candidate.toString()
                            if (queued.size < maxPages * 8 && queued.add(key) && !visited.contains(key)) {
                                // Spend the page budget on title pages first: listing pages link
                                // to thousands of pages and can use the whole budget before a
                                // single detail page is reached.
                                if (looksLikeDetailPage(candidate)) {
                                    queue.addFirst(candidate to depth + 1)
                                } else {
                                    queue.addLast(candidate to depth + 1)
                                }
                                linksQueued++
                            }
                        }
                    }
                    pageDiagnostics.add(
                        "تم تحليل الصفحة: HTTP ${response.code}; type=${contentType.ifBlank { "غير محدد" }}; " +
                            "finalHost=${finalHost}; anchors=${pageLinksFound}; " +
                            "newMedia=${discovered.size - beforeDiscovered}; path=${finalUrl.encodedPath}"
                    )
                }
            } catch (error: Exception) {
                skipped++
                pageDiagnostics.add(
                    "استثناء أثناء طلب ${url.encodedPath}: ${error::class.java.simpleName}: ${error.message?.take(240) ?: "بلا تفاصيل"}"
                )
            }
        }

        if (forbidden > 0) {
            pageDiagnostics.add("الموقع رفض $forbidden صفحة برمز HTTP 403؛ غالبًا حماية ضد الطلبات الآلية.")
        }
        if (queue.isNotEmpty()) {
            pageDiagnostics.add("توقف الفحص عند حد الصفحات؛ صفحات متبقية في قائمة الانتظار=${queue.size}")
        }
        if (pageDiagnostics.isEmpty()) {
            pageDiagnostics.add("لم ينتج الفحص تفاصيل صفحات؛ visited=${visited.size}")
        }
        return WebsiteScanResult(
            discovered = discovered.values.toList(),
            pagesVisited = visited.size,
            pagesSkipped = skipped + queue.size,
            pagesForbidden = forbidden,
            linksFound = linksFound,
            linksQueued = linksQueued,
            pageDiagnostics = pageDiagnostics.take(100)
        )
    }

    private fun normalizeUrl(raw: String): HttpUrl? {
        val parsed = raw.trim().toHttpUrlOrNull() ?: return null
        if (parsed.scheme != "http" && parsed.scheme != "https") return null
        return parsed.newBuilder()
            .fragment(null)
            .removeAllQueryParameters("utm_source")
            .removeAllQueryParameters("utm_medium")
            .removeAllQueryParameters("utm_campaign")
            .removeAllQueryParameters("fbclid")
            .removeAllQueryParameters("gclid")
            .build()
    }

    private fun isSameSite(candidateHost: String, rootHost: String): Boolean {
        fun canonical(host: String) = host.lowercase(Locale.ROOT).removePrefix("www.")
        val candidate = canonical(candidateHost)
        val root = canonical(rootHost)
        return candidate == root || candidate.endsWith(".$root")
    }

    /**
     * A link that is likely to be one title's own page rather than another listing.
     *
     * Index and pagination routes are rejected first. `/series/...` and
     * `/episodes/page/N/` used to pass this test, which is how 29 of 32 saved titles
     * ended up pointing at pages that carry no servers at all.
     */
    private fun looksLikeDetailPage(url: HttpUrl): Boolean {
        val path = url.encodedPath.lowercase(Locale.ROOT)
        val query = url.query.orEmpty().lowercase(Locale.ROOT)
        val segments = path.split('/').filter { it.isNotBlank() }
        if (segments.isEmpty()) return false
        if (segments.first() in INDEX_ROUTE_SEGMENTS) return false
        if (segments.any { it == "page" }) return false
        if (segments.any { segment -> segment.all { character -> character.isDigit() } }) return false
        if (query.contains("vid=")) return true
        return path.contains("watch") || path.contains("/movie") || path.contains("/film") ||
            path.contains("episode") || path.contains("/series") || path.contains("/tv")
    }

    private companion object {
        /** Routes that list many works; a page under one of them is never one work. */
        val INDEX_ROUTE_SEGMENTS = setOf(
            "series", "episodes", "episode", "movies", "movie", "films", "film",
            "category", "categories", "genre", "genres", "production", "productions",
            "page", "tag", "tags", "search", "latest", "home", "tv", "shows"
        )
    }

    private fun isExcluded(url: HttpUrl): Boolean {
        val path = url.encodedPath.lowercase(Locale.ROOT)
        val excluded = listOf(
            "/login", "/logout", "/register", "/signup", "/account",
            "/privacy", "/terms", "/contact", "/about", "/wp-admin"
        )
        return excluded.any { path == it || path.startsWith("$it/") } ||
            path.endsWith(".jpg") || path.endsWith(".jpeg") ||
            path.endsWith(".png") || path.endsWith(".webp") ||
            path.endsWith(".gif") || path.endsWith(".css") ||
            path.endsWith(".js") || path.endsWith(".pdf")
    }
}

private fun String.toHttpUrlOrNull(): HttpUrl? =
    runCatching { this.toHttpUrl() }.getOrNull()
