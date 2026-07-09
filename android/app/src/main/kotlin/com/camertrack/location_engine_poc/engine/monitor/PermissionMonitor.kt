package com.camertrack.location_engine_poc.engine.monitor

import android.content.Context
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import com.camertrack.location_engine_poc.engine.LocationEngineState
import com.camertrack.location_engine_poc.engine.domain.EngineEnvelope
import com.camertrack.location_engine_poc.engine.domain.EngineEventType
import com.camertrack.location_engine_poc.engine.domain.EngineStatus
import com.camertrack.location_engine_poc.utils.LocationEngineLogger
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class PermissionMonitor(private val context: Context, private val sessionId: String?) {

    private var monitorJob: Job? = null
    private var hasPermission = true // On assume qu'on l'a au démarrage puisque le service est lancé

    fun start() {
        if (monitorJob != null) return
        monitorJob = CoroutineScope(Dispatchers.Default).launch {
            while (isActive) {
                checkPermission()
                delay(5000) // Vérification toutes les 5 secondes
            }
        }
    }

    fun stop() {
        monitorJob?.cancel()
        monitorJob = null
    }

    private fun checkPermission() {
        val fineLocationGranted = ContextCompat.checkSelfPermission(
            context,
            android.Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED

        if (!fineLocationGranted && hasPermission) {
            hasPermission = false
            LocationEngineLogger.w("PermissionMonitor: Permission ACCESS_FINE_LOCATION révoquée!")
            
            LocationEngineState.updateStatus(EngineStatus.DEGRADED)
            LocationEngineState.emitEvent(
                EngineEnvelope(
                    type = EngineEventType.PERMISSION_REVOKED,
                    source = "PermissionMonitor",
                    engineSessionId = sessionId
                )
            )
        } else if (fineLocationGranted && !hasPermission) {
            hasPermission = true
            LocationEngineLogger.i("PermissionMonitor: Permission ACCESS_FINE_LOCATION rétablie.")
            // On pourrait relancer le tracking, mais en général on laisse ça au niveau supérieur (Engine/Service)
        }
    }
}
