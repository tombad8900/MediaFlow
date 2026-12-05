package com.tombad8900.mediaflow.ui.player

import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.tombad8900.mediaflow.data.MediaFlowRepository
import com.tombad8900.mediaflow.data.entity.MediaPlayerEntity
import com.tombad8900.mediaflow.data.entity.MediaTitleEntity
import java.util.Locale
import java.util.concurrent.atomic.AtomicReference
import org.json.JSONObject
import org.mlm.adblock.RequestTypeMapper
import kotlin.concurrent.thread
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val Navy = Color(0xFF142536)
private val Teal = Color(0xFF087F83)
private val Muted = Color(0xFF687887)

@Composable
fun MediaPlayerScreen(
    title: MediaTitleEntity,
    repository: MediaFlowRepository,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val players by repository.players.observeForTitle(title.id).collectAsState(initial = emptyList())
    var selectedUrl by rememberSaveable(title.id) { mutableStateOf<String?>(null) }
    var selectedPlayerPage by rememberSaveable(title.id) { mutableStateOf<String?>(null) }
    var playbackError by remember(title.id) { mutableStateOf<String?>(null) }
    var filterSetupDone by remember(title.id) { mutableStateOf(false) }
    var filterEngineReady by remember(title.id) { mutableStateOf(false) }
    var filterRetry by remember(title.id) { mutableStateOf(0) }
    val playable = players.filter { it.extractionStatus == "direct_media" && !it.mediaUrl.isNullOrBlank() }
    val playerPages = players.filter { it.extractionStatus == "player_page" && it.playerPageUrl.isNotBlank() }
    val unplayable = players.filter { it.extractionStatus == "unplayable" }

    val exoPlayer = remember(title.id) { ExoPlayer.Builder(context).build() }
    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onPlayerError(error: PlaybackException) {
                playbackError = "${error.errorCodeName}: ${error.message ?: "فشل تشغيل المصدر"}"
            }
        }
        exoPlayer.addListener(listener)
        onDispose { exoPlayer.removeListener(listener) }
    }
    DisposableEffect(exoPlayer) {
        onDispose { exoPlayer.release() }
    }
    LaunchedEffect(selectedPlayerPage, filterRetry) {
        val page = selectedPlayerPage
        if (page == null) {
            filterSetupDone = false
            filterEngineReady = false
        } else {
            filterSetupDone = false
            filterEngineReady = withContext(Dispatchers.IO) {
                BraveFilterManager.ensureReady(context)
            }
            filterSetupDone = true
        }
    }

    LaunchedEffect(selectedUrl) {
        val url = selectedUrl
        if (!url.isNullOrBlank()) {
            playbackError = null
            selectedPlayerPage = null
            exoPlayer.setMediaItem(MediaItem.fromUri(url))
            exoPlayer.prepare()
            exoPlayer.playWhenReady = true
        } else {
            exoPlayer.stop()
            exoPlayer.clearMediaItems()
        }
    }

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("مشغلات العمل", style = MaterialTheme.typography.titleLarge, color = Navy)
            OutlinedButton(onClick = onBack) { Text("رجوع") }
        }
        Spacer(Modifier.height(6.dp))
        Text(title.title, style = MaterialTheme.typography.titleMedium, color = Teal)
        Text("معرّف العمل: ${title.id}", style = MaterialTheme.typography.bodySmall, color = Muted)
        Spacer(Modifier.height(14.dp))

        val pageUrl = selectedPlayerPage
        if (pageUrl != null) {
            Text("تشغيل صفحة المشغل", style = MaterialTheme.typography.titleMedium, color = Navy)
            Spacer(Modifier.height(8.dp))
            if (!filterSetupDone) {
                Text("تهيئة قوائم Brave لحجب الإعلانات والمتتبعات...", color = Muted)
            } else {
                if (!filterEngineReady) {
                    Text("تعذر تحميل قوائم Brave حاليًا؛ سيعمل الحجب الاحتياطي.", color = Muted)
                    OutlinedButton(onClick = { filterRetry++ }) { Text("إعادة محاولة تحميل القوائم") }
                } else {
                    Text("حماية Brave مفعّلة", color = Teal, style = MaterialTheme.typography.bodySmall)
                }
                AndroidView(
                    modifier = Modifier.fillMaxWidth().height(430.dp),
                    factory = { viewContext ->
                        createPlayerWebView(viewContext, pageUrl)
                    },
                    update = { view ->
                        if (view.tag != pageUrl) {
                            view.tag = pageUrl
                            view.loadUrl(pageUrl)
                        }
                    }
                )
            }
            Spacer(Modifier.height(8.dp))
            OutlinedButton(onClick = { selectedPlayerPage = null }) { Text("إغلاق المشغل") }
            Spacer(Modifier.height(14.dp))
        } else if (selectedUrl != null) {
            AndroidView(
                modifier = Modifier.fillMaxWidth().height(220.dp),
                factory = { viewContext ->
                    PlayerView(viewContext).apply {
                        player = exoPlayer
                        useController = true
                    }
                },
                update = { it.player = exoPlayer }
            )
            Spacer(Modifier.height(8.dp))
            playbackError?.let { error ->
                Text("فشل تشغيل المصدر الحالي: $error", color = MaterialTheme.colorScheme.error)
                val currentIndex = playable.indexOfFirst { it.mediaUrl == selectedUrl }
                val next = playable.drop((currentIndex + 1).coerceAtLeast(0)).firstOrNull()
                if (next != null) Button(onClick = { selectedUrl = next.mediaUrl }) { Text("تجربة مصدر بديل") }
            }
            OutlinedButton(onClick = { selectedUrl = null }) { Text("إيقاف التشغيل") }
            Spacer(Modifier.height(12.dp))
        }

        Text("صفحات المشغلات (${playerPages.size})", style = MaterialTheme.typography.titleMedium, color = Navy)
        Spacer(Modifier.height(8.dp))
        if (playerPages.isEmpty()) {
            Text("لم تُحفظ صفحات مشغلات لهذا العمل بعد.", color = Muted)
        } else {
            playerPages.forEachIndexed { index, item ->
                PlayerPageCard(
                    index = index,
                    item = item,
                    selected = selectedPlayerPage == item.playerPageUrl,
                    onOpen = {
                        selectedUrl = null
                        selectedPlayerPage = item.playerPageUrl
                    }
                )
            }
        }

        Spacer(Modifier.height(14.dp))
        Text("روابط الفيديو المباشرة المتحققة (${playable.size})", style = MaterialTheme.typography.titleMedium, color = Navy)
        Spacer(Modifier.height(8.dp))
        if (playable.isEmpty()) {
            Text(
                "لا يوجد رابط فيديو مباشر محفوظ. يمكنك تجربة صفحات المشغلات أعلاه.",
                color = Muted,
                style = MaterialTheme.typography.bodyMedium
            )
        } else {
            playable.forEachIndexed { index, item ->
                Card(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Column(Modifier.padding(12.dp)) {
                        Text("رابط مباشر ${index + 1} • ${item.format ?: "غير معروف"}", color = Navy)
                        Text(item.mediaUrl.orEmpty(), color = Muted, style = MaterialTheme.typography.bodySmall)
                        Spacer(Modifier.height(8.dp))
                        Button(onClick = {
                            playbackError = null
                            selectedPlayerPage = null
                            selectedUrl = item.mediaUrl
                        }) { Text("تشغيل عبر Media3") }
                    }
                }
            }
        }
        if (unplayable.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            Text("مصادر تعذّر التحقق منها (${unplayable.size})", style = MaterialTheme.typography.titleMedium, color = Navy)
            unplayable.forEach { item ->
                Text("${item.format ?: "وسيط غير معروف"} • ${item.failureReason ?: "تعذر التحقق"}", color = Muted, style = MaterialTheme.typography.bodySmall)
                Text(item.playerPageUrl, color = Muted, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
private fun PlayerPageCard(
    index: Int,
    item: MediaPlayerEntity,
    selected: Boolean,
    onOpen: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        shape = RoundedCornerShape(14.dp)
    ) {
        Column(Modifier.padding(12.dp)) {
            Text("خادم تشغيل ${index + 1}", color = Navy, style = MaterialTheme.typography.titleSmall)
            Text(
                runCatching { java.net.URI(item.playerPageUrl).host }.getOrNull() ?: item.playerPageUrl,
                color = Muted,
                style = MaterialTheme.typography.bodySmall
            )
            Spacer(Modifier.height(8.dp))
            Button(onClick = onOpen) {
                Text(if (selected) "المشغل مفتوح" else "فتح المشغل داخل التطبيق")
            }
        }
    }
}

private fun createPlayerWebView(context: android.content.Context, initialUrl: String): WebView {
    val initialHost = runCatching { java.net.URI(initialUrl).host.orEmpty().lowercase(Locale.ROOT) }.getOrDefault("")
    val pageUrl = AtomicReference(initialUrl)
    return WebView(context).apply {
        tag = initialUrl
        settings.javaScriptEnabled = true
        settings.domStorageEnabled = true
        settings.mediaPlaybackRequiresUserGesture = true
        settings.allowFileAccess = false
        settings.allowContentAccess = false
        settings.javaScriptCanOpenWindowsAutomatically = false
        settings.setSupportMultipleWindows(false)
        settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
        webChromeClient = WebChromeClient()
        webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                val uri = request?.url ?: return true
                val scheme = uri.scheme?.lowercase(Locale.ROOT)
                if (scheme != "http" && scheme != "https") return true
                if (request.isForMainFrame) {
                    val host = uri.host.orEmpty().lowercase(Locale.ROOT)
                    val allowed = host == initialHost || host.endsWith(".$initialHost") || initialHost.endsWith(".$host")
                    if (allowed) pageUrl.set(uri.toString())
                    return !allowed
                }
                return false
            }

            override fun onPageStarted(view: WebView?, url: String?, favicon: android.graphics.Bitmap?) {
                if (!url.isNullOrBlank()) {
                    pageUrl.set(url)
                    val target = view ?: return
                    thread(isDaemon = true, name = "MediaFlowCosmetics") {
                        val cosmetic = BraveFilterManager.cosmeticResources(url) ?: return@thread
                        val css = JSONObject.quote(cosmetic.css())
                        val js = JSONObject.quote(cosmetic.js)
                        target.post {
                            target.evaluateJavascript(
                                "(function(){try{var c=$css;if(c){var s=document.createElement('style');s.textContent=c;(document.head||document.documentElement).appendChild(s);}var j=$js;if(j){(0,eval)(j);}}catch(e){}})();",
                                null
                            )
                        }
                    }
                }
            }

            override fun shouldInterceptRequest(view: WebView?, request: WebResourceRequest?): WebResourceResponse? {
                val uri = request?.url ?: return null
                val url = uri.toString()
                val accept = request.requestHeaders["Accept"].orEmpty()
                val requestType = if (request.isForMainFrame) {
                    "document"
                } else {
                    RequestTypeMapper.from(uri, accept)
                }
                val decision = BraveFilterManager.check(url, pageUrl.get(), requestType)
                if (decision?.matched == true) {
                    BraveFilterManager.redirectResponse(decision)?.let { return it }
                    return WebResourceResponse(
                        "text/plain",
                        "utf-8",
                        204,
                        "No Content",
                        emptyMap(),
                        java.io.ByteArrayInputStream(ByteArray(0))
                    )
                }
                if (decision != null) return null

                val isMedia = requestType == "media" ||
                    listOf(".m3u8", ".mpd", ".mp4", ".m4v", ".webm", ".mp3", ".m4a", ".aac", ".ts")
                        .any { uri.path.orEmpty().lowercase(Locale.ROOT).endsWith(it) }
                if (isMedia) return null

                val host = uri.host?.lowercase(Locale.ROOT) ?: return null
                if (BLOCKED_AD_HOSTS.any { host == it || host.endsWith(".$it") }) {
                    return WebResourceResponse("text/plain", "utf-8", java.io.ByteArrayInputStream(ByteArray(0)))
                }
                return null
            }
        }
        loadUrl(initialUrl)
    }
}

private val BLOCKED_AD_HOSTS = listOf(
    "doubleclick.net", "googlesyndication.com", "google-analytics.com",
    "googletagmanager.com", "googletagservices.com", "adservice.google.com",
    "facebook.net", "ads-twitter.com", "adnxs.com", "adsrvr.org",
    "advertising.com", "popads.net", "popcash.net", "propellerads.com",
    "outbrain.com", "taboola.com", "criteo.com", "criteo.net",
    "scorecardresearch.com", "quantserve.com", "clarity.ms", "mc.yandex.ru"
)
