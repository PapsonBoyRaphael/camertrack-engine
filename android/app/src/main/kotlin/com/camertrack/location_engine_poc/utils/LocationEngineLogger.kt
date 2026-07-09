package com.camertrack.location_engine_poc.utils

import android.util.Log
import com.camertrack.location_engine_poc.config.LocationConfig
import com.camertrack.location_engine_poc.data.local.entity.EventEntity
import com.camertrack.location_engine_poc.data.local.entity.EventLevel
import com.camertrack.location_engine_poc.data.local.entity.SyncState
import com.camertrack.location_engine_poc.repository.EventRepository
import com.camertrack.location_engine_poc.engine.LocationEngineState
import com.camertrack.location_engine_poc.engine.domain.EngineEnvelope
import com.camertrack.location_engine_poc.engine.domain.EngineEventType
import com.camertrack.location_engine_poc.engine.domain.EngineSeverity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Logger dédié au moteur de localisation.
 * Encapsule les appels Android standard Log.* et redirige vers SQLite via EventRepository.
 */
object LocationEngineLogger {

    private var eventRepository: EventRepository? = null
    private var sessionId: String? = null
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun initialize(repository: EventRepository, currentSessionId: String? = null) {
        eventRepository = repository
        sessionId = currentSessionId
    }

    fun d(message: String) {
        Log.d(LocationConfig.TAG, message)
        logToRoom(EventLevel.DEBUG, message)
    }

    fun i(message: String) {
        Log.i(LocationConfig.TAG, message)
        logToRoom(EventLevel.INFO, message)
    }

    fun w(message: String) {
        Log.w(LocationConfig.TAG, message)
        logToRoom(EventLevel.WARNING, message)
        LocationEngineState.emitEvent(
            EngineEnvelope(
                type = EngineEventType.WARNING,
                source = "LocationEngineLogger",
                engineSessionId = sessionId,
                severity = EngineSeverity.WARNING,
                payload = mapOf("message" to message)
            )
        )
    }

    fun e(message: String, throwable: Throwable? = null) {
        val fullMessage = if (throwable != null) "$message - ${throwable.message}" else message
        if (throwable != null) {
            Log.e(LocationConfig.TAG, message, throwable)
        } else {
            Log.e(LocationConfig.TAG, message)
        }
        logToRoom(EventLevel.ERROR, fullMessage)
        
        LocationEngineState.emitEvent(
            EngineEnvelope(
                type = EngineEventType.ERROR,
                source = "LocationEngineLogger",
                engineSessionId = sessionId,
                severity = EngineSeverity.ERROR,
                payload = mapOf(
                    "message" to message,
                    "error" to (throwable?.message ?: "")
                )
            )
        )
    }

    private fun logToRoom(level: EventLevel, message: String) {
        eventRepository?.let { repo ->
            scope.launch {
                try {
                    val entity = EventEntity(
                        timestamp = System.currentTimeMillis(),
                        level = level,
                        message = message,
                        source = "LocationEngineLogger",
                        sessionId = sessionId,
                        createdAt = System.currentTimeMillis(),
                        syncState = SyncState.PENDING
                    )
                    repo.saveEvent(entity)
                } catch (e: Exception) {
                    Log.e(LocationConfig.TAG, "Failed to log event to Room: ${e.message}")
                }
            }
        }
    }
}
