package com.tombad8900.mediaflow.ui.sources

import java.net.URI

/**
 * Normalizes user-entered website addresses while accepting only HTTP(S).
 * A missing scheme follows Web Hook's original https:// default.
 */
object WebsiteUrlNormalizer {
    private val hostWithPort = Regex(
        "^(?:localhost|(?:[A-Za-z0-9](?:[A-Za-z0-9-]*[A-Za-z0-9])?\\.)+[A-Za-z]{2,}|(?:\\d{1,3}\\.){3}\\d{1,3}):\\d+(?:[/?#].*)?$",
        RegexOption.IGNORE_CASE
    )
    private val schemePrefix = Regex("^[a-zA-Z][a-zA-Z0-9+.-]*:")

    fun normalize(rawValue: String): String? {
        val value = rawValue.trim()
        if (value.isEmpty()) return null

        val candidate = when {
            value.startsWith("http://", ignoreCase = true) ||
                value.startsWith("https://", ignoreCase = true) -> value
            hostWithPort.matches(value) -> "https://$value"
            schemePrefix.containsMatchIn(value) -> return null
            else -> "https://$value"
        }

        val uri = runCatching { URI(candidate) }.getOrNull() ?: return null
        if (!uri.scheme.equals("http", true) && !uri.scheme.equals("https", true)) return null
        if (uri.host.isNullOrBlank() || uri.userInfo != null) return null
        if (uri.port !in -1..65535) return null
        return runCatching { uri.normalize().toASCIIString() }.getOrNull()
    }
}
