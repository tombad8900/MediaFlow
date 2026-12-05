package com.tombad8900.mediaflow.data

import android.content.Context
import com.tombad8900.mediaflow.scanner.PlayerExtractionEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/**
 * Rate-limited background batch that extracts players for every saved title,
 * with pause/resume/cancel and a live progress counter. Runs on an internal
 * scope so it continues while the user navigates inside the app.
 */
object PlayerBatchController {
    private const val RATE_LIMIT_MS = 3_000L

    data class BatchState(
        val running: Boolean = false,
        val paused: Boolean = false,
        val total: Int = 0,
        val processed: Int = 0,
        val succeeded: Int = 0,
        val noPlayers: Int = 0,
        val failed: Int = 0,
        val currentTitle: String? = null,
        val lastFile: String? = null,
        val finished: Boolean = false,
        val cancelled: Boolean = false
    )

    private val _state = MutableStateFlow(BatchState())
    val state: StateFlow<BatchState> = _state

    @Volatile private var pauseRequested = false
    @Volatile private var cancelRequested = false
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun start(context: Context, repository: MediaFlowRepository) {
        if (_state.value.running) return
        pauseRequested = false
        cancelRequested = false
        val appContext = context.applicationContext
        scope.launch {
            val engine = PlayerExtractionEngine(appContext)
            val titles = repository.titlesWithPageUrl()
            _state.value = BatchState(running = true, total = titles.size)
            repository.logDiagnostic(
                "INFO", "PLAYER_BATCH", "بدأ استخراج مشغلات كل الأعمال",
                "total=${titles.size}; rateLimitMs=$RATE_LIMIT_MS"
            )
            var processed = 0
            var succeeded = 0
            var noPlayers = 0
            var failed = 0
            for (title in titles) {
                while (pauseRequested && !cancelRequested) delay(500)
                if (cancelRequested) break
                _state.value = _state.value.copy(currentTitle = title.title)
                try {
                    val sourceId = repository.firstSourceIdForTitle(title.id)
                    if (sourceId == null) {
                        failed++
                        repository.logDiagnostic(
                            "WARNING", "PLAYER_BATCH", "عمل بلا موقع مرتبط", "titleId=${title.id}"
                        )
                    } else {
                        val summary = repository.extractPlayersForTitle(appContext, engine, title, sourceId)
                        if (summary.directMediaSaved > 0) succeeded++ else noPlayers++
                        _state.value = _state.value.copy(lastFile = summary.filePath)
                    }
                } catch (error: Exception) {
                    failed++
                    repository.logDiagnostic(
                        "ERROR", "PLAYER_BATCH", "فشل استخراج عمل",
                        "titleId=${title.id}; exception=${error::class.java.simpleName}; " +
                            "message=${error.message?.take(300)}"
                    )
                }
                processed++
                _state.value = _state.value.copy(
                    processed = processed, succeeded = succeeded, noPlayers = noPlayers, failed = failed
                )
                if (!cancelRequested) delay(RATE_LIMIT_MS)
            }
            val cancelled = cancelRequested
            _state.value = _state.value.copy(
                running = false, paused = false, finished = !cancelled,
                cancelled = cancelled, currentTitle = null
            )
            repository.logDiagnostic(
                if (cancelled) "WARNING" else "SUCCESS", "PLAYER_BATCH",
                if (cancelled) "أُلغي استخراج الدفعة" else "اكتمل استخراج الدفعة",
                "processed=$processed; withDirectMedia=$succeeded; playerPagesOnlyOrNone=$noPlayers; failed=$failed; total=${titles.size}"
            )
        }
    }

    fun pause() {
        if (_state.value.running) {
            pauseRequested = true
            _state.value = _state.value.copy(paused = true)
        }
    }

    fun resume() {
        pauseRequested = false
        _state.value = _state.value.copy(paused = false)
    }

    fun cancel() {
        cancelRequested = true
        pauseRequested = false
    }
}
