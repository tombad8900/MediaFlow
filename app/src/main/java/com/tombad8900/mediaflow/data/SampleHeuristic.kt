package com.tombad8900.mediaflow.data

/**
 * Flags direct media files that are too small to be the full work, so the app
 * can say "this looks like a short sample" instead of presenting it as the
 * movie. Generic heuristic: playlists (m3u8/mpd) are excluded because their
 * Content-Length is only the manifest, and unknown sizes stay unflagged.
 */
object SampleHeuristic {
    const val FULL_LENGTH_MIN_BYTES: Long = 50L * 1024 * 1024
    private val directFileFormats = setOf("mp4", "m4v", "webm")

    fun isLikelySample(format: String?, sizeBytes: Long?): Boolean =
        sizeBytes != null && format?.lowercase() in directFileFormats && sizeBytes < FULL_LENGTH_MIN_BYTES
}
