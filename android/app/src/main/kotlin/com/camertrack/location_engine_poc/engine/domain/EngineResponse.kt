package com.camertrack.location_engine_poc.engine.domain

data class EngineResponse(
    val success: Boolean,
    val status: EngineStatus,
    val engineVersion: String = "1.0.0",
    val message: String,
    val errorCode: String? = null,
    val capabilities: Map<String, Boolean> = mapOf(
        "gps" to true,
        "storage" to true,
        "sync" to false
    ),
    val engineSessionId: String? = null,
    val pendingLocations: Int? = null,
    val payload: Map<String, Any>? = null
)
