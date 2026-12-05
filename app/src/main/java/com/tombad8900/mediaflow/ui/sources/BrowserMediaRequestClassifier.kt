package com.tombad8900.mediaflow.ui.sources

import java.net.URI
import java.util.Locale

internal object BrowserMediaRequestClassifier {
    fun mediaType(url: String, headers: Map<String, String> = emptyMap()): String? {
        val uri = runCatching { URI(url) }.getOrNull() ?: return null
        if (!uri.scheme.equals("http", ignoreCase = true) &&
            !uri.scheme.equals("https", ignoreCase = true)
        ) return null

        val path = uri.path.orEmpty().lowercase(Locale.ROOT)
        val extensionType = when {
            path.endsWith(".m3u8") -> "m3u8"
            path.endsWith(".mp4") -> "mp4"
            path.endsWith(".mpd") -> "mpd"
            path.endsWith(".m4s") || path.endsWith(".ts") -> "segment"
            path.endsWith(".aac") -> "audio"
            else -> null
        }
        if (extensionType != null) return extensionType

        val accept = headers.entries
            .firstOrNull { it.key.equals("Accept", ignoreCase = true) }
            ?.value
            ?.lowercase(Locale.ROOT)
            .orEmpty()
        return when {
            "application/vnd.apple.mpegurl" in accept ||
                "application/x-mpegurl" in accept -> "m3u8"
            "application/dash+xml" in accept -> "mpd"
            "video/" in accept -> "video"
            else -> null
        }
    }
}
