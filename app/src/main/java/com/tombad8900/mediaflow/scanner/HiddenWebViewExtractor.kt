package com.tombad8900.mediaflow.scanner

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.webkit.JsPromptResult
import android.webkit.JsResult
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.ByteArrayInputStream
import java.util.Locale
import kotlin.coroutines.resume

/**
 * Hidden WebView fallback for JavaScript-built players.
 *
 * The WebView is created off-screen and is never attached to any window, layout
 * or dialog, so nothing is ever visible. Pop-ups (window.open), JavaScript
 * dialogs, unobserved top-level navigation away from the title site, and generic
 * ad/tracker requests are blocked. Exact external player URLs observed in the page
 * may be followed as bounded extraction hops. No forms are submitted and no page controls
 * are clicked; sources requiring interaction remain player-page references.
 */
class HiddenWebViewExtractor(private val appContext: Context) {

    suspend fun extract(
        pageUrl: String,
        timeoutMs: Long = 45_000L,
        settleMs: Long = 5_000L,
        afterActivateMs: Long = 3_500L,
        maxHops: Int = 3
    ): PlayerExtractionResult = withContext(Dispatchers.Main) {
        suspendCancellableCoroutine { continuation ->
            val collected = linkedMapOf<String, PlayerCandidate>()
            val visitedPlayerPages = mutableSetOf(pageUrl)
            var blockedRequests = 0
            var blockedNavigations = 0
            val blockedNavigationDetails = mutableListOf<String>()
            var probePending = false
            var activatedOnThisPage = false
            var activations = 0
            var lastActivation = "none"
            var hops = 0
            var completed = false
            val handler = Handler(Looper.getMainLooper())
            val rootHost = hostOf(pageUrl)
            val webView = WebView(appContext)

            fun recordBlockedNavigation(url: String, reason: String) {
                blockedNavigations++
                if (blockedNavigationDetails.size < 10) {
                    blockedNavigationDetails += PlayerNavigationPolicy.describeBlockedNavigation(url, reason)
                }
            }

            fun complete(method: String, note: String) {
                if (completed) return
                completed = true
                handler.removeCallbacksAndMessages(null)
                runCatching { webView.stopLoading() }
                runCatching { webView.destroy() }
                if (continuation.isActive) {
                    continuation.resume(
                        PlayerExtractionResult(
                            candidates = collected.values.toList().take(20),
                            method = method,
                            detail = "blockedRequests=$blockedRequests; blockedNavigations=$blockedNavigations; " +
                                "blockedNavigationDetails=${blockedNavigationDetails.joinToString(",").ifBlank { "none" }}; " +
                                "hops=$hops; activations=$activations; lastActivation=$lastActivation; $note"
                        )
                    )
                }
            }

            fun runExtraction(currentUrl: String?) {
                if (completed) return
                webView.evaluateJavascript(EXTRACT_SCRIPT) { raw ->
                    if (completed) return@evaluateJavascript
                    val found = parseScriptCandidates(raw).map { candidate ->
                        if (candidate.kind == "media") {
                            candidate.copy(status = ExtractionStatus.UNPLAYABLE, failureReason = "not_verified")
                        } else {
                            candidate.copy(status = ExtractionStatus.PLAYER_PAGE)
                        }
                    }
                    found.forEach { collected.putIfAbsent("${it.kind}|${it.url}", it) }
                    if (collected.values.any { it.kind == "media" }) {
                        complete("webview-hidden", "candidates=${collected.size}; reason=media_requires_http_verification")
                        return@evaluateJavascript
                    }

                    if (!activatedOnThisPage) {
                        // Some sites create the player iframe only after their own play control runs.
                        activatedOnThisPage = true
                        webView.evaluateJavascript(ACTIVATE_PLAY_SCRIPT) { result ->
                            if (completed) return@evaluateJavascript
                            activations++
                            lastActivation = result?.trim('"')?.take(120) ?: "error"
                            handler.postDelayed({ runExtraction(currentUrl) }, afterActivateMs)
                        }
                        return@evaluateJavascript
                    }

                    val hop = found.firstOrNull {
                        it.kind == "player_page" &&
                            PlayerNavigationPolicy.isAllowedHop(it.url, visitedPlayerPages, hops, maxHops)
                    }

                    if (hop != null) {
                        // Follow only observed, unvisited HTTP(S) player references.
                        // External hosts are permitted only for exact observed player URLs.
                        visitedPlayerPages.add(hop.url)
                        activatedOnThisPage = false
                        hops++
                        webView.loadUrl(hop.url)
                        return@evaluateJavascript
                    }
                    complete("webview-hidden", "candidates=${collected.size}; reason=no_more_allowed_player_pages")
                }
            }

            webView.settings.javaScriptEnabled = true
            webView.settings.domStorageEnabled = true
            webView.settings.mediaPlaybackRequiresUserGesture = true
            webView.settings.allowFileAccess = false
            webView.settings.allowContentAccess = false
            webView.settings.javaScriptCanOpenWindowsAutomatically = false
            webView.settings.setSupportMultipleWindows(false)

            webView.webChromeClient = object : WebChromeClient() {
                override fun onJsAlert(view: WebView?, url: String?, message: String?, result: JsResult?): Boolean {
                    result?.cancel()
                    return true
                }

                override fun onJsConfirm(view: WebView?, url: String?, message: String?, result: JsResult?): Boolean {
                    result?.cancel()
                    return true
                }

                override fun onJsPrompt(
                    view: WebView?,
                    url: String?,
                    message: String?,
                    defaultValue: String?,
                    result: JsPromptResult?
                ): Boolean {
                    result?.cancel()
                    return true
                }

                override fun onJsBeforeUnload(
                    view: WebView?,
                    url: String?,
                    message: String?,
                    result: JsResult?
                ): Boolean {
                    result?.cancel()
                    return true
                }
            }

            webView.webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                    val url = request?.url ?: return false
                    val scheme = url.scheme?.lowercase(Locale.ROOT)
                    if (scheme != "http" && scheme != "https") {
                        recordBlockedNavigation(url.toString(), "unsupported_scheme")
                        return true
                    }
                    // Permit a cross-host main-frame hop only when its exact URL
                    // was observed in the page as a player reference. This preserves
                    // legitimate external embed providers without opening arbitrary navigation.
                    if (request.isForMainFrame &&
                        !PlayerNavigationPolicy.isAllowedMainFrameNavigation(
                            url.toString(), rootHost, visitedPlayerPages
                        )
                    ) {
                        recordBlockedNavigation(url.toString(), "unobserved_external_main_frame")
                        return true
                    }
                    return false
                }

                override fun shouldInterceptRequest(
                    view: WebView?,
                    request: WebResourceRequest?
                ): WebResourceResponse? {
                    val host = request?.url?.host?.lowercase(Locale.ROOT) ?: return null
                    if (PlayerNavigationPolicy.isBlockedHost(host)) {
                        blockedRequests++
                        return WebResourceResponse(
                            "text/plain",
                            "utf-8",
                            ByteArrayInputStream(ByteArray(0))
                        )
                    }
                    return null
                }

                override fun onPageFinished(view: WebView?, url: String?) {
                    if (completed || probePending) return
                    probePending = true
                    handler.postDelayed({
                        probePending = false
                        runExtraction(url)
                    }, settleMs)
                }
            }

