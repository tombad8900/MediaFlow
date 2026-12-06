package com.tombad8900.mediaflow.ui.sources

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import com.tombad8900.mediaflow.data.MediaFlowRepository
import com.tombad8900.mediaflow.data.PlayerBatchController
import com.tombad8900.mediaflow.data.entity.WebsiteSourceEntity
import com.tombad8900.mediaflow.scanner.PlayerExtractionEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

private val Navy = Color(0xFF142536)
private val Teal = Color(0xFF087F83)
private val Muted = Color(0xFF687887)

@Composable
fun SourcesScreen(repository: MediaFlowRepository, appScope: CoroutineScope) {
    val sources by repository.observeSources().collectAsState(initial = emptyList())
    val batchState by PlayerBatchController.state.collectAsState()
    var showAddDialog by rememberSaveable { mutableStateOf(false) }
    var editingSource by remember { mutableStateOf<WebsiteSourceEntity?>(null) }
    var deletingSource by remember { mutableStateOf<WebsiteSourceEntity?>(null) }
    var scanningSourceId by remember { mutableStateOf<Long?>(null) }
    var probing by remember { mutableStateOf(false) }
    var scanMessage by remember { mutableStateOf<String?>(null) }
    var showBrowser by rememberSaveable { mutableStateOf(false) }
    val context = LocalContext.current
    val engine = remember { PlayerExtractionEngine(context.applicationContext) }

    fun probeOneTitle(sourceId: Long, automatic: Boolean) {
        if (probing) return
        appScope.launch {
            probing = true
            try {
                val savedTitle = repository.findFirstTitleForSource(sourceId)
                if (savedTitle?.pageUrl == null) {
                    scanMessage = "لا يوجد عمل محفوظ برابط صفحة صالح لهذا الموقع حتى الآن."
                    return@launch
                }
                scanMessage = "يجري استخراج مشغلات «${savedTitle.title}» في الخلفية بدون أي نافذة..."
                val summary = repository.extractPlayersForTitle(
                    context = context,
                    engine = engine,
                    title = savedTitle,
                    sourceId = sourceId
                )
                scanMessage = if (summary.candidates > 0) {
                    "استخراج «${summary.titleName}»: المرشحات ${summary.candidates} (وسائط ${summary.mediaCandidates}، صفحات مشغل ${summary.playerPageCandidates}، غير قابلة للتشغيل ${summary.unplayable})؛ المباشر المحفوظ ${summary.directMediaSaved}. خلال ${"%.1f".format(summary.durationSec)} ثانية بالطريقة ${summary.method}. أسباب التعذر: ${summary.failureReasons.joinToString().ifBlank { "—" }}. الملف: ${summary.filePath}"
                } else {
                    "استخراج «${summary.titleName}»: لم يُعثر على مرجع مشغل (${summary.method}). الملف: ${summary.filePath}"
                }
            } catch (error: Exception) {
                scanMessage = "تعذر استخراج المشغلات: ${error.message ?: "خطأ غير معروف"}"
            } finally {
                probing = false
            }
        }
    }

    fun startBatch() {
        scanMessage = "بدأ استخراج مشغلات كل الأعمال المحفوظة في الخلفية."
        PlayerBatchController.start(context, repository)
    }

    val storagePermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) startBatch()
        else scanMessage = "بدون إذن التخزين ستُحفظ الملفات في مساحة التطبيق فقط."
    }

    fun requestBatchStart() {
        val needsLegacyPermission = Build.VERSION.SDK_INT < Build.VERSION_CODES.Q &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_EXTERNAL_STORAGE) !=
                PackageManager.PERMISSION_GRANTED
        if (needsLegacyPermission) {
            storagePermissionLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
        } else {
            startBatch()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(18.dp)
    ) {
        Text(
            text = "مواقعك",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = Navy
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = "أضف مواقع الأفلام والمسلسلات وأدر مصادر مكتبتك من مكان واحد.",
            style = MaterialTheme.typography.bodyMedium,
            color = Muted
        )
        Spacer(Modifier.height(16.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = { showAddDialog = true },
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text("إضافة موقع")
            }
            Button(
                onClick = { showBrowser = true },
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text("فتح المتصفح")
            }
        }

        Spacer(Modifier.height(12.dp))
        BatchCard(
            state = batchState,
            onStart = { if (!probing && scanningSourceId == null) requestBatchStart() },
            onPause = { PlayerBatchController.pause() },
            onResume = { PlayerBatchController.resume() },
            onCancel = { PlayerBatchController.cancel() }
        )

        scanMessage?.let {
            Spacer(Modifier.height(10.dp))
            Text(it, color = Teal, style = MaterialTheme.typography.bodyMedium)
        }
        Spacer(Modifier.height(18.dp))

        if (sources.isEmpty()) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "لم تتم إضافة مواقع",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = Navy
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "أضف رابط موقع صالحًا بصيغة HTTP أو HTTPS ليظهر هنا.",
                        color = Muted,
                        textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        } else {
            Text(
                text = "المواقع المضافة (${sources.size})",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = Navy
            )
            Spacer(Modifier.height(10.dp))
            sources.forEach { source ->
                SourceCard(
                    source = source,
                    isScanning = scanningSourceId == source.id || source.lastScanStatus == "running",
                    onEnabledChange = { enabled ->
                        appScope.launch { repository.setSourceEnabled(source.id, enabled) }
                    },
                    onEdit = { editingSource = source },
                    onDelete = { deletingSource = source },
                    onProbe = {
                        if (!probing && scanningSourceId == null && !batchState.running) {
                            probeOneTitle(source.id, automatic = false)
                        }
                    },
                    onScan = {
                        if (scanningSourceId == null && !batchState.running) {
                            scanningSourceId = source.id
                            scanMessage = "جارٍ فحص ${source.name}..."
                            appScope.launch {
                                try {
                                    val result = repository.scanSource(source.id)
                                    val exportedFiles = repository.exportTitleFiles(
                                        context = context,
                                        pageUrls = result.discovered.map { it.pageUrl }
                                    )
                                    scanMessage = "انتهى فحص ${source.name}: اكتُشف ${result.discovered.size} عملًا، وتم إنشاء أو تحديث $exportedFiles ملفًا في Downloads/MediaFlow. يبدأ الآن استخراج مشغلات عمل واحد تلقائيًا."
                                    scanningSourceId = null
                                    probeOneTitle(source.id, automatic = true)
                                } catch (error: Exception) {
                                    scanMessage = "تعذر فحص ${source.name}: ${error.message ?: "خطأ في الاتصال أو الصفحة"}"
                                    scanningSourceId = null
                                }
                            }
                        }
                    }
                )
                Spacer(Modifier.height(10.dp))
            }
        }
    }

    if (showAddDialog || editingSource != null) {
        val source = editingSource
        SourceEditorDialog(
            source = source,
            onDismiss = {
                showAddDialog = false
                editingSource = null
            },
            onSave = { name, url ->
                val record = source?.copy(name = name, url = url)
                    ?: WebsiteSourceEntity(name = name, url = url)
                repository.saveSource(record)
            }
        )
    }

    deletingSource?.let { source ->
        AlertDialog(
            onDismissRequest = { deletingSource = null },
            title = { Text("حذف الموقع؟") },
            text = {
                Text("سيتم حذف «${source.name}» وبيانات المشغلات المرتبطة به. ستبقى الأعمال التي ترتبط بمواقع أخرى.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        appScope.launch {
                            repository.deleteSource(source.id)
                            deletingSource = null
                        }
                    }
                ) {
                    Text("حذف", color = Color(0xFFB3261E))
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingSource = null }) {
                    Text("إلغاء")
                }
            }
        )
    }

    if (showBrowser) {
        Dialog(
            onDismissRequest = { showBrowser = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            WebsiteBrowserScreen(
                onBack = { showBrowser = false },
                onDiagnostic = { event, details ->
                    appScope.launch { repository.logDiagnostic("INFO", "BROWSER", event, details) }
                },
                onSaveCapturedMedia = { media ->
                    val sourcePageUrl = (media.topPageUrl ?: media.frameUrl ?: media.referer).takeIf { it.isNotBlank() }
                        ?: throw IllegalArgumentException("Missing source page URL")
                    repository.saveBrowserCapture(media.host, media.type, media.url, sourcePageUrl, BrowserCapturedMediaHeaderCodec.encode(media))
                    Unit
                }
            )
        }
    }
}

