package com.camertrack.location_engine_poc.security

/**
 * Représente l'état courant de l'authentification.
 */
enum class TokenState {
    /**
     * Un token d'accès valide est présent.
     */
    VALID,

    /**
     * Le token d'accès est expiré, un refresh est nécessaire.
     */
    EXPIRED,

    /**
     * Aucun token n'est présent, une authentification initiale est requise.
     */
    MISSING,

    /**
     * Un rafraîchissement de token est en cours.
     */
    REFRESHING
}
