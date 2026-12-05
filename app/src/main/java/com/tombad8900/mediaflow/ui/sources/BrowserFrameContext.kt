package com.tombad8900.mediaflow.ui.sources

import java.net.URI
import java.util.Locale

internal data class BrowserFrameContext(
    val frameId: String,
    val parentFrameId: String?,
    val documentUrl: String,
    val documentOrigin: String,
    val isMainFrame: Boolean
)

internal class BrowserFrameContextRegistry {
    private val contexts = LinkedHashMap<String, BrowserFrameContext>()

    @Synchronized
    fun record(context: BrowserFrameContext) {
        if (context.frameId.isBlank() ||
            !isHttpUrl(context.documentUrl) ||
            originOf(context.documentUrl) != originOf(context.documentOrigin)
        ) return
        contexts.remove(context.frameId)
        contexts[context.frameId] = context
        while (contexts.size > 64) {
            val oldest = contexts.keys.firstOrNull() ?: break
            contexts.remove(oldest)
        }
    }

    @Synchronized
    fun resolve(
        referer: String?,
        requestOrigin: String?,
        isMainFrame: Boolean
    ): BrowserFrameContext? {
        val normalizedReferer = referer?.takeIf { it.isNotBlank() }?.let(::withoutFragment)
        if (normalizedReferer != null) {
            contexts.values.lastOrNull { withoutFragment(it.documentUrl) == normalizedReferer }?.let { return it }
        }
        val initiatorOrigin = originOf(referer.orEmpty()) ?: originOf(requestOrigin.orEmpty())
        if (initiatorOrigin != null) {
            val sameOriginFrames = contexts.values.filter { originOf(it.documentUrl) == initiatorOrigin }
            if (sameOriginFrames.size == 1) return sameOriginFrames.single()
            if (sameOriginFrames.size > 1) return null
        }
        return if (isMainFrame) contexts.values.lastOrNull { it.isMainFrame } else null
    }

    private fun isHttpUrl(value: String): Boolean {
        val scheme = runCatching { URI(value).scheme }.getOrNull()
        return scheme.equals("http", true) || scheme.equals("https", true)
    }

    private fun originOf(value: String): String? = runCatching {
        val uri = URI(value)
        val scheme = uri.scheme?.lowercase(Locale.ROOT) ?: return@runCatching null
        val host = uri.host?.lowercase(Locale.ROOT) ?: return@runCatching null
        val port = if (uri.port == -1) "" else ":" + uri.port
        scheme + "://" + host + port
    }.getOrNull()

    private fun withoutFragment(value: String): String = value.substringBefore("#")
}

internal object BrowserRequestHeaderPolicy {
    private val sensitiveName = Regex(
        "(authorization|cookie|token|secret|api[-_]?key|signature|credential|csrf|session|password|proxy-auth|auth)",
        RegexOption.IGNORE_CASE
    )
    private val excludedNames = setOf(
        "referer", "origin", "user-agent", "host", "connection",
        "content-length", "transfer-encoding", "accept-encoding"
    )

    fun safeCustomHeaders(headers: Map<String, String>): Map<String, String> =
        headers.entries
            .filter { (name, _) ->
                val normalized = name.trim()
                normalized.isNotEmpty() &&
                    !normalized.startsWith("sec-", ignoreCase = true) &&
                    normalized.lowercase(Locale.ROOT) !in excludedNames &&
                    !sensitiveName.containsMatchIn(normalized) &&
                    (normalized.equals("accept", true) ||
                        normalized.equals("accept-language", true) ||
                        normalized.equals("range", true) ||
                        normalized.equals("x-requested-with", true) ||
                        normalized.startsWith("x-", ignoreCase = true))
            }
            .associate { it.key to it.value }
}
