package com.tombad8900.mediaflow

import android.content.Intent
import android.content.Context
import android.net.Uri
import android.webkit.WebView
import android.os.Handler
import android.os.Looper
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.TextButton
import androidx.compose.material3.Text
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.PlayerView
import org.json.JSONObject
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tombad8900.mediaflow.data.MediaFlowDatabase
import com.tombad8900.mediaflow.SavedMediaLoopbackRelay
import com.tombad8900.mediaflow.BuildConfig
import com.tombad8900.mediaflow.data.MediaFlowRepository
import com.tombad8900.mediaflow.data.entity.BrowserCaptureEntity
import com.tombad8900.mediaflow.data.entity.MediaTitleEntity
import com.tombad8900.mediaflow.ui.player.MediaPlayerScreen
import androidx.compose.runtime.collectAsState
import com.tombad8900.mediaflow.ui.sources.SourcesScreen
import com.tombad8900.mediaflow.ui.sources.CapturedMediaRequest
import com.tombad8900.mediaflow.ui.sources.createBrowserWebView
import com.tombad8900.mediaflow.ui.sources.BrowserCapturedMediaHeaderCodec
import androidx.compose.ui.draw.alpha
import androidx.media3.datasource.HttpDataSource
import kotlinx.coroutines.CompletableDeferred
import java.util.concurrent.atomic.AtomicReference
import com.tombad8900.mediaflow.ui.diagnostics.DiagnosticsScreen
import kotlinx.coroutines.launch
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.runtime.rememberCoroutineScope

private val MediaFlowNavy = Color(0xFF142536)
private val MediaFlowTeal = Color(0xFF087F83)
private val MediaFlowBackground = Color(0xFFF3F5F7)
private val MediaFlowMuted = Color(0xFF687887)

private val MediaFlowColorScheme = lightColorScheme(
    primary = MediaFlowTeal,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD8EEEE),
    onPrimaryContainer = Color(0xFF10494B),
    secondary = MediaFlowNavy,
    onSecondary = Color.White,
    background = MediaFlowBackground,
    onBackground = MediaFlowNavy,
    surface = Color.White,
    onSurface = MediaFlowNavy,
    surfaceVariant = Color(0xFFE8EDF1),
    onSurfaceVariant = MediaFlowMuted
)

private enum class MainDestination(val title: String) {
    Library("المكتبة"),
    Sources("المواقع"),
    Settings("الإعدادات")
}

class MainActivity : ComponentActivity() {
    private val onlineState = mutableStateOf(false)
    private lateinit var connectivityManager: ConnectivityManager
    private var callbackRegistered = false

    private val networkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            refreshNetworkState()
        }

        override fun onLost(network: Network) {
            refreshNetworkState()
        }

        override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
            val online = NetworkConnectivityPolicy.isOnline(
                networkCapabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            )
            runOnUiThread { onlineState.value = online }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        connectivityManager = getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        refreshNetworkState()
        setContent {
            MediaFlowApp(
                isOnline = onlineState.value,
                onRetryConnectivity = { refreshNetworkState() }
            )
        }
    }

    override fun onStart() {
        super.onStart()
        refreshNetworkState()
        if (!callbackRegistered) {
            callbackRegistered = runCatching {
                connectivityManager.registerDefaultNetworkCallback(networkCallback)
                true
            }.getOrDefault(false)
        }
    }

    override fun onStop() {
        if (callbackRegistered) {
            runCatching { connectivityManager.unregisterNetworkCallback(networkCallback) }
            callbackRegistered = false
        }
        super.onStop()
    }

    override fun onDestroy() {
        SavedMediaLoopbackRelay.stop()
        super.onDestroy()
    }

    private fun refreshNetworkState() {
        val network = connectivityManager.activeNetwork
        val capabilities = network?.let { connectivityManager.getNetworkCapabilities(it) }
        val online = capabilities?.let {
            NetworkConnectivityPolicy.isOnline(
                it.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            )
        } ?: false
        runOnUiThread { onlineState.value = online }
    }
}

