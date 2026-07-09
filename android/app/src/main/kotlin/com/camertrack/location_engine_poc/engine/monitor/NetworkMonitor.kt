package com.camertrack.location_engine_poc.engine.monitor

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import com.camertrack.location_engine_poc.engine.LocationEngineState
import com.camertrack.location_engine_poc.engine.domain.EngineEnvelope
import com.camertrack.location_engine_poc.engine.domain.EngineEventType
import com.camertrack.location_engine_poc.utils.LocationEngineLogger

class NetworkMonitor(private val context: Context, private val sessionId: String?) {

    private val connectivityManager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    private var isRegistered = false

    private val networkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            LocationEngineLogger.i("NetworkMonitor: Réseau disponible.")
            LocationEngineState.emitEvent(
                EngineEnvelope(
                    type = EngineEventType.NETWORK_AVAILABLE,
                    source = "NetworkMonitor",
                    engineSessionId = sessionId
                )
            )
        }

        override fun onLost(network: Network) {
            LocationEngineLogger.w("NetworkMonitor: Réseau perdu.")
            LocationEngineState.emitEvent(
                EngineEnvelope(
                    type = EngineEventType.NETWORK_LOST,
                    source = "NetworkMonitor",
                    engineSessionId = sessionId
                )
            )
        }
    }

    fun start() {
        if (isRegistered) return
        val request = NetworkRequest.Builder()
            .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .build()
        connectivityManager.registerNetworkCallback(request, networkCallback)
        isRegistered = true
    }

    fun stop() {
        if (!isRegistered) return
        connectivityManager.unregisterNetworkCallback(networkCallback)
        isRegistered = false
    }
}
