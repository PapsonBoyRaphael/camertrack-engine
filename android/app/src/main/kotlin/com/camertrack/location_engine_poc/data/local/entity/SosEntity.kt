package com.camertrack.location_engine_poc.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "sos_alerts")
data class SosEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sessionId: String?,
    val timestamp: Long,
    val latitude: Double?,
    val longitude: Double?,
    val accuracy: Float?,
    val severity: SosSeverity = SosSeverity.CRITICAL,
    val syncState: SyncState = SyncState.PENDING,
    val retryCount: Int = 0,
    val lastRetryAt: Long? = null,
    val firstRetryAt: Long? = null,
    val createdAt: Long = System.currentTimeMillis()
)
