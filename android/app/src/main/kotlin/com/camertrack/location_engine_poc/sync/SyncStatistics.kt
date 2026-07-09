package com.camertrack.location_engine_poc.sync

/**
 * Métriques temps réel du moteur de synchronisation.
 *
 * Maintenu en mémoire par [SynchronizationEngine] et exposé via un StateFlow
 * dans LocationEngineState. Mis à jour après chaque batch.
 *
 * Le dashboard Flutter peut afficher ces données sans requête supplémentaire.
 */
data class SyncStatistics(
    val pending: Int = 0,
    val inProgress: Int = 0,
    val synced: Int = 0,
    val failed: Int = 0,
    val batchesSent: Int = 0,
    val lastSyncTimestamp: Long? = null,
    val lastErrorMessage: String? = null,
    val networkOnline: Boolean = false,
    val oldestPendingTimestamp: Long? = null,
    val sosPending: Int = 0,
    val sosSynced: Int = 0,
    val sosFailed: Int = 0,
    val sosInProgress: Int = 0,
    val averageSyncTimeMs: Long = 0,
    val averageBatchSize: Double = 0.0,
    val totalRetries: Int = 0,
    val tokenRefreshCount: Int = 0,
    val gpsStatus: String = "STOPPED",
    val sosStatus: String = "STOPPED",
    val syncStatus: String = "STOPPED",
    val authStatus: String = "UNAUTHENTICATED",
    val dbStatus: String = "HEALTHY"
) {
    /** Nombre de positions qui seront retentées (PENDING + IN_PROGRESS potentiellement rollbackés). */
    val retrying: Int get() = inProgress

    /**
     * Âge en millisecondes de la position PENDING la plus ancienne.
     * Calculé à partir de [oldestPendingTimestamp] et de l'heure actuelle.
     *
     * Vaut `null` si aucune position n'est en attente.
     *
     * Exemples d'affichage Flutter :
     *   3 min | 12 h | 4 jours
     */
    val oldestPendingAgeMs: Long?
        get() = oldestPendingTimestamp?.let { System.currentTimeMillis() - it }

    fun toMap(): Map<String, Any?> = mapOf(
        "pending"                to pending,
        "inProgress"             to inProgress,
        "synced"                 to synced,
        "failed"                 to failed,
        "batchesSent"            to batchesSent,
        "lastSyncTimestamp"      to lastSyncTimestamp,
        "lastErrorMessage"       to lastErrorMessage,
        "networkOnline"          to networkOnline,
        "oldestPendingTimestamp" to oldestPendingTimestamp,
        "oldestPendingAgeMs"     to oldestPendingAgeMs,
        "sosPending"             to sosPending,
        "sosSynced"              to sosSynced,
        "sosFailed"              to sosFailed,
        "sosInProgress"          to sosInProgress,
        "averageSyncTimeMs"      to averageSyncTimeMs,
        "averageBatchSize"       to averageBatchSize,
        "totalRetries"           to totalRetries,
        "tokenRefreshCount"      to tokenRefreshCount,
        "gpsStatus"              to gpsStatus,
        "sosStatus"              to sosStatus,
        "syncStatus"             to syncStatus,
        "authStatus"             to authStatus,
        "dbStatus"               to dbStatus
    )
}
