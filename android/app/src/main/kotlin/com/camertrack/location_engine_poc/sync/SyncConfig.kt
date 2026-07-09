package com.camertrack.location_engine_poc.sync

/**
 * Constantes de configuration du moteur de synchronisation.
 * Modifier ces valeurs pour ajuster le comportement en production.
 */
object SyncConfig {
    /** Nombre de positions envoyées par requête réseau. */
    const val BATCH_SIZE = 50

    /** Délai initial entre deux tentatives de retry (en ms). */
    const val BASE_RETRY_DELAY_MS = 1_000L

    /** Délai maximum entre deux retries (5 minutes en ms). */
    const val MAX_RETRY_DELAY_MS = 5 * 60 * 1_000L

    /**
     * Seuil à partir duquel un WARNING est émis vers Flutter.
     * Si une position dépasse ce nombre de retries, elle est probablement bloquée.
     */
    const val RETRY_WARNING_THRESHOLD = 50

    // ─── Timeouts réseau (OkHttp) ───────────────────────────────────────────────
    //
    // Ces constantes sont injectées dans [HttpClientProvider] afin qu'elles soient
    // visibles, documentées et modifiables depuis un seul endroit.
    // Changer le code ici suffit : aucune modification de HttpClientProvider nécessaire.

    /** Timeout d'établissement de connexion TCP (secondes). */
    const val CONNECT_TIMEOUT_S = 10L

    /** Timeout de lecture de la réponse HTTP (secondes). Doit couvrir le traitement serveur. */
    const val READ_TIMEOUT_S = 30L

    /** Timeout d'écriture du corps de la requête (secondes). */
    const val WRITE_TIMEOUT_S = 30L

    /** URL de base de l'API backend (placeholder — à remplacer avant Sprint 9). */
    const val API_BASE_URL = "https://api.camertrack.cm"
}
