package com.tombad8900.mediaflow.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import com.tombad8900.mediaflow.data.entity.EpisodeEntity
import com.tombad8900.mediaflow.data.entity.MediaPlayerEntity
import com.tombad8900.mediaflow.data.entity.MediaTitleEntity
import com.tombad8900.mediaflow.data.entity.ScanHistoryEntity
import com.tombad8900.mediaflow.data.entity.SourceTitleCrossRef
import com.tombad8900.mediaflow.data.entity.WebsiteSourceEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface WebsiteSourceDao {
    @Query("SELECT * FROM website_sources ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<WebsiteSourceEntity>>

    @Query("SELECT * FROM website_sources WHERE id = :sourceId LIMIT 1")
    suspend fun findById(sourceId: Long): WebsiteSourceEntity?

    @Query("SELECT * FROM website_sources WHERE url = :url LIMIT 1")
    suspend fun findByUrl(url: String): WebsiteSourceEntity?

    @Upsert
    suspend fun upsert(source: WebsiteSourceEntity): Long

    @Query("UPDATE website_sources SET isEnabled = :enabled WHERE id = :sourceId")
    suspend fun setEnabled(sourceId: Long, enabled: Boolean)

    @Query("UPDATE website_sources SET lastScanAt = :scannedAt, lastScanStatus = :status, lastScanError = :error WHERE id = :sourceId")
    suspend fun updateScanState(sourceId: Long, scannedAt: Long, status: String, error: String?)

    @Query("DELETE FROM website_sources WHERE id = :sourceId")
    suspend fun deleteById(sourceId: Long)

    @Query("""
        DELETE FROM media_titles
        WHERE id NOT IN (SELECT mediaTitleId FROM source_titles)
    """)
    suspend fun deleteOrphanedTitles()

    @Transaction
    suspend fun deleteSourceAndOrphanedTitles(sourceId: Long) {
        deleteById(sourceId)
        deleteOrphanedTitles()
    }
}

@Dao
interface MediaTitleDao {
    @Query("SELECT * FROM media_titles ORDER BY updatedAt DESC")
    fun observeAll(): Flow<List<MediaTitleEntity>>

    @Query("""
        SELECT * FROM media_titles
        WHERE (:type IS NULL OR contentType = :type)
          AND (title LIKE '%' || :query || '%' OR normalizedTitle LIKE '%' || :query || '%')
        ORDER BY updatedAt DESC
    """)
    fun search(query: String, type: String?): Flow<List<MediaTitleEntity>>

    @Query("SELECT * FROM media_titles WHERE id = :titleId LIMIT 1")
    fun observeById(titleId: Long): Flow<MediaTitleEntity?>

    @Query("SELECT * FROM media_titles WHERE pageUrl = :pageUrl LIMIT 1")
    suspend fun findByPageUrl(pageUrl: String): MediaTitleEntity?

    @Query("SELECT * FROM media_titles WHERE pageUrl IS NOT NULL ORDER BY updatedAt DESC")
    suspend fun findAllWithPageUrl(): List<MediaTitleEntity>

    @Query("""
        SELECT mt.* FROM media_titles mt
        INNER JOIN source_titles st ON st.mediaTitleId = mt.id
        WHERE st.sourceId = :sourceId AND mt.pageUrl IS NOT NULL
        ORDER BY CASE WHEN mt.contentType IN ('movie', 'episode') THEN 0 ELSE 1 END, mt.updatedAt DESC, mt.id DESC
        LIMIT 1
    """)
    suspend fun findLatestForSource(sourceId: Long): MediaTitleEntity?

    @Upsert
    suspend fun upsert(title: MediaTitleEntity): Long

    @Query("DELETE FROM media_titles WHERE id = :titleId")
    suspend fun deleteById(titleId: Long)
}

@Dao
interface EpisodeDao {
    @Query("""
        SELECT * FROM episodes
        WHERE mediaTitleId = :titleId
        ORDER BY seasonNumber, episodeNumber
    """)
    fun observeForTitle(titleId: Long): Flow<List<EpisodeEntity>>

    @Query("SELECT * FROM episodes WHERE mediaTitleId = :titleId ORDER BY seasonNumber, episodeNumber")
    suspend fun findForTitle(titleId: Long): List<EpisodeEntity>

    @Upsert
    suspend fun upsert(episode: EpisodeEntity): Long
}

@Dao
interface SourceTitleDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun link(sourceTitle: SourceTitleCrossRef)

    @Query("SELECT * FROM source_titles WHERE mediaTitleId = :titleId")
    fun observeSourcesForTitle(titleId: Long): Flow<List<SourceTitleCrossRef>>

    @Query("SELECT * FROM source_titles WHERE mediaTitleId = :titleId")
    suspend fun findSourcesForTitle(titleId: Long): List<SourceTitleCrossRef>
}

@Dao
interface MediaPlayerDao {
    @Query("""
        SELECT * FROM media_players
        WHERE mediaTitleId = :titleId
        ORDER BY discoveredAt DESC
    """)
    fun observeForTitle(titleId: Long): Flow<List<MediaPlayerEntity>>

    @Query("SELECT * FROM media_players WHERE mediaTitleId = :titleId ORDER BY discoveredAt DESC")
    suspend fun findForTitle(titleId: Long): List<MediaPlayerEntity>

    @Query("SELECT * FROM media_players WHERE sourceId = :sourceId AND mediaTitleId = :titleId AND playerPageUrl = :pageUrl AND mediaUrl IS :mediaUrl LIMIT 1")
    suspend fun findDuplicate(sourceId: Long, titleId: Long, pageUrl: String, mediaUrl: String?): MediaPlayerEntity?

    @Upsert
    suspend fun upsert(player: MediaPlayerEntity): Long

    @Query("DELETE FROM media_players WHERE id = :playerId")
    suspend fun deleteById(playerId: Long)
}

@Dao
interface ScanHistoryDao {
    @Query("""
        SELECT * FROM scan_history
        WHERE sourceId = :sourceId
        ORDER BY startedAt DESC
    """)
    fun observeForSource(sourceId: Long): Flow<List<ScanHistoryEntity>>

    @Insert
    suspend fun insert(record: ScanHistoryEntity): Long

    @Query("UPDATE scan_history SET finishedAt = :finishedAt, status = :status, discoveredCount = :count, errorMessage = :error WHERE id = :recordId")
    suspend fun finish(recordId: Long, finishedAt: Long, status: String, count: Int, error: String?)
}
