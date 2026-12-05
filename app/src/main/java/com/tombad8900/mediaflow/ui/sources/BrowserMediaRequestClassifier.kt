package com.tombad8900.mediaflow.ui.sources

import java.net.URI
import java.util.Locale

internal object BrowserMediaRequestClassifier {
    fun mediaType(url: String): String? {
        val uri = runCatching { URI(url) }.getOrNull() ?: return null
        if (!uri.scheme.equals("http", ignoreCase = true) &&
            !uri.scheme.equals("https", ignoreCase = true)
        ) return null

        val path = uri.path.orEmpty().lowercase(Locale.ROOT)
        return when {
            path.endsWith(".m3u8") -> "m3u8"
            path.endsWith(".mp4") -> "mp4"
            path.endsWith(".mpd") -> "mpd"
            else -> null
        }
    }

}
