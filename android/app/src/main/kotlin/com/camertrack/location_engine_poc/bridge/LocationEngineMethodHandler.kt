package com.camertrack.location_engine_poc.bridge

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.IntentSender
import com.camertrack.location_engine_poc.engine.LocationEngineState
import com.camertrack.location_engine_poc.engine.domain.EngineResponse
import com.camertrack.location_engine_poc.engine.domain.EngineStatus
import com.camertrack.location_engine_poc.provider.LocationPreflightChecker
import com.camertrack.location_engine_poc.service.BackgroundLocationService
import com.camertrack.location_engine_poc.utils.LocationEngineLogger
import io.flutter.plugin.common.MethodCall
import io.flutter.plugin.common.MethodChannel
import java.lang.ref.WeakReference
import com.camertrack.location_engine_poc.security.BraceletIdentityManager
import com.camertrack.location_engine_poc.security.EncryptedTokenStore
import com.camertrack.location_engine_poc.provisioning.RegistrationManager
import com.camertrack.location_engine_poc.provisioning.ActivationState

/**
 * Handler du MethodChannel "com.camertrack.location/control".
 *
 * Responsabilités :
 *  - Recevoir les appels Flutter (start, stop, status)
 *  - Pour `start` : déléguer la vérification des prérequis à [LocationPreflightChecker]
 *    avant de lancer le [BackgroundLocationService]
 *  - Retourner des réponses structurées avec [errorCode] lisible par Flutter
 *
 * Codes d'erreur retournés à Flutter :
 *  - "PERMISSIONS_DENIED"    : permissions de localisation manquantes
 *  - "LOCATION_DISABLED"     : GPS désactivé → boîte système ouverte, réponse en attente
 *  - "LOCATION_NOT_RESOLVABLE" : GPS non activable (MDM, Play Services absent)
 *  - "GPS_DIALOG_DISMISSED"  : l'utilisateur a refusé d'activer le GPS
 */
