package com.camertrack.location_engine_poc.bridge

import com.camertrack.location_engine_poc.engine.domain.EngineEnvelope
import com.camertrack.location_engine_poc.engine.domain.EngineResponse

object EngineMappers {
    fun toMap(response: EngineResponse): Map<String, Any?> {
        return mapOf(
            "success" to response.success,
            "status" to response.status.name,
            "engineVersion" to response.engineVersion,
            "message" to response.message,
            "error_code" to response.errorCode,
            "capabilities" to response.capabilities,
            "engineSessionId" to response.engineSessionId,
            "pendingLocations" to response.pendingLocations,
            "payload" to response.payload
        )
    }

    fun toMap(envelope: EngineEnvelope): Map<String, Any?> {
        return mapOf(
            "id" to envelope.id,
            "correlationId" to envelope.correlationId,
            "version" to envelope.version,
            "payloadVersion" to envelope.payloadVersion,
            "type" to envelope.type.name,
            "timestamp" to envelope.timestamp,
            "source" to envelope.source,
            "engineSessionId" to envelope.engineSessionId,
            "severity" to envelope.severity.name,
            "payload" to envelope.payload
        )
    }
}