@Composable
private fun MediaFlowApp(isOnline: Boolean, onRetryConnectivity: () -> Unit) {
    val context = LocalContext.current
    val repository = remember { MediaFlowRepository(MediaFlowDatabase.getInstance(context)) }

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        MaterialTheme(colorScheme = MediaFlowColorScheme) {
            var destination by rememberSaveable { mutableStateOf(MainDestination.Library.name) }
            var showDiagnostics by rememberSaveable { mutableStateOf(false) }
            val appScope = rememberCoroutineScope()
            androidx.compose.runtime.LaunchedEffect(Unit) {
                repository.logDiagnostic("INFO", "APP", "بدأ تشغيل MediaFlow", "version=${BuildConfig.VERSION_NAME}; versionCode=${BuildConfig.VERSION_CODE}")
            }
            androidx.compose.runtime.LaunchedEffect(isOnline) {
                repository.logDiagnostic(
                    if (isOnline) "INFO" else "WARNING",
                    "CONNECTIVITY",
                    if (isOnline) "اتصال الإنترنت متاح" else "اتصال الإنترنت غير متاح",
                    "internetCapability=$isOnline"
                )
            }
            val selectedDestination = MainDestination.valueOf(destination)

            if (!isOnline) {
                Column(modifier = Modifier.fillMaxSize()) {
                    MediaFlowHeader()
                    OfflineScreen(onRetry = onRetryConnectivity)
                }
            } else {
                Scaffold(
                containerColor = MediaFlowBackground,
                bottomBar = {
                    NavigationBar(containerColor = Color.White) {
                        MainDestination.entries.forEach { item ->
                            NavigationBarItem(
                                selected = selectedDestination == item,
                                onClick = {
                                    destination = item.name
                                    showDiagnostics = false
                                    appScope.launch { repository.logDiagnostic("INFO", "NAVIGATION", "فتح قسم التطبيق", "destination=${item.name}") }
                                },
                                icon = {},
                                label = { Text(item.title) }
                            )
                        }
                    }
                }
            ) { innerPadding ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    MediaFlowHeader()
                    when (selectedDestination) {
                        MainDestination.Library -> LibraryScreen(
                            repository = repository,
                            onOpenSources = { destination = MainDestination.Sources.name }
                        )
                        MainDestination.Sources -> SourcesScreen(repository = repository, appScope = appScope)
                        MainDestination.Settings -> if (showDiagnostics) {
                            DiagnosticsScreen(repository = repository, onBack = { showDiagnostics = false })
                        } else {
                            SettingsScreen(onOpenDiagnostics = { showDiagnostics = true })
                        }
                    }
                }
            }
            }
        }
    }
}

@Composable
private fun OfflineScreen(onRetry: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("لا يوجد اتصال بالإنترنت", style = MaterialTheme.typography.headlineSmall, color = MediaFlowNavy)
        Spacer(Modifier.height(8.dp))
        Text(
            "يتطلب هذا القسم اتصالًا صالحًا بالإنترنت. أعد المحاولة بعد استعادة الاتصال.",
            color = MediaFlowMuted,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(18.dp))
        Button(onClick = onRetry) { Text("إعادة المحاولة") }
    }
}

@Composable
private fun MediaFlowHeader() {
    Surface(color = Color.White, shadowElevation = 1.dp) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 17.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Start
        ) {
            Text(
                text = "Media",
                color = MediaFlowNavy,
                fontSize = 23.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = (-0.7).sp
            )
            Text(
                text = "Flow",
                color = MediaFlowTeal,
                fontSize = 23.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = (-0.7).sp
            )
        }
    }
}

