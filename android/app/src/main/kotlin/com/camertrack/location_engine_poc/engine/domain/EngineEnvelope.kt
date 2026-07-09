package com.camertrack.location_engine_poc.engine.domain

import java.util.UUID

data class EngineEnvelope(
    val id: String = UUID.randomUUID().toString(),
    val correlationId: String? = null,
    val version: Int = 1,
    val payloadVersion: Int = 1,
    val type: EngineEventType,
    val timestamp: Long = System.currentTimeMillis(),
    val source: String,
    val engineSessionId: String? = null,
    val severity: EngineSeverity = EngineSeverity.INFO,
    val payload: Any? = null
)
