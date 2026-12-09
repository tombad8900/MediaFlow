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

/** What one server did when the app opened it. */
data class ServerAttempt(
    /** 1-based position in the page's own server list, primary server first. */
    val position: Int,
    val label: String,
    val url: String,
    /** True only when a stream request was actually seen while this server was open. */
    val played: Boolean,
    /** The stream address that was seen, or null. */
    val streamUrl: String?,
    /** Short machine-readable note: why it played, or why it did not. */
    val detail: String
)

/** The whole result of one work URL: the page's servers, what each did, and what won. */
data class WorkExtraction(
    val pageUrl: String,
    val title: String,
    val servers: List<WorkServer>,
    val attempts: List<ServerAttempt>,
    val episodes: List<WorkServer>,
    /** Set when the work page was a series page and the servers came from its first episode. */
    val extractedFromEpisode: WorkServer?,
    val playedServer: WorkServer?,
    val streamUrl: String?,
    /** "stream" when a stream request was seen, "no-stream" when every server was tried, "error" when the page never loaded. */
    val method: String,
    val detail: String
) {
    val serversFound: Int get() = servers.size
    val serversTried: Int get() = attempts.size
    val playedPosition: Int get() = attempts.firstOrNull { it.played }?.position ?: 0
    val playedLabel: String get() = attempts.firstOrNull { it.played }?.label.orEmpty()
}

/**
 * The direct route: one work page in, its servers out, and the servers opened in
 * the page's own order until one of them actually yields a stream.
 *
 * No crawling and no index pages. The page is loaded in a hidden WebView only
 * because this site builds its player with JavaScript; the server list itself is
 * read from the page's own markup (`div#WatchList li[data-watch]`), label and
 * address, exactly as the page shows it.
 *
 * Success is never assumed: a server counts as played only when a request for a
 * media file was actually seen while that server was open.
 */
class WorkPageExtractor(private val appContext: Context) {

