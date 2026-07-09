package com.camertrack.location_engine_poc.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.camertrack.location_engine_poc.data.local.entity.LocationEntity
import com.camertrack.location_engine_poc.data.local.entity.SyncState

@Dao
abstract class LocationDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun insertLocation(location: LocationEntity): Long

    @Query("SELECT * FROM locations ORDER BY timestamp DESC")
    abstract suspend fun getAllLocations(): List<LocationEntity>

    @Query("SELECT * FROM locations ORDER BY timestamp DESC LIMIT 1")
    abstract suspend fun getLatestLocation(): LocationEntity?

    @Query("SELECT * FROM locations WHERE syncState = :syncState")
    abstract suspend fun getLocationsBySyncState(syncState: SyncState): List<LocationEntity>

    @Query("UPDATE locations SET syncState = :newState WHERE id IN (:ids)")
    abstract suspend fun updateSyncState(ids: List<Long>, newState: SyncState)

    // ─── Sprint 5 : Requêtes atomiques pour le SynchronizationEngine ──────────

    /**
     * Récupère les positions PENDING par lot (pagination).
     * Usage interne uniquement — préférer [claimPendingBatch] pour éviter
     * la fenêtre de race entre SELECT et UPDATE IN_PROGRESS.
     */
    @Query("SELECT * FROM locations WHERE syncState = 'PENDING' ORDER BY timestamp ASC LIMIT :limit")
    abstract suspend fun getPendingLocationsPage(limit: Int): List<LocationEntity>

    /** Marque un lot de positions comme IN_PROGRESS. */
    @Query("UPDATE locations SET syncState = 'IN_PROGRESS' WHERE id IN (:ids)")
    abstract suspend fun markAsInProgress(ids: List<Long>)

    /**
     * Opération atomique : SELECT PENDING + UPDATE IN_PROGRESS dans la même
     * transaction SQLite.
     *
     * Aucun deuxième moteur ne peut lire les mêmes lignes entre les deux
     * opérations. Équivalent à :
     *
     *   BEGIN TRANSACTION
     *     SELECT … WHERE syncState = 'PENDING' LIMIT :limit
     *     UPDATE … SET syncState = 'IN_PROGRESS' WHERE id IN (…)
     *   COMMIT
     */
    @Transaction
    open suspend fun claimPendingBatch(limit: Int): List<LocationEntity> {
        val batch = getPendingLocationsPage(limit)
        if (batch.isNotEmpty()) {
            markAsInProgress(batch.map { it.id })
        }
        return batch
    }

    /** Remet des positions IN_PROGRESS en PENDING (annulation d'un batch en cours d'envoi). */
    @Query("UPDATE locations SET syncState = 'PENDING' WHERE id IN (:ids) AND syncState = 'IN_PROGRESS'")
    abstract suspend fun rollbackTopending(ids: List<Long>)

    /** Remet TOUTES les positions IN_PROGRESS en PENDING. Utile lors de l'arrêt du service. */
    @Query("UPDATE locations SET syncState = 'PENDING' WHERE syncState = 'IN_PROGRESS'")
    abstract suspend fun rollbackAllInProgressToPending()

    /**
     * Incrémente le compteur de retries et met à jour les horodatages.
     *
     * - [lastRetryAt] : mis à jour à chaque tentative.
     * - [firstRetryAt] : fixé une seule fois lors de la toute première tentative
     *   (CASE WHEN … IS NULL THEN :now ELSE firstRetryAt END).
     *
     * Ces deux valeurs permettent de détecter qu'une donnée est bloquée depuis
     * N minutes / heures / jours (monitoring).
     */
    @Query("""
        UPDATE locations
        SET retryCount    = retryCount + 1,
            lastRetryAt   = :now,
            firstRetryAt  = CASE WHEN firstRetryAt IS NULL THEN :now ELSE firstRetryAt END
        WHERE id IN (:ids)
    """)
    abstract suspend fun incrementRetryCount(ids: List<Long>, now: Long = System.currentTimeMillis())

    // ─── Statistiques pour SyncStatistics ─────────────────────────────────────

    @Query("SELECT COUNT(*) FROM locations WHERE syncState = 'PENDING'")
    abstract suspend fun countPending(): Int

    @Query("SELECT COUNT(*) FROM locations WHERE syncState = 'IN_PROGRESS'")
    abstract suspend fun countInProgress(): Int

    @Query("SELECT COUNT(*) FROM locations WHERE syncState = 'SYNCED'")
    abstract suspend fun countSynced(): Int

    @Query("SELECT COUNT(*) FROM locations WHERE syncState = 'FAILED'")
    abstract suspend fun countFailed(): Int

    @Query("SELECT MIN(timestamp) FROM locations WHERE syncState = 'PENDING'")
    abstract suspend fun getOldestPendingTimestamp(): Long?
}
