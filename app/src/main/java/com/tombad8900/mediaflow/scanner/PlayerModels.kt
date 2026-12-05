package com.tombad8900.mediaflow.scanner

data class PlayerCandidate(
    val url: String,
    /** "player_page" for an embedded/player page, "media" for a direct media resource. */
    val kind: String,
    /** Content-Length from a HEAD probe of a direct media file, when known. */
    val sizeBytes: Long? = null
)
