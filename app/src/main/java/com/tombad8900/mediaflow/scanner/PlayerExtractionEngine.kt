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
        if (httpResult.candidates.any { it.status == ExtractionStatus.DIRECT_MEDIA }) return httpResult

        val webViewResult = runCatching { webViewExtractor.extract(pageUrl) }
            .getOrElse {
                PlayerExtractionResult(emptyList(), "webview-error", it.message?.take(200) ?: "WebView failure")
            }
        val verifiedWebViewCandidates = withContext(Dispatchers.IO) {
            httpExtractor.verifyCandidates(webViewResult.candidates, pageUrl)
        }
        val verifiedWebView = webViewResult.copy(candidates = verifiedWebViewCandidates)
        if (verifiedWebViewCandidates.any { it.status == ExtractionStatus.DIRECT_MEDIA } || httpResult.candidates.isEmpty()) {
            // Keep the HTTP attempt visible in the acceptance log line.
            val mergedCandidates = (httpResult.candidates + verifiedWebViewCandidates)
                .distinctBy { "${it.kind}|${it.url}" }
                .take(20)
            return verifiedWebView.copy(
                candidates = mergedCandidates,
                detail = "http=${httpResult.method}:${httpResult.candidates.size}c; " + verifiedWebView.detail
            )
        }
        // Retain candidates from both attempts, keeping their explicit failure/classification states.
        val merged = (httpResult.candidates + verifiedWebViewCandidates)
            .distinctBy { "${it.kind}|${it.url}" }
            .take(20)
        return httpResult.copy(candidates = merged, detail = httpResult.detail + "; webview=" + webViewResult.detail)
    }
}
