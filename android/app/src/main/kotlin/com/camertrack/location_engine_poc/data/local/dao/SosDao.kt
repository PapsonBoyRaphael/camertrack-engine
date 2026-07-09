package com.camertrack.location_engine_poc.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import com.camertrack.location_engine_poc.data.local.entity.SosEntity

@Dao
interface SosDao {
    @Insert
    suspend fun insert(sos: SosEntity): Long

    @Query("""
        UPDATE sos_alerts 
        SET syncState = 'IN_PROGRESS' 
        WHERE id IN (
            SELECT id FROM sos_alerts 
            WHERE syncState = 'PENDING' 
            ORDER BY timestamp ASC 
            LIMIT :batchSize
        )
    """)
    suspend fun markNextBatchAsInProgress(batchSize: Int)

    @Query("SELECT * FROM sos_alerts WHERE syncState = 'IN_PROGRESS'")
    suspend fun getInProgressBatch(): List<SosEntity>

    @Query("UPDATE sos_alerts SET syncState = 'SYNCED' WHERE id IN (:ids)")
    suspend fun markAsSynced(ids: List<Long>)

    @Query("UPDATE sos_alerts SET syncState = 'FAILED' WHERE id IN (:ids)")
    suspend fun markAsFailed(ids: List<Long>)

    @Query("""
        UPDATE sos_alerts 
        SET syncState = 'PENDING' 
        WHERE syncState = 'IN_PROGRESS'
    """)
    suspend fun rollbackAllInProgressToPending()

    @Query("""
        UPDATE sos_alerts 
        SET syncState = 'PENDING' 
        WHERE id IN (:ids)
    """)
    suspend fun rollbackToPending(ids: List<Long>)

    @Query("""
        UPDATE sos_alerts 
        SET retryCount = retryCount + 1,
            lastRetryAt = :timestamp,
            firstRetryAt = COALESCE(firstRetryAt, :timestamp)
        WHERE id IN (:ids)
    """)
    suspend fun incrementRetryCount(ids: List<Long>, timestamp: Long = System.currentTimeMillis())
    
    @Query("SELECT COUNT(*) FROM sos_alerts WHERE syncState = 'PENDING'")
    suspend fun getPendingCount(): Int
    
    @Query("SELECT COUNT(*) FROM sos_alerts WHERE syncState = 'IN_PROGRESS'")
    suspend fun getInProgressCount(): Int

    @Query("SELECT COUNT(*) FROM sos_alerts WHERE syncState = 'SYNCED'")
    suspend fun getSyncedCount(): Int

    @Query("SELECT COUNT(*) FROM sos_alerts WHERE syncState = 'FAILED'")
    suspend fun getFailedCount(): Int
}
