package com.camertrack.location_engine_poc.engine

import com.camertrack.location_engine_poc.data.local.entity.SosEntity
import com.camertrack.location_engine_poc.data.local.entity.SosSeverity
import com.camertrack.location_engine_poc.data.local.entity.SyncState
import com.camertrack.location_engine_poc.engine.domain.EngineEnvelope
import com.camertrack.location_engine_poc.engine.domain.EngineEventType
import com.camertrack.location_engine_poc.engine.domain.EngineSeverity
import com.camertrack.location_engine_poc.repository.LocationRepository
import com.camertrack.location_engine_poc.repository.SosRepository
import com.camertrack.location_engine_poc.utils.LocationEngineLogger
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class SosEngine(
    private val sosRepository: SosRepository,
    private val locationRepository: LocationRepository,
    private val sessionId: String
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun triggerSos(severity: SosSeverity = SosSeverity.CRITICAL) {
        LocationEngineLogger.w("Alerte SOS déclenchée (sévérité: ${severity.name}) !")
        
        scope.launch {
            try {
                // Tenter de récupérer la dernière position
                val lastLocation = locationRepository.getLatestLocation()
                
                val sosEntity = SosEntity(
                    sessionId = sessionId,
                    timestamp = System.currentTimeMillis(),
                    latitude = lastLocation?.latitude,
                    longitude = lastLocation?.longitude,
                    accuracy = lastLocation?.accuracy,
                    severity = severity,
                    syncState = SyncState.PENDING,
                    createdAt = System.currentTimeMillis()
                )
                
                val insertedId = sosRepository.saveSos(sosEntity)
                
                LocationEngineState.emitEvent(
                    EngineEnvelope(
                        type = EngineEventType.SOS_TRIGGERED,
                        source = "SosEngine",
                        engineSessionId = sessionId,
                        severity = EngineSeverity.ERROR,
                        payload = mapOf(
                            "sosId" to insertedId,
                            "severity" to severity.name,
                            "latitude" to sosEntity.latitude,
                            "longitude" to sosEntity.longitude
                        )
                    )
                )
            } catch (e: Exception) {
                LocationEngineLogger.e("Erreur lors de l'enregistrement de l'alerte SOS", e)
            }
        }
    }
}
