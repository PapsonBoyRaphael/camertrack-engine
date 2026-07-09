package com.camertrack.location_engine_poc.security

/**
 * Interface définissant le stockage des tokens d'authentification.
 * 
 * Cette abstraction permet de masquer l'implémentation sous-jacente
 * (EncryptedSharedPreferences, DataStore, ou en mémoire pour les tests).
 */
interface TokenStore {
    
    /**
     * Enregistre les nouveaux tokens.
     */
    fun saveTokens(accessToken: String, refreshToken: String)
    
    /**
     * Retourne le Access Token courant (ou null s'il n'y en a pas).
     */
    fun getAccessToken(): String?
    
    /**
     * Retourne le Refresh Token courant (ou null s'il n'y en a pas).
     */
    fun getRefreshToken(): String?
    
    /**
     * Supprime tous les tokens stockés.
     */
    fun clear()
}
