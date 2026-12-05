package com.tombad8900.mediaflow.scanner

data class PlayerCandidate(
    val url: String,
    /** "player_page" for an embedded/player page, "media" for a direct media resource. */
    val kind: String,
    val sizeBytes: Long? = null,
    /** direct_media requires a verified HTTP response, not a URL suffix. */
    val status: String = if (kind == "media") ExtractionStatus.UNPLAYABLE else ExtractionStatus.PLAYER_PAGE,
    val format: String? = null,
    val failureReason: String? = if (kind == "media") "not_verified" else null
)
