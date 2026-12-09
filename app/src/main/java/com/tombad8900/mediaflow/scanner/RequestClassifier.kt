package com.tombad8900.mediaflow.scanner

import java.util.Locale

/**
 * Classifies one network request a page makes, so the hidden WebView can find a
 * player the DOM alone does not show: the player document an iframe loads, the
 * request that carries the source list, the media manifest itself.
 *
 * Pure Kotlin, no Android, so the rules are unit-tested. Fully generic: nothing
 * here names a site.
 *
 * A request is only kept when something about it says a *document* is coming
 * back: its path names a document, its fetch destination is a frame or the main
 * frame, or it asks for HTML. A URL with no extension used to be kept on the
 * theory that it might be an API that brings the player in. That rule filled the
 * player list with font stylesheets, ad scripts and beacons, so it is gone.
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

    /** `Sec-Fetch-Dest` values that mean a document is being loaded. */
    private val DOCUMENT_DESTINATIONS = setOf("document", "iframe", "frame", "embed", "object")

    /** `Sec-Fetch-Dest` values that can never be a player page. */
    private val ASSET_DESTINATIONS = setOf(
        "script", "style", "image", "font", "audio", "video", "track", "manifest",
        "worker", "sharedworker", "serviceworker", "report", "prefetch", "prerender"
    )

    /** Accept values that say "not a document", used when the URL itself has no extension. */
    private val NON_DOCUMENT_ACCEPT = listOf(
        "text/css", "javascript", "ecmascript", "image/", "font/", "audio/", "video/",
        "application/json", "application/xml", "text/plain", "application/octet-stream"
    )

    /**
     * Returns [KIND_MEDIA] for a playable file, [KIND_PLAYER_PAGE] for a document
     * that may carry one, and null for anything that cannot be a source.
     *
     * [fetchDest] is the request's `Sec-Fetch-Dest` header when the platform
     * provides it; it is the strongest evidence of what the request is for.
     */
    fun classify(url: String, acceptHeader: String?, pageUrl: String, fetchDest: String? = null): String? {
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

        val dest = fetchDest?.trim()?.lowercase(Locale.ROOT).orEmpty()
        if (dest in DOCUMENT_DESTINATIONS) return KIND_PLAYER_PAGE
        if (dest in ASSET_DESTINATIONS) return null

        val accept = acceptHeader.orEmpty().lowercase(Locale.ROOT)
        if (accept.contains("text/html")) return KIND_PLAYER_PAGE
        if (accept.isNotBlank() && NON_DOCUMENT_ACCEPT.any { accept.contains(it) }) return null
        if (DOCUMENT_EXTENSION.containsMatchIn(path)) return KIND_PLAYER_PAGE
        // Nothing here says a document is coming back. A font stylesheet, an ad
        // script and a tracking beacon all look like this, so it is not a page.
        return null
    }
}