    suspend fun extract(
        workUrl: String,
        timeoutMs: Long = 120_000L,
        settleMs: Long = 3_000L,
        afterActivateMs: Long = 2_500L
    ): WorkExtraction = withContext(Dispatchers.Main) {
        suspendCancellableCoroutine { continuation ->
            var completed = false
            var phase = PHASE_PAGE
            var serverIndex = -1
            var activated = false
            var pageTitle = ""
            var servers: List<WorkServer> = emptyList()
            var episodes: List<WorkServer> = emptyList()
            var episodeTried: WorkServer? = null
            var capturedMedia: String? = null
            var capturedForCurrentServer = false
            var requestsSeen = 0
            var blockedRequests = 0
            var lastUrl = ""
            var lastError = ""
            val attempts = mutableListOf<ServerAttempt>()
            val handler = Handler(Looper.getMainLooper())
            val webView = WebView(appContext)

            fun finish(method: String, note: String) {
                if (completed) return
                completed = true
                handler.removeCallbacksAndMessages(null)
                val played = attempts.firstOrNull { it.played }
                val playedServer = played?.let { attempt -> servers.firstOrNull { it.url == attempt.url } }
                runCatching { webView.stopLoading() }
                runCatching { webView.destroy() }
                if (continuation.isActive) {
                    continuation.resume(
                        WorkExtraction(
                            pageUrl = workUrl,
                            title = pageTitle,
                            servers = servers,
                            attempts = attempts.toList(),
                            episodes = episodes,
                            extractedFromEpisode = episodeTried,
                            playedServer = playedServer,
                            streamUrl = played?.streamUrl,
                            method = method,
                            detail = "servers=${servers.size}; tried=${attempts.size}; " +
                                "played=${played?.let { "${it.position}:${it.label}" } ?: "none"}; " +
                                "requests=$requestsSeen; blocked=$blockedRequests; " +
                                "episodes=${episodes.size}; lastUrl=$lastUrl; $note"
                        )
                    )
                }
            }

            fun load(url: String, referer: String) {
                activated = false
                capturedForCurrentServer = false
                lastUrl = url
                webView.loadUrl(url, headersFor(referer))
            }

            fun recordAttempt(played: Boolean, note: String) {
                val index = serverIndex
                val server = servers.getOrNull(index) ?: return
                attempts.add(
                    ServerAttempt(
                        position = index + 1,
                        label = server.label,
                        url = server.url,
                        played = played,
                        streamUrl = if (played) capturedMedia else null,
                        detail = note
                    )
                )
            }

            fun startNextServer() {
                val next = serverIndex + 1
                if (next >= servers.size) {
                    finish("no-stream", "every server was tried; no stream request was seen")
                    return
                }
                serverIndex = next
                phase = PHASE_SERVER
                load(servers[next].url, workUrl)
            }

            fun afterPageReady(url: String?) {
                if (completed) return
                if (phase == PHASE_PAGE) {
                    webView.evaluateJavascript(SERVER_LIST_SCRIPT) { raw ->
                        if (completed) return@evaluateJavascript
                        val scan = ServerListReader.parseScriptScan(raw)
                        pageTitle = scan.title
                        servers = scan.servers
                        episodes = scan.episodes
                        if (capturedMedia != null) {
                            // The work page itself started a stream; nothing else to try.
                            attempts.add(
                                ServerAttempt(
                                    position = 1,
                                    label = "صفحة العمل",
                                    url = workUrl,
                                    played = true,
                                    streamUrl = capturedMedia,
                                    detail = "stream from the work page itself"
                                )
                            )
                            finish("stream", "stream seen on the work page itself")
                            return@evaluateJavascript
                        }
                        if (servers.isEmpty() && scan.episodes.isNotEmpty() && episodeTried == null) {
                            // A series page: the servers live on its episode pages. This build
                            // opens the first episode only and says so in the result.
                            val first = scan.episodes.first()
                            episodeTried = first
                            phase = PHASE_PAGE
                            load(first.url, workUrl)
                            return@evaluateJavascript
                        }
                        if (servers.isEmpty()) {
                            finish("no-stream", "no server list on this page; ${scan.summary}")
                            return@evaluateJavascript
                        }
                        serverIndex = -1
                        startNextServer()
                    }
                    return
                }
                // A server page: a stream request is what counts.
                if (capturedForCurrentServer && capturedMedia != null) {
                    recordAttempt(true, "stream request seen")
                    finish("stream", "stream request seen while the server was open")
                    return
                }
                if (!activated) {
                    // Some servers only build the player after their own play control runs.
                    activated = true
                    webView.evaluateJavascript(ACTIVATE_PLAY_SCRIPT) {
                        handler.postDelayed({ afterPageReady(url) }, afterActivateMs)
                    }
                    return
                }
                recordAttempt(false, if (capturedMedia != null) "stream seen on an earlier page" else "no stream request")
                startNextServer()
            }

            webView.settings.javaScriptEnabled = true
            webView.settings.domStorageEnabled = true
            // The player must be allowed to set itself up without a gesture: with
            // preload=auto that is what makes the manifest request happen at all.
            webView.settings.mediaPlaybackRequiresUserGesture = false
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
                override fun shouldInterceptRequest(view: WebView?, request: WebResourceRequest?): WebResourceResponse? {
                    val url = request?.url?.toString() ?: return null
                    val host = request.url.host?.lowercase(Locale.ROOT) ?: return null
                    if (isBlockedHost(host)) {
                        blockedRequests++
                        return WebResourceResponse("text/plain", "utf-8", ByteArrayInputStream(ByteArray(0)))
                    }
                    if (!completed) {
                        requestsSeen++
                        val headers = runCatching { request.requestHeaders }.getOrNull().orEmpty()
                        val accept = headers.entries.firstOrNull { it.key.equals("Accept", true) }?.value
                        val dest = headers.entries.firstOrNull { it.key.equals("Sec-Fetch-Dest", true) }?.value
                        val kind = RequestClassifier.classify(url, accept, workUrl, dest)
                        if (kind == RequestClassifier.KIND_MEDIA && capturedMedia == null) {
                            capturedMedia = url
                            if (phase == PHASE_SERVER) capturedForCurrentServer = true
                        }
                    }
                    return null
                }

                override fun onPageFinished(view: WebView?, url: String?) {
                    if (completed) return
                    handler.postDelayed({ afterPageReady(url) }, settleMs)
                }
            }

            continuation.invokeOnCancellation {
                handler.post { finish("error", "extraction coroutine cancelled") }
            }

            runCatching {
                val ua = webView.settings.userAgentString.orEmpty()
                if (ua.contains("; wv")) webView.settings.userAgentString = ua.replace("; wv", "")
            }
            load(workUrl, rootOf(workUrl))
            handler.postDelayed(
                { finish(if (servers.isEmpty()) "error" else "no-stream", "timeoutMs=$timeoutMs") },
                timeoutMs
            )
        }
    }

    private fun rootOf(url: String): String = runCatching {
        val uri = java.net.URI(url)
        "${uri.scheme}://${uri.rawAuthority}/"
    }.getOrDefault("")

    private fun headersFor(referer: String): Map<String, String> =
        if (referer.isBlank()) emptyMap() else mapOf("Referer" to referer)

    private fun isBlockedHost(host: String): Boolean =
        BLOCKED_HOST_SUFFIXES.any { host == it || host.endsWith(".$it") }

    private companion object {
        const val PHASE_PAGE = "page"
        const val PHASE_SERVER = "server"

        /** Generic ad/tracker networks. Requests to these hosts are dropped. */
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

        /** Reads the page's own server list and its episode links. */
        const val SERVER_LIST_SCRIPT = """
(function() {
  const out = {title: '', servers: [], episodes: []};
  try {
    const heading = document.querySelector('h1');
    out.title = String((heading && heading.textContent) || document.title || '').trim().slice(0, 120);
    const attrs = ['data-watch', 'data-server', 'data-mirror', 'data-embed', 'data-player', 'data-url', 'data-src'];
    let nodes = [];
    ['#WatchList', '#watch', '.WatchServers'].forEach((scope) => {
      document.querySelectorAll(scope + ' [data-watch], ' + scope + ' li[data-server], ' + scope + ' li[data-mirror]').forEach((el) => nodes.push(el));
    });
    if (!nodes.length) {
      document.querySelectorAll('[data-watch], li[data-server], li[data-mirror]').forEach((el) => nodes.push(el));
    }
    const seen = new Set();
    for (const el of nodes) {
      const raw = attrs.map((a) => String(el.getAttribute(a) || '').trim()).find((v) => /^(https?:)?\/\//i.test(v));
      if (!raw) continue;
      let abs;
      try { abs = new URL(raw, location.href).href; } catch (_) { continue; }
      if (seen.has(abs)) continue;
      seen.add(abs);
      const label = String(el.textContent || '').trim() || String(el.getAttribute('data-server') || '').trim() || new URL(abs).host;
      out.servers.push({label: label.slice(0, 60), url: abs});
    }
    const seenEpisodes = new Set();
    const pageHost = location.host.replace(/^www\./, '');
    document.querySelectorAll('a[href]').forEach((anchor) => {
      let abs;
      try { abs = new URL(anchor.getAttribute('href'), location.href).href; } catch (_) { return; }
      if (abs === location.href) return;
      let host = '';
      let path = '';
      try { host = new URL(abs).host.replace(/^www\./, ''); path = decodeURIComponent(new URL(abs).pathname); } catch (_) { return; }
      if (host !== pageHost) return;
      if (!/episode|الحلقة|حلقة/i.test(path)) return;
      if (seenEpisodes.has(abs)) return;
      seenEpisodes.add(abs);
      const label = String(anchor.textContent || '').trim().slice(0, 80) || path;
      out.episodes.push({label: label, url: abs});
    });
  } catch (e) {}
  return JSON.stringify(out);
})()
"""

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
      return ('clicked ' + el.tagName.toLowerCase()).slice(0, 100);
    }
    return 'none';
  } catch (e) {
    return 'error';
  }
})()
"""
    }
}
