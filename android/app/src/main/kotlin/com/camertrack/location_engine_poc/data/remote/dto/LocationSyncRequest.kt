package com.camertrack.location_engine_poc.data.remote.dto

import com.squareup.moshi.JsonClass

/**
 * Enveloppe de synchronisation de positions envoyée à l'API.
 *
 * Contient une version de schéma pour permettre les évolutions futures du protocole
 * sans casser la compatibilité avec les anciennes versions de l'application cliente.
 */
@JsonClass(generateAdapter = true)
data class LocationSyncRequest(
    val schemaVersion: Int = 1,
    val locations: List<LocationPayload>
)
