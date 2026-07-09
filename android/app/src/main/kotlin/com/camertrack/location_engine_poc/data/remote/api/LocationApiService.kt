package com.camertrack.location_engine_poc.data.remote.api

import com.camertrack.location_engine_poc.data.remote.dto.LocationPayload
import com.camertrack.location_engine_poc.data.remote.dto.SyncAcknowledgement

/**
 * Interface du service HTTP de synchronisation des positions.
 *
 * L'implémentation est découplée pour permettre le mock dans les tests.
 * Endpoint cible : POST /api/v1/location/sync
 */
interface LocationApiService {
    /**
     * Envoie un lot de positions au backend et retourne l'accusé de réception granulaire.
     *
     * @param locations Les positions à synchroniser (max [SyncConfig.BATCH_SIZE])
     * @return [Result.success] avec un [SyncAcknowledgement] en cas de réponse 2xx
     *         [Result.failure] en cas d'erreur réseau (timeout, pas de connexion, 5xx)
     *         Les erreurs métier (4xx) sont encodées dans [SyncAcknowledgement.failed]
     */
    suspend fun syncBatch(locations: List<LocationPayload>): Result<SyncAcknowledgement>
}
