package com.camertrack.location_engine_poc.data.remote.network

import com.camertrack.location_engine_poc.security.AuthenticationManager
import com.camertrack.location_engine_poc.security.TokenState
import okhttp3.Interceptor
import okhttp3.Response

/**
 * Intercepteur OkHttp qui ajoute le header Authorization: Bearer sur toutes
 * les requêtes sortantes qui le nécessitent.
 */
class AuthInterceptor(
    private val authManager: AuthenticationManager
) : Interceptor {

    override fun intercept(chain: Interceptor.Chain): Response {
        val originalRequest = chain.request()

        // Ne pas ajouter le token si on va vers un endpoint d'authentification (ex: /auth/refresh)
        if (originalRequest.url.encodedPath.contains("/auth/")) {
            return chain.proceed(originalRequest)
        }

        // Si nous avons un token valide, on l'ajoute
        val tokenState = authManager.getTokenState()
        if (tokenState == TokenState.VALID || tokenState == TokenState.EXPIRED) {
            authManager.getAccessToken()?.let { token ->
                val newRequest = originalRequest.newBuilder()
                    .header("Authorization", "Bearer $token")
                    .build()
                return chain.proceed(newRequest)
            }
        }

        // S'il est MISSING, on laisse passer (le NetworkAuthenticator gèrera peut-être le 401 si le backend le renvoie,
        // ou le backend refusera avec 401 et l'authenticator demandera la connexion)
        return chain.proceed(originalRequest)
    }
}
