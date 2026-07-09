package com.camertrack.location_engine_poc.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.camertrack.location_engine_poc.data.local.entity.EventEntity
import com.camertrack.location_engine_poc.data.local.entity.SyncState

@Dao
interface EventDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEvent(event: EventEntity): Long

    @Query("SELECT * FROM events ORDER BY timestamp DESC")
    suspend fun getAllEvents(): List<EventEntity>

    @Query("SELECT * FROM events WHERE syncState = :syncState")
    suspend fun getEventsBySyncState(syncState: SyncState): List<EventEntity>
    
    @Query("UPDATE events SET syncState = :newState WHERE id IN (:ids)")
    suspend fun updateSyncState(ids: List<Long>, newState: SyncState)
}
