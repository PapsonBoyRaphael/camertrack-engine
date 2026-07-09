package com.camertrack.location_engine_poc.repository

import com.camertrack.location_engine_poc.data.local.dao.EventDao
import com.camertrack.location_engine_poc.data.local.entity.EventEntity

/**
 * Abstraction de l'accès aux événements système journalisés.
 */
class EventRepository(private val eventDao: EventDao) {

    suspend fun saveEvent(event: EventEntity): Long {
        return eventDao.insertEvent(event)
    }

    suspend fun getAllEvents(): List<EventEntity> {
        return eventDao.getAllEvents()
    }
}
