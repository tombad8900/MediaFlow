package com.tombad8900.mediaflow.scanner

import org.jsoup.Jsoup
import java.net.URI
import java.text.Normalizer
import java.util.Locale

/** Conservative, site-independent metadata extraction. */
class DefaultHtmlMetadataExtractor : MediaMetadataExtractor {

    private companion object {
        /** Frame paths that mean "this page plays something", not an ad slot. */
        val PLAYER_FRAME_HINT = Regex("(embed|player|watch|play|stream|vod)", RegexOption.IGNORE_CASE)
    }

    override fun extract(html: String, pageUrl: String): DiscoveredMedia? {
        val document = Jsoup.parse(html, pageUrl)
        val path = runCatching { URI(pageUrl).path.orEmpty().lowercase(Locale.ROOT) }.getOrDefault("")
        val structuredType = document.select("script[type=application/ld+json]")
            .joinToString(" ") { it.data() + it.html() }.lowercase(Locale.ROOT)
        val ogType = document.selectFirst("meta[property=og:type]")?.attr("content")
            ?.lowercase(Locale.ROOT).orEmpty()
        val pathSegments = path.split("/").filter { it.isNotBlank() }
        val lastSegment = pathSegments.lastOrNull().orEmpty()
        val categorySegments = setOf(
            "movie", "movies", "film", "films", "series", "tv", "shows",
            "category", "categories", "genre", "genres", "latest", "home",
            "مسلسلات", "أفلام", "افلام", "تصنيف"
        )
        // Listing routes must never become title records just because their slug
        // contains words such as "movie", "series", or their Arabic equivalents.
        val listingRouteSegments = setOf(
            "category", "categories", "genre", "genres", "latest", "popular",
            "upcoming", "home", "search", "tag", "tags", "archive", "tv-series",
            "tv-shows", "series", "episodes", "episode", "movies", "movie", "films",
            "film", "production", "productions", "page", "tv", "shows"
        )
        val isListingRoute = pathSegments.any { segment ->
            segment in listingRouteSegments ||
                segment.startsWith("latest-") ||
                segment.startsWith("popular-") ||
                segment.startsWith("upcoming-")
        }
        val pathLooksLikeDetail = pathSegments.size >= 2 &&
            !isListingRoute &&
            !categorySegments.contains(lastSegment)

        if (isListingRoute) return null

        val title = sequenceOf(
            document.selectFirst("meta[property=og:title]")?.attr("content"),
            document.selectFirst("meta[name=twitter:title]")?.attr("content"),
            document.selectFirst("h1")?.text(),
            document.title()
        ).map { it.orEmpty().trim() }
            .firstOrNull { it.isNotBlank() && !it.equals("home", true) } ?: return null

        val typeHint = when {
            structuredType.contains("tvepisode") || (pathLooksLikeDetail && path.hasAny("episode", "episodes", "الحلقة", "حلقة")) -> "episode"
            structuredType.contains("tvseries") || structuredType.contains("tvshow") ||
                (pathLooksLikeDetail && path.hasAny("series", "tv-show", "مسلسل", "مسلسلات")) -> "series"
            structuredType.contains("\"movie\"") || ogType.contains("video.movie") ||
                (pathLooksLikeDetail && path.hasAny("movie", "movies", "film", "films", "فيلم", "افلام", "أفلام")) -> "movie"
            ogType.contains("video.tv_show") -> "series"
            // A page that carries a player is a detail page even when neither the path nor
            // the structured data names a type. mycima-style sites keep every title at
            // `watch.php?vid=...`, so the path alone can never identify them.
            hasPlayerSignal(document) -> when {
                title.hasAny("الحلقة", "حلقة", "episode") -> "episode"
                title.hasAny("مسلسل", "series", "tv show", "tv-show") -> "series"
                else -> "movie"
            }
            else -> null
        } ?: return null

        val description = sequenceOf(
            document.selectFirst("meta[property=og:description]")?.attr("content"),
            document.selectFirst("meta[name=description]")?.attr("content")
        ).map { it.orEmpty().trim() }.firstOrNull { it.isNotBlank() }

        val posterRaw = sequenceOf(
            document.selectFirst("meta[property=og:image]")?.attr("content"),
            document.selectFirst("meta[name=twitter:image]")?.attr("content")
        ).firstOrNull { !it.isNullOrBlank() }
        val poster = posterRaw?.let { runCatching { URI(pageUrl).resolve(it).toString() }.getOrNull() }
        val year = Regex("\\b(19|20)\\d{2}\\b").find("$title ${description.orEmpty()}")?.value?.toIntOrNull()

        return DiscoveredMedia(
            title = title,
            normalizedTitle = normalizeTitle(title),
            contentType = typeHint,
            pageUrl = pageUrl,
            posterUrl = poster,
            description = description,
            releaseYear = year
        )
    }

    /**
     * True when the page itself carries something playable: a video meta declaration, a
     * player-like frame, an embed-url container, or a media tag. Ad and tracker frames do
     * not count, which is what keeps category pages from being read as titles.
     */
    private fun hasPlayerSignal(document: org.jsoup.nodes.Document): Boolean {
        if (document.selectFirst(
                "meta[property=og:video], meta[property=og:video:url], meta[property=og:video:secure_url], " +
                    "meta[name=twitter:player], meta[name=twitter:player:stream]"
            ) != null
        ) return true
        if (document.selectFirst("video[src], video source[src], [data-embed-url], [data-watch]") != null) return true
        val playerFrame = document.selectFirst("iframe[src], iframe[data-src], embed[src], object[data]") ?: return false
        val frameUrl = playerFrame.attr("src")
            .ifBlank { playerFrame.attr("data-src") }
            .ifBlank { playerFrame.attr("data") }
            .lowercase(Locale.ROOT)
        return PLAYER_FRAME_HINT.containsMatchIn(frameUrl)
    }

    private fun String.hasAny(vararg values: String): Boolean = values.any { contains(it) }

    private fun normalizeTitle(value: String): String =
        Normalizer.normalize(value, Normalizer.Form.NFKC)
            .lowercase(Locale.ROOT)
            .replace(Regex("[^\\p{L}\\p{N}]+"), " ")
            .trim()
}
