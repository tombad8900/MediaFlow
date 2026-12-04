package com.tombad8900.mediaflow.data.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "diagnostic_events",
    indices = [Index(value = ["timestamp"]), Index(value = ["level"]), Index(value = ["category"])]
)
data class DiagnosticEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestamp: Long = System.currentTimeMillis(),
    val level: String,
    val category: String,
    val event: String,
    val details: String? = null
)
