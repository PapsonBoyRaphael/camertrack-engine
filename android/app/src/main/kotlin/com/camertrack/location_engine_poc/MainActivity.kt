package com.camertrack.location_engine_poc

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.camertrack.location_engine_poc.bridge.LocationEngineEventHandler
import com.camertrack.location_engine_poc.bridge.LocationEngineMethodHandler
import com.camertrack.location_engine_poc.provider.LocationPreflightChecker
import com.camertrack.location_engine_poc.utils.LocationEngineLogger
import io.flutter.embedding.android.FlutterActivity
import io.flutter.embedding.engine.FlutterEngine
import io.flutter.plugin.common.EventChannel
import io.flutter.plugin.common.MethodChannel

/**
 * Activité principale de l'application.
 *
 * Responsabilités :
 *  - Enregistrer les Handlers du Bridge Flutter ↔ Android
 *  - Demander les permissions de localisation au démarrage (une seule fois)
 *  - Relayer le résultat de la boîte système GPS vers [LocationEngineMethodHandler]
 *    via [onActivityResult]
 *
 * Note : La vérification fine des permissions et de l'état GPS (SettingsClient)
 * est déléguée à [LocationPreflightChecker], qui est appelée par
 * [LocationEngineMethodHandler] à chaque tentative de démarrage du moteur.
 */
class MainActivity : FlutterActivity() {

    private val PERMISSION_REQUEST_CODE = 1001
    private val BACKGROUND_LOCATION_REQUEST_CODE = 1002

    /**
     * Référence vers le handler pour pouvoir lui relayer [onActivityResult].
     * Initialisé dans [configureFlutterEngine].
     */
    private lateinit var methodHandler: LocationEngineMethodHandler

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        LocationEngineLogger.d("MainActivity onCreate - Initialisation...")

        // Demande des permissions au démarrage (avant le premier start())
        checkAndRequestPermissions()
    }

    override fun configureFlutterEngine(flutterEngine: FlutterEngine) {
        super.configureFlutterEngine(flutterEngine)

        // Le handler reçoit l'Activity pour pouvoir ouvrir la boîte système GPS
        methodHandler = LocationEngineMethodHandler(this, this)

        MethodChannel(flutterEngine.dartExecutor.binaryMessenger, "com.camertrack.location/control")
            .setMethodCallHandler(methodHandler)

        EventChannel(flutterEngine.dartExecutor.binaryMessenger, "com.camertrack.location/events")
            .setStreamHandler(LocationEngineEventHandler())
    }

    /**
     * Reçoit le résultat de la boîte système "Activer la localisation" ouverte
     * par [LocationPreflightChecker] via [ResolvableApiException.startResolutionForResult].
     *
     * Le code [LocationPreflightChecker.REQUEST_CHECK_SETTINGS] est utilisé pour
     * distinguer cette réponse des autres intents.
     */
    @Deprecated("Required for ResolvableApiException resolution on all API levels")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: android.content.Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == LocationPreflightChecker.REQUEST_CHECK_SETTINGS) {
            methodHandler.onLocationSettingsResult(resultCode)
        }
    }

    // ─── Permissions de démarrage ─────────────────────────────────────────────
    //
    // Ces demandes sont faites au démarrage de l'Activity pour que l'utilisateur
    // accorde les permissions AVANT d'appuyer sur START dans le dashboard.
    // La vérification définitive reste dans LocationPreflightChecker.runChecks().

    private fun checkAndRequestPermissions() {
        val permissionsToRequest = mutableListOf<String>()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            permissionsToRequest.add(Manifest.permission.POST_NOTIFICATIONS)
        }

        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            permissionsToRequest.add(Manifest.permission.ACCESS_FINE_LOCATION)
        }

        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            permissionsToRequest.add(Manifest.permission.ACCESS_COARSE_LOCATION)
        }

        if (permissionsToRequest.isNotEmpty()) {
            LocationEngineLogger.d("Demande des permissions initiales : $permissionsToRequest")
            ActivityCompat.requestPermissions(this, permissionsToRequest.toTypedArray(), PERMISSION_REQUEST_CODE)
        } else {
            LocationEngineLogger.d("Permissions de base déjà accordées.")
            checkAndRequestBackgroundPermission()
        }
    }

    private fun checkAndRequestBackgroundPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_BACKGROUND_LOCATION) != PackageManager.PERMISSION_GRANTED
        ) {
            LocationEngineLogger.d("Demande de la permission en arrière-plan")
            ActivityCompat.requestPermissions(
                this,
                arrayOf(Manifest.permission.ACCESS_BACKGROUND_LOCATION),
                BACKGROUND_LOCATION_REQUEST_CODE
            )
        } else {
            LocationEngineLogger.d("Toutes les permissions (y compris arrière-plan) sont accordées.")
        }
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)

        if (requestCode == PERMISSION_REQUEST_CODE) {
            val fineGranted = ContextCompat.checkSelfPermission(
                this, Manifest.permission.ACCESS_FINE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED

            if (fineGranted) {
                LocationEngineLogger.d("Permissions de localisation de base accordées.")
                checkAndRequestBackgroundPermission()
            } else {
                LocationEngineLogger.e("Permissions de localisation refusées.")
            }
        } else if (requestCode == BACKGROUND_LOCATION_REQUEST_CODE) {
            if (grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                LocationEngineLogger.d("Permission de localisation en arrière-plan accordée.")
            } else {
                LocationEngineLogger.e(
                    "Permission en arrière-plan refusée (le GPS peut fonctionner en foreground)."
                )
            }
        }
    }
}
