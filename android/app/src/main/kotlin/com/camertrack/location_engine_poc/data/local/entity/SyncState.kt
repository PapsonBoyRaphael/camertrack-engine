package com.camertrack.location_engine_poc.data.local.entity

/**
 * État de synchronisation d'une donnée locale vers le backend.
 *
 * - PENDING      : jamais tenté. En attente de synchronisation.
 * - IN_PROGRESS  : inclus dans un batch en cours d'envoi (verrou optimiste).
 * - SYNCED       : ACK reçu du serveur. Donnée confirmée.
 * - FAILED       : rejet MÉTIER du serveur (4xx, données invalides).
 *                  Les erreurs réseau (timeout, 5xx) remettent en PENDING,
 *                  elles ne produisent JAMAIS FAILED.
 */
enum class SyncState {
    PENDING,
    IN_PROGRESS,
    SYNCED,
    FAILED
}
