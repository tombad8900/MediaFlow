package com.tombad8900.mediaflow.data

import androidx.room.withTransaction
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
import com.tombad8900.mediaflow.scanner.StaticWebsiteScanner
import com.tombad8900.mediaflow.scanner.WebsiteScanResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext

/**
 * App-facing data boundary. UI and scanning features use this repository
 * instead of accessing Room directly.
 */
class MediaFlowRepository(private val database: MediaFlowDatabase) {
    private val sourceDao: WebsiteSourceDao = database.websiteSourceDao()

    val titles: MediaTitleDao = database.mediaTitleDao()
    val episodes: EpisodeDao = database.episodeDao()
    val sourceTitles: SourceTitleDao = database.sourceTitleDao()
    val players: MediaPlayerDao = database.mediaPlayerDao()
    val scanHistory: ScanHistoryDao = database.scanHistoryDao()

    fun observeSources(): Flow<List<WebsiteSourceEntity>> = sourceDao.observeAll()

    /** Returns false when another source already uses the same URL. */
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

    /**
     * Runs one bounded static scan and stores discovered title pages and source links.
     * A failed scan is recorded before the original exception is rethrown to the UI.
     */
    suspend fun scanSource(
        sourceId: Long,
        scanner: StaticWebsiteScanner = StaticWebsiteScanner()
    ): WebsiteScanResult {
        val source = sourceDao.findById(sourceId)
            ?: throw IllegalArgumentException("الموقع غير موجود.")
        if (!source.isEnabled) throw IllegalStateException("فعّل الموقع قبل بدء الفحص.")

        val startedAt = System.currentTimeMillis()
        val historyId = scanHistory.insert(
            ScanHistoryEntity(
                sourceId = sourceId,
                startedAt = startedAt,
                status = "running"
            )
        )
        sourceDao.updateScanState(sourceId, startedAt, "running", null)

        try {
            val result = withContext(Dispatchers.IO) {
                scanner.scan(source.url)
            }

            database.withTransaction {
                result.discovered.forEach { item ->
                    val existing = titles.findByPageUrl(item.pageUrl)
                    val titleId = titles.upsert(
                        MediaTitleEntity(
                            id = existing?.id ?: 0,
                            title = item.title,
                            normalizedTitle = item.normalizedTitle,
                            contentType = item.contentType,
                            pageUrl = item.pageUrl,
                            posterUrl = item.posterUrl ?: existing?.posterUrl,
                            description = item.description ?: existing?.description,
                            releaseYear = item.releaseYear ?: existing?.releaseYear,
                            createdAt = existing?.createdAt ?: System.currentTimeMillis(),
                            updatedAt = System.currentTimeMillis()
                        )
                    )
                    sourceTitles.link(SourceTitleCrossRef(sourceId = sourceId, mediaTitleId = titleId))
                }
            }

            val status = if (result.pagesSkipped > 0) "partial" else "success"
            val finishedAt = System.currentTimeMillis()
            scanHistory.finish(
                historyId,
                finishedAt,
                status,
                result.discovered.size,
                if (result.pagesSkipped > 0) "تعذر فحص بعض الصفحات أو تم تجاوزها." else null
            )
            sourceDao.updateScanState(
                sourceId,
                finishedAt,
                status,
                if (result.pagesSkipped > 0) "تعذر فحص بعض الصفحات أو تم تجاوزها." else null
            )
            return result
        } catch (error: Exception) {
            val finishedAt = System.currentTimeMillis()
            val message = error.message?.take(500) ?: "حدث خطأ غير معروف أثناء الفحص."
            scanHistory.finish(historyId, finishedAt, "failed", 0, message)
            sourceDao.updateScanState(sourceId, finishedAt, "failed", message)
            throw error
        }
    }
}
