package com.camertrack.location_engine_poc.engine.recovery

import com.camertrack.location_engine_poc.repository.LocationRepository
import com.camertrack.location_engine_poc.repository.SosRepository
import com.camertrack.location_engine_poc.utils.LocationEngineLogger

class EngineRecoveryManager(
    private val locationRepository: LocationRepository,
    private val sosRepository: SosRepository
) {
    suspend fun recover() {
        try {
            LocationEngineLogger.i("EngineRecoveryManager: Démarrage du nettoyage des états IN_PROGRESS...")
            
            // Si le moteur a planté ou a été tué pendant une synchronisation,
            // certaines entrées sont coincées en IN_PROGRESS.
            // On les remet en PENDING pour qu'elles soient reprises.
            
            locationRepository.rollbackAllInProgressToPending()
            sosRepository.rollbackAllInProgressToPending()
            
            LocationEngineLogger.i("EngineRecoveryManager: Nettoyage terminé avec succès.")
        } catch (e: Exception) {
            LocationEngineLogger.e("EngineRecoveryManager: Erreur lors de la récupération", e)
        }
    }
}
