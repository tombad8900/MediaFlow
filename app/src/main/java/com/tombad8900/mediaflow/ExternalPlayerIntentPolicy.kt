package com.tombad8900.mediaflow

internal object ExternalPlayerIntentPolicy {
    const val HLS_MIME_TYPE = "application/x-mpegURL"
    const val VIDEO_MIME_TYPE = "video/*"

    fun mimeType(mediaType: String): String =
        if (mediaType.equals("m3u8", ignoreCase = true) ||
            mediaType.contains("hls", ignoreCase = true) ||
            mediaType.contains("mpegurl", ignoreCase = true)
        ) HLS_MIME_TYPE else VIDEO_MIME_TYPE

    fun nonBrowserPackages(
        mediaPackages: Collection<String>,
        browserPackages: Set<String>
    ): Set<String> = mediaPackages.filterNot { it in browserPackages }.toSet()
}