            continuation.invokeOnCancellation {
                handler.post { complete("webview-cancelled", "extraction coroutine cancelled") }
            }

            webView.loadUrl(pageUrl)
            handler.postDelayed(
                { complete("webview-timeout", "timeoutMs=$timeoutMs; candidates=${collected.size}") },
                timeoutMs
            )
        }
    }



    internal companion object {
        /**
         * Activates only the first visible, non-ad play/watch control.
         * This is intentionally a page-owned control, never a video element.
         */
        const val ACTIVATE_PLAY_SCRIPT = """
(function() {
  try {
    const nodes = document.querySelectorAll('[id*="play" i], [class*="play" i], [class*="watch" i], button, [role="button"]');
    for (const el of nodes) {
      const label = String(el.id || '') + ' ' + String(el.className || '');
      if (/advert|banner|(^|[-_ ])(ad|ads|adx)([-_ ]|$)/i.test(label)) continue;
      let node = el;
      let insideAd = false;
      while (node) {
        const chain = String(node.id || '') + ' ' + String(node.className || '');
        if (/ad-container|advert/i.test(chain)) { insideAd = true; break; }
        node = node.parentElement;
      }
      if (insideAd) continue;
      if (el.tagName.toLowerCase() === 'video') continue;
      const rect = el.getBoundingClientRect();
      if (rect.width < 24 || rect.height < 24) continue;
      el.click();
      return ('clicked ' + el.tagName.toLowerCase() + ' ' + label).slice(0, 100);
    }
    return 'none';
  } catch (e) {
    return 'error';
  }
})()
"""
    }

}
