package com.tombad8900.mediaflow.scanner

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Headless player extraction engine. Plain HTTP/HTML inspection runs first;
 * the hidden WebView fallback runs only when HTTP finds no playable media
 * (JavaScript-built players). The engine stays fully generic: it carries no
 * site-specific code or selectors.
 */
class PlayerExtractionEngine(
    appContext: Context,
    private val httpExtractor: HttpPlayerExtractor = HttpPlayerExtractor()
) {
    private val webViewExtractor = HiddenWebViewExtractor(appContext.applicationContext)

    suspend fun extractPlayers(pageUrl: String): PlayerExtractionResult {
        val httpResult = withContext(Dispatchers.IO) {
            runCatching { httpExtractor.extract(pageUrl) }
                .getOrElse {
                    PlayerExtractionResult(emptyList(), "http-error", it.message?.take(200) ?: "HTTP failure")
                }
        }
        if (httpResult.candidates.any { it.kind == "media" }) return httpResult

        // The page may carry its server links without any player markup of its own:
        // those server pages are where the JavaScript player lives, so the fallback
        // starts from them as well as from the page itself.
        val seeds = httpResult.candidates
            .filter { it.kind == "player_page" }
            .map { it.url }
            .distinct()
            .take(2)
        val webViewResult = runCatching { webViewExtractor.extract(pageUrl, seeds = seeds) }
            .getOrElse {
                PlayerExtractionResult(emptyList(), "webview-error", it.message?.take(200) ?: "WebView failure")
            }
        if (webViewResult.candidates.any { it.kind == "media" } || httpResult.candidates.isEmpty()) {
            // Keep the HTTP attempt visible in the acceptance log line.
            val httpReason = if (httpResult.method.startsWith("http-error")) " (${httpResult.detail})" else ""
            return webViewResult.copy(
                detail = "http=${httpResult.method}:${httpResult.candidates.size}c$httpReason; " + webViewResult.detail
            )
        }
        // The WebView found nothing new; keep the HTTP references instead of dropping them.
        return httpResult.copy(detail = httpResult.detail + "; webview=" + webViewResult.detail)
    }
}