@Composable
private fun LibraryScreen(
    repository: MediaFlowRepository,
    onOpenSources: () -> Unit
) {
    val context = LocalContext.current
    val titles by repository.titles.observeAll().collectAsState(initial = emptyList())
    val captures by repository.observeBrowserCaptures().collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboardManager.current
    var selectedCapture by remember { mutableStateOf<BrowserCaptureEntity?>(null) }
    var refreshSelectedCaptureOnOpen by remember { mutableStateOf(false) }
    var expandedCaptureBranches by remember { mutableStateOf(emptySet<String>()) }
    val captureGroups = captures.filter { capture ->
        val parent = savedCapturePlaylistParent(capture)
        parent.isNullOrBlank() || captures.none { it.mediaUrl == parent }
    }.map { master -> master to captures.filter { child ->
        child.id != master.id && savedCapturePlaylistParent(child) == master.mediaUrl
    } }
    var librarySection by rememberSaveable { mutableStateOf("الأعمال") }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var selectedFilter by rememberSaveable { mutableStateOf("الكل") }
    var selectedTitle by remember { mutableStateOf<MediaTitleEntity?>(null) }
    val filters = listOf("الكل", "أفلام", "مسلسلات")
    val visibleTitles = titles.filter { title ->
        val matchesQuery = searchQuery.isBlank() ||
            title.title.contains(searchQuery, ignoreCase = true) ||
            title.normalizedTitle.contains(searchQuery, ignoreCase = true)
        val matchesType = when (selectedFilter) {
            "أفلام" -> title.contentType == "movie"
            "مسلسلات" -> title.contentType == "series" || title.contentType == "episode"
            else -> true
        }
        matchesQuery && matchesType
    }

    val activeTitle = selectedTitle
    if (activeTitle != null) {
        MediaPlayerScreen(
            title = activeTitle,
            repository = repository,
            onBack = { selectedTitle = null }
        )
    } else {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 20.dp)
        ) {
            Text(
                text = "مكتبتك",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = MediaFlowNavy
            )
            Spacer(Modifier.height(14.dp))
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                placeholder = { Text("ابحث عن فيلم أو مسلسل") },
                label = { Text("بحث") }
            )
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                filters.forEach { filter ->
                    FilterChip(
                        selected = selectedFilter == filter,
                        onClick = { selectedFilter = filter },
                        label = { Text(filter) }
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = librarySection == "الأعمال", onClick = { librarySection = "الأعمال" }, label = { Text("الأعمال") })
                FilterChip(selected = librarySection == "الالتقاطات", onClick = { librarySection = "الالتقاطات" }, label = { Text("الالتقاطات (${captures.size})") })
            }
            Spacer(Modifier.height(22.dp))
            if (librarySection == "الالتقاطات") {
                if (captures.isEmpty()) {
                    Text("لا توجد التقاطات محفوظة بعد.", color = MediaFlowMuted)
                } else {
                    Text("الوسائط المحفوظة (${captures.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = MediaFlowNavy)
                    Spacer(Modifier.height(10.dp))
                    captureGroups.forEach { (master, variants) ->
                        SavedCaptureCard(
                            capture = master,
                            title = if (master.mediaType.equals("m3u8", true) && variants.isNotEmpty()) "قائمة HLS الرئيسية • ${master.host}" else "${master.host} • ${master.mediaType}",
                            onPlay = { refreshSelectedCaptureOnOpen = false; selectedCapture = master },
                            onRefresh = { refreshSelectedCaptureOnOpen = true; selectedCapture = master },
                            onCopy = { clipboard.setText(AnnotatedString(savedCaptureCopyText(master))) },
                            onExternal = { openSavedCaptureExternally(context, master, scope) },
                            onDelete = { scope.launch { repository.deleteBrowserCapture(master.id) } }
                        )
                        if (variants.isNotEmpty()) {
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Text("الفروع والجودات المحفوظة (${variants.size})", modifier = Modifier.weight(1f), color = MediaFlowMuted, style = MaterialTheme.typography.bodySmall)
                                TextButton(onClick = {
                                    expandedCaptureBranches = if (master.mediaUrl in expandedCaptureBranches) expandedCaptureBranches - master.mediaUrl else expandedCaptureBranches + master.mediaUrl
                                }) { Text(if (master.mediaUrl in expandedCaptureBranches) "إخفاء" else "عرض") }
                            }
                            if (master.mediaUrl in expandedCaptureBranches) variants.forEach { variant ->
                                SavedCaptureCard(
                                    capture = variant,
                                    title = "${savedCaptureQualityLabel(variant) ?: "فرع HLS"} • ${variant.host}",
                                    onPlay = { refreshSelectedCaptureOnOpen = false; selectedCapture = variant },
                                    onRefresh = { refreshSelectedCaptureOnOpen = true; selectedCapture = variant },
                                    onCopy = { clipboard.setText(AnnotatedString(savedCaptureCopyText(variant))) },
                                    onExternal = { openSavedCaptureExternally(context, variant, scope) },
                                    onDelete = { scope.launch { repository.deleteBrowserCapture(variant.id) } }
                                )
                            }
                        }
                    }
                }
            } else if (visibleTitles.isEmpty()) {
                EmptyLibraryCard(onOpenSources = onOpenSources)
            } else {
                Text(
                    "الأعمال المحفوظة (${visibleTitles.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MediaFlowNavy
                )
                Spacer(Modifier.height(10.dp))
                visibleTitles.forEach { title ->
                    Card(
                        modifier = Modifier.fillMaxWidth().padding(bottom = 9.dp),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                        onClick = { selectedTitle = title }
                    ) {
                        Column(Modifier.padding(15.dp)) {
                            Text(title.title, color = MediaFlowNavy, fontWeight = FontWeight.SemiBold)
                            Spacer(Modifier.height(4.dp))
                            Text(
                                "${if (title.contentType == "movie") "فيلم" else if (title.contentType == "series") "مسلسل" else title.contentType} • اضغط لاختبار المشغلات",
                                color = MediaFlowMuted,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
            }
        }
    }
    selectedCapture?.let { capture ->
        SavedCapturePlaybackDialog(
            capture = capture,
            repository = repository,
            refreshOnOpen = refreshSelectedCaptureOnOpen,
            onDismiss = { selectedCapture = null; refreshSelectedCaptureOnOpen = false }
        )
    }
}

@Composable
private fun EmptyLibraryCard(onOpenSources: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 22.dp, vertical = 30.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(68.dp)
                    .background(Color(0xFFD8EEEE), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "MF",
                    color = MediaFlowTeal,
                    fontSize = 21.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-1).sp
                )
            }
            Spacer(Modifier.height(20.dp))
            Text(
                text = "لا توجد أعمال في مكتبتك بعد",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MediaFlowNavy,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "أضف موقعًا لتبدأ في اكتشاف الأفلام والمسلسلات المتاحة عليه.",
                style = MaterialTheme.typography.bodyMedium,
                color = MediaFlowMuted,
                textAlign = TextAlign.Center,
                lineHeight = 22.sp
            )
            Spacer(Modifier.height(22.dp))
            Button(
                onClick = onOpenSources,
                shape = RoundedCornerShape(14.dp)
            ) {
                Text("إدارة المواقع")
            }
        }
    }
}

