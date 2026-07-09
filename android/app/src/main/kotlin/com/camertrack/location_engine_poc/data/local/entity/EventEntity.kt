package com.camertrack.location_engine_poc.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "events")
data class EventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestamp: Long,
    val level: EventLevel,
    val message: String,
    val source: String,
    val sessionId: String?,
    val createdAt: Long,
    val syncState: SyncState
)
