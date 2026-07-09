package com.camertrack.location_engine_poc.security

/**
 * Implémentation en mémoire de TokenStore, utile pour les tests
 * ou comme fallback si le Keystore matériel échoue.
 */
class InMemoryTokenStore : TokenStore {
    
    private var access: String? = null
    private var refresh: String? = null

    override fun saveTokens(accessToken: String, refreshToken: String) {
        this.access = accessToken
        this.refresh = refreshToken
    }

    override fun getAccessToken(): String? = access

    override fun getRefreshToken(): String? = refresh

    override fun clear() {
        this.access = null
        this.refresh = null
    }
}
