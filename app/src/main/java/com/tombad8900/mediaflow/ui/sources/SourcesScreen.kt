package com.tombad8900.mediaflow.ui.sources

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
import com.tombad8900.mediaflow.data.MediaFlowRepository
import com.tombad8900.mediaflow.data.entity.MediaTitleEntity
import com.tombad8900.mediaflow.data.entity.WebsiteSourceEntity
import com.tombad8900.mediaflow.ui.player.PlayerProbeDialog
import java.net.URI
import kotlinx.coroutines.launch

private val Navy = Color(0xFF142536)
private val Teal = Color(0xFF087F83)
private val Muted = Color(0xFF687887)

@Composable
fun SourcesScreen(repository: MediaFlowRepository) {
    val sources by repository.observeSources().collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()
    var showAddDialog by rememberSaveable { mutableStateOf(false) }
    var editingSource by remember { mutableStateOf<WebsiteSourceEntity?>(null) }
    var deletingSource by remember { mutableStateOf<WebsiteSourceEntity?>(null) }
    var scanningSourceId by remember { mutableStateOf<Long?>(null) }
    var scanMessage by remember { mutableStateOf<String?>(null) }
    var probingTitle by remember { mutableStateOf<MediaTitleEntity?>(null) }
    var probingSourceId by remember { mutableStateOf<Long?>(null) }
    val context = LocalContext.current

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
        Button(
            onClick = { showAddDialog = true },
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp)
        ) {
            Text("إضافة موقع")
        }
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
                    modifier = Modifier.fillMaxWidth().padding(24.dp),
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
                    isScanning = scanningSourceId == source.id,
                    onEnabledChange = { enabled ->
                        scope.launch { repository.setSourceEnabled(source.id, enabled) }
                    },
                    onEdit = { editingSource = source },
                    onDelete = { deletingSource = source },
                    onProbe = {
                        if (probingTitle == null && scanningSourceId == null) {
                            scope.launch {
                                val savedTitle = repository.findFirstTitleForSource(source.id)
                                if (savedTitle?.pageUrl != null) {
                                    probingSourceId = source.id
                                    probingTitle = savedTitle
                                    scanMessage = "يجري اختبار مشغلات العمل المحفوظ: ${savedTitle.title}"
                                } else {
                                    scanMessage = "لا يوجد عمل محفوظ برابط صفحة صالح لهذا الموقع حتى الآن."
                                }
                            }
                        }
                    },
                    onScan = {
                        if (scanningSourceId == null) {
                            scanningSourceId = source.id
                            scanMessage = "جارٍ فحص ${source.name}..."
                            scope.launch {
                                try {
                                    val result = repository.scanSource(source.id)
                                    val exportedFiles = repository.exportTitleFiles(
                                        context = context,
                                        pageUrls = result.discovered.map { it.pageUrl }
                                    )
                                    val firstTitle = result.discovered.firstOrNull()?.pageUrl
                                        ?.let { repository.titles.findByPageUrl(it) }
                                        ?: repository.findFirstTitleForSource(source.id)
                                    scanMessage = "انتهى فحص ${source.name}: اكتُشف ${result.discovered.size} عملًا، وتم إنشاء أو تحديث $exportedFiles ملفًا مستقلًا. يبدأ الآن اختبار المشغلات تلقائيًا لعمل واحد."
                                    if (firstTitle?.pageUrl != null) {
                                        probingSourceId = source.id
                                        probingTitle = firstTitle
                                    } else {
                                        scanMessage = "انتهى الفحص، لكن لا يوجد عمل محفوظ برابط صفحة صالح لاختبار مشغلاته."
                                    }
                                } catch (error: Exception) {
                                    scanMessage = "تعذر فحص ${source.name}: ${error.message ?: "خطأ في الاتصال أو الصفحة"}"
                                } finally {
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

    val titleForProbe = probingTitle
    val sourceIdForProbe = probingSourceId
    if (titleForProbe != null && sourceIdForProbe != null) {
        PlayerProbeDialog(
            title = titleForProbe,
            onFinished = { candidates ->
                scope.launch {
                    try {
                        val fileName = repository.savePlayerCandidates(
                            context = context,
                            sourceId = sourceIdForProbe,
                            titlePageUrl = titleForProbe.pageUrl.orEmpty(),
                            candidates = candidates
                        )
                        val savedCount = repository.players.findForTitle(titleForProbe.id).size
                        scanMessage = if (candidates.isNotEmpty()) {
                            "اختبار ${titleForProbe.title}: عُثر على ${candidates.size} مرجع مشغل، وأصبح عدد سجلاته المحفوظة $savedCount. ملف العمل: $fileName."
                        } else {
                            "اختبار ${titleForProbe.title}: لم يُعثر على رابط مشغل قابل للحفظ. تم إنشاء ملف العمل $fileName ببياناته الحالية."
                        }
                    } catch (error: Exception) {
                        scanMessage = "تعذر حفظ نتيجة اختبار المشغلات: ${error.message ?: "خطأ غير معروف"}"
                    } finally {
                        probingTitle = null
                        probingSourceId = null
                    }
                }
            },
            onClose = {
                probingTitle = null
                probingSourceId = null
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
                        scope.launch {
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
                TextButton(onClick = onProbe, enabled = source.isEnabled && !isScanning) { Text("اختبار مشغلات") }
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
                    val cleanUrl = url.trim()
                    when {
                        cleanName.isEmpty() -> error = "اكتب اسم الموقع."
                        !isValidHttpUrl(cleanUrl) -> error = "أدخل رابطًا صحيحًا يبدأ بـ http:// أو https://."
                        else -> scope.launch {
                            saving = true
                            error = null
                            try {
                                if (onSave(cleanName, cleanUrl)) onDismiss()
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

private fun isValidHttpUrl(value: String): Boolean = runCatching {
    val uri = URI(value)
    (uri.scheme.equals("http", ignoreCase = true) ||
        uri.scheme.equals("https", ignoreCase = true)) &&
        !uri.host.isNullOrBlank()
}.getOrDefault(false)
