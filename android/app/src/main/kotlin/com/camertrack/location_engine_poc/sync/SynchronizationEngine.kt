package com.camertrack.location_engine_poc.sync

import android.content.Context
import com.camertrack.location_engine_poc.data.remote.HttpClientProvider
import com.camertrack.location_engine_poc.data.remote.api.LocationApiService
import com.camertrack.location_engine_poc.data.remote.api.LocationApiServiceImpl
import com.camertrack.location_engine_poc.data.remote.dto.LocationPayload
import com.camertrack.location_engine_poc.engine.LocationEngineState
import com.camertrack.location_engine_poc.engine.domain.EngineSeverity
import com.camertrack.location_engine_poc.engine.domain.EngineStatus
import com.camertrack.location_engine_poc.security.SecurityStatisticsManager
import com.camertrack.location_engine_poc.engine.domain.EngineEnvelope
import com.camertrack.location_engine_poc.engine.domain.EngineEventType
import com.camertrack.location_engine_poc.repository.PendingSyncRepository
import com.camertrack.location_engine_poc.utils.LocationEngineLogger
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch

import com.camertrack.location_engine_poc.data.remote.api.SosApiService
import com.camertrack.location_engine_poc.data.remote.dto.SosPayload
import com.camertrack.location_engine_poc.repository.SosRepository
import com.camertrack.location_engine_poc.data.local.entity.SosEntity

/**
 * Moteur de synchronisation Offline-First.
 *
 * Responsabilités :
 * - Surveiller la connectivité réseau via [ConnectivityObserver]
 * - Déclencher une synchronisation dès que réseau disponible + positions PENDING
 * - Récupérer les PENDING par lots de [SyncConfig.BATCH_SIZE]
 * - Marquer IN_PROGRESS avant envoi (verrou optimiste)
 * - Envoyer via [LocationApiService.syncBatch]
 * - Sur ACK : appliquer les états SYNCED/FAILED de manière granulaire
 * - Sur erreur réseau : remettre en PENDING + backoff exponentiel
 * - Émettre les événements de sync vers Flutter via [LocationEngineState]
 *
 * RÈGLE ABSOLUE : Ce composant tourne dans son propre [CoroutineScope].
 * Il ne partage JAMAIS de thread avec [LocationProcessor].
 * Le GPS ne doit JAMAIS attendre le réseau.
 */
