package com.tombad8900.mediaflow.scanner

import java.util.Locale

/**
 * Classifies one network request a page makes, so the hidden WebView can find a
 * player the DOM alone does not show: the player document an iframe loads, the
 * request that carries the source list, the media manifest itself.
 *
 * Pure Kotlin, no Android, so the rules are unit-tested. Fully generic: nothing
 * here names a site.
 */
internal object RequestClassifier {

    const val KIND_MEDIA = "media"
    const val KIND_PLAYER_PAGE = "player_page"

    private val MEDIA_EXTENSION = Regex(
        """\.(m3u8|mpd|mp4|m4v|webm|mkv|mov|flv)(?:$|[?#])""",
        RegexOption.IGNORE_CASE
    )
    /** Never a source: styles, scripts, images, fonts, data files. */
    private val ASSET_EXTENSION = Regex(
        """\.(jpe?g|png|gif|webp|avif|svg|ico|bmp|css|js|mjs|woff2?|ttf|eot|otf|map|json|xml|pdf|txt|webmanifest)(?:$|[?#])""",
        RegexOption.IGNORE_CASE
    )
    private val DOCUMENT_EXTENSION = Regex(
        """\.(php\d?|html?|aspx?|jsp|cgi)(?:$|[?#])""",
        RegexOption.IGNORE_CASE
    )

    /**
     * Returns [KIND_MEDIA] for a playable file, [KIND_PLAYER_PAGE] for a document
     * that may carry one, and null for anything that cannot be a source.
     */
    fun classify(url: String, acceptHeader: String?, pageUrl: String): String? {
        if (url.isBlank()) return null
        val lowered = url.lowercase(Locale.ROOT)
        if (!lowered.startsWith("http://") && !lowered.startsWith("https://")) return null
        if (url == pageUrl) return null
        val path = runCatching { java.net.URI(url).path.orEmpty() }.getOrDefault("")
        // The path decides first: a thumbnail is a thumbnail even when its query
        // mentions a video file.
        if (MEDIA_EXTENSION.containsMatchIn(path)) return KIND_MEDIA
        if (ASSET_EXTENSION.containsMatchIn(path)) return null
        // A media file named in the query is still a media file (`?file=stream.mp4`).
        if (MEDIA_EXTENSION.containsMatchIn(url)) return KIND_MEDIA
        if (acceptHeader?.contains("text/html", ignoreCase = true) == true) return KIND_PLAYER_PAGE
        if (DOCUMENT_EXTENSION.containsMatchIn(path)) return KIND_PLAYER_PAGE
        // No extension at all: a route or an API answer, either of which can be the
        // request that brings the player in.
        val lastSegment = path.substringAfterLast('/')
        return if (lastSegment.contains('.')) null else KIND_PLAYER_PAGE
    }
}