@Composable
private fun SettingsScreen(onOpenDiagnostics: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(18.dp)
    ) {
        Text(
            text = "الإعدادات",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = MediaFlowNavy
        )
        Spacer(Modifier.height(16.dp))
        SettingsRow("الفحص التلقائي", "جدولة فحص المواقع وإدارة توقيته")
        SettingsRow("المتصفح والمشاهدة", "خيارات فتح صفحات المشغلات وتشغيل الوسائط")
        SettingsRow("حجب الإعلانات", "إعدادات التصفية واستثناء المواقع")
        SettingsRow("النسخ الاحتياطي", "حفظ المكتبة المحلية واستعادتها")
        SettingsRow("إصدار التطبيق", "${BuildConfig.VERSION_NAME} (رقم ${BuildConfig.VERSION_CODE})")
        Card(
            modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            onClick = onOpenDiagnostics
        ) {
            Column(Modifier.padding(16.dp)) {
                Text("التشخيص والسجلات", fontWeight = FontWeight.SemiBold, color = MediaFlowNavy)
                Spacer(Modifier.height(4.dp))
                Text("عرض أحداث التطبيق والأخطاء ونسخ السجل أو تصديره", color = MediaFlowMuted, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
private fun SettingsRow(title: String, description: String) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 10.dp),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White)
    ) {
        Column(Modifier.padding(16.dp)) {
            Text(title, fontWeight = FontWeight.SemiBold, color = MediaFlowNavy)
            Spacer(Modifier.height(4.dp))
            Text(description, color = MediaFlowMuted, style = MaterialTheme.typography.bodySmall)
        }
    }
}


@Composable
private fun SavedCaptureCard(
    capture: BrowserCaptureEntity,
    title: String,
    onPlay: () -> Unit,
    onRefresh: () -> Unit,
    onCopy: () -> Unit,
    onExternal: () -> Unit,
    onDelete: () -> Unit
) {
    Card(modifier = Modifier.fillMaxWidth().padding(bottom = 9.dp), shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = Color.White)) {
        Column(Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(title, modifier = Modifier.weight(1f), color = MediaFlowNavy, fontWeight = FontWeight.SemiBold)
                TextButton(onClick = onDelete) { Text("حذف", color = Color(0xFFB3261E)) }
            }
            Text(capture.mediaUrl, color = MediaFlowMuted, style = MaterialTheme.typography.bodySmall, maxLines = 3)
            Spacer(Modifier.height(4.dp))
            Text("صفحة المصدر: ${capture.sourcePageUrl}", color = MediaFlowMuted, style = MaterialTheme.typography.bodySmall, maxLines = 2)
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Button(onClick = onPlay) { Text("تشغيل") }
                OutlinedButton(onClick = onRefresh) { Text("تحديث الرابط") }
            }
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedButton(onClick = onCopy) { Text("نسخ الرابط والرؤوس") }
                OutlinedButton(onClick = onExternal) { Text("مشغل خارجي") }
            }
        }
    }
}

