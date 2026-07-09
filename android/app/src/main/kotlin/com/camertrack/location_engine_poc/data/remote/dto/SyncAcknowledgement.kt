package com.camertrack.location_engine_poc.data.remote.dto

/**
 * DTO de réponse de l'API après synchronisation d'un batch.
 *
 * L'ACK est granulaire : chaque position est individuellement acceptée ou refusée.
 * Jamais un batch entier n'est mis en FAILED à cause de quelques positions corrompues.
 *
 * @param synced IDs des positions acceptées par le serveur → passeront à SYNCED
 * @param failed IDs des positions rejetées par le serveur → passeront à FAILED (erreur métier)
 */
data class SyncAcknowledgement(
    val synced: List<Long>,
    val failed: List<Long>
)
