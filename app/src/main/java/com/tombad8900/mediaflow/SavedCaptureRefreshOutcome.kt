package com.tombad8900.mediaflow

import java.net.URI
import java.util.Locale

/** Identity guard for refreshed media: query parameters are deliberately ignored. */
internal object SavedCaptureRefreshIdentityPolicy {
    enum class Candidate { MATCH, DIFFERENT, SKIP }

    private val adAndTrackerDomains = setOf(
        "doubleclick.net", "googlesyndication.com", "googleadservices.com",
        "googletagmanager.com", "google-analytics.com", "analytics.google.com",
        "adservice.google.com", "adnxs.com", "adsrvr.org", "taboola.com",
        "outbrain.com", "criteo.com", "rubiconproject.com", "pubmatic.com",
        "openx.net", "amazon-adsystem.com", "moatads.com", "scorecardresearch.com",
        "quantserve.com", "demdex.net", "hotjar.com", "mixpanel.com",
        "segment.io", "appsflyer.com", "adjust.com"
    )

    fun isAdOrTrackerHost(host: String): Boolean {
        val normalized = host.trim().trimEnd('.').lowercase(Locale.ROOT)
        return normalized.isNotEmpty() && adAndTrackerDomains.any {
            normalized == it || normalized.endsWith(".$it")
        }
    }

    fun classify(savedUrl: String, candidateUrl: String): Candidate {
        val saved = parseHttpUrl(savedUrl) ?: return Candidate.SKIP
        val candidate = parseHttpUrl(candidateUrl) ?: return Candidate.SKIP
        val candidateHost = candidate.host?.lowercase(Locale.ROOT) ?: return Candidate.SKIP
        if (isAdOrTrackerHost(candidateHost)) return Candidate.SKIP

        val sameHost = saved.host.equals(candidate.host, ignoreCase = true)
        val samePathPattern = pathPattern(saved.path) == pathPattern(candidate.path)
        return if (sameHost && samePathPattern) Candidate.MATCH else Candidate.DIFFERENT
    }

    fun previousUrlForUpdate(currentUrl: String, freshUrl: String, existingBackup: String?): String? =
        if (currentUrl != freshUrl) currentUrl else existingBackup

    private fun parseHttpUrl(value: String): URI? {
        val uri = runCatching { URI(value) }.getOrNull() ?: return null
        if (!uri.scheme.equals("http", true) && !uri.scheme.equals("https", true)) return null
        if (uri.host.isNullOrBlank()) return null
        return uri
    }

    private fun pathPattern(path: String): List<String> =
        path.split('/').filter { it.isNotEmpty() }.map { segment ->
            when {
                segment.matches(Regex("(?i)[0-9a-f]{8}-[0-9a-f-]{27,}")) -> "{id}"
                segment.matches(Regex("[0-9]{5,}")) -> "{id}"
                segment.matches(Regex("(?i)[0-9a-f]{16,}")) -> "{id}"
                else -> segment.lowercase(Locale.ROOT)
            }
        }
}

internal data class SavedCaptureRefreshOutcome(
    val kind: Kind,
    val cause: String? = null
) {
    enum class Kind { UPDATED, SAME, DIFFERENT, FAILED }

    val message: String
        get() = when (kind) {
            Kind.UPDATED -> "تم تحديث الرابط"
            Kind.SAME -> "الرابط نفسه لم يتغير"
            Kind.DIFFERENT -> "وجدت رابط مختلف، لم أستبدل القديم"
            Kind.FAILED -> "فشل التحديث: ${cause ?: "تعذر تحديث الرابط"}"
        }
}

internal object SavedCaptureRefreshOutcomePolicy {
    fun decide(savedUrl: String, freshUrl: String?, failureCause: String?): SavedCaptureRefreshOutcome {
        if (failureCause != null || freshUrl.isNullOrBlank()) {
            return failed(failureCause ?: "لم يصل رابط وسائط صالح")
        }
        return when (SavedCaptureRefreshIdentityPolicy.classify(savedUrl, freshUrl)) {
            SavedCaptureRefreshIdentityPolicy.Candidate.MATCH ->
                SavedCaptureRefreshOutcome(
                    if (savedUrl == freshUrl) SavedCaptureRefreshOutcome.Kind.SAME
                    else SavedCaptureRefreshOutcome.Kind.UPDATED
                )
            SavedCaptureRefreshIdentityPolicy.Candidate.DIFFERENT ->
                SavedCaptureRefreshOutcome(SavedCaptureRefreshOutcome.Kind.DIFFERENT)
            SavedCaptureRefreshIdentityPolicy.Candidate.SKIP ->
                failed("رابط الوسائط غير صالح")
        }
    }

    fun failed(cause: String) =
        SavedCaptureRefreshOutcome(SavedCaptureRefreshOutcome.Kind.FAILED, cause)
}
