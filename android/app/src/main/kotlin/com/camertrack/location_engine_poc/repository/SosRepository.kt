package com.camertrack.location_engine_poc.repository

import com.camertrack.location_engine_poc.data.local.dao.SosDao
import com.camertrack.location_engine_poc.data.local.entity.SosEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class SosRepository(private val sosDao: SosDao) {
    suspend fun saveSos(sos: SosEntity): Long {
        return withContext(Dispatchers.IO) {
            sosDao.insert(sos)
        }
    }

    suspend fun claimPendingBatch(batchSize: Int): List<SosEntity> {
        return withContext(Dispatchers.IO) {
            sosDao.markNextBatchAsInProgress(batchSize)
            sosDao.getInProgressBatch()
        }
    }

    suspend fun markSosAsSynced(ids: List<Long>) {
        if (ids.isEmpty()) return
        withContext(Dispatchers.IO) {
            sosDao.markAsSynced(ids)
        }
    }

    suspend fun markSosAsFailed(ids: List<Long>) {
        if (ids.isEmpty()) return
        withContext(Dispatchers.IO) {
            sosDao.markAsFailed(ids)
        }
    }

    suspend fun rollbackAllInProgressToPending() {
        withContext(Dispatchers.IO) {
            sosDao.rollbackAllInProgressToPending()
        }
    }

    suspend fun rollbackToPending(ids: List<Long>) {
        if (ids.isEmpty()) return
        withContext(Dispatchers.IO) {
            sosDao.rollbackToPending(ids)
        }
    }

    suspend fun incrementRetryCount(ids: List<Long>) {
        if (ids.isEmpty()) return
        withContext(Dispatchers.IO) {
            sosDao.incrementRetryCount(ids)
        }
    }

    suspend fun getPendingCount(): Int {
        return withContext(Dispatchers.IO) {
            sosDao.getPendingCount()
        }
    }

    suspend fun getInProgressCount(): Int {
        return withContext(Dispatchers.IO) {
            sosDao.getInProgressCount()
        }
    }

    suspend fun getSyncedCount(): Int {
        return withContext(Dispatchers.IO) {
            sosDao.getSyncedCount()
        }
    }

    suspend fun getFailedCount(): Int {
        return withContext(Dispatchers.IO) {
            sosDao.getFailedCount()
        }
    }
}
