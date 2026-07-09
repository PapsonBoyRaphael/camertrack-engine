package com.camertrack.location_engine_poc.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "tracking_sessions")
data class TrackingSessionEntity(
    @PrimaryKey val id: String, // UUID pour correspondre avec LocationEntity.sessionId
    val startTime: Long,
    val endTime: Long?,
    val deviceId: String?,
    val reason: String?,
    val status: SessionStatus,
    val syncState: SyncState
)
