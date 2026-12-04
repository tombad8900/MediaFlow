package com.tombad8900.mediaflow.ui.player

import android.graphics.Bitmap
import android.os.Handler
import android.os.Looper
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.tombad8900.mediaflow.data.entity.MediaTitleEntity
import com.tombad8900.mediaflow.scanner.PlayerCandidate
import org.json.JSONArray
import org.json.JSONTokener

@Composable
fun PlayerProbeDialog(
    title: MediaTitleEntity,
    onFinished: (List<PlayerCandidate>) -> Unit,
    onClose: () -> Unit
) {
    var status by remember(title.id) { mutableStateOf("يفحص صفحة العمل ويبحث عن المشغلات...") }
    val latestOnFinished by rememberUpdatedState(onFinished)
    var webView: WebView? by remember(title.id) { mutableStateOf(null) }

    AlertDialog(
            onDismissRequest = onClose,
            title = { Text("استخراج مشغلات: ${title.title}") },
            text = {
                Column {
                    Text(status, modifier = Modifier.padding(bottom = 8.dp))
                    AndroidView(
                        modifier = Modifier.fillMaxWidth().height(360.dp),
                        factory = { context ->
                            WebView(context).also { view ->
                                webView = view
                                view.settings.javaScriptEnabled = true
                                view.settings.domStorageEnabled = true
                                view.settings.mediaPlaybackRequiresUserGesture = true
                                view.settings.allowFileAccess = false
                                view.settings.allowContentAccess = false
                                val collected = linkedMapOf<String, PlayerCandidate>()
                                var titlePage = true
                                var probePending = false
                                var completed = false
                                val handler = Handler(Looper.getMainLooper())

                                fun complete() {
                                    if (completed) return
                                    completed = true
                                    latestOnFinished(collected.values.toList())
                                }

                                view.webViewClient = object : WebViewClient() {
                                    override fun shouldOverrideUrlLoading(
                                        view: WebView?,
                                        request: WebResourceRequest?
                                    ): Boolean {
                                        val scheme = request?.url?.scheme?.lowercase()
                                        return scheme != "http" && scheme != "https"
                                    }

                                    override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                                        status = if (titlePage) "تحميل صفحة العمل..." else "تحميل صفحة المشغل..."
                                    }

                                    override fun onReceivedError(
                                        view: WebView?,
                                        request: WebResourceRequest?,
                                        error: WebResourceError?
                                    ) {
                                        if (request?.isForMainFrame == true && !completed) {
                                            status = "تعذر تحميل صفحة العمل أو المشغل."
                                            complete()
                                        }
                                    }

                                    override fun onPageFinished(view: WebView?, url: String?) {
                                        val current = view ?: return
                                        if (completed || probePending) return
                                        probePending = true
                                        status = "انتظار اكتمال عناصر JavaScript..."
                                        handler.postDelayed({
                                            if (completed) return@postDelayed
                                            current.evaluateJavascript(EXTRACT_SCRIPT) { raw ->
                                                val found = parseCandidates(raw)
                                                found.forEach { collected["${it.kind}|${it.url}"] = it }
                                                val mediaFound = found.any { it.kind == "media" }
                                                val playerPage = found.firstOrNull { it.kind == "player_page" }
                                                if (titlePage && !mediaFound && playerPage != null &&
                                                    playerPage.url != title.pageUrl
                                                ) {
                                                    titlePage = false
                                                    probePending = false
                                                    status = "تم العثور على صفحة مشغل؛ يجري فحصها..."
                                                    current.loadUrl(playerPage.url)
                                                } else {
                                                    status = if (collected.isEmpty()) {
                                                        "لم تظهر روابط مشغلات قابلة للقراءة في الصفحة."
                                                    } else {
                                                        "اكتمل الفحص: عُثر على ${collected.size} مرجعًا."
                                                    }
                                                    complete()
                                                }
                                            }
                                        }, 5000L)
                                    }
                                }
                                view.loadUrl(title.pageUrl ?: "")
                                handler.postDelayed({
                                    if (!completed) {
                                        status = "انتهت مهلة انتظار صفحة المشغل."
                                        complete()
                                    }
                                }, 45000L)
                            }
                        },
                        update = {}
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = onClose) { Text("إغلاق") }
            }
    )

    DisposableEffect(title.id) {
        onDispose {
            webView?.stopLoading()
            webView?.destroy()
            webView = null
        }
    }
}

private fun parseCandidates(raw: String?): List<PlayerCandidate> {
    if (raw.isNullOrBlank() || raw == "null") return emptyList()
    return runCatching {
        val decoded = JSONTokener(raw).nextValue() as? String ?: return@runCatching emptyList()
        val array = JSONArray(decoded)
        buildList {
            for (index in 0 until array.length()) {
                val item = array.optJSONObject(index) ?: continue
                val url = item.optString("url").takeIf { it.startsWith("https://") || it.startsWith("http://") }
                    ?: continue
                val kind = item.optString("kind").takeIf { it == "media" || it == "player_page" }
                    ?: continue
                add(PlayerCandidate(url, kind))
            }
        }.distinctBy { "${it.kind}|${it.url}" }.take(20)
    }.getOrDefault(emptyList())
}

private const val EXTRACT_SCRIPT = """
(function() {
  const found = [];
  const add = (value, kind) => {
    try {
      const url = new URL(value, location.href);
      if (url.protocol === 'http:' || url.protocol === 'https:') {
        found.push({url: url.href, kind: kind});
      }
    } catch (_) {}
  };
  document.querySelectorAll('iframe[src], iframe[data-src], video[src], video source[src], source[src], embed[src], object[data]').forEach((element) => {
    const value = element.getAttribute('src') || element.getAttribute('data-src') || element.getAttribute('data') || '';
    const tag = element.tagName.toLowerCase();
    add(value, tag === 'video' || tag === 'source' ? 'media' : 'player_page');
  });
  document.querySelectorAll('video').forEach((video) => add(video.currentSrc || video.src, 'media'));
  document.querySelectorAll('a[href]').forEach((anchor) => {
    try {
      const url = new URL(anchor.href, location.href);
      if (/(player|embed|watch|play|stream)/i.test(url.pathname)) add(url.href, 'player_page');
    } catch (_) {}
  });
  performance.getEntriesByType('resource').forEach((entry) => {
    if (/\.(m3u8|mp4|m4v|mpd|webm)(?:$|[?#])/i.test(entry.name) || /(manifest|playlist|stream)/i.test(entry.name)) add(entry.name, 'media');
  });
  return JSON.stringify(found);
})()
"""
