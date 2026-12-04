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
    private val maxDocumentBytes: Long = 1_500_000L
) {
    private val client = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .callTimeout(18, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    fun scan(startUrl: String): WebsiteScanResult {
        val start = normalizeUrl(startUrl) ?: throw IOException("رابط الموقع غير صالح.")
        val rootHost = start.host.lowercase(Locale.ROOT)
        val queue = ArrayDeque<Pair<HttpUrl, Int>>()
        val queued = mutableSetOf<String>()
        val visited = mutableSetOf<String>()
        val discovered = linkedMapOf<String, DiscoveredMedia>()
        var skipped = 0
        var linksFound = 0
        var linksQueued = 0

        queue.add(start to 0)
        queued.add(start.toString())

        while (queue.isNotEmpty() && visited.size < maxPages) {
            val (url, depth) = queue.removeFirst()
            if (!visited.add(url.toString())) continue

            val request = Request.Builder()
                .url(url)
                .header("User-Agent", "MediaFlow/0.1 (Android; compatible media catalogue scanner)")
                .header("Accept", "text/html,application/xhtml+xml;q=0.9,*/*;q=0.1")
                .build()

            try {
                client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        skipped++
                        return@use
                    }
                    val body = response.body ?: run {
                        skipped++
                        return@use
                    }
                    val contentType = body.contentType()?.toString().orEmpty()
                    if (contentType.isNotBlank() && !contentType.contains("html", true)) {
                        skipped++
                        return@use
                    }
                    if (body.contentLength() > maxDocumentBytes) {
                        skipped++
                        return@use
                    }
                    val bytes = body.source().readByteArray(maxDocumentBytes + 1)
                    if (bytes.size.toLong() > maxDocumentBytes) {
                        skipped++
                        return@use
                    }
                    val charset = body.contentType()?.charset(Charsets.UTF_8) ?: Charsets.UTF_8
                    val html = String(bytes, charset)
                    val finalUrl = response.request.url
                    val finalHost = finalUrl.host.lowercase(Locale.ROOT)
                    if (!isSameSite(finalHost, rootHost)) {
                        skipped++
                        return@use
                    }

                    metadataExtractor.extract(html, finalUrl.toString())?.let { item ->
                        discovered[item.pageUrl] = item
                    }

                    if (depth < maxDepth) {
                        val document = Jsoup.parse(html, finalUrl.toString())
                        document.select("a[href]").forEach { anchor ->
                            val candidate = normalizeUrl(anchor.absUrl("href")) ?: return@forEach
                            linksFound++
                            if (!isSameSite(candidate.host, rootHost)) return@forEach
                            if (isExcluded(candidate)) return@forEach
                            val key = candidate.toString()
                            if (queued.size < maxPages * 8 && queued.add(key) && !visited.contains(key)) {
                                queue.add(candidate to depth + 1)
                                linksQueued++
                            }
                        }
                    }
                }
            } catch (_: Exception) {
                skipped++
            }
        }

        return WebsiteScanResult(
            discovered = discovered.values.toList(),
            pagesVisited = visited.size,
            pagesSkipped = skipped + queue.size,
            linksFound = linksFound,
            linksQueued = linksQueued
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
