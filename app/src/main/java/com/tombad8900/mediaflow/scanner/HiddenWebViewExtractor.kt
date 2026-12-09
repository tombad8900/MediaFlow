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
 * ad/tracker requests are all blocked. No form is submitted and no ad element
 * is clicked; the only click ever simulated is the site's own primary play
 * control, because several sites build the player iframe only after it.
 *
 * One title usually lists several servers and most of them are dead, so the
 * fallback works through them: the site's own server list in page order, the
 * primary server first, stopping at the first one that yields a media stream.
 * Inside a server page it may follow one more layer (the server's own iframe)
 * before moving on. The result says how many servers were found, how many were
 * tried and which one played.
 */
class HiddenWebViewExtractor(private val appContext: Context) {

    suspend fun extract(
        pageUrl: String,
        /** Server links the page reader already found, in the page's own order. */
        seeds: List<String> = emptyList(),
        timeoutMs: Long = 120_000L,
        settleMs: Long = 3_000L,
        afterActivateMs: Long = 2_500L
    ): PlayerExtractionResult = withContext(Dispatchers.Main) {
        suspendCancellableCoroutine { continuation ->
            val collected = linkedMapOf<String, PlayerCandidate>()
            val hidden = linkedSetOf<String>()
            val visited = linkedSetOf<String>()
            val serverSeeds = seeds.map {
                PlayerCandidate(it, RequestClassifier.KIND_PLAYER_PAGE, origin = PlayerCandidate.ORIGIN_SERVER_LINK)
            }
            var blockedRequests = 0
            var blockedNavigations = 0
            var requestsSeen = 0
            var requestsKept = 0
            var probePending = false
            var activatedOnThisPage = false
            var activations = 0
            var hops = 0
            var hopsOnServer = 0
            var servers: List<String> = emptyList()
            var serverIndex = -1
            var serversTried = 0
            var playedPosition = 0
            var playedHost = ""
            var lastActivation = "none"
            var completed = false
            val handler = Handler(Looper.getMainLooper())
            val rootHost = hostOf(pageUrl)
            val webView = WebView(appContext)

            fun serversFound(): Int =
                (serverSeeds + collected.values.toList())
                    .filter {
                        it.kind == RequestClassifier.KIND_PLAYER_PAGE &&
                            it.origin == PlayerCandidate.ORIGIN_SERVER_LINK
                    }
                    .map { it.url }
                    .distinct()
                    .size

            fun complete(method: String, note: String) {
                if (completed) return
                completed = true
                handler.removeCallbacksAndMessages(null)
                val lastUrl = runCatching { webView.url }.getOrNull().orEmpty()
                val title = runCatching { webView.title }.getOrNull().orEmpty().take(60)
                runCatching { webView.stopLoading() }
                runCatching { webView.destroy() }
                if (continuation.isActive) {
                    val played = if (playedPosition > 0) "$playedPosition:$playedHost" else "none"
                    continuation.resume(
                        PlayerExtractionResult(
                            candidates = collected.values.toList().take(20),
                            method = method,
                            detail = "servers=${serversFound()}; tried=$serversTried; played=$played; " +
                                "requests=$requestsSeen; net=$requestsKept; " +
                                "blockedRequests=$blockedRequests; blockedNavigations=$blockedNavigations; " +
                                "hops=$hops; activations=$activations; hidden=${hidden.size}; " +
                                "lastUrl=$lastUrl; title=$title; $note",
                            serversFound = serversFound(),
                            serversTried = serversTried,
                            playedServerPosition = playedPosition,
                            playedServerHost = playedHost,
                            streamCaptured = collected.values.any { it.kind == RequestClassifier.KIND_MEDIA }
                        )
                    )
                }
            }

            /** Opens [url] as a page, remembering that this page has not been activated yet. */
            fun load(url: String, referer: String) {
                activatedOnThisPage = false
                visited.add(url)
                webView.loadUrl(url, headersFor(referer))
            }

            fun runExtraction(currentUrl: String?) {
                if (completed) return
                webView.evaluateJavascript(EXTRACT_SCRIPT) { raw ->
                    if (completed) return@evaluateJavascript
                    val script = parseScriptResult(raw)
                    hidden.addAll(script.hidden)
                    script.found.forEach { collected.putIfAbsent("${it.kind}|${it.url}", it) }
                    // A frame the page hides is a tracker, not a server, wherever it came from.
                    hidden.forEach { url -> collected.remove("${RequestClassifier.KIND_PLAYER_PAGE}|$url") }
                    if (collected.values.any { it.kind == RequestClassifier.KIND_MEDIA }) {
                        if (serverIndex >= 0 && serverIndex < servers.size) {
                            playedPosition = serverIndex + 1
                            playedHost = hostOf(servers[serverIndex])
                        }
                        complete("webview-hidden", "candidates=${collected.size}; lastActivation=$lastActivation")
                        return@evaluateJavascript
                    }
                    if (!activatedOnThisPage) {
                        // The site may build the player only after its play control runs.
                        activatedOnThisPage = true
                        webView.evaluateJavascript(ACTIVATE_PLAY_SCRIPT) { result ->
                            activations++
                            lastActivation = result?.trim('"')?.take(120) ?: "error"
                            handler.postDelayed({ runExtraction(currentUrl) }, afterActivateMs)
                        }
                        return@evaluateJavascript
                    }
                    val serverHosts = CandidateRanker.serverHosts(serverSeeds + collected.values.toList())
                    if (serverIndex < 0) {
                        // The title page: its own frame first, then the site's server list.
                        val frame = HopPlanner.nextHop(
                            collected.values.filter { it.origin == PlayerCandidate.ORIGIN_IFRAME },
                            pageUrl, currentUrl, serverHosts, visited
                        ) { isBlockedHost(it) }
                        if (frame != null && hops < HopPlanner.MAX_HOPS) {
                            hops++
                            load(frame, currentUrl ?: pageUrl)
                            return@evaluateJavascript
                        }
                        servers = CandidateRanker.serverLinks(
                            serverSeeds + collected.values.toList(), hidden, ::isBlockedHost
                        )
                        if (servers.isEmpty()) {
                            complete("webview-no-servers", "candidates=${collected.size}")
                            return@evaluateJavascript
                        }
                        serverIndex = 0
                        serversTried = 1
                        hopsOnServer = 0
                        load(servers[0], currentUrl ?: pageUrl)
                        return@evaluateJavascript
                    }
                    // A server page: follow one more layer inside it, then move to the next server.
                    val hop = HopPlanner.nextHop(
                        collected.values.toList(), pageUrl, currentUrl, serverHosts, visited
                    ) { isBlockedHost(it) }
                    if (hopsOnServer < HopPlanner.MAX_HOPS_PER_SERVER && hop != null) {
                        hopsOnServer++
                        hops++
                        load(hop, currentUrl ?: pageUrl)
                        return@evaluateJavascript
                    }
                    val next = serverIndex + 1
                    if (next < servers.size) {
                        serverIndex = next
                        serversTried++
                        hopsOnServer = 0
                        load(servers[next], pageUrl)
                    } else {
                        complete("webview-none-played", "serversTried=$serversTried; candidates=${collected.size}")
                    }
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
                    val url = request?.url?.toString() ?: return null
                    val host = request.url.host?.lowercase(Locale.ROOT) ?: return null
                    if (isBlockedHost(host)) {
                        blockedRequests++
                        return WebResourceResponse("text/plain", "utf-8", ByteArrayInputStream(ByteArray(0)))
                    }
                    // Every request the page makes passes through here, including the
                    // documents iframes load and the calls that bring a source list.
                    // That is what a page builds with JavaScript, seen without reading
                    // the DOM at all. What counts as a document is decided by the URL,
                    // the Accept header and the fetch destination, never by "it has no
                    // extension, so it might be a page".
                    if (!completed) {
                        requestsSeen++
                        val headers = runCatching { request.requestHeaders }.getOrNull().orEmpty()
                        val accept = headers.entries.firstOrNull { it.key.equals("Accept", true) }?.value
                        val dest = headers.entries.firstOrNull { it.key.equals("Sec-Fetch-Dest", true) }?.value
                        val kind = RequestClassifier.classify(url, accept, pageUrl, dest)
                        if (kind != null && !collected.containsKey("$kind|$url")) {
                            val origin = if (dest?.equals("iframe", true) == true) {
                                PlayerCandidate.ORIGIN_IFRAME
                            } else {
                                PlayerCandidate.ORIGIN_NETWORK
                            }
                            collected["$kind|$url"] = PlayerCandidate(url, kind, origin = origin)
                            requestsKept++
                        }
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

            // A plain WebView announces itself as one ("; wv"); several sites answer
            // that with a stripped or redirected page. Ask as the browser it is.
            runCatching {
                val ua = webView.settings.userAgentString.orEmpty()
                if (ua.contains("; wv")) webView.settings.userAgentString = ua.replace("; wv", "")
            }
            load(pageUrl, rootOf(pageUrl))
            handler.postDelayed(
                { complete("webview-timeout", "timeoutMs=$timeoutMs; candidates=${collected.size}") },
                timeoutMs
            )
        }
    }

    /** The site root of [url]: what a browser sends as the Referer from one of its pages. */
    private fun rootOf(url: String): String = runCatching {
        val uri = java.net.URI(url)
        "${uri.scheme}://${uri.rawAuthority}/"
    }.getOrDefault("")

    private fun headersFor(referer: String): Map<String, String> =
        if (referer.isBlank()) emptyMap() else mapOf("Referer" to referer)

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

        /**
         * Clicks the first visible play/watch control that is not inside an ad
         * container. Several sites only create the player iframe (or set its
         * src) from their own play handler. Returns a short diagnostic string.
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
