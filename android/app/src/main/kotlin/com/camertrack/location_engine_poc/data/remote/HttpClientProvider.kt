package com.camertrack.location_engine_poc.data.remote

import com.camertrack.location_engine_poc.data.remote.network.AuthInterceptor
import com.camertrack.location_engine_poc.data.remote.network.NetworkAuthenticator
import com.camertrack.location_engine_poc.security.AuthenticationManager
import com.camertrack.location_engine_poc.sync.SyncConfig
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import java.util.concurrent.TimeUnit

/**
 * Constructeur du client OkHttp.
 *
 * Classe injectée (pas un singleton object) pour permettre le mock lors des tests.
 *
 * @param baseUrl URL de base de l'API (doit être en HTTPS).
 * @param authManager Le gestionnaire d'authentification pour injecter et rafraîchir les tokens.
 */
class HttpClientProvider(
    val baseUrl: String,
    private val authManager: AuthenticationManager? = null
) {

    init {
        val isLocalOrDebug = baseUrl.startsWith("http://localhost") ||
                baseUrl.startsWith("http://127.0.0.1") ||
                baseUrl.startsWith("http://10.0.2.2") ||
                baseUrl.startsWith("http://192.168.") ||
                baseUrl.startsWith("http://172.") ||
                baseUrl.startsWith("http://10.")

        require(baseUrl.startsWith("https://") || isLocalOrDebug) {
            "Sécurité: Toutes les communications doivent s'effectuer via HTTPS en production. URL invalide: $baseUrl"
        }
    }

    fun createClient(): OkHttpClient {
        val loggingInterceptor = HttpLoggingInterceptor().apply {
            level = HttpLoggingInterceptor.Level.BODY
        }

        val builder = OkHttpClient.Builder()
            .connectTimeout(SyncConfig.CONNECT_TIMEOUT_S, TimeUnit.SECONDS)
            .readTimeout(SyncConfig.READ_TIMEOUT_S,    TimeUnit.SECONDS)
            .writeTimeout(SyncConfig.WRITE_TIMEOUT_S,  TimeUnit.SECONDS)
            .addInterceptor(loggingInterceptor)
            
        // Ajout de la couche de sécurité si fournie
        authManager?.let {
            builder.addInterceptor(AuthInterceptor(it))
            builder.authenticator(NetworkAuthenticator(it))
        }

        // Pour un passage en production, on pourrait ajouter ici le CertificatePinner
        // val certificatePinner = CertificatePinner.Builder()
        //     .add("api.camertrack.cm", "sha256/AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=")
        //     .build()
        // builder.certificatePinner(certificatePinner)

        return builder.build()
    }
}
