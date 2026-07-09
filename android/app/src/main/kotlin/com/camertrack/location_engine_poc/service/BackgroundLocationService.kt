package com.camertrack.location_engine_poc.service

import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.util.Log
import com.camertrack.location_engine_poc.config.LocationConfig
import com.camertrack.location_engine_poc.data.local.DatabaseProvider
import com.camertrack.location_engine_poc.data.remote.HttpClientProvider
import com.camertrack.location_engine_poc.data.remote.api.LocationApiServiceImpl
import com.camertrack.location_engine_poc.engine.LocationEngineState
import com.camertrack.location_engine_poc.engine.domain.EngineEnvelope
import com.camertrack.location_engine_poc.engine.domain.EngineEventType
import com.camertrack.location_engine_poc.engine.domain.EngineStatus
import com.camertrack.location_engine_poc.notification.NotificationHelper
import com.camertrack.location_engine_poc.processor.LocationProcessor
import com.camertrack.location_engine_poc.provider.FusedLocationProvider
import com.camertrack.location_engine_poc.provider.LocationProvider
import com.camertrack.location_engine_poc.repository.EventRepository
import com.camertrack.location_engine_poc.repository.LocationRepository
import com.camertrack.location_engine_poc.repository.PendingSyncRepository
import com.camertrack.location_engine_poc.sync.SyncConfig
import com.camertrack.location_engine_poc.sync.SynchronizationEngine
import com.camertrack.location_engine_poc.utils.LocationEngineLogger
import com.camertrack.location_engine_poc.engine.recovery.EngineStateManager
import com.camertrack.location_engine_poc.engine.recovery.EngineRuntimeState
import com.camertrack.location_engine_poc.engine.recovery.EngineRecoveryManager
import com.camertrack.location_engine_poc.engine.monitor.GpsStateMonitor
import com.camertrack.location_engine_poc.engine.monitor.NetworkMonitor
import com.camertrack.location_engine_poc.engine.monitor.PermissionMonitor
import com.camertrack.location_engine_poc.security.EncryptedTokenStore
import com.camertrack.location_engine_poc.security.MockAuthenticationManager
import com.camertrack.location_engine_poc.utils.SystemClock
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Service de premier plan (Foreground Service) natif responsable du suivi GPS en arrière-plan.
 */
class BackgroundLocationService : Service() {

    companion object {
        const val ACTION_START = "com.camertrack.location_engine_poc.ACTION_START"
        const val ACTION_RESTORE_ENGINE = "com.camertrack.location_engine_poc.ACTION_RESTORE_ENGINE"
        const val ACTION_STOP = "com.camertrack.location_engine_poc.ACTION_STOP"
        const val ACTION_TRIGGER_SOS = "com.camertrack.location_engine_poc.ACTION_TRIGGER_SOS"
        const val EXTRA_SESSION_ID = "com.camertrack.location_engine_poc.EXTRA_SESSION_ID"
    }

    private val notificationHelper by lazy { NotificationHelper(this) }
    private var isServiceRunning = false
    private var sessionId: String? = null

    private lateinit var locationProvider: LocationProvider
    private lateinit var synchronizationEngine: SynchronizationEngine
    private lateinit var sosEngine: com.camertrack.location_engine_poc.engine.SosEngine

    private lateinit var gpsStateMonitor: GpsStateMonitor
    private lateinit var networkMonitor: NetworkMonitor
    private lateinit var permissionMonitor: PermissionMonitor

