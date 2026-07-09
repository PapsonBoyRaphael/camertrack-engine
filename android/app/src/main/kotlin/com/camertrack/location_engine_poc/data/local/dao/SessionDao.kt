package com.camertrack.location_engine_poc.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.camertrack.location_engine_poc.data.local.entity.TrackingSessionEntity
import com.camertrack.location_engine_poc.data.local.entity.SyncState

@Dao
interface SessionDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSession(session: TrackingSessionEntity)

    @Update
    suspend fun updateSession(session: TrackingSessionEntity)

    @Query("SELECT * FROM tracking_sessions WHERE id = :sessionId")
    suspend fun getSessionById(sessionId: String): TrackingSessionEntity?

    @Query("SELECT * FROM tracking_sessions ORDER BY startTime DESC")
    suspend fun getAllSessions(): List<TrackingSessionEntity>

    @Query("SELECT * FROM tracking_sessions WHERE syncState = :syncState")
    suspend fun getSessionsBySyncState(syncState: SyncState): List<TrackingSessionEntity>
}
