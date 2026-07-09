package com.camertrack.location_engine_poc.repository

import com.camertrack.location_engine_poc.data.local.dao.LocationDao
import com.camertrack.location_engine_poc.data.local.entity.LocationEntity

/**
 * Abstraction de l'accès aux données de localisation.
 * Isole la logique métier (LocationProcessor) de la technologie de persistance (Room).
 */
class LocationRepository(private val locationDao: LocationDao) {

    suspend fun saveLocation(location: LocationEntity): Long {
        return locationDao.insertLocation(location)
    }

    suspend fun getAllLocations(): List<LocationEntity> {
        return locationDao.getAllLocations()
    }

    suspend fun getLatestLocation(): LocationEntity? {
        return locationDao.getLatestLocation()
    }

    suspend fun rollbackAllInProgressToPending() {
        locationDao.rollbackAllInProgressToPending()
    }
}
