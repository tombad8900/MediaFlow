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
import androidx.compose.foundation.text.selection.SelectionContainer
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextDirection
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

internal data class CapturedMediaRequest(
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
    val playlistParentUrl: String? = null,
)

@Composable
fun WebsiteBrowserScreen(
    onBack: () -> Unit,
    onDiagnostic: (event: String, details: String) -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    var address by rememberSaveable { mutableStateOf("") }
    var currentUrl by rememberSaveable { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var browserView by remember { mutableStateOf<WebView?>(null) }
    var popupView by remember { mutableStateOf<WebView?>(null) }
    val capturedMedia = remember { mutableStateListOf<CapturedMediaRequest>() }
    val capturedGroups = BrowserCapturedMediaPolicy.groups(capturedMedia)
    var capturedPanelExpanded by rememberSaveable { mutableStateOf(true) }
    var expandedCapturedMediaId by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedCapturedMedia by remember { mutableStateOf<CapturedMediaRequest?>(null) }
    val mainHandler = remember { Handler(Looper.getMainLooper()) }

    val onMediaRequest: (CapturedMediaRequest) -> Unit = { item ->
        if (BrowserCapturedMediaPolicy.isListable(item.type)) mainHandler.post {
            val normalizedUrl = BrowserCapturedMediaPolicy.normalizedUrl(item.url)
            val parentPlaylist = if (item.type == "m3u8") {
                BrowserCapturedMediaPolicy.playlistParentUrl(item.frameId, item.referer, capturedMedia)
            } else null
            val updated = item.copy(playlistParentUrl = parentPlaylist)
            val identity = BrowserCapturedMediaPolicy.identity(item.frameId, item.frameUrl ?: item.referer, item.url)
            val existingIndex = capturedMedia.indexOfFirst { existing ->
                BrowserCapturedMediaPolicy.identity(existing.frameId, existing.frameUrl ?: existing.referer, existing.url) == identity
            }
            if (existingIndex >= 0) {
                val previous = capturedMedia[existingIndex]
                capturedMedia[existingIndex] = updated.copy(
                    playlistParentUrl = updated.playlistParentUrl ?: previous.playlistParentUrl
                )
            } else capturedMedia.add(updated)
            if (normalizedUrl != null && item.type == "m3u8") {
                capturedMedia.indices.forEach { index ->
                    val child = capturedMedia[index]
                    if (child.frameId == item.frameId && child.type == "m3u8" &&
                        BrowserCapturedMediaPolicy.normalizedUrl(child.referer) == normalizedUrl
                    ) capturedMedia[index] = child.copy(playlistParentUrl = item.url)
                }
            }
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
                                    "${capturedGroups.size} عنصر",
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
                                    .heightIn(max = 360.dp)
                                    .verticalScroll(rememberScrollState()),
                                verticalArrangement = Arrangement.spacedBy(7.dp)
                            ) {
                                capturedGroups.forEach { group ->
                                    val item = group.master
                                    val itemIdentity = BrowserCapturedMediaPolicy.identity(item.frameId, item.frameUrl ?: item.referer, item.url)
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
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
                                            ) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text("${item.host} • ${item.type}", style = MaterialTheme.typography.labelLarge)
                                                    Text(item.url, style = MaterialTheme.typography.bodySmall.copy(textDirection = TextDirection.Ltr), color = MaterialTheme.colorScheme.onSurfaceVariant)
                                                }
                                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                                    Button(onClick = { selectedCapturedMedia = item }, shape = RoundedCornerShape(10.dp)) { Text("شغّل") }
                                                    OutlinedButton(onClick = {
                                                        clipboard.setText(AnnotatedString(CapturedMediaExportFormatter.format(item)))
                                                    }, shape = RoundedCornerShape(10.dp)) { Text("نسخ") }
                                                }
                                            }
                                            if (group.variants.isNotEmpty()) {
                                                Column(Modifier.fillMaxWidth().padding(top = 6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                                    Text("خيارات الجودة", style = MaterialTheme.typography.labelMedium)
                                                    group.variants.forEach { variant ->
                                                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                                                            TextButton(onClick = { selectedCapturedMedia = variant }) { Text(BrowserCapturedMediaPolicy.playlistLabel(variant.url)) }
                                                            OutlinedButton(onClick = { clipboard.setText(AnnotatedString(CapturedMediaExportFormatter.format(variant))) }) { Text("نسخ") }
                                                        }
                                                    }
                                                }
                                            }
                                            TextButton(onClick = { expandedCapturedMediaId = if (expandedCapturedMediaId == itemIdentity) null else itemIdentity }) {
                                                Text(if (expandedCapturedMediaId == itemIdentity) "إخفاء تفاصيل الطلب" else "تفاصيل الطلب")
                                            }
                                            if (expandedCapturedMediaId == itemIdentity) {
                                                SelectionContainer {
                                                    Column(Modifier.fillMaxWidth()) {
                                                        listOf(
                                                            "URL: ${item.url}",
                                                            "Referer: ${item.referer.ifBlank { "—" }}",
                                                            "Origin: ${item.origin.ifBlank { "—" }}",
                                                            "User-Agent: ${item.userAgent.ifBlank { "—" }}",
                                                            "Cookie: ${item.cookies.ifBlank { "—" }}",
                                                            "Frame ID: ${item.frameId ?: "—"}",
                                                            "Parent frame ID: ${item.parentFrameId ?: "—"}",
                                                            "Frame URL: ${item.frameUrl ?: "—"}",
                                                            "Frame origin: ${item.frameOrigin ?: "—"}",
                                                            "Main frame: ${item.frameIsMainFrame?.toString() ?: "—"}",
                                                            "HLS master: ${item.playlistParentUrl ?: "—"}"
                                                        ).forEach { line ->
                                                            Text(line, modifier = Modifier.fillMaxWidth(), style = MaterialTheme.typography.bodySmall.copy(textDirection = TextDirection.Ltr))
                                                        }
                                                        item.customHeaders.toSortedMap(String.CASE_INSENSITIVE_ORDER).forEach { (name, value) ->
                                                            Text("$name: $value", modifier = Modifier.fillMaxWidth(), style = MaterialTheme.typography.bodySmall.copy(textDirection = TextDirection.Ltr))
                                                        }
                                                    }
                                                }
                                                Text("انسخ بيانات الطلب مع أمر ffplay. يختلف دعم الرؤوس بين المشغلات الخارجية.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
            media.origin.takeIf { it.isNotBlank() }?.let { put("Origin", it) }
            media.cookies.takeIf { it.isNotBlank() }?.let { put("Cookie", it) }
            media.customHeaders.forEach { (name, value) -> put(name, value) }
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
