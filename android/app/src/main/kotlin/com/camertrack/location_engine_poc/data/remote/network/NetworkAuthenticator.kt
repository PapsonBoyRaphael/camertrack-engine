package com.camertrack.location_engine_poc.data.remote.network

import com.camertrack.location_engine_poc.engine.LocationEngineState
import com.camertrack.location_engine_poc.engine.domain.EngineEnvelope
import com.camertrack.location_engine_poc.engine.domain.EngineEventType
import com.camertrack.location_engine_poc.engine.domain.EngineSeverity
import com.camertrack.location_engine_poc.security.AuthenticationManager
import com.camertrack.location_engine_poc.utils.LocationEngineLogger
import kotlinx.coroutines.runBlocking
import okhttp3.Authenticator
import okhttp3.Request
import okhttp3.Response
import okhttp3.Route

/**
 * Authenticator OkHttp.
 * Invoqué automatiquement lorsque le serveur répond avec un code HTTP 401.
 */
class NetworkAuthenticator(
    private val authManager: AuthenticationManager
) : Authenticator {

    override fun authenticate(route: Route?, response: Response): Request? {
        // Pour éviter les boucles infinies (si le refresh token est lui-même expiré et renvoie 401)
        if (response.request.header("Authorization") == null && response.request.url.encodedPath.contains("/auth/refresh")) {
            return null
        }
        
        if (responseCount(response) >= 3) {
            LocationEngineLogger.e("Trop de tentatives de rafraîchissement échouées (401).")
            LocationEngineState.emitEvent(
                EngineEnvelope(
                    type = EngineEventType.AUTHORIZATION_FAILED,
                    source = "NetworkAuthenticator",
                    severity = EngineSeverity.CRITICAL
                )
            )
            return null
        }

        LocationEngineLogger.w("Erreur 401 interceptée. Tentative de rafraîchissement du token...")

        // Appel bloquant, car l'Authenticator OkHttp s'exécute sur un thread d'I/O (pool OkHttp)
        // Le Mutex à l'intérieur de refreshToken gèrera la concurrence de manière transparente
        val refreshSuccess = runBlocking {
            authManager.refreshToken()
        }

        if (refreshSuccess) {
            val newToken = authManager.getAccessToken()
            if (newToken != null) {
                LocationEngineLogger.d("Token rafraîchi. Re-jeu de la requête d'origine.")
                return response.request.newBuilder()
                    .header("Authorization", "Bearer $newToken")
                    .build()
            }
        }

        LocationEngineLogger.e("Impossible de rafraîchir le token. L'authentification est requise.")
        LocationEngineState.emitEvent(
            EngineEnvelope(
                type = EngineEventType.AUTHENTICATION_REQUIRED,
                source = "NetworkAuthenticator",
                severity = EngineSeverity.CRITICAL,
                payload = mapOf("message" to "Refresh failed or no valid token available")
            )
        )
        return null // Abandonne la requête originale (qui sera rattrapée par le système de retry / pending sync)
    }

    private fun responseCount(response: Response): Int {
        var count = 1
        var priorResponse = response.priorResponse
        while (priorResponse != null) {
            count++
            priorResponse = priorResponse.priorResponse
        }
        return count
    }
}
