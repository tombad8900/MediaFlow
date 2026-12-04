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
 * dialogs, top-level navigation away from the title site, and generic
 * ad/tracker requests are all blocked. Nothing on the page is clicked and no
 * form is submitted.
 */
class HiddenWebViewExtractor(private val appContext: Context) {

    suspend fun extract(
        pageUrl: String,
        timeoutMs: Long = 30_000L,
        settleMs: Long = 4_000L
    ): PlayerExtractionResult = withContext(Dispatchers.Main) {
        suspendCancellableCoroutine { continuation ->
            val collected = linkedMapOf<String, PlayerCandidate>()
            var blockedRequests = 0
            var blockedNavigations = 0
            var titlePage = true
            var probePending = false
            var completed = false
            val handler = Handler(Looper.getMainLooper())
            val rootHost = hostOf(pageUrl)
            val webView = WebView(appContext)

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
                            detail = "blockedRequests=$blockedRequests; blockedNavigations=$blockedNavigations; $note"
                        )
                    )
                }
            }

            webView.settings.javaScriptEnabled = true
            webView.settings.domStorageEnabled = true
            webView.settings.mediaPlaybackRequiresUserGesture = true
            webView.settings.allowFileAccess = false
            webView.settings.allowContentAccess = false

            webView.webChromeClient = object : WebChromeClient() {
                override fun onJsAlert(view: WebView?, url: String?, message: String?, result: JsResult?): Boolean {
                    result?.cancel(); return true
                }
                override fun onJsConfirm(view: WebView?, url: String?, message: String?, result: JsResult?): Boolean {
                    result?.cancel(); return true
                }
                override fun onJsPrompt(view: WebView?, url: String?, message: String?, defaultValue: String?, result: JsPromptResult?): Boolean {
                    result?.cancel(); return true
                }
                override fun onJsBeforeUnload(view: WebView?, url: String?, message: String?, result: JsResult?): Boolean {
                    result?.cancel(); return true
                }
            }

            webView.webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                    val url = request?.url ?: return false
                    val scheme = url.scheme?.lowercase(Locale.ROOT)
                    if (scheme != "http" && scheme != "https") {
                        blockedNavigations++
                        return true
                    }
                    if (request.isForMainFrame && !sameSite(url.host?.lowercase(Locale.ROOT).orEmpty(), rootHost)) {
                        blockedNavigations++
                        return true
                    }
                    return false
                }

                override fun shouldInterceptRequest(view: WebView?, request: WebResourceRequest?): WebResourceResponse? {
                    val host = request?.url?.host?.lowercase(Locale.ROOT) ?: return null
                    if (isBlockedHost(host)) {
                        blockedRequests++
                        return WebResourceResponse("text/plain", "utf-8", ByteArrayInputStream(ByteArray(0)))
                    }
                    return null
                }

                override fun onPageFinished(view: WebView?, url: String?) {
                    if (completed || probePending) return
                    probePending = true
                    handler.postDelayed({
                        if (completed) return@postDelayed
                        webView.evaluateJavascript(EXTRACT_SCRIPT) { raw ->
                            val found = parseScriptCandidates(raw)
                            found.forEach { collected.putIfAbsent("${it.kind}|${it.url}", it) }
                            val mediaFound = collected.values.any { it.kind == "media" }
                            val hop = found.firstOrNull {
                                it.kind == "player_page" && it.url != pageUrl && it.url != url &&
                                    sameSite(hostOf(it.url), rootHost)
                            }
                            if (titlePage && !mediaFound && hop != null) {
                                titlePage = false
                                probePending = false
                                webView.loadUrl(hop.url)
                            } else {
                                complete("webview-hidden", "candidates=${collected.size}")
                            }
                        }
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

    private fun isBlockedHost(host: String): Boolean =
        BLOCKED_HOST_SUFFIXES.any { host == it || host.endsWith(".$it") }

    private companion object {
        /** Generic, site-independent ad/tracker networks. Requests to these hosts are dropped. */
        val BLOCKED_HOST_SUFFIXES = listOf(
            "doubleclick.net",
            "googlesyndication.com",
            "google-analytics.com",
            "googletagmanager.com",
            "googletagservices.com",
            "adservice.google.com",
            "facebook.net",
            "ads-twitter.com",
            "adnxs.com",
            "adsrvr.org",
            "advertising.com",
            "popads.net",
            "popcash.net",
            "propellerads.com",
            "outbrain.com",
            "taboola.com",
            "criteo.com",
            "criteo.net",
            "scorecardresearch.com",
            "quantserve.com",
            "clarity.ms",
            "mc.yandex.ru"
        )
    }
}