private const val SAVED_CAPTURE_METADATA_KEY = "_mediaflow"

private fun savedCaptureMetadata(capture: BrowserCaptureEntity): JSONObject =
    runCatching { JSONObject(capture.headersJson).optJSONObject(SAVED_CAPTURE_METADATA_KEY) ?: JSONObject() }.getOrDefault(JSONObject())

private fun savedCapturePlaylistParent(capture: BrowserCaptureEntity): String? =
    savedCaptureMetadata(capture).optString("playlistParentUrl").takeIf { it.isNotBlank() && it != "null" }

private fun savedCaptureQualityLabel(capture: BrowserCaptureEntity): String? =
    savedCaptureMetadata(capture).optString("qualityLabel").takeIf { it.isNotBlank() && it != "null" }

private fun savedCaptureHeaders(capture: BrowserCaptureEntity): Map<String, String> = buildMap {
    val json = runCatching { JSONObject(capture.headersJson) }.getOrNull() ?: return@buildMap
    val keys = json.keys()
    while (keys.hasNext()) {
        val key = keys.next()
        if (key == SAVED_CAPTURE_METADATA_KEY) continue
        val value = json.optString(key)
        if (value.isNotBlank() && value != "null") put(key, value)
    }
}

private fun savedCaptureCopyText(capture: BrowserCaptureEntity): String {
    val headers = savedCaptureHeaders(capture)
    val displayHeaders = headers.entries.joinToString("\n") { "${it.key}: ${it.value}" }.ifBlank { "(no saved headers)" }
    val ffplayHeaders = headers.entries.joinToString(separator = "\r\n", postfix = if (headers.isEmpty()) "" else "\r\n") { "${it.key}: ${it.value}" }
    fun shellAnsi(value: String) = value.replace("\\", "\\\\").replace("'", "\\'").replace("\r", "\\r").replace("\n", "\\n")
    fun shellQuote(value: String) = "'" + value.replace("'", "'\\''") + "'"
    return "${capture.mediaUrl}\n\nHeaders:\n${displayHeaders}\n\nffplay -headers $'${shellAnsi(ffplayHeaders)}' ${shellQuote(capture.mediaUrl)}"
}

private fun openSavedCaptureExternally(
    context: Context,
    capture: BrowserCaptureEntity,
    scope: CoroutineScope
) {
    fun showFailure(message: String) {
        android.widget.Toast.makeText(context, message, android.widget.Toast.LENGTH_LONG).show()
    }

    scope.launch {
        val mediaUri = try {
            withContext(Dispatchers.IO) {
                SavedMediaLoopbackRelay.start(capture.mediaUrl, savedCaptureHeaders(capture))
            }
        } catch (error: Exception) {
            showFailure(ExternalPlayerIntentPolicy.relayFailureMessage(error))
            return@launch
        }

        val chooser = try {
            val mediaIntent = Intent(Intent.ACTION_VIEW).setDataAndType(
                mediaUri,
                ExternalPlayerIntentPolicy.mimeType(capture.mediaType)
            )
            val browserProbe = Intent(
                Intent.ACTION_VIEW,
                Uri.parse("https://example.com")
            ).addCategory(Intent.CATEGORY_BROWSABLE)
            val browserActivities = context.packageManager.queryIntentActivities(
                browserProbe,
                android.content.pm.PackageManager.MATCH_DEFAULT_ONLY
            )
            Intent.createChooser(mediaIntent, "فتح باستخدام").apply {
                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.N) {
                    val browserPackages = browserActivities.map { it.activityInfo.packageName }.toSet()
                    val excluded = browserActivities
                        .filter {
                            ExternalPlayerIntentPolicy.isBrowserPackage(
                                it.activityInfo.packageName,
                                browserPackages
                            )
                        }
                        .map { android.content.ComponentName(it.activityInfo.packageName, it.activityInfo.name) }
                        .toTypedArray()
                    putExtra(Intent.EXTRA_EXCLUDE_COMPONENTS, excluded)
                }
            }
        } catch (_: Exception) {
            showFailure(ExternalPlayerIntentPolicy.intentBuildFailureMessage())
            SavedMediaLoopbackRelay.stop()
            return@launch
        }

        try {
            context.startActivity(chooser)
        } catch (_: android.content.ActivityNotFoundException) {
            showFailure(ExternalPlayerIntentPolicy.noPlayerLaunchFailureMessage())
            SavedMediaLoopbackRelay.stop()
        } catch (_: Exception) {
            showFailure(ExternalPlayerIntentPolicy.launchFailureMessage())
            SavedMediaLoopbackRelay.stop()
        }
    }
}

