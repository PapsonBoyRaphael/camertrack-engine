package com.camertrack.location_engine_poc.data.remote.dto

data class SosAcknowledgement(
    val status: String,
    val message: String,
    val synced: List<Long> = emptyList(),
    val failed: List<Long> = emptyList()
)
