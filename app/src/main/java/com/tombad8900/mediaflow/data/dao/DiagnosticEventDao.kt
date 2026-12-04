package com.tombad8900.mediaflow.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import com.tombad8900.mediaflow.data.entity.DiagnosticEventEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface DiagnosticEventDao {
    @Query("SELECT * FROM diagnostic_events ORDER BY timestamp DESC LIMIT 1000")
    fun observeRecent(): Flow<List<DiagnosticEventEntity>>

    @Insert
    suspend fun insert(event: DiagnosticEventEntity)

    @Query("DELETE FROM diagnostic_events WHERE id = :eventId")
    suspend fun deleteById(eventId: Long)

    @Query("DELETE FROM diagnostic_events")
    suspend fun deleteAll()

    @Query("DELETE FROM diagnostic_events WHERE id NOT IN (SELECT id FROM diagnostic_events ORDER BY timestamp DESC LIMIT 5000)")
    suspend fun trimToLatest5000()
}
