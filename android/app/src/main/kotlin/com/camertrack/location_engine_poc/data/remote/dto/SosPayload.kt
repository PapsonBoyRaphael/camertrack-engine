package com.camertrack.location_engine_poc.data.remote.dto

data class SosPayload(
    val id: Long,
    val sessionId: String?,
    val latitude: Double?,
    val longitude: Double?,
    val accuracy: Float?,
    val timestamp: Long,
    val severity: String
)

data class SosBatchPayload(
    val schemaVersion: Int = 1,
    val alerts: List<SosPayload>
)
