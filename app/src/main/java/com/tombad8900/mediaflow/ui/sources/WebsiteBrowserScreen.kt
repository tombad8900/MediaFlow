package com.tombad8900.mediaflow.ui.sources

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.ui.platform.LocalConfiguration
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
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.width
import androidx.compose.ui.text.style.TextOverflow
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.HttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.PlayerView
import androidx.compose.ui.window.Dialog
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import org.json.JSONObject
import java.net.URI
import kotlinx.coroutines.launch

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
    val qualityLabel: String? = null,
    val playlistRole: HlsPlaylistRole? = null,
    val topPageUrl: String? = null,
)

@Composable
internal fun WebsiteBrowserScreen(
    onBack: () -> Unit,
    onDiagnostic: (event: String, details: String) -> Unit,
    onSaveCapturedMedia: suspend (CapturedMediaRequest) -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    var address by rememberSaveable { mutableStateOf("") }
    var currentUrl by rememberSaveable { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var browserView by remember { mutableStateOf<WebView?>(null) }
    var canGoBack by remember { mutableStateOf(false) }
    var canGoForward by remember { mutableStateOf(false) }
    val capturedMedia = remember { mutableStateListOf<CapturedMediaRequest>() }
    val saveScope = rememberCoroutineScope()
    var savedCaptureIds by remember { mutableStateOf(emptySet<String>()) }
    var captureSaveError by remember { mutableStateOf<String?>(null) }
    val segmentCounter = remember { CapturedMediaSegmentCounter() }
    var hiddenSegmentCount by remember { mutableStateOf(0) }
    val capturedGroups = BrowserCapturedMediaPolicy.groups(capturedMedia)
    val captureCounts = BrowserCapturedMediaPolicy.counts(capturedGroups, hiddenSegmentCount)
    var capturedPanelExpanded by rememberSaveable { mutableStateOf(false) }
    var expandedPlaylistBranches by remember { mutableStateOf(emptySet<String>()) }
    var captureSite by remember { mutableStateOf<String?>(null) }
    var selectedCapturedMedia by remember { mutableStateOf<CapturedMediaRequest?>(null) }
    val mainHandler = remember { Handler(Looper.getMainLooper()) }
    val screenHeight = LocalConfiguration.current.screenHeightDp.dp

    fun refreshHistory(view: WebView?) {
        canGoBack = view?.canGoBack() == true
        canGoForward = view?.canGoForward() == true
    }

    val onMediaRequest: (CapturedMediaRequest) -> Unit = { item ->
        mainHandler.post {
            val capturedItem = if (item.type == "m3u8") item.copy(
                playlistParentUrl = item.playlistParentUrl ?: BrowserCapturedMediaPolicy.playlistParentUrl(
                    item.frameId, item.referer, capturedMedia
                )
            ) else item
            if (capturedItem.type == "m3u8" || capturedItem.type == "mpd") segmentCounter.registerManifest(capturedItem)
            if (segmentCounter.record(capturedItem)) {
                hiddenSegmentCount = segmentCounter.totalCount()
                return@post
            }
            val identity = BrowserCapturedMediaPolicy.identity(capturedItem.frameId, capturedItem.frameUrl ?: capturedItem.referer, capturedItem.url)
            val index = capturedMedia.indexOfFirst { existing ->
                BrowserCapturedMediaPolicy.identity(existing.frameId, existing.frameUrl ?: existing.referer, existing.url) == identity
            }
            if (index >= 0) capturedMedia[index] = capturedItem.copy(
                playlistParentUrl = capturedItem.playlistParentUrl ?: capturedMedia[index].playlistParentUrl
            ) else capturedMedia.add(capturedItem)
            if (capturedItem.type == "m3u8" && index < 0) {
                Thread {
                    // Fetch each captured playlist once with its original playback headers.
                    val manifestText = BrowserHlsManifestLoader.fetch(capturedItem)
                    val manifest = manifestText?.let { BrowserHlsManifestParser.parseManifest(capturedItem.url, it) }
                    if (manifest != null) mainHandler.post {
                        val itemId = BrowserCapturedMediaPolicy.identity(capturedItem.frameId, capturedItem.frameUrl ?: capturedItem.referer, capturedItem.url)
                        val currentIndex = capturedMedia.indexOfFirst { current ->
                            BrowserCapturedMediaPolicy.identity(current.frameId, current.frameUrl ?: current.referer, current.url) == itemId
                        }
                        if (currentIndex >= 0) {
                            val current = capturedMedia[currentIndex]
                            capturedMedia[currentIndex] = current.copy(
                                playlistRole = when {
                                    current.playlistParentUrl != null -> HlsPlaylistRole.CHILD
                                    manifest.isMaster -> HlsPlaylistRole.MASTER
                                    else -> HlsPlaylistRole.MEDIA
                                }
                            )
                        }
                        val referencedPlaylists = manifest.children.mapNotNull { child -> runCatching {
                            val uri = URI(child.url)
                            capturedItem.copy(host = uri.host ?: capturedItem.host, url = child.url,
                                playlistParentUrl = capturedItem.url, qualityLabel = child.label,
                                playlistRole = HlsPlaylistRole.CHILD)
                        }.getOrNull() }
                        referencedPlaylists.forEach { child ->
                            val childId = BrowserCapturedMediaPolicy.identity(child.frameId, child.frameUrl ?: child.referer, child.url)
                            val found = capturedMedia.indexOfFirst { existing ->
                                BrowserCapturedMediaPolicy.identity(existing.frameId, existing.frameUrl ?: existing.referer, existing.url) == childId
                            }
                            if (found >= 0) {
                                val existing = capturedMedia[found]
                                capturedMedia[found] = existing.copy(playlistParentUrl = child.playlistParentUrl,
                                    qualityLabel = existing.qualityLabel ?: child.qualityLabel,
                                    playlistRole = HlsPlaylistRole.CHILD)
                            } else capturedMedia.add(child)
                            segmentCounter.registerManifest(child)
                        }
                    }
                }.start()
            }
        }
    }

    val saveCapturedMedia: (CapturedMediaRequest) -> Unit = { item ->
        val identity = BrowserCapturedMediaPolicy.identity(item.frameId, item.frameUrl ?: item.referer, item.url)
        val sourcePageUrl = (item.topPageUrl ?: item.frameUrl ?: item.referer).takeIf { it.isNotBlank() }
        if (sourcePageUrl == null) {
            captureSaveError = "تعذر حفظ الالتقاط لعدم توفر رابط الصفحة الأصلية."
        } else if (identity !in savedCaptureIds) {
            saveScope.launch {
                try {
                    onSaveCapturedMedia(item)
                    savedCaptureIds = savedCaptureIds + identity
                    captureSaveError = null
                } catch (_: Exception) {
                    captureSaveError = "تعذر حفظ الالتقاط في المكتبة."
                }
            }
        }
    }

    BackHandler {
        val view = browserView
        if (view?.canGoBack() == true) {
            view.goBack()
            refreshHistory(view)
        } else onBack()
    }

    DisposableEffect(Unit) {
        onDispose { runCatching { browserView?.stopLoading(); browserView?.destroy() } }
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
                            capturedMedia.clear()
                            segmentCounter.clear()
                            hiddenSegmentCount = 0
                            selectedCapturedMedia = null
                            captureSite = BrowserNavigationPolicy.registrableDomain(normalized)
                            currentUrl = normalized
                            browserView?.let { view ->
                                view.tag = normalized
                                view.loadUrl(normalized)
                                refreshHistory(view)
                            }
                            error = null
                        }
                    }
                ) { Text("فتح") }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedButton(onClick = { browserView?.let { it.goBack(); refreshHistory(it) } }, enabled = canGoBack) { Text("رجوع") }
                OutlinedButton(onClick = { browserView?.let { it.goForward(); refreshHistory(it) } }, enabled = canGoForward) { Text("تقدم") }
                OutlinedButton(onClick = { browserView?.reload() }, enabled = browserView != null) { Text("تحديث") }
            }
            error?.let {
                Spacer(Modifier.height(6.dp))
                Text(it, color = MaterialTheme.colorScheme.error)
            }

            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                val page = currentUrl
                if (page == null) {
                    Surface(modifier = Modifier.fillMaxSize(), shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surfaceVariant) {
                        Column(Modifier.padding(20.dp)) { Text("أدخل عنوان موقع لفتحه داخل MediaFlow.") }
                    }
                } else {
                    AndroidView(
                        modifier = Modifier.fillMaxSize(),
                        factory = { viewContext ->
                            createBrowserWebView(
                                context = viewContext,
                                onMediaRequest = onMediaRequest,
                                onHistoryChanged = { view -> refreshHistory(view) },
                                onMainFrameUrlChanged = { navigatedUrl ->
                                    val nextSite = BrowserNavigationPolicy.registrableDomain(navigatedUrl)
                                    if (BrowserNavigationPolicy.shouldClearCapturedMedia(captureSite, nextSite)) {
                                        capturedMedia.clear()
                                        selectedCapturedMedia = null
                                    }
                                    captureSite = nextSite
                                },
                                onDownload = { url ->
                                    val host = runCatching { URI(url).host }.getOrNull() ?: "unknown"
                                    onDiagnostic("بدء تنزيل من المتصفح", "host=$host; action=android_view")
                                    runCatching { viewContext.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
                                        .onFailure { onDiagnostic("تعذر فتح رابط التنزيل", "host=$host; reason=${it.javaClass.simpleName}") }
                                }
                            ).also {
                                browserView = it
                                it.tag = page
                                it.loadUrl(page)
                                refreshHistory(it)
                            }
                        },
                        update = { view ->
                            if (view.tag != page) {
                                view.tag = page
                                view.loadUrl(page)
                                refreshHistory(view)
                            }
                        }
                    )
                }
                if (capturedMedia.isNotEmpty()) {
                    Card(
                        modifier = Modifier.align(Alignment.TopCenter).fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp)
                            .heightIn(max = screenHeight * 0.4f),
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                    ) {
                        Column(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 5.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text("${captureCounts.mediaCount} وسائط • ${captureCounts.qualityCount} جودة • ${captureCounts.segmentCount} مقاطع",
                                    style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f),
                                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                                TextButton(onClick = { capturedPanelExpanded = !capturedPanelExpanded }) {
                                    Text(if (capturedPanelExpanded) "إخفاء" else "عرض")
                                }
                            }
                            captureSaveError?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                            if (capturedPanelExpanded) {
                                Column(Modifier.fillMaxWidth().heightIn(max = screenHeight * 0.34f).verticalScroll(rememberScrollState()),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    capturedGroups.forEach { group ->
                                        CapturedMediaRow(
                                            media = group.master,
                                            onPlay = { selectedCapturedMedia = group.master },
                                            onCopy = { clipboard.setText(AnnotatedString(CapturedMediaExportFormatter.format(group.master))) },
                                            onSave = { saveCapturedMedia(group.master) },
                                            isSaved = BrowserCapturedMediaPolicy.identity(group.master.frameId, group.master.frameUrl ?: group.master.referer, group.master.url) in savedCaptureIds
                                        )
                                        if (group.variants.isNotEmpty()) {
                                            val branchesExpanded = group.master.url in expandedPlaylistBranches
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    "${group.variants.size} فروع",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    modifier = Modifier.weight(1f)
                                                )
                                                TextButton(onClick = {
                                                    expandedPlaylistBranches = if (branchesExpanded) {
                                                        expandedPlaylistBranches - group.master.url
                                                    } else {
                                                        expandedPlaylistBranches + group.master.url
                                                    }
                                                }) {
                                                    Text(if (branchesExpanded) "إخفاء الفروع" else "إظهار الفروع")
                                                }
                                            }
                                            if (branchesExpanded) {
                                                Column(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                                ) {
                                                    group.variants.forEach { variant ->
                                                        CapturedMediaRow(
                                                            media = variant.copy(
                                                                host = variant.qualityLabel ?: BrowserCapturedMediaPolicy.playlistLabel(variant.url)
                                                            ),
                                                            onPlay = { selectedCapturedMedia = variant },
                                                            onCopy = { clipboard.setText(AnnotatedString(CapturedMediaExportFormatter.format(variant))) },
                                                            onSave = { saveCapturedMedia(variant) },
                                                            isSaved = BrowserCapturedMediaPolicy.identity(variant.frameId, variant.frameUrl ?: variant.referer, variant.url) in savedCaptureIds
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
                }
            }
        }
    }

    selectedCapturedMedia?.let { media ->
        CapturedMediaPlaybackDialog(
            media = media,
            onDiagnostic = onDiagnostic,
            onDismiss = { selectedCapturedMedia = null }
        )
    }
}

@Composable
private fun CapturedMediaRow(
    media: CapturedMediaRequest,
    onPlay: () -> Unit,
    onCopy: () -> Unit,
    onSave: () -> Unit,
    isSaved: Boolean
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text("${media.host} • ${media.type}", style = MaterialTheme.typography.labelLarge,
            modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
        Button(onClick = onPlay, modifier = Modifier.width(72.dp), shape = RoundedCornerShape(10.dp)) { Text("شغّل") }
        OutlinedButton(onClick = onCopy, modifier = Modifier.width(64.dp), shape = RoundedCornerShape(10.dp)) { Text("نسخ") }
        OutlinedButton(onClick = onSave, enabled = !isSaved, modifier = Modifier.width(64.dp), shape = RoundedCornerShape(10.dp)) { Text(if (isSaved) "حُفظ" else "حفظ") }
    }
}

@Composable
private fun CapturedQualityOption(label: String, onPlay: () -> Unit, onCopy: () -> Unit) {
    Row(modifier = Modifier.width(244.dp), horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.labelMedium)
        Button(onClick = onPlay, modifier = Modifier.width(66.dp), shape = RoundedCornerShape(10.dp)) { Text("شغّل") }
        OutlinedButton(onClick = onCopy, modifier = Modifier.width(76.dp), shape = RoundedCornerShape(10.dp)) { Text("نسخ", maxLines = 1, softWrap = false) }
    }
}

@Composable
private fun CapturedMediaPlaybackDialog(
    media: CapturedMediaRequest,
    onDiagnostic: (event: String, details: String) -> Unit,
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
    val latestHttpDataSource = remember(media.url, requestHeaders) {
        java.util.concurrent.atomic.AtomicReference<androidx.media3.datasource.DefaultHttpDataSource?>(null)
    }
    val player = remember(media.url, requestHeaders) {
        val httpFactory = DataSource.Factory {
            DefaultHttpDataSource.Factory()
                .setDefaultRequestProperties(requestHeaders)
                .createDataSource()
                .also(latestHttpDataSource::set)
        }
        val dataSourceFactory = DefaultDataSource.Factory(context, httpFactory)
        ExoPlayer.Builder(context)
            .setMediaSourceFactory(DefaultMediaSourceFactory(dataSourceFactory))
            .build()
    }
    val loggedResponse = remember(media.url) { java.util.concurrent.atomic.AtomicInteger(0) }
    fun logHttpStatus(status: Int) {
        if (status > 0 && loggedResponse.compareAndSet(0, status)) {
            onDiagnostic("استجابة HTTP لتشغيل الوسيط", "host=${media.host}; status=$status")
        }
    }
    fun responseCodeFromDataSource(): Int? = runCatching {
        val source = latestHttpDataSource.get() ?: return@runCatching null
        source.javaClass.methods.firstOrNull {
            it.name == "getResponseCode" && it.parameterCount == 0
        }?.invoke(source) as? Int
    }.getOrNull()

    androidx.compose.runtime.DisposableEffect(player, latestHttpDataSource) {
        val listener = object : Player.Listener {
            override fun onPlayerError(error: PlaybackException) {
                playbackError = "تعذر تشغيل الوسيط."
                val response = generateSequence<Throwable>(error) { it.cause }
                    .filterIsInstance<HttpDataSource.InvalidResponseCodeException>()
                    .firstOrNull()
                response?.responseCode?.let(::logHttpStatus)
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_READY) {
                    responseCodeFromDataSource()?.let(::logHttpStatus)
                }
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

internal fun createBrowserWebView(
    context: android.content.Context,
    onMediaRequest: (CapturedMediaRequest) -> Unit,
    onDownload: (String) -> Unit,
    onHistoryChanged: (WebView) -> Unit,
    onMainFrameUrlChanged: (String) -> Unit,
    allowAutoplay: Boolean = false,
    onPageFinished: (WebView) -> Unit = {}
): WebView {
    return WebView(context).apply {
        settings.javaScriptEnabled = true
        settings.domStorageEnabled = true
        settings.mediaPlaybackRequiresUserGesture = !allowAutoplay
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
        settings.javaScriptCanOpenWindowsAutomatically = false
        settings.setSupportMultipleWindows(true)
        webChromeClient = object : WebChromeClient() {
            override fun onCreateWindow(view: WebView?, isDialog: Boolean, isUserGesture: Boolean, resultMsg: android.os.Message?): Boolean = false
        }
        val browserUserAgent = settings.userAgentString
        installMediaObservation(this, browserUserAgent, onMediaRequest, onHistoryChanged, onMainFrameUrlChanged, onPageFinished)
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
  const send = payload => {
    try {
      window.MediaFlowObserver.postMessage(JSON.stringify(Object.assign({
        frameId: frameId, parentFrameId: parentFrameId,
        documentUrl: String(location.href),
        documentReferrer: String(document.referrer || "")
      }, payload)));
    } catch (_) {}
  };
  const publish = () => send({event: "frame"});
  const seenMedia = new Set();
  const scanMedia = () => {
    try {
      document.querySelectorAll("video,audio,source,iframe").forEach(element => {
        const tag = String(element.tagName || "").toLowerCase();
        const parentTag = String(element.parentElement && element.parentElement.tagName || "").toLowerCase();
        if (tag === "source" && parentTag !== "video" && parentTag !== "audio") return;
        const kind = tag === "source" ? parentTag : tag;
        const values = tag === "video" || tag === "audio"
          ? [element.currentSrc, element.getAttribute("src"), element.src]
          : [element.getAttribute("src"), element.src];
        values.forEach(value => {
          if (!value) return;
          let url;
          try { url = new URL(String(value), document.baseURI).href; } catch (_) { return; }
          const key = kind + "|" + url;
          if (seenMedia.has(key)) return;
          seenMedia.add(key);
          send({event: "media", mediaUrl: url, elementType: kind});
        });
      });
    } catch (_) {}
  };
  let scanQueued = false;
  const scheduleScan = () => {
    if (scanQueued) return;
    scanQueued = true;
    setTimeout(() => { scanQueued = false; scanMedia(); }, 150);
  };
  window.addEventListener("message", event => {
    const data = event.data;
    if (!data || typeof data !== "object") return;
    if (data.__mediaFlowFrameHello === true && typeof data.frameId === "string") {
      try {
        event.source.postMessage({
          __mediaFlowFrameParent: true, childFrameId: data.frameId, parentFrameId: frameId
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
  window.addEventListener("pageshow", () => { publish(); scheduleScan(); });
  window.addEventListener("popstate", () => { publish(); scheduleScan(); });
  window.addEventListener("hashchange", () => { publish(); scheduleScan(); });
  document.addEventListener("loadedmetadata", scheduleScan, true);
  document.addEventListener("load", scheduleScan, true);
  try {
    new MutationObserver(scheduleScan).observe(document, {
      subtree: true, childList: true, attributes: true, attributeFilter: ["src"]
    });
  } catch (_) {}
  scheduleScan();
})();
"""

private fun installMediaObservation(
    webView: WebView,
    userAgentFallback: String,
    onMediaRequest: (CapturedMediaRequest) -> Unit,
    onHistoryChanged: (WebView) -> Unit,
    onMainFrameUrlChanged: (String) -> Unit,
    onPageFinished: (WebView) -> Unit = {}
) {
    val frameContexts = BrowserFrameContextRegistry()
    val pageUrlCache = BrowserPageUrlCache()
    if (WebViewFeature.isFeatureSupported(WebViewFeature.WEB_MESSAGE_LISTENER) &&
        WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)
    ) {
        runCatching {
            WebViewCompat.addWebMessageListener(
                webView, BROWSER_FRAME_BRIDGE_NAME, setOf("*")
            ) { _, message, sourceOrigin, isMainFrame, _ ->
                runCatching {
                    val payload = JSONObject(message.data)
                    val documentUrl = payload.optString("documentUrl")
                    val frameId = payload.optString("frameId")
                    if (documentUrl.startsWith("https://") || documentUrl.startsWith("http://")) {
                        val frameContext = BrowserFrameContext(
                            frameId = frameId,
                            parentFrameId = payload.optString("parentFrameId").takeIf { it.isNotBlank() },
                            documentUrl = documentUrl,
                            documentOrigin = sourceOrigin.toString(),
                            isMainFrame = isMainFrame
                        )
                        frameContexts.record(frameContext)
                        if (payload.optString("event") == "media") {
                            val mediaUrl = payload.optString("mediaUrl")
                            val topPageUrl = pageUrlCache.currentUrl ?: documentUrl.takeIf { isMainFrame }
                            val cookies = runCatching { CookieManager.getInstance().getCookie(mediaUrl) }.getOrNull().orEmpty()
                            BrowserDomMediaCandidatePolicy.createRequest(
                                url = mediaUrl,
                                elementType = payload.optString("elementType"),
                                frame = frameContexts.resolve(documentUrl, sourceOrigin.toString(), isMainFrame),
                                topPageUrl = topPageUrl,
                                userAgent = userAgentFallback,
                                cookies = cookies
                            )?.let(onMediaRequest)
                        }
                    }
                }
            }
            WebViewCompat.addDocumentStartJavaScript(webView, BROWSER_FRAME_OBSERVER, setOf("*"))
        }
    }

    webView.webViewClient = object : WebViewClient() {

        override fun onPageStarted(view: WebView?, url: String?, favicon: android.graphics.Bitmap?) {
            pageUrlCache.update(url)
            url?.let(onMainFrameUrlChanged)
        }

        override fun onPageFinished(view: WebView?, url: String?) {
            pageUrlCache.update(url)
            if (view != null) {
                onHistoryChanged(view)
                onPageFinished(view)
            }
        }

        override fun doUpdateVisitedHistory(view: WebView?, url: String?, isReload: Boolean) {
            pageUrlCache.update(url)
            if (view != null) onHistoryChanged(view)
        }

        override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
            val uri = request?.url ?: return true
            val scheme = uri.scheme?.lowercase()
            if (scheme != "http" && scheme != "https") return true
            if (request.isForMainFrame && BrowserNavigationPolicy.shouldBlockMainFrameNavigation(
                    view?.url.orEmpty(), uri.toString(), request.hasGesture()
                )) return true
            return false
        }

        override fun shouldInterceptRequest(
            view: WebView?,
            request: WebResourceRequest?
        ): WebResourceResponse? {
            inspectMediaRequest(request, userAgentFallback, frameContexts, pageUrlCache.currentUrl, onMediaRequest)
            return null
        }
    }
}

private fun inspectMediaRequest(
    request: WebResourceRequest?,
    userAgentFallback: String,
    frameContexts: BrowserFrameContextRegistry,
    fallbackPageUrl: String?,
    onMediaRequest: (CapturedMediaRequest) -> Unit
) {
    request ?: return
    val url = request.url.toString()
    val headers = request.requestHeaders
    val type = BrowserMediaRequestClassifier.mediaType(url, headers) ?: return
    fun header(name: String): String? =
        headers.entries.firstOrNull { it.key.equals(name, ignoreCase = true) }?.value

    val frame = frameContexts.resolve(header("Referer"), header("Origin"), request.isForMainFrame)
    val pageUrl = BrowserFrameContextRegistry.fallbackDocumentUrl(frame, fallbackPageUrl)
    val referer = header("Referer")?.takeIf { it.isNotBlank() } ?: pageUrl.orEmpty()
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
            frameUrl = pageUrl,
            frameOrigin = frame?.documentOrigin,
            customHeaders = BrowserRequestHeaderPolicy.safeCustomHeaders(headers),
            topPageUrl = fallbackPageUrl
        )
    )
}
