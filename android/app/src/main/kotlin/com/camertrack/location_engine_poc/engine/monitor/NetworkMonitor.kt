package com.camertrack.location_engine_poc.engine.monitor

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.os.Build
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

    private fun isConnected(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            val activeNetwork = connectivityManager.activeNetwork ?: return false
            val capabilities = connectivityManager.getNetworkCapabilities(activeNetwork) ?: return false
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
                    capabilities.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) ||
                    capabilities.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
        } else {
            @Suppress("DEPRECATION")
            val activeNetworkInfo = connectivityManager.activeNetworkInfo
            @Suppress("DEPRECATION")
            activeNetworkInfo?.isConnected == true
        }
    }

    fun start() {
        if (isRegistered) return

        // Vérification et émission immédiate si déjà connecté (évite d'attendre un changement d'état)
        if (isConnected()) {
            LocationEngineLogger.i("NetworkMonitor: Réseau déjà disponible au démarrage.")
            LocationEngineState.emitEvent(
                EngineEnvelope(
                    type = EngineEventType.NETWORK_AVAILABLE,
                    source = "NetworkMonitor",
                    engineSessionId = sessionId
                )
            )
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            connectivityManager.registerDefaultNetworkCallback(networkCallback)
        } else {
            val request = NetworkRequest.Builder()
                .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                .build()
            connectivityManager.registerNetworkCallback(request, networkCallback)
        }
        isRegistered = true
    }

    fun stop() {
        if (!isRegistered) return
        connectivityManager.unregisterNetworkCallback(networkCallback)
        isRegistered = false
    }
}
