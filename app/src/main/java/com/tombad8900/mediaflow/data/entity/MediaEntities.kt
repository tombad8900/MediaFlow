package com.tombad8900.mediaflow.data.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "website_sources",
    indices = [Index(value = ["url"], unique = true)]
)
data class WebsiteSourceEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val url: String,
    val isEnabled: Boolean = true,
    val createdAt: Long = System.currentTimeMillis(),
    val lastScanAt: Long? = null,
    val lastScanStatus: String? = null,
    val lastScanError: String? = null
)

@Entity(
    tableName = "media_titles",
    indices = [Index(value = ["contentType"]), Index(value = ["normalizedTitle"])]
)
data class MediaTitleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val normalizedTitle: String,
    val contentType: String,
    val pageUrl: String? = null,
    val posterUrl: String? = null,
    val description: String? = null,
    val releaseYear: Int? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "episodes",
    foreignKeys = [
        ForeignKey(
            entity = MediaTitleEntity::class,
            parentColumns = ["id"],
            childColumns = ["mediaTitleId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["mediaTitleId"]),
        Index(value = ["mediaTitleId", "seasonNumber", "episodeNumber"], unique = true)
    ]
)
data class EpisodeEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val mediaTitleId: Long,
    val seasonNumber: Int,
    val episodeNumber: Int,
    val title: String? = null,
    val pageUrl: String? = null,
    val description: String? = null
)

@Entity(
    tableName = "source_titles",
    primaryKeys = ["sourceId", "mediaTitleId"],
    foreignKeys = [
        ForeignKey(
            entity = WebsiteSourceEntity::class,
            parentColumns = ["id"],
            childColumns = ["sourceId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = MediaTitleEntity::class,
            parentColumns = ["id"],
            childColumns = ["mediaTitleId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["mediaTitleId"])]
)
data class SourceTitleCrossRef(
    val sourceId: Long,
    val mediaTitleId: Long
)

@Entity(
    tableName = "media_players",
    foreignKeys = [
        ForeignKey(
            entity = WebsiteSourceEntity::class,
            parentColumns = ["id"],
            childColumns = ["sourceId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = MediaTitleEntity::class,
            parentColumns = ["id"],
            childColumns = ["mediaTitleId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = EpisodeEntity::class,
            parentColumns = ["id"],
            childColumns = ["episodeId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["sourceId"]),
        Index(value = ["mediaTitleId"]),
        Index(value = ["episodeId"])
    ]
)
data class MediaPlayerEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sourceId: Long,
    val mediaTitleId: Long,
    val episodeId: Long? = null,
    val playerPageUrl: String,
    val mediaUrl: String? = null,
    val format: String? = null,
    /** Content-Length of a direct media file when the extractor probed it. */
    val sizeBytes: Long? = null,
    val discoveredAt: Long = System.currentTimeMillis(),
    val extractionStatus: String = if (mediaUrl != null) "direct_media" else "player_page",
    val failureReason: String? = null
)

@Entity(
    tableName = "scan_history",
    foreignKeys = [
        ForeignKey(
            entity = WebsiteSourceEntity::class,
            parentColumns = ["id"],
            childColumns = ["sourceId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["sourceId", "startedAt"])]
)
data class ScanHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sourceId: Long,
    val startedAt: Long,
    val finishedAt: Long? = null,
    val status: String,
    val discoveredCount: Int = 0,
    val errorMessage: String? = null
)
