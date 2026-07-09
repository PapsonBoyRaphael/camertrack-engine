package com.camertrack.location_engine_poc.security

import com.camertrack.location_engine_poc.engine.LocationEngineState
import com.camertrack.location_engine_poc.engine.domain.EngineEnvelope
import com.camertrack.location_engine_poc.engine.domain.EngineEventType
import com.camertrack.location_engine_poc.engine.domain.EngineSeverity
import com.camertrack.location_engine_poc.utils.Clock
import com.camertrack.location_engine_poc.utils.LocationEngineLogger
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Implémentation Mock de AuthenticationManager pour valider l'architecture.
 * Simule des appels réseaux avec des délais et met à jour les SecurityStatistics.
 */
class MockAuthenticationManager(
    private val tokenStore: TokenStore,
    private val clock: Clock
) : AuthenticationManager {

    private val mutex = Mutex()
    private var isRefreshing = false

    // Initialisation simulée
    init {
        if (tokenStore.getAccessToken() == null) {
            tokenStore.saveTokens("mock_initial_access_token", "mock_initial_refresh_token")
        }
    }

    override fun getTokenState(): TokenState {
        val access = tokenStore.getAccessToken()
        return when {
            isRefreshing -> TokenState.REFRESHING
            access == null -> TokenState.MISSING
            // On considère que le token est expiré si on retourne "mock_expired_token"
            // Pour le vrai backend, on décoderait le JWT. Ici, on s'appuie sur le 401 reçu.
            else -> TokenState.VALID // Le validité finale est décidée par le 401 de l'API.
        }
    }

    override fun getAccessToken(): String? {
        return tokenStore.getAccessToken()
    }

    override suspend fun refreshToken(): Boolean {
        // Le Mutex empêche les appels concurrents (ex: SOS et Batch GPS en même temps)
        mutex.withLock {
            // Si on était en train de rafraîchir et qu'un token valide a été obtenu entre-temps
            // (le 1er thread a fini, le 2ème prend le lock), on ne refait pas l'appel.
            // On peut s'assurer que c'est le cas si getAccessToken a changé. Mais le mock va juste simuler.

            if (isRefreshing) {
                // Technically with Mutex, it won't be true here unless reentrant, but just in case.
                return true
            }

            isRefreshing = true
            LocationEngineState.emitEvent(
                EngineEnvelope(
                    type = EngineEventType.TOKEN_REFRESH_STARTED,
                    source = "MockAuthenticationManager",
                    severity = EngineSeverity.INFO
                )
            )

            try {
                LocationEngineLogger.i("Début du rafraîchissement du token...")
                delay(1500) // Simule l'appel réseau

                val newAccessToken = "mock_access_token_${clock.now()}"
                val newRefreshToken = "mock_refresh_token_${clock.now()}"

                tokenStore.saveTokens(newAccessToken, newRefreshToken)

                // Mise à jour des stats
                SecurityStatisticsManager.updateStats { current ->
                    current.copy(
                        authenticated = true,
                        accessTokenExpiresAt = clock.now() + 3600_000, // 1h
                        refreshCount = current.refreshCount + 1,
                        lastRefresh = clock.now()
                    )
                }

                LocationEngineLogger.i("Token rafraîchi avec succès.")
                LocationEngineState.emitEvent(
                    EngineEnvelope(
                        type = EngineEventType.TOKEN_REFRESH_SUCCESS,
                        source = "MockAuthenticationManager",
                        severity = EngineSeverity.INFO
                    )
                )
                return true
            } catch (e: Exception) {
                LocationEngineLogger.e("Échec du rafraîchissement du token", e)
                
                SecurityStatisticsManager.updateStats { current ->
                    current.copy(
                        authenticated = false,
                        authenticationFailures = current.authenticationFailures + 1
                    )
                }

                LocationEngineState.emitEvent(
                    EngineEnvelope(
                        type = EngineEventType.TOKEN_REFRESH_FAILED,
                        source = "MockAuthenticationManager",
                        severity = EngineSeverity.ERROR
                    )
                )
                return false
            } finally {
                isRefreshing = false
            }
        }
    }
}
