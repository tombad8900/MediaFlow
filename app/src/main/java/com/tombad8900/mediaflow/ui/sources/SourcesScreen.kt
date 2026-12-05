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
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.tombad8900.mediaflow.data.MediaFlowRepository
import com.tombad8900.mediaflow.data.entity.WebsiteSourceEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.delay
import com.tombad8900.mediaflow.data.PlayerBatchController
import com.tombad8900.mediaflow.scanner.PlayerExtractionEngine
import android.widget.Toast
import androidx.compose.ui.platform.LocalContext
import kotlin.math.max

private val Teal = Color(0xFF087F83)
private val Navy = Color(0xFF142536)
private val Muted = Color(0xFF687887)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SourcesScreen(repository: MediaFlowRepository, appScope: CoroutineScope) {
    val context = LocalContext.current
    val sources by repository.observeSources().collectAsState(initial = emptyList())
    val titles by repository.observeTitles().collectAsState(initial = emptyList())
    val histories by remember(sources) { sources.associate { it.id to repository.observeScanHistory(it.id) } }
    . let { kotlinx.coroutines.flow.combine(it.values.toList()) { arrays -> arrays.flatMap { it as List<Any> } } }
    // source-management composable content omitted
}
