package com.camertrack.location_engine_poc.engine.domain

enum class EngineStatus {
    STOPPED,
    STARTING,
    RUNNING,
    STOPPING,
    ERROR,
    DEGRADED
}