class SynchronizationEngine(
    private val context: Context,
    private val repository: PendingSyncRepository,
    private val apiService: LocationApiService,
    private val sosRepository: SosRepository,
    private val sosApiService: SosApiService,
    private val sessionId: String?
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var syncJob: Job? = null
    private var isNetworkAvailable = false // Initialisé par le premier événement du NetworkMonitor
    private var retryDelayMs = SyncConfig.BASE_RETRY_DELAY_MS
    private var batchesSent = 0

    private var totalSyncDurationMs: Long = 0L
    private var totalSyncSuccessCount: Int = 0
    private var totalItemsSent: Int = 0
    private var totalRetries: Int = 0
    private var lastErrorMessage: String? = null
    private var dbStatus: String = "HEALTHY"
    private var currentSyncStatus: String = "STOPPED"
    private var isGpsEnabled: Boolean = true
    private var hasPermission: Boolean = true

    private suspend fun <T> safeDbQuery(default: T, query: suspend () -> T): T {
        return try {
            val res = query()
            dbStatus = "HEALTHY"
            res
        } catch (e: Exception) {
            LocationEngineLogger.e("Database operation failure", e)
            dbStatus = "ERROR"
            default
        }
    }

    private suspend fun safeDbWrite(operation: suspend () -> Unit) {
        try {
            operation()
            dbStatus = "HEALTHY"
        } catch (e: Exception) {
            LocationEngineLogger.e("Database write operation failure", e)
            dbStatus = "ERROR"
        }
    }

    fun start() {
        currentSyncStatus = "IDLE"
        LocationEngineLogger.d("SynchronizationEngine démarré.")
        observeEngineEvents()

        // Observes status flow to update gps status when it goes degraded or stopped
        scope.launch {
            LocationEngineState.status.collect { status ->
                if (status == EngineStatus.RUNNING) {
                    hasPermission = true
                }
                refreshStatistics()
            }
        }

        // Observes security stats flow to get token refresh counts
        scope.launch {
            SecurityStatisticsManager.stats.collect {
                refreshStatistics()
            }
        }
    }

    private fun observeEngineEvents() {
        LocationEngineState.events
            .onEach { envelope ->
                when (envelope.type) {
                    EngineEventType.LOCATION_PERSISTED, EngineEventType.SOS_TRIGGERED -> {
                        if (isNetworkAvailable) {
                            triggerSync()
                        } else {
                            refreshStatistics()
                        }
                    }
                    EngineEventType.NETWORK_AVAILABLE -> {
                        isNetworkAvailable = true
                        updateStatisticsNetworkStatus(true)
                        triggerSync()
                    }
                    EngineEventType.NETWORK_LOST -> {
                        isNetworkAvailable = false
                        updateStatisticsNetworkStatus(false)
                    }
                    EngineEventType.GPS_ENABLED -> {
                        isGpsEnabled = true
                        refreshStatistics()
                    }
                    EngineEventType.GPS_DISABLED -> {
                        isGpsEnabled = false
                        refreshStatistics()
                    }
                    EngineEventType.PERMISSION_REVOKED -> {
                        hasPermission = false
                        refreshStatistics()
                    }
                    else -> {}
                }
            }
            .launchIn(scope)
    }

    fun stop() {
        syncJob?.cancel()
        currentSyncStatus = "STOPPED"
        scope.launch {
            try {
                safeDbWrite {
                    repository.rollbackAllInProgressToPending()
                    sosRepository.rollbackAllInProgressToPending()
                }
                refreshStatistics()
                LocationEngineLogger.d("Rollback des positions et SOS IN_PROGRESS effectué avec succès.")
            } catch (e: Exception) {
                LocationEngineLogger.e("Erreur lors du rollback des IN_PROGRESS à l'arrêt.", e)
            }
        }
        LocationEngineLogger.d("SynchronizationEngine arrêté.")
    }

    private fun triggerSync() {
        if (syncJob?.isActive == true) return // sync déjà en cours
        syncJob = scope.launch {
            syncLoop()
        }
    }

    private suspend fun syncLoop() {
        currentSyncStatus = "RUNNING"
        refreshStatistics()
        while (isNetworkAvailable) {
            // Priorité Absolue : SOS
            val pendingSos = safeDbQuery(emptyList<SosEntity>()) {
                sosRepository.claimPendingBatch(SyncConfig.BATCH_SIZE)
            }
            if (pendingSos.isNotEmpty()) {
                emitSyncEvent(EngineEventType.SYNC_STARTED, mapOf("sosPendingCount" to pendingSos.size))
                syncSosBatch(pendingSos)
                continue // Re-évaluer réseau et SOS en priorité
            }

            // claimPendingBatch : SELECT + UPDATE IN_PROGRESS en une seule transaction SQLite
            val pending = safeDbQuery(emptyList<com.camertrack.location_engine_poc.data.local.entity.LocationEntity>()) {
                repository.claimPendingBatch(SyncConfig.BATCH_SIZE)
            }
            if (pending.isEmpty()) {
                LocationEngineLogger.d("Aucune donnée PENDING (GPS ou SOS). Sync terminé.")
                emitSyncEvent(EngineEventType.SYNC_COMPLETED, mapOf("batchesSent" to batchesSent))
                currentSyncStatus = "IDLE"
                refreshStatistics()
                break
            }

            emitSyncEvent(EngineEventType.SYNC_STARTED, mapOf("pendingCount" to pending.size))
            syncBatch(pending)
        }
        if (!isNetworkAvailable) {
            currentSyncStatus = "IDLE"
            refreshStatistics()
        }
    }
    
    private suspend fun syncSosBatch(entities: List<SosEntity>) {
        val ids = entities.map { it.id }

        val payloads = entities.map { entity ->
            SosPayload(
                id = entity.id,
                sessionId = entity.sessionId,
                latitude = entity.latitude,
                longitude = entity.longitude,
                accuracy = entity.accuracy,
                timestamp = entity.timestamp,
                severity = entity.severity.name
            )
        }

        val batchId = "sos_batch_${java.util.UUID.randomUUID().toString().substring(0, 8)}"
        emitSyncEvent(EngineEventType.BATCH_SENT, mapOf("batchId" to batchId, "type" to "SOS", "batchSize" to payloads.size))

        val startTime = System.currentTimeMillis()
        val result = sosApiService.syncSosBatch(payloads)
        val duration = System.currentTimeMillis() - startTime

        result.fold(
            onSuccess = { ack ->
                safeDbWrite {
                    if (ack.synced.isNotEmpty()) {
                        sosRepository.markSosAsSynced(ack.synced)
                    }
                    if (ack.failed.isNotEmpty()) {
                        sosRepository.markSosAsFailed(ack.failed)
                        LocationEngineLogger.w("${ack.failed.size} SOS rejetés par le serveur (FAILED).")
                    }
                }

                batchesSent++
                totalSyncDurationMs += duration
                totalSyncSuccessCount++
                totalItemsSent += payloads.size
                lastErrorMessage = null
                retryDelayMs = SyncConfig.BASE_RETRY_DELAY_MS 

                emitSyncEvent(
                    EngineEventType.SOS_ACKNOWLEDGED,
                    mapOf("batchId" to batchId, "synced" to ack.synced.size, "failed" to ack.failed.size)
                )
                refreshStatistics()
            },
            onFailure = { error ->
                safeDbWrite {
                    sosRepository.rollbackToPending(ids)
                    sosRepository.incrementRetryCount(ids)
                }

                LocationEngineLogger.w("Erreur réseau SOS : ${error.message}. Retry dans ${retryDelayMs}ms.")
                totalRetries++
                lastErrorMessage = error.message ?: "Unknown network error (SOS)"

                emitSyncEvent(
                    EngineEventType.SOS_FAILED,
                    mapOf("error" to (error.message ?: "Unknown"), "retryDelayMs" to retryDelayMs)
                )

                currentSyncStatus = "RETRYING"
                refreshStatistics()

                delay(retryDelayMs)
                retryDelayMs = minOf(retryDelayMs * 2, SyncConfig.MAX_RETRY_DELAY_MS)
                currentSyncStatus = "RUNNING"
                refreshStatistics()
            }
        )
    }

    private suspend fun syncBatch(entities: List<com.camertrack.location_engine_poc.data.local.entity.LocationEntity>) {
        // Les entités sont déjà IN_PROGRESS (verrou atomique posé par claimPendingBatch).
        val ids = entities.map { it.id }

        val payloads = entities.map { entity ->
            LocationPayload(
                id = entity.id,
                sessionId = entity.sessionId,
                latitude = entity.latitude,
                longitude = entity.longitude,
                accuracy = entity.accuracy,
                altitude = entity.altitude,
                speed = entity.speed,
                bearing = entity.bearing,
                timestamp = entity.timestamp,
                source = entity.source
            )
        }

        val batchId = "batch_${java.util.UUID.randomUUID().toString().substring(0, 8)}"
        emitSyncEvent(EngineEventType.BATCH_SENT, mapOf("batchId" to batchId, "batchSize" to payloads.size))

        val startTime = System.currentTimeMillis()
        val result = apiService.syncBatch(payloads)
        val duration = System.currentTimeMillis() - startTime

        result.fold(
            onSuccess = { ack ->
                // ACK granulaire : traiter chaque ID individuellement
                safeDbWrite {
                    if (ack.synced.isNotEmpty()) {
                        repository.markLocationsAsSynced(ack.synced)
                    }
                    if (ack.failed.isNotEmpty()) {
                        repository.markLocationsAsFailed(ack.failed)
                        LocationEngineLogger.w("${ack.failed.size} positions rejetées par le serveur (FAILED).")
                    }
                }

                batchesSent++
                totalSyncDurationMs += duration
                totalSyncSuccessCount++
                totalItemsSent += payloads.size
                lastErrorMessage = null
                retryDelayMs = SyncConfig.BASE_RETRY_DELAY_MS // reset backoff on success

                emitSyncEvent(
                    EngineEventType.BATCH_ACKNOWLEDGED,
                    mapOf("batchId" to batchId, "synced" to ack.synced.size, "failed" to ack.failed.size)
                )
                refreshStatistics()
            },
            onFailure = { error ->
                // Erreur réseau : rollback en PENDING + backoff exponentiel
                safeDbWrite {
                    repository.rollbackToPending(ids)
                    repository.incrementRetryCount(ids)
                    // Vérifier si certaines positions dépassent le seuil d'alerte
                    checkRetryThreshold(entities)
                }

                LocationEngineLogger.w("Erreur réseau : ${error.message}. Retry dans ${retryDelayMs}ms.")
                totalRetries++
                lastErrorMessage = error.message ?: "Unknown network error"

                emitSyncEvent(
                    EngineEventType.SYNC_FAILED,
                    mapOf("error" to (error.message ?: "Unknown"), "retryDelayMs" to retryDelayMs)
                )

                currentSyncStatus = "RETRYING"
                refreshStatistics()

                delay(retryDelayMs)
                retryDelayMs = minOf(retryDelayMs * 2, SyncConfig.MAX_RETRY_DELAY_MS)
                currentSyncStatus = "RUNNING"
                refreshStatistics()
            }
        )
    }

    private suspend fun checkRetryThreshold(
        entities: List<com.camertrack.location_engine_poc.data.local.entity.LocationEntity>
    ) {
        val overThreshold = entities.count { it.retryCount >= SyncConfig.RETRY_WARNING_THRESHOLD }
        if (overThreshold > 0) {
            LocationEngineLogger.w(
                "$overThreshold position(s) ont dépassé ${SyncConfig.RETRY_WARNING_THRESHOLD} tentatives."
            )
        }
    }

    private suspend fun refreshStatistics() {
        val stats = safeDbQuery(SyncStatistics()) {
            repository.getStatistics()
        }

        val sosPending = safeDbQuery(0) { sosRepository.getPendingCount() }
        val sosSynced = safeDbQuery(0) { sosRepository.getSyncedCount() }
        val sosFailed = safeDbQuery(0) { sosRepository.getFailedCount() }
        val sosInProgress = safeDbQuery(0) { sosRepository.getInProgressCount() }

        // Token status from SecurityStatisticsManager
        val securityStats = SecurityStatisticsManager.stats.value
        val authStatus = if (securityStats.authenticated) "AUTHENTICATED" else "UNAUTHENTICATED"
        val tokenRefreshCount = securityStats.refreshCount

        // Compute GPS status
        val gpsStatus = when {
            LocationEngineState.status.value == EngineStatus.STOPPED -> "STOPPED"
            !isGpsEnabled -> "DEGRADED (GPS disabled)"
            LocationEngineState.status.value == EngineStatus.DEGRADED -> "DEGRADED (No permissions)"
            else -> "RUNNING"
        }

        // SOS Status
        val sosStatus = if (LocationEngineState.status.value != EngineStatus.STOPPED) "RUNNING" else "STOPPED"

        val finalStats = stats.copy(
            batchesSent = batchesSent,
            networkOnline = isNetworkAvailable,
            lastSyncTimestamp = System.currentTimeMillis(),
            lastErrorMessage = lastErrorMessage,
            sosPending = sosPending,
            sosSynced = sosSynced,
            sosFailed = sosFailed,
            sosInProgress = sosInProgress,
            averageSyncTimeMs = if (totalSyncSuccessCount > 0) totalSyncDurationMs / totalSyncSuccessCount else 0,
            averageBatchSize = if (batchesSent > 0) totalItemsSent.toDouble() / batchesSent else 0.0,
            totalRetries = totalRetries,
            tokenRefreshCount = tokenRefreshCount,
            gpsStatus = gpsStatus,
            sosStatus = sosStatus,
            syncStatus = if (LocationEngineState.status.value == EngineStatus.STOPPED) "STOPPED" else currentSyncStatus,
            authStatus = authStatus,
            dbStatus = dbStatus
        )
        LocationEngineState.updateSyncStatistics(finalStats)
        emitSyncEvent(EngineEventType.SYNC_STATS_UPDATED, finalStats.toMap())
    }

    private fun updateStatisticsNetworkStatus(online: Boolean) {
        scope.launch {
            refreshStatistics()
        }
    }

    private fun emitSyncEvent(type: EngineEventType, payload: Map<String, Any?> = emptyMap()) {
        LocationEngineState.emitEvent(
            EngineEnvelope(
                type = type,
                source = "SynchronizationEngine",
                engineSessionId = sessionId,
                severity = when (type) {
                    EngineEventType.SYNC_FAILED -> EngineSeverity.ERROR
                    else -> EngineSeverity.INFO
                },
                payload = payload
            )
        )
    }
}
