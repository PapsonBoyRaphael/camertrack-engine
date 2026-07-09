package com.camertrack.location_engine_poc.repository

import com.camertrack.location_engine_poc.data.local.dao.LocationDao
import com.camertrack.location_engine_poc.data.local.dao.EventDao
import com.camertrack.location_engine_poc.data.local.entity.LocationEntity
import com.camertrack.location_engine_poc.data.local.entity.SyncState
import com.camertrack.location_engine_poc.sync.SyncStatistics

/**
 * Repository dédié à la gestion du cycle de vie de la synchronisation.
 * Sert d'interface entre le [SynchronizationEngine] et la couche DAO.
 */
class PendingSyncRepository(
    private val locationDao: LocationDao,
    private val eventDao: EventDao
) {
    // ─── Lecture & verrou atomique ────────────────────────────────────────────

    suspend fun getPendingLocations() = locationDao.getLocationsBySyncState(SyncState.PENDING)

    /**
     * Sélectionne un lot de positions PENDING et les bascule immédiatement en IN_PROGRESS
     * dans une même transaction SQLite.
     *
     * Aucune fenêtre de race possible entre le SELECT et l'UPDATE.
     */
    suspend fun claimPendingBatch(limit: Int): List<LocationEntity> =
        locationDao.claimPendingBatch(limit)

    suspend fun getPendingEvents() = eventDao.getEventsBySyncState(SyncState.PENDING)

    // ─── Transitions d'état ───────────────────────────────────────────────────

    suspend fun markLocationsAsSynced(ids: List<Long>) =
        locationDao.updateSyncState(ids, SyncState.SYNCED)

    suspend fun markLocationsAsFailed(ids: List<Long>) =
        locationDao.updateSyncState(ids, SyncState.FAILED)

    suspend fun rollbackToPending(ids: List<Long>) = locationDao.rollbackTopending(ids)

    suspend fun rollbackAllInProgressToPending() = locationDao.rollbackAllInProgressToPending()

    suspend fun markEventsAsSynced(ids: List<Long>) =
        eventDao.updateSyncState(ids, SyncState.SYNCED)

    // ─── Retry ────────────────────────────────────────────────────────────────

    suspend fun incrementRetryCount(ids: List<Long>) =
        locationDao.incrementRetryCount(ids, System.currentTimeMillis())

    // ─── Statistiques ─────────────────────────────────────────────────────────

    suspend fun getStatistics(): SyncStatistics = SyncStatistics(
        pending                = locationDao.countPending(),
        inProgress             = locationDao.countInProgress(),
        synced                 = locationDao.countSynced(),
        failed                 = locationDao.countFailed(),
        oldestPendingTimestamp = locationDao.getOldestPendingTimestamp()
    )
}
