package com.tombad8900.mediaflow.data

import com.tombad8900.mediaflow.data.dao.EpisodeDao
import com.tombad8900.mediaflow.data.dao.MediaPlayerDao
import com.tombad8900.mediaflow.data.dao.MediaTitleDao
import com.tombad8900.mediaflow.data.dao.ScanHistoryDao
import com.tombad8900.mediaflow.data.dao.SourceTitleDao
import com.tombad8900.mediaflow.data.dao.WebsiteSourceDao
import com.tombad8900.mediaflow.data.entity.EpisodeEntity
import com.tombad8900.mediaflow.data.entity.MediaPlayerEntity
import com.tombad8900.mediaflow.data.entity.MediaTitleEntity
import com.tombad8900.mediaflow.data.entity.ScanHistoryEntity
import com.tombad8900.mediaflow.data.entity.SourceTitleCrossRef
import com.tombad8900.mediaflow.data.entity.WebsiteSourceEntity
import kotlinx.coroutines.flow.Flow

/**
 * App-facing data boundary. UI and scanning features should use this repository
 * instead of accessing Room directly.
 */
class MediaFlowRepository(database: MediaFlowDatabase) {
    private val sourceDao: WebsiteSourceDao = database.websiteSourceDao()

    val titles: MediaTitleDao = database.mediaTitleDao()
    val episodes: EpisodeDao = database.episodeDao()
    val sourceTitles: SourceTitleDao = database.sourceTitleDao()
    val players: MediaPlayerDao = database.mediaPlayerDao()
    val scanHistory: ScanHistoryDao = database.scanHistoryDao()

    fun observeSources(): Flow<List<WebsiteSourceEntity>> = sourceDao.observeAll()

    /**
     * Returns false when another source already uses the same URL.
     */
    suspend fun saveSource(source: WebsiteSourceEntity): Boolean {
        val existing = sourceDao.findByUrl(source.url)
        if (existing != null && existing.id != source.id) return false
        sourceDao.upsert(source)
        return true
    }

    suspend fun setSourceEnabled(sourceId: Long, enabled: Boolean) {
        sourceDao.setEnabled(sourceId, enabled)
    }

    suspend fun deleteSource(sourceId: Long) {
        sourceDao.deleteSourceAndOrphanedTitles(sourceId)
    }
}
