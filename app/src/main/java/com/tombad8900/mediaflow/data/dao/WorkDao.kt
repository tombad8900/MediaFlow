package com.tombad8900.mediaflow.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Upsert
import com.tombad8900.mediaflow.data.entity.WorkEntity
import com.tombad8900.mediaflow.data.entity.WorkEpisodeEntity
import com.tombad8900.mediaflow.data.entity.WorkServerEntity
import kotlinx.coroutines.flow.Flow

/** Works added by URL, their servers, and their episodes. */
@Dao
interface WorkDao {

    @Query("SELECT * FROM works ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<WorkEntity>>

    @Query("SELECT * FROM works WHERE url = :url LIMIT 1")
    suspend fun findByUrl(url: String): WorkEntity?

    @Query("SELECT * FROM works WHERE id = :workId LIMIT 1")
    suspend fun findById(workId: Long): WorkEntity?

    @Upsert
    suspend fun upsertWork(work: WorkEntity): Long

    @Query("SELECT * FROM work_servers WHERE workId = :workId ORDER BY position ASC")
    fun observeServers(workId: Long): Flow<List<WorkServerEntity>>

    @Query("SELECT * FROM work_servers WHERE workId = :workId ORDER BY position ASC")
    suspend fun serversFor(workId: Long): List<WorkServerEntity>

    @Query("DELETE FROM work_servers WHERE workId = :workId")
    suspend fun clearServers(workId: Long)

    @Insert
    suspend fun insertServers(servers: List<WorkServerEntity>)

    @Query("SELECT * FROM work_episodes WHERE workId = :workId ORDER BY position ASC")
    suspend fun episodesFor(workId: Long): List<WorkEpisodeEntity>

    @Query("DELETE FROM work_episodes WHERE workId = :workId")
    suspend fun clearEpisodes(workId: Long)

    @Insert
    suspend fun insertEpisodes(episodes: List<WorkEpisodeEntity>)

    @Query("DELETE FROM works WHERE id = :workId")
    suspend fun deleteWork(workId: Long)
}
