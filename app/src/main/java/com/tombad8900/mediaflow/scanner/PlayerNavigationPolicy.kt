package com.tombad8900.mediaflow.scanner

import java.net.URI
import java.util.Locale

/** Pure navigation policy shared by the hidden WebView and JVM tests. */
internal object PlayerNavigationPolicy {
    private val blockedHostSuffixes = listOf(
        "doubleclick.net", "googlesyndication.com", "google-analytics.com",
        "googletagmanager.com", "googletagservices.com", "adservice.google.com",
        "facebook.net", "ads-twitter.com", "adnxs.com", "adsrvr.org",
        "advertising.com", "popads.net", "popcash.net", "propellerads.com",
        "outbrain.com", "taboola.com", "criteo.com", "criteo.net",
        "scorecardresearch.com", "quantserve.com", "clarity.ms", "mc.yandex.ru"
    )

    fun isBlockedHost(host: String): Boolean {
        val normalized = host.lowercase(Locale.ROOT)
        return blockedHostSuffixes.any { normalized == it || normalized.endsWith(".$it") }
    }

    fun isAllowedHop(url: String, visited: Set<String>, hops: Int, maxHops: Int): Boolean {
        if (hops >= maxHops || url in visited) return false
        val uri = parseHttpUri(url) ?: return false
        val host = uri.host.lowercase(Locale.ROOT)
        return !isBlockedHost(host)
    }

    /**
     * Safe diagnostic label for a rejected navigation. Only the host (or scheme
     * when no host exists) and a fixed reason are retained; paths, queries,
     * fragments, user-info, cookies and tokens are never copied to diagnostics.
     */
    fun describeBlockedNavigation(url: String, reason: String): String {
        val uri = runCatching { URI(url) }.getOrNull()
        val host = uri?.host?.lowercase(Locale.ROOT)
        val target = if (!host.isNullOrBlank()) "host=$host"
            else "scheme=" + (uri?.scheme?.lowercase(Locale.ROOT) ?: "unknown")
        val safeReason = reason.take(64).filter { it.isLetterOrDigit() || it == '_' || it == '-' }
        return "$target; reason=${safeReason.ifBlank { "unspecified" }}"
    }

    fun isAllowedMainFrameNavigation(url: String, rootHost: String, observedPlayerPages: Set<String>): Boolean {
        val uri = parseHttpUri(url) ?: return false
        fun canonical(host: String) = host.lowercase(Locale.ROOT).removePrefix("www.")
        val host = canonical(uri.host)
        val root = canonical(rootHost)
        val sameSite = root.isNotBlank() && (host == root || host.endsWith(".$root"))
        return sameSite || url in observedPlayerPages
    }

    private fun parseHttpUri(url: String): URI? {
        val uri = runCatching { URI(url) }.getOrNull() ?: return null
        if (!uri.scheme.equals("http", true) && !uri.scheme.equals("https", true)) return null
        if (uri.host.isNullOrBlank()) return null
        return uri
    }
}
