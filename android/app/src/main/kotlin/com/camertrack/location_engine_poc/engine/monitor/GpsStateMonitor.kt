package com.camertrack.location_engine_poc.engine.monitor

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.location.LocationManager
import com.camertrack.location_engine_poc.engine.LocationEngineState
import com.camertrack.location_engine_poc.engine.domain.EngineEnvelope
import com.camertrack.location_engine_poc.engine.domain.EngineEventType
import com.camertrack.location_engine_poc.utils.LocationEngineLogger

class GpsStateMonitor(private val context: Context, private val sessionId: String?) {

    private var isRegistered = false
    private var lastState = true // Supposons allumé par défaut

    private val gpsReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.action == LocationManager.PROVIDERS_CHANGED_ACTION) {
                checkGpsState()
            }
        }
    }

    fun start() {
        if (isRegistered) return
        val filter = IntentFilter(LocationManager.PROVIDERS_CHANGED_ACTION)
        context.registerReceiver(gpsReceiver, filter)
        isRegistered = true
        checkGpsState() // Vérification initiale
    }

    fun stop() {
        if (!isRegistered) return
        context.unregisterReceiver(gpsReceiver)
        isRegistered = false
    }

    private fun checkGpsState() {
        val locationManager = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
        val isGpsEnabled = locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER)
        val isNetworkEnabled = locationManager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)
        
        val currentState = isGpsEnabled || isNetworkEnabled

        if (currentState != lastState) {
            lastState = currentState
            if (currentState) {
                LocationEngineLogger.i("GpsStateMonitor: GPS réactivé.")
                LocationEngineState.emitEvent(
                    EngineEnvelope(
                        type = EngineEventType.GPS_ENABLED,
                        source = "GpsStateMonitor",
                        engineSessionId = sessionId
                    )
                )
            } else {
                LocationEngineLogger.w("GpsStateMonitor: GPS désactivé par l'utilisateur.")
                LocationEngineState.emitEvent(
                    EngineEnvelope(
                        type = EngineEventType.GPS_DISABLED,
                        source = "GpsStateMonitor",
                        engineSessionId = sessionId
                    )
                )
            }
        }
    }
}
