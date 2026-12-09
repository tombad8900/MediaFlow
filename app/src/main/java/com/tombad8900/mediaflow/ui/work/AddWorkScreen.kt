package com.tombad8900.mediaflow.ui.work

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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.tombad8900.mediaflow.data.MediaFlowRepository
import com.tombad8900.mediaflow.data.entity.WorkServerEntity
import com.tombad8900.mediaflow.scanner.WorkExtraction
import com.tombad8900.mediaflow.scanner.WorkPageExtractor
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch

private val Navy = Color(0xFF142536)
private val Teal = Color(0xFF087F83)
private val Muted = Color(0xFF687887)

/**
 * Add one work by its page URL: the app reads that page's own server list,
 * opens the servers in the page's order, and shows which one actually played.
 */
@Composable
fun AddWorkScreen(repository: MediaFlowRepository) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var url by rememberSaveable { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<WorkExtraction?>(null) }
    var failure by remember { mutableStateOf<String?>(null) }

    val works by repository.works.observeAll().collectAsState(initial = emptyList())
    val latest = works.firstOrNull()
    val serversFlow = remember(latest?.id) {
        latest?.let { repository.works.observeServers(it.id) } ?: flowOf(emptyList<WorkServerEntity>())
    }
    val servers by serversFlow.collectAsState(initial = emptyList())

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 20.dp)
    ) {
        Text("إضافة برابط العمل", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = Navy)
        Spacer(Modifier.height(6.dp))
        Text(
            "الصق رابط صفحة العمل. يقرأ التطبيق سيرفرات الصفحة نفسها ثم يجرّبها بالترتيب.",
            style = MaterialTheme.typography.bodyMedium,
            color = Muted
        )
        Spacer(Modifier.height(14.dp))
        OutlinedTextField(
            value = url,
            onValueChange = { url = it.trim() },
            modifier = Modifier.fillMaxWidth(),
            singleLine = false,
            maxLines = 3,
            shape = RoundedCornerShape(16.dp),
            placeholder = { Text("https://...") },
            label = { Text("رابط صفحة العمل") }
        )
        Spacer(Modifier.height(12.dp))
        Button(
            onClick = {
                val target = url.trim()
                if (target.isBlank()) return@Button
                busy = true
                failure = null
                result = null
                scope.launch {
                    val outcome = runCatching {
                        repository.extractWorkByUrl(WorkPageExtractor(context.applicationContext), target)
                    }
                    busy = false
                    outcome.onSuccess { result = it }.onFailure { failure = it.message ?: it::class.java.simpleName }
                }
            },
            enabled = url.isNotBlank() && !busy,
            shape = RoundedCornerShape(14.dp)
        ) { Text(if (busy) "جارٍ الفحص..." else "استخراج المشغلات") }

        failure?.let {
            Spacer(Modifier.height(12.dp))
            Text("تعذّر إكمال الفحص: $it", color = Color(0xFFB3261E), style = MaterialTheme.typography.bodyMedium)
        }

        result?.let { extraction ->
            Spacer(Modifier.height(18.dp))
            ResultCard(extraction)
        }

        if (servers.isNotEmpty()) {
            Spacer(Modifier.height(18.dp))
            Text("سيرفرات آخر عمل", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = Navy)
            Spacer(Modifier.height(8.dp))
            servers.forEach { server -> ServerRow(server) }
        }

        if (works.size > 1) {
            Spacer(Modifier.height(18.dp))
            Text("الأعمال المضافة (${works.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = Navy)
            Spacer(Modifier.height(8.dp))
            works.drop(1).take(10).forEach { work ->
                Text("• ${work.title.take(70)}", color = Muted, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
private fun ResultCard(extraction: WorkExtraction) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White)
    ) {
        Column(Modifier.padding(14.dp)) {
            Text(extraction.title.ifBlank { extraction.pageUrl }.take(90), color = Navy, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(6.dp))
            Text(
                "السيرفرات: ${extraction.serversFound} • جُرّب: ${extraction.serversTried}",
                color = Muted,
                style = MaterialTheme.typography.bodySmall
            )
            Spacer(Modifier.height(4.dp))
            if (extraction.playedPosition > 0) {
                Text(
                    "يعمل: ${extraction.playedLabel} (رقم ${extraction.playedPosition})",
                    color = Teal,
                    style = MaterialTheme.typography.bodyMedium
                )
                val stream = extraction.streamUrl
                Text(
                    if (stream.isNullOrBlank()) "التُقط البث ويعمل الآن، ورابطه مؤقت." else "رابط البث: $stream",
                    color = Muted,
                    style = MaterialTheme.typography.bodySmall
                )
            } else {
                Text("لم يعمل أي سيرفر: لم يُرصد أي طلب بث.", color = Color(0xFFB3261E), style = MaterialTheme.typography.bodyMedium)
            }
            if (extraction.episodes.isNotEmpty()) {
                Spacer(Modifier.height(6.dp))
                Text(
                    "صفحة مسلسل: ${extraction.episodes.size} حلقة. " +
                        (extraction.extractedFromEpisode?.let { "تم الفحص من الحلقة الأولى فقط." } ?: ""),
                    color = Muted,
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
    }
}

@Composable
private fun ServerRow(server: WorkServerEntity) {
    Card(
        modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White)
    ) {
        Column(Modifier.padding(12.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("${server.position}.", color = Muted)
                Text(server.label.ifBlank { server.url.take(40) }, color = Navy, fontWeight = FontWeight.Medium)
                Spacer(Modifier.weight(1f))
                Text(
                    if (server.played) "يعمل" else "فشل",
                    color = if (server.played) Teal else Muted,
                    style = MaterialTheme.typography.bodySmall
                )
            }
            server.streamUrl?.let {
                Spacer(Modifier.height(4.dp))
                Text(it, color = Muted, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}
