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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import android.widget.Toast
import com.tombad8900.mediaflow.data.MediaFlowRepository
import com.tombad8900.mediaflow.data.PlayerBatchController
import com.tombad8900.mediaflow.data.entity.MediaTitleEntity
import com.tombad8900.mediaflow.data.entity.WebsiteSourceEntity
import com.tombad8900.mediaflow.scanner.PlayerExtractionEngine
import com.tombad8900.mediaflow.scanner.StaticWebsiteScanner
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.max

private val Teal = Color(0xFF087F83)
private val Navy = Color(0xFF142536)
private val Muted = Color(0xFF687887)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SourcesScreen(repository: MediaFlowRepository, appScope: CoroutineScope) {
    val context = LocalContext.current
    val sources by repository.observeSources().collectAsState(initial = emptyList())
    val titles by repository.titles.observeAll().collectAsState(initial = emptyList())
    val titleRows by repository.titles.observeWithSourceNames().collectAsState(initial = emptyList())
    val histories by remember(sources) { androidx.compose.runtime.mutableStateOf(emptyMap<Long, kotlinx.coroutines.flow.StateFlow<List<com.tombad8900.mediaflow.data.entity.ScanHistoryEntity>>>()) }
    var selectedSource by remember { mutableStateOf<WebsiteSourceEntity?>(null) }
    var scanBusy by remember { mutableStateOf(false) }
    var batchBusy by remember { mutableStateOf(false) }
    var scanMessage by remember { mutableStateOf<String?>(null) }
    var showAddDialog by remember { mutableStateOf(false) }
    var sourceName by remember { mutableStateOf("") }
    var sourceUrl by remember { mutableStateOf("") }
    var titleNeedle by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    val scanner = remember { StaticWebsiteScanner() }
    val engine = remember(context) { PlayerExtractionEngine(context.applicationContext) }

    fun addSource() {
        if (sourceName.isBlank() || sourceUrl.isBlank()) return
        scope.launch {
            try {
                repository.saveSource(sourceName.trim(), sourceUrl.trim())
                showAddDialog = false
                sourceName = ""
                sourceUrl = ""
            } catch (error: Exception) {
                scanMessage = error.message ?: "تعذر حفظ المصدر"
            }
        }
    }

    fun runScan(source: WebsiteSourceEntity) {
        if (scanBusy) return
        scanBusy = true
        scanMessage = "جارٍ فحص ${source.name}..."
        scope.launch {
            try {
                val result = withContext(Dispatchers.IO) { repository.scanSource(source.id, scanner) }
                repository.exportTitleFiles(context, result.discovered.map { it.pageUrl })
                scanMessage = if (result.discovered.isNotEmpty()) "تم العثور على ${result.discovered.size} عمل وحفظ ملف مستقل لكل عمل." else "انتهى الفحص دون أعمال جديدة."
            } catch (error: Exception) {
                scanMessage = "فشل الفحص: ${error.message ?: "خطأ غير معروف"}"
            } finally { scanBusy = false }
        }
    }

    fun extractTitle(savedTitle: MediaTitleEntity, sourceId: Long) {
        if (scanBusy) return
        scanBusy = true
        scanMessage = "جارٍ استخراج الوسائط من ${savedTitle.title}..."
        scope.launch {
            try {
                val summary = withContext(Dispatchers.IO) { repository.extractPlayersForTitle(context, engine, savedTitle, sourceId) }
                scanMessage = "استخراج «${summary.titleName}»: المرشحات ${summary.candidates} (وسائط ${summary.mediaCandidates}، صفحات مشغل ${summary.playerPageCandidates}، غير قابلة للتشغيل ${summary.unplayable})؛ المباشر المحفوظ ${summary.directMediaSaved}. خلال ${"%.1f".format(summary.durationSec)} ثانية بالطريقة ${summary.method}. أسباب التعذر: ${summary.failureReasons.joinToString().ifBlank { "—" }}. الملف: ${summary.filePath}"
            } catch (error: Exception) {
                scanMessage = "تعذر استخراج المشغلات: ${error.message ?: "خطأ غير معروف"}"
            } finally { scanBusy = false }
        }
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Column {
                Text("المصادر والأعمال", style = MaterialTheme.typography.titleLarge, color = Navy)
                Text("أضف مواقع عامة، افحص صفحات الأعمال، ثم استخرج مرشحات الوسائط", color = Muted)
            }
            OutlinedButton(onClick = { showAddDialog = true }) { Text("إضافة مصدر") }
        }
        scanMessage?.let { Text(it, color = Muted, modifier = Modifier.padding(vertical = 8.dp)) }
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(value = titleNeedle, onValueChange = { titleNeedle = it }, modifier = Modifier.fillMaxWidth(), label = { Text("تصفية الأعمال المحفوظة") }, singleLine = true)
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("مصادر المواقع (${sources.size})", style = MaterialTheme.typography.titleMedium, color = Navy)
            Button(onClick = {
                if (batchBusy) return@Button
                batchBusy = true
                scope.launch {
                    try {
                        val controller = PlayerBatchController(repository, context)
                        controller.runBatch(onProgress = { done, total, _ -> scanMessage = "استخراج الدفعة: $done / $total" })
                        scanMessage = "اكتمل استخراج دفعة الأعمال."
                    } catch (error: Exception) {
                        scanMessage = "تعذر إكمال الدفعة: ${error.message ?: "خطأ غير معروف"}"
                    } finally { batchBusy = false }
                }
            }, enabled = !batchBusy && !scanBusy) { Text(if (batchBusy) "جارٍ الاستخراج..." else "استخراج دفعة الأعمال") }
        }
        if (sources.isEmpty()) Text("لا توجد مصادر بعد. أضف موقعًا للبدء.", color = Muted, modifier = Modifier.padding(vertical = 10.dp))
        sources.forEach { source ->
            Card(Modifier.fillMaxWidth().padding(vertical = 5.dp), colors = CardDefaults.cardColors(containerColor = Color.White)) {
                Column(Modifier.padding(12.dp)) {
                    Text(source.name, style = MaterialTheme.typography.titleSmall, color = Navy)
                    Text(source.url, color = Muted, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    source.lastScanStatus?.let { Text("حالة آخر فحص: $it", color = Muted, style = MaterialTheme.typography.bodySmall) }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { runScan(source) }, enabled = !scanBusy) { Text("فحص الموقع") }
                        OutlinedButton(onClick = { repository.setSourceEnabled(source.id, !source.isEnabled) }) { Text(if (source.isEnabled) "تعطيل" else "تفعيل") }
                        OutlinedButton(onClick = { selectedSource = source }) { Text("حذف") }
                    }
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        Text("الأعمال المكتشفة (${titleRows.size})", style = MaterialTheme.typography.titleMedium, color = Navy)
        titleRows.filter { it.title.title.contains(titleNeedle, ignoreCase = true) }.forEach { row ->
            Card(Modifier.fillMaxWidth().padding(vertical = 5.dp), colors = CardDefaults.cardColors(containerColor = Color.White)) {
                Column(Modifier.padding(12.dp)) {
                    Text(row.title.title, style = MaterialTheme.typography.titleSmall, color = Navy)
                    Text("المصدر: ${row.sourceNames.ifEmpty { listOf("غير معروف") }.joinToString()}", color = Muted, style = MaterialTheme.typography.bodySmall)
                    Text(row.title.pageUrl.orEmpty(), color = Muted, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { row.sourceIds.firstOrNull()?.let { extractTitle(row.title, it) } }, enabled = !scanBusy && row.sourceIds.isNotEmpty()) { Text("استخراج وسائط") }
                        OutlinedButton(onClick = { row.sourceIds.firstOrNull()?.let { extractTitle(row.title, it) } }, enabled = !scanBusy && row.sourceIds.isNotEmpty()) { Text("تفاصيل المشغلات") }
                    }
                }
            }
        }
    }
    if (showAddDialog) AlertDialog(onDismissRequest = { showAddDialog = false }, title = { Text("إضافة مصدر موقع") },
        text = { Column { OutlinedTextField(sourceName, { sourceName = it }, label = { Text("الاسم") }); OutlinedTextField(sourceUrl, { sourceUrl = it }, label = { Text("رابط يبدأ بـ https://") }) } },
        confirmButton = { TextButton(onClick = ::addSource) { Text("حفظ") } }, dismissButton = { TextButton(onClick = { showAddDialog = false }) { Text("إلغاء") } })
    selectedSource?.let { source -> AlertDialog(onDismissRequest = { selectedSource = null }, title = { Text("حذف ${source.name}؟") },
        text = { Text("سيؤدي الحذف إلى إزالة المصدر والبيانات المرتبطة به وفق قيود قاعدة البيانات.") },
        confirmButton = { TextButton(onClick = { scope.launch { repository.deleteSource(source.id); selectedSource = null } }) { Text("حذف") } },
        dismissButton = { TextButton(onClick = { selectedSource = null }) { Text("إلغاء") } }) }
}