    override fun onCreate() {
        super.onCreate()
        LocationEngineLogger.d("BackgroundLocationService onCreate")
        LocationEngineState.emitEvent(
            com.camertrack.location_engine_poc.engine.domain.EngineEnvelope(
                type = com.camertrack.location_engine_poc.engine.domain.EngineEventType.SERVICE_CREATED,
                source = "BackgroundLocationService",
                engineSessionId = sessionId
            )
        )

        // Initialisation de la base de données (TODO: Remplacer par Hilt)
        val database = DatabaseProvider.getDatabase(this)
        val eventRepository = EventRepository(database.eventDao())
        val locationRepository = LocationRepository(database.locationDao())
        val pendingSyncRepository = PendingSyncRepository(database.locationDao(), database.eventDao())
        val sosRepository = com.camertrack.location_engine_poc.repository.SosRepository(database.sosDao())
        
        // Nettoyage des données IN_PROGRESS (Recovery)
        val recoveryManager = EngineRecoveryManager(locationRepository, sosRepository)
        CoroutineScope(Dispatchers.IO).launch {
            recoveryManager.recover()
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val action = intent?.action
        LocationEngineLogger.d("BackgroundLocationService onStartCommand reçu avec action : $action")

        when (action) {
            ACTION_START -> {
                val newSessionId = intent.getStringExtra(EXTRA_SESSION_ID) ?: "session_${System.currentTimeMillis()}"
                startServiceInternal(newSessionId)
            }
            ACTION_RESTORE_ENGINE -> {
                startServiceInternal(null)
            }
            ACTION_STOP -> stopServiceInternal()
            ACTION_TRIGGER_SOS -> {
                if (isServiceRunning) {
                    sosEngine.triggerSos()
                } else {
                    LocationEngineLogger.w("Impossible de déclencher SOS : service non démarré.")
                }
            }
            else -> {
                startServiceInternal(null)
            }
        }

        return START_STICKY
    }

    private fun startServiceInternal(providedSessionId: String?) {
        if (isServiceRunning) {
            LocationEngineLogger.d("Le service tourne déjà.")
            return
        }

        val restoredState = EngineStateManager.getState(this)
        sessionId = providedSessionId ?: (if (restoredState.running) restoredState.sessionId else null) ?: "session_${System.currentTimeMillis()}"

        // Initialisation des dépendances
        val database = DatabaseProvider.getDatabase(this)
        val eventRepository = EventRepository(database.eventDao())
        val locationRepository = LocationRepository(database.locationDao())
        val pendingSyncRepository = PendingSyncRepository(database.locationDao(), database.eventDao())
        val sosRepository = com.camertrack.location_engine_poc.repository.SosRepository(database.sosDao())

        LocationEngineLogger.initialize(eventRepository, sessionId!!)
        val processor = LocationProcessor(locationRepository, sessionId!!)
        locationProvider = FusedLocationProvider(this, processor)
        sosEngine = com.camertrack.location_engine_poc.engine.SosEngine(sosRepository, locationRepository, sessionId!!)

        // Security Layer
        val tokenStore = EncryptedTokenStore(this)
        val clock = SystemClock()
        val authManager = MockAuthenticationManager(tokenStore, clock)

        val httpClientProvider = HttpClientProvider(SyncConfig.API_BASE_URL, authManager)
        val apiService = LocationApiServiceImpl(httpClientProvider.createClient(), SyncConfig.API_BASE_URL)
        val sosApiService = com.camertrack.location_engine_poc.data.remote.api.SosApiServiceImpl(httpClientProvider.createClient(), SyncConfig.API_BASE_URL)

        synchronizationEngine = SynchronizationEngine(
            context = this,
            repository = pendingSyncRepository,
            apiService = apiService,
            sosRepository = sosRepository,
            sosApiService = sosApiService,
            sessionId = sessionId
        )

        gpsStateMonitor = GpsStateMonitor(this, sessionId)
        networkMonitor = NetworkMonitor(this, sessionId)
        permissionMonitor = PermissionMonitor(this, sessionId)

        LocationEngineLogger.d("Démarrage en tant que Foreground Service...")
        val notification = notificationHelper.buildNotification()

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(
                    LocationConfig.NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION
                )
            } else {
                startForeground(
                    LocationConfig.NOTIFICATION_ID,
                    notification
                )
            }
            
            isServiceRunning = true
            
            locationProvider.startLocationUpdates()
            synchronizationEngine.start()
            gpsStateMonitor.start()
            networkMonitor.start()
            permissionMonitor.start()

            Log.i(LocationConfig.TAG, "BackgroundLocationService started")
            LocationEngineLogger.i("Service Started")
            
            EngineStateManager.saveState(
                this,
                EngineRuntimeState(running = true, sessionId = sessionId, startedAt = System.currentTimeMillis())
            )
            
            LocationEngineState.updateStatus(EngineStatus.RUNNING)
            val eventType = if (providedSessionId == null) EngineEventType.ENGINE_RESTARTED else EngineEventType.SERVICE_STARTED
            LocationEngineState.emitEvent(
                EngineEnvelope(
                    type = eventType,
                    source = "BackgroundLocationService",
                    engineSessionId = sessionId
                )
            )
            
        } catch (e: Exception) {
            LocationEngineLogger.e("Erreur lors de l'élévation en Foreground Service", e)
        }
    }

    private fun stopServiceInternal() {
        LocationEngineLogger.d("Arrêt du Foreground Service...")
        isServiceRunning = false
        
        // Arrêt de l'acquisition des positions
        locationProvider.stopLocationUpdates()

        // Arrêt du moteur de synchronisation
        synchronizationEngine.stop()

        // Arrêt des moniteurs
        gpsStateMonitor.stop()
        networkMonitor.stop()
        permissionMonitor.stop()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            stopForeground(STOP_FOREGROUND_REMOVE)
        } else {
            @Suppress("DEPRECATION")
            stopForeground(true)
        }

        // Effacement de l'état
        EngineStateManager.saveState(this, EngineRuntimeState(running = false, sessionId = null, startedAt = 0L))

        LocationEngineState.updateStatus(EngineStatus.STOPPED)
        LocationEngineState.emitEvent(
            EngineEnvelope(
                type = EngineEventType.SERVICE_STOPPED,
                source = "BackgroundLocationService",
                engineSessionId = sessionId
            )
        )

        stopSelf()
    }

    override fun onBind(intent: Intent?): IBinder? {
        return null
    }

    override fun onDestroy() {
        LocationEngineLogger.d("BackgroundLocationService onDestroy")
        LocationEngineState.emitEvent(
            com.camertrack.location_engine_poc.engine.domain.EngineEnvelope(
                type = com.camertrack.location_engine_poc.engine.domain.EngineEventType.SERVICE_DESTROYED,
                source = "BackgroundLocationService",
                engineSessionId = sessionId
            )
        )
        // Assurer que les mises à jour sont arrêtées si le service est détruit
        if (isServiceRunning) {
            locationProvider.stopLocationUpdates()
            gpsStateMonitor.stop()
            networkMonitor.stop()
            permissionMonitor.stop()
        }
        super.onDestroy()
    }
}
