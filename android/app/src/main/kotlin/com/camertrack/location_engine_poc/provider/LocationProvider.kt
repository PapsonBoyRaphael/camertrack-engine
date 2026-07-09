package com.camertrack.location_engine_poc.provider

/**
 * Abstraction pour le fournisseur de géolocalisation.
 * Permet de découpler le service natif de l'implémentation sous-jacente
 * (ex: Google Play Services, LocationManager classique, ou mock pour les tests).
 */
interface LocationProvider {
    fun startLocationUpdates()
    fun stopLocationUpdates()
}
