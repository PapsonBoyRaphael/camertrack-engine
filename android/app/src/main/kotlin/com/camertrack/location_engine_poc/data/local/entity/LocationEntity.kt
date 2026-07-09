package com.camertrack.location_engine_poc.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "locations")
data class LocationEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val latitude: Double,
    val longitude: Double,
    val accuracy: Float,
    val altitude: Double,
    val speed: Float,
    val bearing: Float,
    val timestamp: Long,
    val sessionId: String?,
    val createdAt: Long,
    val syncState: SyncState,
    val source: String,
    // Sprint 5 : suivi des tentatives de synchronisation
    val retryCount: Int = 0,
    val lastRetryAt: Long? = null,
    /** Horodatage de la première tentative. Permet de mesurer l'ancienneté d'un blocage. */
    val firstRetryAt: Long? = null
)
