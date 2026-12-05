package com.tombad8900.mediaflow.scanner

data class DiscoveredMedia(
    val title: String,
    val normalizedTitle: String,
    val contentType: String,
    val pageUrl: String,
    val posterUrl: String? = null,
    val description: String? = null,
    val releaseYear: Int? = null
)

data class WebsiteScanResult(
    val discovered: List<DiscoveredMedia>,
    val pagesVisited: Int,
    val pagesSkipped: Int,
    val linksFound: Int = 0,
    /** Pages the site refused with HTTP 403 (bot-protection signal). */
    val pagesForbidden: Int = 0,
    val linksQueued: Int = 0,
    val pageDiagnostics: List<String> = emptyList()
)

fun interface MediaMetadataExtractor {
    fun extract(html: String, pageUrl: String): DiscoveredMedia?
}
