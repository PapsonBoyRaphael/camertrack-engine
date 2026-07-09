package com.camertrack.location_engine_poc.security

/**
 * Interface responsable de la gestion du cycle de vie des tokens d'authentification.
 */
interface AuthenticationManager {
    
    /**
     * Retourne le TokenState actuel (VALID, EXPIRED, MISSING, REFRESHING).
     */
    fun getTokenState(): TokenState
    
    /**
     * Récupère le Access Token courant.
     */
    fun getAccessToken(): String?
    
    /**
     * Tente de rafraîchir le token via le backend.
     * Cette méthode doit être thread-safe (via Mutex par exemple) pour
     * empêcher de multiples requêtes de refresh concurrentes.
     * 
     * @return true si le refresh a réussi, false sinon (nécessitera potentiellement une reconnexion manuelle).
     */
    suspend fun refreshToken(): Boolean

}
