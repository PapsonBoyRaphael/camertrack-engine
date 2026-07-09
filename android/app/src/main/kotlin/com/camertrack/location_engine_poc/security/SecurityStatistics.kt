package com.camertrack.location_engine_poc.security

import com.camertrack.location_engine_poc.engine.LocationEngineState
import com.camertrack.location_engine_poc.engine.domain.EngineEnvelope
import com.camertrack.location_engine_poc.engine.domain.EngineEventType
import com.camertrack.location_engine_poc.engine.domain.EngineSeverity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * Modèle de données pour les statistiques de sécurité et d'authentification.
 */
data class SecurityStatistics(
    val authenticated: Boolean = false,
    val accessTokenExpiresAt: Long? = null,
    val refreshCount: Int = 0,
    val lastRefresh: Long? = null,
    val last401: Long? = null,
    val authenticationFailures: Int = 0
)

/**
 * Manager pour maintenir et diffuser les statistiques de sécurité.
 */
object SecurityStatisticsManager {
    private val _stats = MutableStateFlow(SecurityStatistics())
    val stats: StateFlow<SecurityStatistics> = _stats.asStateFlow()

    fun updateStats(updater: (SecurityStatistics) -> SecurityStatistics) {
        _stats.update(updater)
        emitStatsEvent()
    }

    private fun emitStatsEvent() {
        val current = _stats.value
        LocationEngineState.emitEvent(
            EngineEnvelope(
                type = EngineEventType.SECURITY_STATS_UPDATED,
                source = "SecurityStatisticsManager",
                severity = EngineSeverity.INFO,
                payload = mapOf(
                    "authenticated" to current.authenticated,
                    "accessTokenExpiresAt" to current.accessTokenExpiresAt,
                    "refreshCount" to current.refreshCount,
                    "lastRefresh" to current.lastRefresh,
                    "last401" to current.last401,
                    "authenticationFailures" to current.authenticationFailures
                )
            )
        )
    }
}
