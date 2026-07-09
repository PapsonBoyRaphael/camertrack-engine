package com.camertrack.location_engine_poc.data.remote.dto

/**
 * DTO représentant une position GPS à envoyer au backend.
 *
 * Ne contient JAMAIS les champs internes (syncState, createdAt, retryCount).
 * Le champ [id] est inclus pour permettre l'idempotence côté serveur.
 */
data class LocationPayload(
    val id: Long,
    val sessionId: String?,
    val latitude: Double,
    val longitude: Double,
    val accuracy: Float,
    val altitude: Double,
    val speed: Float,
    val bearing: Float,
    val timestamp: Long,
    val source: String
)
