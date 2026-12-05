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

    fun looksLikeDrmRequest(url: String, headers: Map<String, String>): Boolean {
        val evidence = buildString {
            append(url.lowercase(Locale.ROOT))
            headers.forEach { (name, value) ->
                append(' ')
                append(name.lowercase(Locale.ROOT))
                append(':')
                append(value.lowercase(Locale.ROOT))
            }
        }
        return listOf(
            "widevine",
            "playready",
            "fairplay",
            "drm",
            "license",
            "licence",
            "acquirelicense",
            "contentprotection",
            "/ckc"
        ).any(evidence::contains)
    }
}