@Composable
private fun BatchCard(
    state: PlayerBatchController.BatchState,
    onStart: () -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onCancel: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White)
    ) {
        Column(Modifier.padding(16.dp)) {
            Text("استخراج المشغلات التلقائي", fontWeight = FontWeight.Bold, color = Navy)
            Spacer(Modifier.height(4.dp))
            Text(
                "يفحص كل الأعمال المحفوظة في الخلفية بدون فتح أي نافذة، ويحفظ ملف JSON لكل عمل في Downloads/MediaFlow.",
                color = Muted,
                style = MaterialTheme.typography.bodySmall
            )
            Spacer(Modifier.height(10.dp))
            when {
                state.running -> {
                    Text(
                        "التقدم: ${state.processed} من ${state.total} • بمشغلات ${state.succeeded} • بلا مشغلات ${state.noPlayers} • فشل ${state.failed}" +
                            if (state.paused) " (متوقف مؤقتًا)" else "",
                        color = Teal,
                        style = MaterialTheme.typography.bodyMedium
                    )
                    state.currentTitle?.let {
                        Text("الحالي: $it", color = Muted, style = MaterialTheme.typography.bodySmall)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (state.paused) {
                            TextButton(onClick = onResume) { Text("استئناف") }
                        } else {
                            TextButton(onClick = onPause) { Text("إيقاف مؤقت") }
                        }
                        TextButton(onClick = onCancel) { Text("إلغاء", color = Color(0xFFB3261E)) }
                    }
                }
                else -> {
                    if (state.finished || state.cancelled || state.processed > 0) {
                        Text(
                            "آخر دفعة: عولج ${state.processed} من ${state.total} • بمشغلات ${state.succeeded} • بلا مشغلات ${state.noPlayers} • فشل ${state.failed}" +
                                if (state.cancelled) " (أُلغيت)" else "",
                            color = Muted,
                            style = MaterialTheme.typography.bodySmall
                        )
                        state.lastFile?.let {
                            Text("آخر ملف: $it", color = Muted, style = MaterialTheme.typography.bodySmall)
                        }
                        Spacer(Modifier.height(6.dp))
                    }
                    Button(
                        onClick = onStart,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("استخراج مشغلات كل الأعمال")
                    }
                }
            }
        }
    }
}

