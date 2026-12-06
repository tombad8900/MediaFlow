package com.tombad8900.mediaflow.data.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/** Independent, user-saved browser capture; intentionally has no source/title foreign key. */
@Entity(
    tableName = "browser_captures",
    indices = [
        Index(value = ["mediaUrl", "sourcePageUrl"], unique = true),
        Index(value = ["savedAt"])
    ]
)
data class BrowserCaptureEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val host: String,
    val mediaType: String,
    val mediaUrl: String,
    val previousMediaUrl: String? = null,
    val sourcePageUrl: String,
    val headersJson: String,
    val savedAt: Long = System.currentTimeMillis()
)
