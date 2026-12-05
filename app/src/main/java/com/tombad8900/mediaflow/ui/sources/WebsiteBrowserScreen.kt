package com.tombad8900.mediaflow.ui.sources

import android.content.Intent
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.webkit.CookieManager
import android.webkit.DownloadListener
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import android.webkit.WebSettings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.TextButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.PlayerView
import androidx.compose.ui.window.Dialog
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import org.json.JSONObject
import java.net.URI

private data class CapturedMediaRequest(
    val host: String,
    val url: String,
    val type: String,
    val referer: String,
    val userAgent: String,
    val cookies: String,
    val origin: String,
    val frameId: String?,
    val frameIsMainFrame: Boolean?,
    val parentFrameId: String?,
    val frameUrl: String?,
    val frameOrigin: String?,
    val customHeaders: Map<String, String>,
)

@Composable
fun WebsiteBrowserScreen(
    onBack: () -> Unit,
    onDiagnostic: (event: String, details: String) -> Unit
) {
    val context = LocalContext.current
    var address by rememberSaveable { mutableStateOf("") }
    var currentUrl by rememberSaveable { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var browserView by remember { mutableStateOf<WebView?>(null) }
    var popupView by remember { mutableStateOf<WebView?>(null) }
    val capturedMedia = remember { mutableStateListOf<CapturedMediaRequest>() }
    var capturedPanelExpanded by rememberSaveable { mutableStateOf(true) }
    var expandedCapturedMediaUrl by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedCapturedMedia by remember { mutableStateOf<CapturedMediaRequest?>(null) }
    val mainHandler = remember { Handler(Looper.getMainLooper()) }

    val onMediaRequest: (CapturedMediaRequest) -> Unit = { item ->
        mainHandler.post {
            val existingIndex = capturedMedia.indexOfFirst {
                it.url == item.url && it.frameUrl == item.frameUrl && it.referer == item.referer
            }
            if (existingIndex >= 0) capturedMedia[existingIndex] = item
            else capturedMedia.add(item)
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            runCatching { popupView?.stopLoading(); popupView?.destroy() }
            runCatching { browserView?.stopLoading(); browserView?.destroy() }
        }
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(modifier = Modifier.fillMaxSize().padding(12.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("متصفح المواقع", style = MaterialTheme.typography.titleLarge)
                OutlinedButton(onClick = onBack) { Text("رجوع") }
            }
            Spacer(Modifier.height(8.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = address,
                    onValueChange = { address = it; error = null },
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                    label = { Text("رابط الموقع") },
                    placeholder = { Text("example.com") }
                )
                Button(
                    onClick = {
                        val normalized = WebsiteUrlNormalizer.normalize(address)
                        if (normalized == null) {
                            error = "أدخل رابط HTTP أو HTTPS صالحًا."
                        } else {
                            address = normalized
                            currentUrl = normalized
                            error = null
                        }
                    }
                ) { Text("فتح") }
            }
            error?.let {
                Spacer(Modifier.height(6.dp))
                Text(it, color = MaterialTheme.colorScheme.error)
            }

            if (capturedMedia.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Column(Modifier.padding(horizontal = 12.dp, vertical = 9.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    "الوسائط الملتقطة",
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Text(
                                    "${capturedMedia.size} عنصر",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            TextButton(onClick = { capturedPanelExpanded = !capturedPanelExpanded }) {
                                Text(if (capturedPanelExpanded) "إخفاء" else "عرض")
                            }
                        }
                        if (capturedPanelExpanded) {
                            Spacer(Modifier.height(6.dp))
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 220.dp)
                                    .verticalScroll(rememberScrollState()),
                                verticalArrangement = Arrangement.spacedBy(7.dp)
                            ) {
                                capturedMedia.forEach { item ->
                                    Card(
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(11.dp),
                                        colors = CardDefaults.cardColors(
                                            containerColor = MaterialTheme.colorScheme.surface
                                        )
                                    ) {
                                        Column(Modifier.padding(10.dp)) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
                                            ) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        "${item.host} • ${item.type}",
                                                        style = MaterialTheme.typography.labelLarge,
                                                        maxLines = 1
                                                    )
                                                    Text(
                                                        item.url,
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        maxLines = 3
                                                    )
                                                }
                                                Button(
                                                    onClick = { selectedCapturedMedia = item },
                                                    shape = RoundedCornerShape(10.dp)
                                                ) { Text("شغّل") }
                                            }
                                            TextButton(
                                                onClick = {
                                                    expandedCapturedMediaUrl =
                                                        if (expandedCapturedMediaUrl == item.url) null else item.url
                                                }
                                            ) {
                                                Text(
                                                    if (expandedCapturedMediaUrl == item.url) "إخفاء تفاصيل الطلب"
                                                    else "تفاصيل الطلب"
                                                )
                                            }
                                            if (expandedCapturedMediaUrl == item.url) {
                                                Text(
                                                    "Referer: ${item.referer.ifBlank { "—" }}",
                                                    style = MaterialTheme.typography.bodySmall
                                                )
                                                Text(
                                                    "User-Agent: ${item.userAgent.ifBlank { "—" }}",
                                                    style = MaterialTheme.typography.bodySmall
                                                )
                                                Text("Origin: ${item.origin.ifBlank { "—" }}", style = MaterialTheme.typography.bodySmall)
                                                Text(
                                                    "Frame: ${if (item.frameIsMainFrame == true) "الرئيسي" else if (item.frameIsMainFrame == false) "فرعي" else "غير محدد"} • ${item.frameId ?: "—"} • ${item.frameUrl ?: "عنوان المستند غير متاح"}",
                                                    style = MaterialTheme.typography.bodySmall
                                                )
                                                Text(
                                                    "Parent frame: ${item.parentFrameId ?: "—"} • Frame origin: ${item.frameOrigin ?: "—"}",
                                                    style = MaterialTheme.typography.bodySmall
                                                )
                                                Text(
                                                    "Cookies: ${if (item.cookies.isBlank()) "—" else "متاحة لهذا الطلب"}",
                                                    style = MaterialTheme.typography.bodySmall
                                                )
                                                Text(
                                                    "Custom headers: ${item.customHeaders.keys.sorted().joinToString().ifBlank { "—" }}",
                                                    style = MaterialTheme.typography.bodySmall
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(8.dp))
            val page = currentUrl
            if (page == null) {
                Surface(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Column(Modifier.padding(20.dp)) {
                        Text("أدخل عنوان موقع لفتحه داخل MediaFlow.")
                    }
                }
            } else {
                AndroidView(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    factory = { viewContext ->
                        createBrowserWebView(
                            context = viewContext,
                            onPopupCreated = { popupView = it },
                            onMediaRequest = onMediaRequest,
                            onDownload = { url ->
                                val host = runCatching { URI(url).host }.getOrNull() ?: "unknown"
                                onDiagnostic("بدء تنزيل من المتصفح", "host=$host; action=android_view")
                                runCatching {
                                    viewContext.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                                }.onFailure {
                                    onDiagnostic("تعذر فتح رابط التنزيل", "host=$host; reason=${it.javaClass.simpleName}")
                                }
                            }
                        ).also {
                            browserView = it
                            it.tag = page
                            it.loadUrl(page)
                        }
                    },
                    update = { view ->
                        if (view.tag != page) {
                            view.tag = page
                            view.loadUrl(page)
                        }
                    }
                )
            }
        }
    }

    popupView?.let { popup ->
        Dialog(onDismissRequest = {
            runCatching { popup.stopLoading(); popup.destroy() }
            popupView = null
        }) {
            Surface(
                modifier = Modifier.fillMaxWidth().height(560.dp),
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface
            ) {
                Column(Modifier.fillMaxSize().padding(8.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        OutlinedButton(onClick = {
                            runCatching { popup.stopLoading(); popup.destroy() }
                            popupView = null
                        }) { Text("إغلاق النافذة") }
                    }
                    AndroidView(modifier = Modifier.fillMaxSize(), factory = { popup }, update = {})
                }
            }
        }
    }

    selectedCapturedMedia?.let { media ->
        CapturedMediaPlaybackDialog(
            media = media,
            onDismiss = { selectedCapturedMedia = null }
        )
    }
}

@Composable
private fun CapturedMediaPlaybackDialog(
    media: CapturedMediaRequest,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val requestHeaders = remember(media.url, media.referer, media.userAgent, media.cookies) {
        buildMap {
            media.referer.takeIf { it.isNotBlank() }?.let { put("Referer", it) }
            media.userAgent.takeIf { it.isNotBlank() }?.let { put("User-Agent", it) }
            media.cookies.takeIf { it.isNotBlank() }?.let { put("Cookie", it) }
        }
    }
    var playbackError by remember(media.url) { mutableStateOf<String?>(null) }
    val player = remember(media.url, requestHeaders) {
        val httpFactory = DefaultHttpDataSource.Factory()
            .setDefaultRequestProperties(requestHeaders)
        val dataSourceFactory = DefaultDataSource.Factory(context, httpFactory)
        ExoPlayer.Builder(context)
            .setMediaSourceFactory(DefaultMediaSourceFactory(dataSourceFactory))
            .build()
    }

    androidx.compose.runtime.DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onPlayerError(error: PlaybackException) {
                playbackError = "تعذر تشغيل الوسيط."
            }
        }
        player.addListener(listener)
        onDispose {
            player.removeListener(listener)
            player.release()
        }
    }
    androidx.compose.runtime.LaunchedEffect(player, media.url) {
        player.setMediaItem(MediaItem.fromUri(media.url))
        player.prepare()
        player.playWhenReady = true
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface
        ) {
            Column(Modifier.padding(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
                ) {
                    Text("مشغل MediaFlow", style = MaterialTheme.typography.titleMedium)
                    OutlinedButton(onClick = onDismiss) { Text("إغلاق") }
                }
                Spacer(Modifier.height(8.dp))
                AndroidView(
                    modifier = Modifier.fillMaxWidth().height(230.dp),
                    factory = { viewContext ->
                        PlayerView(viewContext).apply {
                            this.player = player
                            useController = true
                        }
                    },
                    update = { it.player = player }
                )
                playbackError?.let { message ->
                    Spacer(Modifier.height(6.dp))
                    Text(message, color = MaterialTheme.colorScheme.error)
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    "${media.host} • ${media.type}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

private fun createBrowserWebView(
    context: android.content.Context,
    onPopupCreated: (WebView) -> Unit,
    onMediaRequest: (CapturedMediaRequest) -> Unit,
    onDownload: (String) -> Unit
): WebView {
    return WebView(context).apply {
        settings.javaScriptEnabled = true
        settings.domStorageEnabled = true
        settings.mediaPlaybackRequiresUserGesture = true
        settings.allowFileAccess = false
        settings.allowContentAccess = false
        settings.databaseEnabled = true
        settings.setSupportZoom(true)
        settings.builtInZoomControls = true
        settings.displayZoomControls = false
        settings.loadWithOverviewMode = true
        settings.useWideViewPort = true
        settings.loadsImagesAutomatically = true
        settings.cacheMode = WebSettings.LOAD_DEFAULT
        settings.javaScriptCanOpenWindowsAutomatically = true
        settings.setSupportMultipleWindows(true)

        webChromeClient = object : WebChromeClient() {
            override fun onCreateWindow(
                view: WebView?,
                isDialog: Boolean,
                isUserGesture: Boolean,
                resultMsg: android.os.Message?
            ): Boolean {
                val message = resultMsg ?: return false
                val popup = WebView(context)
                popup.settings.javaScriptEnabled = true
                popup.settings.domStorageEnabled = true
                popup.settings.mediaPlaybackRequiresUserGesture = true
                popup.settings.allowFileAccess = false
                popup.settings.allowContentAccess = false
                popup.settings.databaseEnabled = true
                popup.settings.javaScriptCanOpenWindowsAutomatically = true
                popup.settings.setSupportMultipleWindows(true)
                val popupUserAgent = popup.settings.userAgentString
                popup.webChromeClient = this
                installMediaObservation(popup, popupUserAgent, onMediaRequest)
                val transport = message.obj as? WebView.WebViewTransport ?: return false
                transport.webView = popup
                onPopupCreated(popup)
                message.sendToTarget()
                return true
            }
        }
        val browserUserAgent = settings.userAgentString
        installMediaObservation(this, browserUserAgent, onMediaRequest)
        setDownloadListener(DownloadListener { url, _, _, _, _ ->
            if (url.startsWith("http://", true) || url.startsWith("https://", true)) {
                onDownload(url)
            }
        })
    }
}

private const val BROWSER_FRAME_BRIDGE_NAME = "MediaFlowObserver"

private const val BROWSER_FRAME_OBSERVER = """
(() => {
  if (window.__mediaFlowFrameObserverInstalled || !window.MediaFlowObserver) return;
  window.__mediaFlowFrameObserverInstalled = true;
  const frameId = (window.crypto && crypto.randomUUID)
    ? crypto.randomUUID()
    : ("mf-" + Math.random().toString(36).slice(2) + Date.now().toString(36));
  let parentFrameId = null;
  const publish = () => {
    try {
      window.MediaFlowObserver.postMessage(JSON.stringify({
        frameId: frameId,
        parentFrameId: parentFrameId,
        documentUrl: String(location.href),
        documentReferrer: String(document.referrer || "")
      }));
    } catch (_) {}
  };
  window.addEventListener("message", event => {
    const data = event.data;
    if (!data || typeof data !== "object") return;
    if (data.__mediaFlowFrameHello === true && typeof data.frameId === "string") {
      try {
        event.source.postMessage({
          __mediaFlowFrameParent: true,
          childFrameId: data.frameId,
          parentFrameId: frameId
        }, "*");
      } catch (_) {}
    } else if (data.__mediaFlowFrameParent === true && data.childFrameId === frameId) {
      parentFrameId = String(data.parentFrameId || "") || null;
      publish();
    }
  });
  if (window !== window.top) {
    try { window.parent.postMessage({__mediaFlowFrameHello: true, frameId: frameId}, "*"); } catch (_) {}
  }
  publish();
  window.addEventListener("pageshow", publish);
  window.addEventListener("popstate", publish);
  window.addEventListener("hashchange", publish);
})();
"""

private fun installMediaObservation(
    webView: WebView,
    userAgentFallback: String,
    onMediaRequest: (CapturedMediaRequest) -> Unit
) {
    val frameContexts = BrowserFrameContextRegistry()
    if (WebViewFeature.isFeatureSupported(WebViewFeature.WEB_MESSAGE_LISTENER) &&
        WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)
    ) {
        runCatching {
            WebViewCompat.addWebMessageListener(
                webView,
                BROWSER_FRAME_BRIDGE_NAME,
                setOf("*")
            ) { _, message, sourceOrigin, isMainFrame, _ ->
                runCatching {
                    val payload = JSONObject(message.data)
                    val documentUrl = payload.optString("documentUrl")
                    val frameId = payload.optString("frameId")
                    if (documentUrl.startsWith("https://") || documentUrl.startsWith("http://")) {
                        frameContexts.record(
                            BrowserFrameContext(
                                frameId = frameId,
                                parentFrameId = payload.optString("parentFrameId").takeIf { it.isNotBlank() },
                                documentUrl = documentUrl,
                                documentOrigin = sourceOrigin.toString(),
                                isMainFrame = isMainFrame
                            )
                        )
                    }
                }
            }
            WebViewCompat.addDocumentStartJavaScript(webView, BROWSER_FRAME_OBSERVER, setOf("*"))
        }
    }

    webView.webViewClient = object : WebViewClient() {
        override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
            val uri = request?.url ?: return true
            val scheme = uri.scheme?.lowercase()
            return scheme != "http" && scheme != "https"
        }

        override fun shouldInterceptRequest(
            view: WebView?,
            request: WebResourceRequest?
        ): WebResourceResponse? {
            inspectMediaRequest(request, userAgentFallback, frameContexts, onMediaRequest)
            return null
        }
    }
}

private fun inspectMediaRequest(
    request: WebResourceRequest?,
    userAgentFallback: String,
    frameContexts: BrowserFrameContextRegistry,
    onMediaRequest: (CapturedMediaRequest) -> Unit
) {
    request ?: return
    val url = request.url.toString()
    val headers = request.requestHeaders
    val type = BrowserMediaRequestClassifier.mediaType(url, headers) ?: return
    fun header(name: String): String? =
        headers.entries.firstOrNull { it.key.equals(name, ignoreCase = true) }?.value

    val frame = frameContexts.resolve(header("Referer"), header("Origin"), request.isForMainFrame)
    val referer = header("Referer")?.takeIf { it.isNotBlank() } ?: frame?.documentUrl.orEmpty()
    val origin = header("Origin")?.takeIf { it.isNotBlank() } ?: frame?.documentOrigin.orEmpty()
    val cookies = header("Cookie")?.takeIf { it.isNotBlank() }
        ?: runCatching { CookieManager.getInstance().getCookie(url) }.getOrNull().orEmpty()
    val host = runCatching { URI(url).host }.getOrNull() ?: request.url.host.orEmpty()
    onMediaRequest(
        CapturedMediaRequest(
            host = host,
            url = url,
            type = type,
            referer = referer,
            userAgent = header("User-Agent")?.takeIf { it.isNotBlank() } ?: userAgentFallback,
            cookies = cookies,
            origin = origin,
            frameId = frame?.frameId,
            frameIsMainFrame = frame?.isMainFrame,
            parentFrameId = frame?.parentFrameId,
            frameUrl = frame?.documentUrl,
            frameOrigin = frame?.documentOrigin,
            customHeaders = BrowserRequestHeaderPolicy.safeCustomHeaders(headers)
        )
    )
}
