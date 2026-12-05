package com.tombad8900.mediaflow.ui.sources

import android.content.Intent
import android.net.Uri
import android.webkit.DownloadListener
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import java.net.URI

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
        Spacer(Modifier.height(8.dp))
        val page = currentUrl
        if (page == null) {
            Surface(
                modifier = Modifier.fillMaxSize(),
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant
            ) {
                Column(Modifier.padding(20.dp)) {
                    Text("أدخل عنوان موقع لفتحه داخل MediaFlow.")
                }
            }
        } else {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { viewContext ->
                    createBrowserWebView(
                        context = viewContext,
                        onPopupCreated = { popupView = it },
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
}

private fun createBrowserWebView(
    context: android.content.Context,
    onPopupCreated: (WebView) -> Unit,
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
                popup.webChromeClient = this
                popup.webViewClient = object : WebViewClient() {
                    override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                        val uri = request?.url ?: return true
                        return uri.scheme != "http" && uri.scheme != "https"
                    }
                }
                val transport = message.obj as? WebView.WebViewTransport ?: return false
                transport.webView = popup
                onPopupCreated(popup)
                message.sendToTarget()
                return true
            }
        }
        webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                val uri = request?.url ?: return true
                val scheme = uri.scheme?.lowercase()
                if (scheme == "http" || scheme == "https") return false
                return true
            }
        }
        setDownloadListener(DownloadListener { url, _, _, _, _ ->
            if (url.startsWith("http://", true) || url.startsWith("https://", true)) {
                onDownload(url)
            }
        })
    }
}
