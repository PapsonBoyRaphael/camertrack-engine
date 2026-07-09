package com.camertrack.location_engine_poc.engine.recovery

import com.camertrack.location_engine_poc.engine.domain.TrackingMode

data class EngineRuntimeState(
    val version: Int = 1,
    val running: Boolean,
    val autoStartOnBoot: Boolean = true,
    val sessionId: String?,
    val startedAt: Long,
    val trackingMode: TrackingMode = TrackingMode.DEFAULT
)
