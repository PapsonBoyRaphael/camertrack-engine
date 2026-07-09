package com.camertrack.location_engine_poc.provider

import android.annotation.SuppressLint
import android.content.Context
import android.os.Looper
import com.camertrack.location_engine_poc.config.LocationConfig
import com.camertrack.location_engine_poc.processor.LocationProcessor
import com.camertrack.location_engine_poc.utils.LocationEngineLogger
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices

class FusedLocationProvider(
    private val context: Context,
    private val processor: LocationProcessor
) : LocationProvider {

    private val fusedLocationClient: FusedLocationProviderClient = 
        LocationServices.getFusedLocationProviderClient(context)
    
    private val locationCallback = object : LocationCallback() {
        override fun onLocationResult(locationResult: LocationResult) {
            for (location in locationResult.locations) {
                processor.processLocation(location)
            }
        }
    }

    @SuppressLint("MissingPermission")
    override fun startLocationUpdates() {
        try {
            val locationRequest = LocationRequest.Builder(
                LocationConfig.PRIORITY,
                LocationConfig.UPDATE_INTERVAL_MS
            ).apply {
                setMinUpdateIntervalMillis(LocationConfig.FASTEST_INTERVAL_MS)
                setMinUpdateDistanceMeters(LocationConfig.MIN_DISTANCE_METERS)
            }.build()

            fusedLocationClient.requestLocationUpdates(
                locationRequest,
                locationCallback,
                Looper.getMainLooper()
            )
            LocationEngineLogger.d("Mises à jour de localisation démarrées via FusedLocationProvider.")
        } catch (e: SecurityException) {
            LocationEngineLogger.e("Erreur de permission : impossible de démarrer le suivi GPS.", e)
        } catch (e: Exception) {
            LocationEngineLogger.e("Erreur inattendue lors du démarrage du suivi GPS.", e)
        }
    }

    override fun stopLocationUpdates() {
        try {
            fusedLocationClient.removeLocationUpdates(locationCallback)
            LocationEngineLogger.d("Mises à jour de localisation arrêtées.")
        } catch (e: Exception) {
            LocationEngineLogger.e("Erreur lors de l'arrêt des mises à jour de localisation.", e)
        }
    }
}
