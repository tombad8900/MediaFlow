package com.tombad8900.mediaflow.data

import android.content.Context
import androidx.room.withTransaction
import com.tombad8900.mediaflow.data.dao.DiagnosticEventDao
import com.tombad8900.mediaflow.data.dao.EpisodeDao
import com.tombad8900.mediaflow.data.dao.MediaPlayerDao
import com.tombad8900.mediaflow.data.dao.MediaTitleDao
import com.tombad8900.mediaflow.data.dao.ScanHistoryDao
import com.tombad8900.mediaflow.data.dao.SourceTitleDao
import com.tombad8900.mediaflow.data.dao.WebsiteSourceDao
import com.tombad8900.mediaflow.data.entity.DiagnosticEventEntity
import com.tombad8900.mediaflow.data.entity.EpisodeEntity
import com.tombad8900.mediaflow.data.entity.MediaPlayerEntity
import com.tombad8900.mediaflow.data.entity.MediaTitleEntity
import com.tombad8900.mediaflow.data.entity.ScanHistoryEntity
import com.tombad8900.mediaflow.data.entity.SourceTitleCrossRef
import com.tombad8900.mediaflow.data.entity.WebsiteSourceEntity
import com.tombad8900.mediaflow.diagnostics.DiagnosticLogger
import com.tombad8900.mediaflow.scanner.DiscoveredMedia
import com.tombad8900.mediaflow.scanner.PlayerCandidate
import com.tombad8900.mediaflow.scanner.PlayerExtractionEngine
import com.tombad8900.mediaflow.scanner.StaticWebsiteScanner
import com.tombad8900.mediaflow.scanner.WebsiteScanResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.text.Normalizer

class MediaFlowRepository(
    private val database: MediaFlowDatabase,
    private val sourceDao: WebsiteSourceDao,
    private val titles: MediaTitleDao,
    private val episodes: EpisodeDao,
    private val sourceTitles: SourceTitleDao,
    val players: MediaPlayerDao,
    private val scanHistory: ScanHistoryDao,
    private val diagnosticEvents: DiagnosticEventDao
) {
    fun observeSources(): Flow<List<WebsiteSourceEntity>> = sourceDao.observeAll()
    fun observeTitles(): Flow<List<MediaTitleEntity>> = titles.observeAll()
    fun observeDiagnosticEvents(): Flow<List<DiagnosticEventEntity>> = diagnosticEvents.observeLatest()

