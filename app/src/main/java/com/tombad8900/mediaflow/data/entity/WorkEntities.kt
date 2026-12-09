package com.tombad8900.mediaflow.data.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * One work added directly by its URL: a movie page, or a series page.
 *
 * This is the direct route, separate from a scanned site: the user pastes one
 * work page and the app reads that page's own server list.
 */
@Entity(
    tableName = "works",
    indices = [Index(value = ["url"], unique = true)]
)
data class WorkEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val url: String,
    val title: String,
    /** "movie" or "series". */
    val contentType: String,
    val createdAt: Long = System.currentTimeMillis(),
    val lastExtractAt: Long? = null
)

/** One server a work page listed, and what happened when the app opened it. */
@Entity(
    tableName = "work_servers",
    foreignKeys = [
        ForeignKey(
            entity = WorkEntity::class,
            parentColumns = ["id"],
            childColumns = ["workId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["workId"])]
)
data class WorkServerEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val workId: Long,
    /** 1-based position in the page's own list; the primary server is 1. */
    val position: Int,
    val label: String,
    val url: String,
    /** True only when a stream request was actually seen for this server. */
    val played: Boolean = false,
    /** The stream address that was seen, redacted by the same rule as every other link. */
    val streamUrl: String? = null,
    val detail: String? = null,
    val updatedAt: Long = System.currentTimeMillis()
)

/** An episode link a series page carries. */
@Entity(
    tableName = "work_episodes",
    foreignKeys = [
        ForeignKey(
            entity = WorkEntity::class,
            parentColumns = ["id"],
            childColumns = ["workId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["workId"])]
)
data class WorkEpisodeEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val workId: Long,
    val position: Int,
    val label: String,
    val url: String
)
