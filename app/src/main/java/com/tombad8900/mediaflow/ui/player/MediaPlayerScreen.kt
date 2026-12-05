package com.tombad8900.mediaflow.ui.player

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
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.tombad8900.mediaflow.data.MediaFlowRepository
import com.tombad8900.mediaflow.data.entity.MediaTitleEntity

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
    val playable = players.filter { !it.mediaUrl.isNullOrBlank() }

    val exoPlayer = remember(title.id) { ExoPlayer.Builder(context).build() }
    DisposableEffect(exoPlayer) {
        onDispose { exoPlayer.release() }
    }
    LaunchedEffect(selectedUrl) {
        val url = selectedUrl
        if (!url.isNullOrBlank()) {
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
            Text("اختبار مشغلات العمل", style = MaterialTheme.typography.titleLarge, color = Navy)
            OutlinedButton(onClick = onBack) { Text("رجوع") }
        }
        Spacer(Modifier.height(6.dp))
        Text(title.title, style = MaterialTheme.typography.titleMedium, color = Teal)
        Text("معرّف العمل: ${title.id}", style = MaterialTheme.typography.bodySmall, color = Muted)
        Spacer(Modifier.height(14.dp))

        if (selectedUrl != null) {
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
            OutlinedButton(onClick = { selectedUrl = null }) { Text("إيقاف التشغيل") }
            Spacer(Modifier.height(12.dp))
        }

        Text("الروابط المباشرة القابلة للاختبار (${playable.size})", style = MaterialTheme.typography.titleMedium, color = Navy)
        Spacer(Modifier.height(8.dp))
        if (playable.isEmpty()) {
            Text(
                "لا يوجد رابط فيديو مباشر محفوظ لهذا العمل. قد تكون النتائج صفحات مشغلات فقط، أو روابط مؤقتة أُخفيت لحماية بيانات الوصول.",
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
                        Text("رابط ${index + 1} • ${item.format ?: "غير معروف"}", color = Navy)
                        Text(item.mediaUrl.orEmpty(), color = Muted, style = MaterialTheme.typography.bodySmall)
                        Spacer(Modifier.height(8.dp))
                        Button(onClick = { selectedUrl = item.mediaUrl }) { Text("تشغيل واختبار") }
                    }
                }
            }
        }

        Spacer(Modifier.height(14.dp))
        Text("صفحات المشغلات المكتشفة (${players.count { it.mediaUrl == null && it.format == "embedded" }})", style = MaterialTheme.typography.titleMedium, color = Navy)
        Spacer(Modifier.height(6.dp))
        players.filter { it.mediaUrl == null }.forEach { item ->
            Card(
                modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White)
            ) {
                Column(Modifier.padding(12.dp)) {
                    Text("صفحة مشغل فقط — ليست رابط فيديو مباشر", color = Muted, style = MaterialTheme.typography.bodySmall)
                    Text(item.playerPageUrl, color = Navy, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}
