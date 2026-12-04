package com.tombad8900.mediaflow.ui.diagnostics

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.tombad8900.mediaflow.data.MediaFlowRepository
import com.tombad8900.mediaflow.data.entity.DiagnosticEventEntity
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val Navy = Color(0xFF142536)
private val Muted = Color(0xFF687887)

@Composable
fun DiagnosticsScreen(repository: MediaFlowRepository, onBack: () -> Unit) {
    val events by repository.observeDiagnostics().collectAsState(initial = emptyList())
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var confirmClear by remember { mutableStateOf(false) }
    var expandedId by remember { mutableStateOf<Long?>(null) }
    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/plain")
    ) { uri ->
        if (uri != null) {
            val snapshot = events
            scope.launch {
                runCatching {
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { writer ->
                            writer.write(formatEvents(snapshot))
                        } ?: error("تعذر فتح ملف التصدير.")
                    }
                }.onSuccess {
                    repository.logDiagnostic("SUCCESS", "DIAGNOSTICS", "تم تصدير سجل التشخيص", "events=\${snapshot.size}")
                }.onFailure { error ->
                    repository.logDiagnostic("ERROR", "DIAGNOSTICS", "فشل تصدير سجل التشخيص", error.message)
                }
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        Text("التشخيص والسجلات", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = Navy)
        Spacer(Modifier.height(6.dp))
        Text("آخر \${events.size} حدث محفوظ محليًا. يحتفظ التطبيق بحد أقصى 5000 حدث.", color = Muted, style = MaterialTheme.typography.bodySmall)
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = onBack) { Text("رجوع") }
            OutlinedButton(onClick = {
                clipboard.setText(AnnotatedString(formatEvents(events)))
                scope.launch { repository.logDiagnostic("SUCCESS", "DIAGNOSTICS", "تم نسخ سجل التشخيص", "events=\${events.size}") }
            }, enabled = events.isNotEmpty()) { Text("نسخ الكل") }
            Button(onClick = { exportLauncher.launch("MediaFlow-diagnostics.txt") }, enabled = events.isNotEmpty()) { Text("تصدير") }
        }
        Spacer(Modifier.height(8.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            TextButton(onClick = { confirmClear = true }, enabled = events.isNotEmpty()) {
                Text("مسح السجل بالكامل", color = Color(0xFFB3261E))
            }
        }
        if (events.isEmpty()) {
            Text("لا توجد أحداث مسجلة حتى الآن.", color = Muted, modifier = Modifier.padding(top = 24.dp))
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(events, key = { it.id }) { event ->
                    DiagnosticEventCard(
                        event = event,
                        expanded = expandedId == event.id,
                        onToggle = { expandedId = if (expandedId == event.id) null else event.id },
                        onCopy = {
                            clipboard.setText(AnnotatedString(formatEvent(event)))
                            scope.launch { repository.logDiagnostic("INFO", "DIAGNOSTICS", "نسخ حدث تشخيصي", "eventId=\${event.id}") }
                        },
                        onDelete = { scope.launch { repository.deleteDiagnostic(event.id) } }
                    )
                }
            }
        }
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text("مسح سجل التشخيص؟") },
            text = { Text("سيتم حذف جميع الأحداث التشخيصية المحفوظة من هذا الجهاز.") },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch {
                        repository.clearDiagnostics()
                        repository.logDiagnostic("WARNING", "DIAGNOSTICS", "تم مسح سجل التشخيص بالكامل")
                    }
                    confirmClear = false
                }) { Text("مسح", color = Color(0xFFB3261E)) }
            },
            dismissButton = { TextButton(onClick = { confirmClear = false }) { Text("إلغاء") } }
        )
    }
}

@Composable
private fun DiagnosticEventCard(
    event: DiagnosticEventEntity,
    expanded: Boolean,
    onToggle: () -> Unit,
    onCopy: () -> Unit,
    onDelete: () -> Unit
) {
    val levelColor = when (event.level) {
        "ERROR" -> Color(0xFFB3261E)
        "WARNING" -> Color(0xFF946200)
        "SUCCESS" -> Color(0xFF087F83)
        else -> Navy
    }
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        onClick = onToggle
    ) {
        Column(Modifier.padding(14.dp)) {
            Text(event.level, color = levelColor, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelMedium)
            Text(event.event, color = Navy, fontWeight = FontWeight.SemiBold)
            Text("\${formatTime(event.timestamp)}  •  \${event.category}", color = Muted, style = MaterialTheme.typography.bodySmall)
            if (expanded) {
                event.details?.let {
                    Spacer(Modifier.height(8.dp))
                    Text(it, color = Navy, style = MaterialTheme.typography.bodySmall)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = onCopy) { Text("نسخ") }
                    TextButton(onClick = onDelete) { Text("حذف", color = Color(0xFFB3261E)) }
                }
            }
        }
    }
}

private fun formatEvents(events: List<DiagnosticEventEntity>): String =
    events.sortedBy { it.timestamp }.joinToString(separator = "\n\n") { formatEvent(it) }

private fun formatEvent(event: DiagnosticEventEntity): String = buildString {
    append(formatTime(event.timestamp))
    append(" | ").append(event.level)
    append(" | ").append(event.category)
    append("\n").append(event.event)
    event.details?.let { append("\n").append(it) }
}

private fun formatTime(timestamp: Long): String =
    SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.getDefault()).format(Date(timestamp))
