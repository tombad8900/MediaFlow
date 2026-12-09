package com.tombad8900.mediaflow.scanner

/**
 * One place a page points at, or one request it made.
 *
 * [origin] says how we learned about it, because that decides the order the app
 * tries things in: the server links the page itself lists come first, then the
 * frames the page loads, then whatever else was captured.
 */
data class PlayerCandidate(
    val url: String,
    /** "player_page" for an embedded/player page, "media" for a direct media resource. */
    val kind: String,
    /** Content-Length from a HEAD probe of a direct media file, when known. */
    val sizeBytes: Long? = null,
    /** [ORIGIN_SERVER_LINK], [ORIGIN_IFRAME], [ORIGIN_DOM] or [ORIGIN_NETWORK]. */
    val origin: String = ORIGIN_NETWORK
) {
    companion object {
        /** A server link the page carries (the site's own list of its servers). */
        const val ORIGIN_SERVER_LINK = "server_link"

        /** A document this page loads in a frame. */
        const val ORIGIN_IFRAME = "iframe"

        /** Something the page's own markup points at. */
        const val ORIGIN_DOM = "dom"

        /** A request the page made that was captured on the wire. */
        const val ORIGIN_NETWORK = "network"
    }
}