@Composable
private fun SavedCapturePlaybackDialog(
    capture: BrowserCaptureEntity,
    repository: MediaFlowRepository,
    refreshOnOpen: Boolean,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var activeCapture by remember(capture.id) { mutableStateOf(capture) }
    val headers = remember(activeCapture.id, activeCapture.headersJson) { savedCaptureHeaders(activeCapture) }
    var playbackError by remember(activeCapture.id) { mutableStateOf<String?>(null) }
    var refreshInProgress by remember(activeCapture.id) { mutableStateOf(false) }
    var refreshAttempted by remember(activeCapture.id) { mutableStateOf(false) }
    var hiddenWebView by remember { mutableStateOf<WebView?>(null) }
    val pendingCapture = remember(capture.id) { CompletableDeferred<CapturedMediaRequest>() }
    val differentCandidate = remember(capture.id) { AtomicReference<CapturedMediaRequest?>(null) }
    val player = remember(activeCapture.id, activeCapture.mediaUrl, activeCapture.headersJson) {
        val httpFactory = DefaultHttpDataSource.Factory().setDefaultRequestProperties(headers)
        ExoPlayer.Builder(context).setMediaSourceFactory(DefaultMediaSourceFactory(DefaultDataSource.Factory(context, httpFactory))).build()
    }
    fun showRefreshOutcome(outcome: SavedCaptureRefreshOutcome) {
        android.widget.Toast.makeText(context, outcome.message, android.widget.Toast.LENGTH_LONG).show()
    }

    fun startRefresh() {
        if (refreshAttempted || refreshInProgress) return
        refreshAttempted = true
        refreshInProgress = true
        playbackError = "انتهت صلاحية الرابط؛ جارٍ التحقق من صفحة المصدر."
        scope.launch {
            var timedOut = false
            try {
                val fresh = kotlinx.coroutines.withTimeoutOrNull(15_000L) { pendingCapture.await() }
                timedOut = fresh == null
                val candidate = fresh ?: differentCandidate.get()
                val outcome = if (candidate == null) {
                    SavedCaptureRefreshOutcomePolicy.failed(
                        if (timedOut) "انتهت المهلة" else "لم يصل رابط وسائط صالح"
                    )
                } else {
                    SavedCaptureRefreshOutcomePolicy.decide(capture.mediaUrl, candidate.url, null)
                }

                when (outcome.kind) {
                    SavedCaptureRefreshOutcome.Kind.UPDATED,
                    SavedCaptureRefreshOutcome.Kind.SAME -> {
                        val accepted = candidate ?: return@launch
                        val encodedHeaders = BrowserCapturedMediaHeaderCodec.encode(accepted)
                        repository.updateBrowserCapture(
                            capture.id, accepted.host, accepted.type, accepted.url, encodedHeaders
                        )
                        activeCapture = activeCapture.copy(
                            host = accepted.host,
                            mediaType = accepted.type,
                            previousMediaUrl = SavedCaptureRefreshIdentityPolicy.previousUrlForUpdate(
                                activeCapture.mediaUrl, accepted.url, activeCapture.previousMediaUrl
                            ),
                            mediaUrl = accepted.url,
                            headersJson = encodedHeaders,
                            savedAt = System.currentTimeMillis()
                        )
                        playbackError = null
                        showRefreshOutcome(outcome)
                    }
                    SavedCaptureRefreshOutcome.Kind.DIFFERENT -> {
                        playbackError = outcome.message
                        showRefreshOutcome(outcome)
                    }
                    SavedCaptureRefreshOutcome.Kind.FAILED -> {
                        playbackError = if (timedOut) "لم يتم تحديث الرابط" else outcome.message
                        if (timedOut) {
                            android.widget.Toast.makeText(
                                context, "لم يتم تحديث الرابط", android.widget.Toast.LENGTH_LONG
                            ).show()
                            try {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(capture.sourcePageUrl)))
                            } catch (_: Exception) {
                                android.widget.Toast.makeText(
                                    context, "تعذر فتح صفحة المصدر", android.widget.Toast.LENGTH_LONG
                                ).show()
                            }
                        } else {
                            showRefreshOutcome(outcome)
                        }
                    }
                }
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                val outcome = SavedCaptureRefreshOutcomePolicy.failed("تعذر حفظ الرابط")
                playbackError = outcome.message
                showRefreshOutcome(outcome)
            } finally {
                hiddenWebView?.let { view ->
                    runCatching { view.stopLoading(); view.loadUrl("about:blank"); view.destroy() }
                }
                hiddenWebView = null
                refreshInProgress = false
            }
        }
    }
    LaunchedEffect(capture.id, refreshOnOpen) {
        if (refreshOnOpen) startRefresh()
    }
    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onPlayerError(error: PlaybackException) {
                val status = generateSequence<Throwable>(error) { it.cause }
                    .filterIsInstance<HttpDataSource.InvalidResponseCodeException>().firstOrNull()?.responseCode
                if (SavedCaptureRefreshPolicy.shouldRefresh(status)) startRefresh()
                else playbackError = "تعذر تشغيل الوسيط."
            }
        }
        player.addListener(listener)
        onDispose { player.removeListener(listener); player.release() }
    }
    LaunchedEffect(player, activeCapture.mediaUrl) {
        player.setMediaItem(MediaItem.fromUri(activeCapture.mediaUrl))
        player.prepare()
        player.playWhenReady = true
    }
    DisposableEffect(Unit) {
        onDispose { hiddenWebView?.let { view -> runCatching { view.stopLoading(); view.destroy() } }; hiddenWebView = null }
    }
    Dialog(onDismissRequest = onDismiss) {
        Surface(modifier=Modifier.fillMaxWidth(), shape=RoundedCornerShape(16.dp), color=MaterialTheme.colorScheme.surface) {
            Column(Modifier.padding(12.dp)) {
                Row(modifier=Modifier.fillMaxWidth(), horizontalArrangement=Arrangement.SpaceBetween, verticalAlignment=Alignment.CenterVertically) {
                    Text("مشغل MediaFlow", style=MaterialTheme.typography.titleMedium)
                    OutlinedButton(onClick=onDismiss) { Text("إغلاق") }
                }
                Spacer(Modifier.height(8.dp))
                AndroidView(modifier=Modifier.fillMaxWidth().height(230.dp),
                    factory={ vc -> PlayerView(vc).apply { this.player=player; useController=true } },
                    update={ it.player=player })
                if (refreshInProgress) {
                    AndroidView(modifier=Modifier.size(1.dp).alpha(0f), factory={ vc ->
                        createBrowserWebView(context=vc, onMediaRequest={ item ->
                            if (item.type.equals(capture.mediaType,true)) {
                                when (SavedCaptureRefreshIdentityPolicy.classify(capture.mediaUrl, item.url)) {
                                    SavedCaptureRefreshIdentityPolicy.Candidate.MATCH ->
                                        Handler(Looper.getMainLooper()).post { pendingCapture.complete(item) }
                                    SavedCaptureRefreshIdentityPolicy.Candidate.DIFFERENT ->
                                        differentCandidate.compareAndSet(null, item)
                                    SavedCaptureRefreshIdentityPolicy.Candidate.SKIP -> Unit
                                }
                            }
                        }, onDownload={}, onHistoryChanged={}, onMainFrameUrlChanged={}, allowAutoplay=true,
                            onPageFinished={ view -> view.evaluateJavascript(
                                """(function(){try{document.querySelectorAll('video,audio').forEach(function(v){v.muted=true;var p=v.play();if(p&&p.catch)p.catch(function(){});v.click();});['.vjs-big-play-button','.plyr__control--overlaid','.jw-icon-play','.dplayer-play-icon','[data-plyr="play"]','button[aria-label*="play" i]'].forEach(function(s){document.querySelectorAll(s).forEach(function(e){e.click();});});}catch(e){}})();""", null) }
                        ).also { view -> hiddenWebView=view; view.loadUrl(activeCapture.sourcePageUrl) }
                    })
                }
                playbackError?.let { Text(it,color=MaterialTheme.colorScheme.error) }
                Spacer(Modifier.height(6.dp))
                Text("${activeCapture.host} • ${activeCapture.mediaType}",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
