package com.camertrack.location_engine_poc.provider

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.IntentSender
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import com.google.android.gms.common.api.ResolvableApiException
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.LocationSettingsRequest
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.Task

/**
 * Vérificateur de prérequis avant le démarrage du moteur de localisation.
 *
 * Responsabilités (et UNIQUEMENT celles-ci) :
 *  1. Vérifier les permissions de localisation (fine, coarse, background, notifications)
 *  2. Vérifier que le GPS est activé via [LocationSettingsRequest] (API Google)
 *  3. Si le GPS est désactivé : ouvrir la boîte système Google via [ResolvableApiException]
 *
 * Ce composant ne démarre JAMAIS le [BackgroundLocationService] lui-même.
 * Il retourne un [PreflightResult] au [LocationEngineMethodHandler] qui prend la décision.
 *
 * Flux :
 *   Flutter.start()
 *       ↓
 *   LocationPreflightChecker.runChecks(activity)
 *       ↓ OK
 *   BackgroundLocationService.start()
 *       ↓ GPS désactivé
 *   Boîte système Google "Activer la localisation"
 *       ↓ Utilisateur accepte / refuse
 *   onActivityResult → retour à Flutter via MethodChannel.Result en attente
 */
class LocationPreflightChecker(private val context: Context) {

    companion object {
        /** Code utilisé pour l'intent de résolution GPS (à passer à startIntentSenderForResult). */
        const val REQUEST_CHECK_SETTINGS = 2001
    }

    // ─── Résultats possibles ──────────────────────────────────────────────────

    sealed class PreflightResult {
        /** Tous les prérequis sont satisfaits : le service peut démarrer. */
        object OK : PreflightResult()

        /**
         * Une ou plusieurs permissions sont manquantes.
         * [missing] contient les noms des permissions refusées.
         */
        data class PermissionsDenied(val missing: List<String>) : PreflightResult()

        /**
         * Le GPS est désactivé mais peut être activé via la boîte système.
         * [exception] doit être passée à [Activity.startIntentSenderForResult].
         */
        data class LocationDisabled(val exception: ResolvableApiException) : PreflightResult()

        /**
         * Le GPS est désactivé et non résolvable automatiquement
         * (ex. : Google Play Services absent ou désactivé par politique MDM).
         */
        object LocationNotResolvable : PreflightResult()
    }

    // ─── Vérification des permissions ────────────────────────────────────────

    /**
     * Vérifie synchroniquement si toutes les permissions nécessaires sont accordées.
     * Retourne la liste des permissions manquantes (vide = tout OK).
     */
    fun getMissingPermissions(): List<String> {
        val missing = mutableListOf<String>()

        // Localisation précise
        if (!isGranted(Manifest.permission.ACCESS_FINE_LOCATION)) {
            missing.add(Manifest.permission.ACCESS_FINE_LOCATION)
        }
        // Localisation approximative (fallback)
        if (!isGranted(Manifest.permission.ACCESS_COARSE_LOCATION)) {
            missing.add(Manifest.permission.ACCESS_COARSE_LOCATION)
        }
        // Localisation en arrière-plan (Android 10+)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q &&
            !isGranted(Manifest.permission.ACCESS_BACKGROUND_LOCATION)
        ) {
            missing.add(Manifest.permission.ACCESS_BACKGROUND_LOCATION)
        }
        // Notifications (Android 13+)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !isGranted(Manifest.permission.POST_NOTIFICATIONS)
        ) {
            missing.add(Manifest.permission.POST_NOTIFICATIONS)
        }

        return missing
    }

    fun arePermissionsGranted(): Boolean = getMissingPermissions().isEmpty()

    // ─── Vérification du GPS via SettingsClient ───────────────────────────────

    /**
     * Vérifie de manière asynchrone si les paramètres de localisation sont satisfaits.
     *
     * Construit une [LocationSettingsRequest] identique à celle que le
     * [FusedLocationProviderClient] utilisera, puis interroge [SettingsClient].
     *
     * @param onResult Callback appelé sur le résultat (peut se déclencher depuis n'importe quel thread)
     */
    fun checkLocationSettings(onResult: (PreflightResult) -> Unit) {
        val locationRequest = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 5_000L)
            .setMinUpdateIntervalMillis(2_000L)
            .build()

        val settingsRequest = LocationSettingsRequest.Builder()
            .addLocationRequest(locationRequest)
            .setAlwaysShow(true) // Affiche toujours la boîte même si GPS partiellement actif
            .build()

        val settingsClient = LocationServices.getSettingsClient(context)
        val task: Task<*> = settingsClient.checkLocationSettings(settingsRequest)

        task.addOnSuccessListener {
            // GPS satisfaisant → OK
            onResult(PreflightResult.OK)
        }

        task.addOnFailureListener { exception ->
            if (exception is ResolvableApiException) {
                // GPS désactivé mais l'utilisateur peut l'activer via la boîte système
                onResult(PreflightResult.LocationDisabled(exception))
            } else {
                // Non résolvable (ex. : politique MDM, émulateur sans Play Services)
                onResult(PreflightResult.LocationNotResolvable)
            }
        }
    }

    /**
     * Exécute la vérification complète en séquence :
     *  1. Permissions
     *  2. GPS (asynchrone)
     *
     * C'est le point d'entrée principal utilisé par [LocationEngineMethodHandler].
     */
    fun runChecks(onResult: (PreflightResult) -> Unit) {
        val missing = getMissingPermissions()
        if (missing.isNotEmpty()) {
            onResult(PreflightResult.PermissionsDenied(missing))
            return
        }
        checkLocationSettings(onResult)
    }

    // ─── Utilitaire ───────────────────────────────────────────────────────────

    private fun isGranted(permission: String): Boolean =
        ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
}