class LocationEngineMethodHandler(
    private val context: Context,
    activityRef: Activity
) : MethodChannel.MethodCallHandler {

    private val activityRef = WeakReference(activityRef)
    private val preflight = LocationPreflightChecker(context)

    /**
     * Résultat Flutter en attente lorsque la boîte système GPS est affichée.
     * Renseigné dans [handleStart] et consommé dans [onLocationSettingsResult].
     */
    private var pendingResult: MethodChannel.Result? = null

    private val identityManager = BraceletIdentityManager(context)
    private val tokenStore = EncryptedTokenStore(context)
    private val registrationManager = RegistrationManager(context, identityManager, tokenStore)

    // ─── Dispatch ─────────────────────────────────────────────────────────────

    override fun onMethodCall(call: MethodCall, result: MethodChannel.Result) {
        when (call.method) {
            "start"      -> handleStart(call, result)
            "stop"       -> handleStop(call, result)
            "status"     -> handleStatus(call, result)
            "triggerSos" -> handleTriggerSos(call, result)
            "requestGpsActivation" -> handleRequestGpsActivation(call, result)
            "getActivationState" -> handleGetActivationState(call, result)
            "startProvisioning" -> handleStartProvisioning(call, result)
            "mockProvisioningSuccess" -> handleMockProvisioningSuccess(call, result)
            else         -> result.notImplemented()
        }
    }

    // ─── Provisioning ────────────────────────────────────────────────────────

    private fun handleGetActivationState(call: MethodCall, result: MethodChannel.Result) {
        val state = registrationManager.activationState.value
        val stateMap = mutableMapOf<String, Any>()
        
        when (state) {
            is ActivationState.Unknown -> stateMap["state"] = "Unknown"
            is ActivationState.FirstOpen -> stateMap["state"] = "FirstOpen"
            is ActivationState.WaitingForParentScan -> {
                stateMap["state"] = "WaitingForParentScan"
                stateMap["identifiantUnique"] = state.identifiantUnique
            }
            is ActivationState.ParentLinked -> stateMap["state"] = "ParentLinked"
            is ActivationState.ProvisioningSuccess -> stateMap["state"] = "ProvisioningSuccess"
            is ActivationState.ProvisioningFailed -> {
                stateMap["state"] = "ProvisioningFailed"
                stateMap["error"] = state.error
            }
        }
        
        result.success(EngineMappers.toMap(EngineResponse(
            success = true,
            status = LocationEngineState.status.value,
            message = "Activation state retrieved",
            payload = stateMap
        )))
    }

    private fun handleStartProvisioning(call: MethodCall, result: MethodChannel.Result) {
        registrationManager.startProvisioning()
        result.success(EngineMappers.toMap(EngineResponse(
            success = true,
            status = LocationEngineState.status.value,
            message = "Provisioning started"
        )))
    }

    private fun handleMockProvisioningSuccess(call: MethodCall, result: MethodChannel.Result) {
        val accessToken = call.argument<String>("accessToken")
        val refreshToken = call.argument<String>("refreshToken")
        registrationManager.mockProvisioningSuccess(accessToken, refreshToken)
        
        // Démarrage automatique du moteur après un provisioning réussi (Simulé)
        // Mais techniquement le ForegroundService peut déjà être en cours.
        // On s'assure qu'il démarre.
        launchService()
        
        result.success(EngineMappers.toMap(EngineResponse(
            success = true,
            status = LocationEngineState.status.value,
            message = "Mock provisioning success triggered"
        )))
    }

    // ─── triggerSos ──────────────────────────────────────────────────────────

    private fun handleTriggerSos(call: MethodCall, result: MethodChannel.Result) {
        val currentStatus = LocationEngineState.status.value
        if (currentStatus != EngineStatus.RUNNING) {
            result.success(EngineMappers.toMap(EngineResponse(
                success = false,
                status  = currentStatus,
                message = "Cannot trigger SOS when engine is not running",
                errorCode = "ENGINE_NOT_RUNNING"
            )))
            return
        }

        val intent = Intent(context, BackgroundLocationService::class.java).apply {
            action = BackgroundLocationService.ACTION_TRIGGER_SOS
        }
        context.startService(intent)

        result.success(EngineMappers.toMap(EngineResponse(
            success = true,
            status  = currentStatus,
            message = "SOS trigger requested."
        )))
    }

    // ─── start ────────────────────────────────────────────────────────────────

    private fun handleStart(call: MethodCall, result: MethodChannel.Result) {
        val currentStatus = LocationEngineState.status.value
        if (currentStatus == EngineStatus.RUNNING || currentStatus == EngineStatus.STARTING) {
            result.success(EngineMappers.toMap(EngineResponse(
                success = true,
                status  = currentStatus,
                message = "Engine is already ${currentStatus.name.lowercase()}"
            )))
            return
        }

        // ── Prérequis ──────────────────────────────────────────────────────────
        preflight.runChecks { preflightResult ->
            when (preflightResult) {
                is LocationPreflightChecker.PreflightResult.OK -> {
                    launchService()
                    result.success(EngineMappers.toMap(EngineResponse(
                        success = true,
                        status  = EngineStatus.STARTING,
                        message = "Foreground Service initialization requested."
                    )))
                }

                is LocationPreflightChecker.PreflightResult.PermissionsDenied -> {
                    val missing = preflightResult.missing.joinToString(", ")
                    LocationEngineLogger.w("Permissions manquantes : $missing")
                    result.success(EngineMappers.toMap(EngineResponse(
                        success   = false,
                        status    = EngineStatus.STOPPED,
                        message   = "Location permissions are not granted.",
                        errorCode = "PERMISSIONS_DENIED"
                    )))
                }

                is LocationPreflightChecker.PreflightResult.LocationDisabled -> {
                    LocationEngineLogger.w("GPS désactivé — ouverture de la boîte système Google.")
                    // Conserver le résultat Flutter : il sera consommé dans onLocationSettingsResult
                    pendingResult = result
                    val activity = activityRef.get()
                    if (activity == null) {
                        pendingResult = null
                        result.success(EngineMappers.toMap(EngineResponse(
                            success   = false,
                            status    = EngineStatus.STOPPED,
                            message   = "Activity is no longer available.",
                            errorCode = "LOCATION_NOT_RESOLVABLE"
                        )))
                        return@runChecks
                    }
                    try {
                        preflightResult.exception.startResolutionForResult(
                            activity,
                            LocationPreflightChecker.REQUEST_CHECK_SETTINGS
                        )
                        // La réponse Flutter sera envoyée dans onLocationSettingsResult()
                    } catch (e: IntentSender.SendIntentException) {
                        pendingResult = null
                        LocationEngineLogger.e("Impossible d'ouvrir la boîte système GPS.", e)
                        result.success(EngineMappers.toMap(EngineResponse(
                            success   = false,
                            status    = EngineStatus.STOPPED,
                            message   = "Could not open GPS settings dialog.",
                            errorCode = "LOCATION_NOT_RESOLVABLE"
                        )))
                    }
                }

                is LocationPreflightChecker.PreflightResult.LocationNotResolvable -> {
                    LocationEngineLogger.w("GPS non résolvable (MDM ou Play Services indisponible).")
                    result.success(EngineMappers.toMap(EngineResponse(
                        success   = false,
                        status    = EngineStatus.STOPPED,
                        message   = "Location services cannot be enabled on this device.",
                        errorCode = "LOCATION_NOT_RESOLVABLE"
                    )))
                }
            }
        }
    }

    private fun handleRequestGpsActivation(call: MethodCall, result: MethodChannel.Result) {
        preflight.checkLocationSettings { preflightResult ->
            when (preflightResult) {
                is LocationPreflightChecker.PreflightResult.OK -> {
                    result.success(EngineMappers.toMap(EngineResponse(
                        success = true,
                        status  = LocationEngineState.status.value,
                        message = "GPS is already enabled."
                    )))
                }

                is LocationPreflightChecker.PreflightResult.LocationDisabled -> {
                    LocationEngineLogger.w("GPS désactivé — ouverture de la boîte système Google.")
                    pendingResult = result
                    val activity = activityRef.get()
                    if (activity == null) {
                        pendingResult = null
                        result.success(EngineMappers.toMap(EngineResponse(
                            success   = false,
                            status    = LocationEngineState.status.value,
                            message   = "Activity is no longer available.",
                            errorCode = "LOCATION_NOT_RESOLVABLE"
                        )))
                        return@checkLocationSettings
                    }
                    try {
                        preflightResult.exception.startResolutionForResult(
                            activity,
                            LocationPreflightChecker.REQUEST_CHECK_SETTINGS
                        )
                    } catch (e: IntentSender.SendIntentException) {
                        pendingResult = null
                        LocationEngineLogger.e("Impossible d'ouvrir la boîte système GPS.", e)
                        result.success(EngineMappers.toMap(EngineResponse(
                            success   = false,
                            status    = LocationEngineState.status.value,
                            message   = "Could not open GPS settings dialog.",
                            errorCode = "LOCATION_NOT_RESOLVABLE"
                        )))
                    }
                }

                is LocationPreflightChecker.PreflightResult.LocationNotResolvable -> {
                    LocationEngineLogger.w("GPS non résolvable.")
                    result.success(EngineMappers.toMap(EngineResponse(
                        success   = false,
                        status    = LocationEngineState.status.value,
                        message   = "Location services cannot be enabled on this device.",
                        errorCode = "LOCATION_NOT_RESOLVABLE"
                    )))
                }

                is LocationPreflightChecker.PreflightResult.PermissionsDenied -> {
                    LocationEngineLogger.w("Permissions manquantes lors de la demande d'activation GPS.")
                    result.success(EngineMappers.toMap(EngineResponse(
                        success   = false,
                        status    = LocationEngineState.status.value,
                        message   = "Permissions are missing.",
                        errorCode = "PERMISSIONS_DENIED"
                    )))
                }
            }
        }
    }

    /**
     * Appelé par [MainActivity.onActivityResult] lorsque l'utilisateur
     * a répondu à la boîte système "Activer la localisation".
     *
     * @param resultCode [Activity.RESULT_OK] si l'utilisateur a accepté.
     */
    fun onLocationSettingsResult(resultCode: Int) {
        val pending = pendingResult ?: return
        pendingResult = null

        val currentStatus = LocationEngineState.status.value

        if (resultCode == Activity.RESULT_OK) {
            LocationEngineLogger.d("GPS activé par l'utilisateur.")
            if (currentStatus != EngineStatus.RUNNING && currentStatus != EngineStatus.STARTING) {
                launchService()
                pending.success(EngineMappers.toMap(EngineResponse(
                    success = true,
                    status  = EngineStatus.STARTING,
                    message = "GPS enabled by user. Foreground Service initialization requested."
                )))
            } else {
                pending.success(EngineMappers.toMap(EngineResponse(
                    success = true,
                    status  = currentStatus,
                    message = "GPS enabled by user."
                )))
            }
        } else {
            LocationEngineLogger.w("L'utilisateur a refusé d'activer le GPS.")
            pending.success(EngineMappers.toMap(EngineResponse(
                success   = false,
                status    = currentStatus,
                message   = "Location services are disabled. Please enable GPS to use the engine.",
                errorCode = "GPS_DIALOG_DISMISSED"
            )))
        }
    }

    // ─── stop ─────────────────────────────────────────────────────────────────

    private fun handleStop(call: MethodCall, result: MethodChannel.Result) {
        val currentStatus = LocationEngineState.status.value
        if (currentStatus == EngineStatus.STOPPED) {
            result.success(EngineMappers.toMap(EngineResponse(
                success = true,
                status  = EngineStatus.STOPPED,
                message = "Engine is already stopped."
            )))
            return
        }

        LocationEngineState.updateStatus(EngineStatus.STOPPING)
        val intent = Intent(context, BackgroundLocationService::class.java).apply {
            action = BackgroundLocationService.ACTION_STOP
        }
        context.startService(intent)

        result.success(EngineMappers.toMap(EngineResponse(
            success = true,
            status  = EngineStatus.STOPPING,
            message = "Engine stop requested."
        )))
    }

    // ─── status ───────────────────────────────────────────────────────────────

    private fun handleStatus(call: MethodCall, result: MethodChannel.Result) {
        result.success(EngineMappers.toMap(EngineResponse(
            success = true,
            status  = LocationEngineState.status.value,
            message = "Engine status retrieved."
        )))
    }

    // ─── Utilitaire ───────────────────────────────────────────────────────────

    private fun launchService() {
        LocationEngineState.updateStatus(EngineStatus.STARTING)
        val intent = Intent(context, BackgroundLocationService::class.java).apply {
            action = BackgroundLocationService.ACTION_START
        }
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
            context.startForegroundService(intent)
        } else {
            context.startService(intent)
        }
    }
}
