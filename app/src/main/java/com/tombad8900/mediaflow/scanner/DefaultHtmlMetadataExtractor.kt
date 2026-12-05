package com.tombad8900.mediaflow.scanner

import org.jsoup.Jsoup
import java.net.URI
import java.text.Normalizer
import java.util.Locale

/** Conservative, site-independent metadata extraction. */
class DefaultHtmlMetadataExtractor : MediaMetadataExtractor {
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
            "tv-shows"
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

        val typeHint = when {
            structuredType.contains("tvepisode") || (pathLooksLikeDetail && path.hasAny("episode", "episodes", "الحلقة", "حلقة")) -> "episode"
            structuredType.contains("tvseries") || structuredType.contains("tvshow") ||
                (pathLooksLikeDetail && path.hasAny("series", "tv-show", "مسلسل", "مسلسلات")) -> "series"
            structuredType.contains("\"movie\"") || ogType.contains("video.movie") ||
                (pathLooksLikeDetail && path.hasAny("movie", "movies", "film", "films", "فيلم", "افلام", "أفلام")) -> "movie"
            ogType.contains("video.tv_show") -> "series"
            else -> null
        } ?: return null

        val title = sequenceOf(
            document.selectFirst("meta[property=og:title]")?.attr("content"),
            document.selectFirst("meta[name=twitter:title]")?.attr("content"),
            document.selectFirst("h1")?.text(),
            document.title()
        ).map { it.orEmpty().trim() }
            .firstOrNull { it.isNotBlank() && !it.equals("home", true) } ?: return null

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

    private fun String.hasAny(vararg values: String): Boolean = values.any { contains(it) }

    private fun normalizeTitle(value: String): String =
        Normalizer.normalize(value, Normalizer.Form.NFKC)
            .lowercase(Locale.ROOT)
            .replace(Regex("[^\\p{L}\\p{N}]+"), " ")
            .trim()
}
