package com.camertrack.location_engine_poc.processor

import android.location.Location
import com.camertrack.location_engine_poc.data.local.entity.LocationEntity
import com.camertrack.location_engine_poc.data.local.entity.SyncState
import com.camertrack.location_engine_poc.repository.LocationRepository
import com.camertrack.location_engine_poc.utils.LocationEngineLogger
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach

import com.camertrack.location_engine_poc.engine.LocationEngineState
import com.camertrack.location_engine_poc.engine.domain.EngineEnvelope
import com.camertrack.location_engine_poc.engine.domain.EngineEventType
import com.camertrack.location_engine_poc.engine.domain.EngineSeverity

/**
 * Traite les mises à jour de position reçues du GPS.
 * Sauvegarde directement en base SQLite via le LocationRepository.
 */
class LocationProcessor(
    private val locationRepository: LocationRepository,
    private val sessionId: String
) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var isPaused = false

    init {
        observeEngineEvents()
    }

    private fun observeEngineEvents() {
        LocationEngineState.events.onEach { envelope ->
            when (envelope.type) {
                EngineEventType.GPS_DISABLED, EngineEventType.PERMISSION_REVOKED -> pause()
                EngineEventType.GPS_ENABLED -> resume() // Note: Permission granted n'emet pas d'événement pour l'instant, on assume que GPS_ENABLED ou un START resume.
                else -> {}
            }
        }.launchIn(scope)
    }

    fun pause() {
        isPaused = true
        LocationEngineLogger.d("LocationProcessor est en pause. (ex: Perte de permissions ou GPS désactivé)")
    }

    fun resume() {
        isPaused = false
        LocationEngineLogger.d("LocationProcessor a repris.")
    }

    fun processLocation(location: Location) {
        if (isPaused) {
            LocationEngineLogger.d("Location rejetée : Le processeur est en pause.")
            return
        }

        LocationEngineLogger.i("Nouvelle position : lat=${location.latitude}, lng=${location.longitude}, précision=${location.accuracy}m")
        
        // 1. Émettre l'événement de réception brute (avant persistance)
        LocationEngineState.emitEvent(
            EngineEnvelope(
                type = EngineEventType.LOCATION_RECEIVED,
                source = "LocationProcessor",
                engineSessionId = sessionId,
                severity = EngineSeverity.INFO,
                payload = mapOf(
                    "latitude" to location.latitude,
                    "longitude" to location.longitude,
                    "accuracy" to location.accuracy,
                    "speed" to location.speed
                )
            )
        )

        scope.launch {
            try {
                val entity = LocationEntity(
                    latitude = location.latitude,
                    longitude = location.longitude,
                    accuracy = location.accuracy,
                    altitude = location.altitude,
                    speed = location.speed,
                    bearing = location.bearing,
                    timestamp = location.time,
                    sessionId = sessionId,
                    createdAt = System.currentTimeMillis(),
                    syncState = SyncState.PENDING,
                    source = "GPS_FUSED"
                )
                val insertedId = locationRepository.saveLocation(entity)
                
                // 2. Émettre l'événement post-persistance (garantie de non perte)
                LocationEngineState.emitEvent(
                    EngineEnvelope(
                        type = EngineEventType.LOCATION_PERSISTED,
                        source = "LocationProcessor",
                        engineSessionId = sessionId,
                        severity = EngineSeverity.INFO,
                        payload = mapOf(
                            "locationId" to insertedId,
                            "sessionId" to sessionId
                        )
                    )
                )
            } catch (e: Exception) {
                LocationEngineLogger.e("Erreur lors de la sauvegarde de la position", e)
                LocationEngineState.emitEvent(
                    EngineEnvelope(
                        type = EngineEventType.ERROR,
                        source = "LocationProcessor",
                        engineSessionId = sessionId,
                        severity = EngineSeverity.ERROR,
                        payload = mapOf(
                            "message" to "Erreur de sauvegarde Room",
                            "error" to (e.message ?: "Unknown")
                        )
                    )
                )
            }
        }
    }
}
