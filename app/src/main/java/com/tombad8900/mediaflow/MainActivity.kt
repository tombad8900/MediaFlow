package com.tombad8900.mediaflow

import android.content.Context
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
import androidx.compose.material3.TextButton
import androidx.compose.material3.Text
import androidx.compose.material3.lightColorScheme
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
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tombad8900.mediaflow.data.MediaFlowDatabase
import com.tombad8900.mediaflow.BuildConfig
import com.tombad8900.mediaflow.data.MediaFlowRepository
import com.tombad8900.mediaflow.data.entity.BrowserCaptureEntity
import com.tombad8900.mediaflow.data.entity.MediaTitleEntity
import com.tombad8900.mediaflow.ui.player.MediaPlayerScreen
import androidx.compose.runtime.collectAsState
import com.tombad8900.mediaflow.ui.sources.SourcesScreen
import com.tombad8900.mediaflow.ui.diagnostics.DiagnosticsScreen
import kotlinx.coroutines.launch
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
    val titles by repository.titles.observeAll().collectAsState(initial = emptyList())
    val captures by repository.observeBrowserCaptures().collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()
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
                    captures.forEach { capture ->
                        Card(modifier = Modifier.fillMaxWidth().padding(bottom = 9.dp), shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = Color.White)) {
                            Column(Modifier.padding(14.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text("${capture.host} • ${capture.mediaType}", modifier = Modifier.weight(1f), color = MediaFlowNavy, fontWeight = FontWeight.SemiBold)
                                    TextButton(onClick = { scope.launch { repository.deleteBrowserCapture(capture.id) } }) { Text("حذف", color = Color(0xFFB3261E)) }
                                }
                                Text(capture.mediaUrl, color = MediaFlowMuted, style = MaterialTheme.typography.bodySmall, maxLines = 2)
                                Spacer(Modifier.height(4.dp))
                                Text("صفحة المصدر: ${capture.sourcePageUrl}", color = MediaFlowMuted, style = MaterialTheme.typography.bodySmall, maxLines = 2)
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