@Composable
private fun SourceCard(
    source: WebsiteSourceEntity,
    isScanning: Boolean,
    onEnabledChange: (Boolean) -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onProbe: () -> Unit,
    onScan: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White)
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(source.name, fontWeight = FontWeight.Bold, color = Navy)
                    Spacer(Modifier.height(4.dp))
                    Text(source.url, color = Muted, style = MaterialTheme.typography.bodySmall)
                }
                Switch(
                    checked = source.isEnabled,
                    onCheckedChange = onEnabledChange
                )
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = if (source.isEnabled) "مفعّل" else "متوقف",
                color = if (source.isEnabled) Teal else Muted,
                style = MaterialTheme.typography.labelMedium
            )
            source.lastScanStatus?.let { status ->
                Spacer(Modifier.height(4.dp))
                Text(
                    text = when (status) {
                        "running" -> "الفحص جارٍ..."
                        "success" -> "آخر فحص: اكتمل"
                        "partial" -> "آخر فحص: اكتمل مع صفحات متجاوزة"
                        "failed" -> "آخر فحص: تعذّر"
                        else -> "حالة الفحص: $status"
                    },
                    color = if (status == "failed") Color(0xFFB3261E) else Muted,
                    style = MaterialTheme.typography.bodySmall
                )
                source.lastScanError?.takeIf { status == "failed" }?.let {
                    Text(it, color = Color(0xFFB3261E), style = MaterialTheme.typography.bodySmall)
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = onEdit) { Text("تعديل") }
                TextButton(onClick = onDelete) { Text("حذف", color = Color(0xFFB3261E)) }
                TextButton(onClick = onProbe, enabled = source.isEnabled && !isScanning) { Text("استخراج مشغلات") }
                TextButton(
                    onClick = onScan,
                    enabled = source.isEnabled && !isScanning
                ) { Text(if (isScanning) "جارٍ الفحص..." else "فحص الآن") }
            }
        }
    }
}

@Composable
private fun SourceEditorDialog(
    source: WebsiteSourceEntity?,
    onDismiss: () -> Unit,
    onSave: suspend (String, String) -> Boolean
) {
    var name by remember(source?.id) { mutableStateOf(source?.name.orEmpty()) }
    var url by remember(source?.id) { mutableStateOf(source?.url.orEmpty()) }
    var error by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    AlertDialog(
        onDismissRequest = { if (!saving) onDismiss() },
        title = { Text(if (source == null) "إضافة موقع" else "تعديل الموقع") },
        text = {
            Column {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it; error = null },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text("اسم الموقع") },
                    shape = RoundedCornerShape(12.dp)
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it; error = null },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text("رابط الموقع") },
                    placeholder = { Text("https://example.com") },
                    shape = RoundedCornerShape(12.dp)
                )
                if (error != null) {
                    Spacer(Modifier.height(8.dp))
                    Text(error!!, color = Color(0xFFB3261E), style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !saving,
                onClick = {
                    val cleanName = name.trim()
                    val normalizedUrl = WebsiteUrlNormalizer.normalize(url)
                    when {
                        cleanName.isEmpty() -> error = "اكتب اسم الموقع."
                        normalizedUrl == null -> error = "أدخل رابط HTTP أو HTTPS صالحًا."
                        else -> scope.launch {
                            saving = true
                            error = null
                            try {
                                if (onSave(cleanName, normalizedUrl)) onDismiss()
                                else error = "هذا الرابط مضاف بالفعل."
                            } catch (_: Exception) {
                                error = "تعذر حفظ الموقع. تحقق من البيانات ثم حاول مجددًا."
                            } finally {
                                saving = false
                            }
                        }
                    }
                }
            ) {
                Text(if (saving) "جارٍ الحفظ..." else "حفظ")
            }
        },
        dismissButton = {
            TextButton(enabled = !saving, onClick = onDismiss) { Text("إلغاء") }
        }
    )
}

