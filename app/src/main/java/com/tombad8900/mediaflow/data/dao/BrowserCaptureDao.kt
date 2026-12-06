package com.tombad8900.mediaflow.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.tombad8900.mediaflow.data.entity.BrowserCaptureEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface BrowserCaptureDao {
    @Query("SELECT * FROM browser_captures ORDER BY savedAt DESC, id DESC LIMIT 500")
    fun observeRecent(): Flow<List<BrowserCaptureEntity>>

    @Query("SELECT * FROM browser_captures WHERE mediaUrl = :mediaUrl AND sourcePageUrl = :sourcePageUrl LIMIT 1")
    suspend fun findDuplicate(mediaUrl: String, sourcePageUrl: String): BrowserCaptureEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(capture: BrowserCaptureEntity): Long

    @Query("DELETE FROM browser_captures WHERE id NOT IN (SELECT id FROM browser_captures ORDER BY savedAt DESC, id DESC LIMIT 500)")
    suspend fun trimToLatest500()

    @Query("UPDATE browser_captures SET host = :host, mediaType = :mediaType, previousMediaUrl = CASE WHEN mediaUrl != :mediaUrl THEN mediaUrl ELSE previousMediaUrl END, mediaUrl = :mediaUrl, headersJson = :headersJson, savedAt = :savedAt WHERE id = :captureId")
    suspend fun updateById(captureId: Long, host: String, mediaType: String, mediaUrl: String, headersJson: String, savedAt: Long)

    @Query("DELETE FROM browser_captures WHERE id = :captureId")
    suspend fun deleteById(captureId: Long)

    @Transaction
    suspend fun saveAndTrim(capture: BrowserCaptureEntity): Long {
        val existing = findDuplicate(capture.mediaUrl, capture.sourcePageUrl)
        val id = insert(capture.copy(id = existing?.id ?: 0))
        trimToLatest500()
        return id
    }
}
