package com.camertrack.location_engine_poc.provisioning

import android.content.Context
import android.os.Build
import com.camertrack.location_engine_poc.engine.LocationEngineState
import com.camertrack.location_engine_poc.engine.domain.EngineEnvelope
import com.camertrack.location_engine_poc.engine.domain.EngineEventType
import com.camertrack.location_engine_poc.security.BraceletIdentityManager
import com.camertrack.location_engine_poc.security.TokenStore
import com.camertrack.location_engine_poc.utils.LocationEngineLogger
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay

/**
 * Orchestrateur du flux d'enrôlement.
 */
class RegistrationManager(
    private val context: Context,
    private val identityManager: BraceletIdentityManager,
    private val tokenStore: TokenStore
) {
    private val _activationState = MutableStateFlow<ActivationState>(ActivationState.Unknown)
    val activationState: StateFlow<ActivationState> = _activationState

    private var provisioningState = ProvisioningState.NOT_PROVISIONED

    init {
        checkInitialState()
    }

    private fun checkInitialState() {
        val accessToken = tokenStore.getAccessToken()
        if (accessToken != null) {
            provisioningState = ProvisioningState.PROVISIONED
            _activationState.value = ActivationState.ProvisioningSuccess
        } else {
            // Pas de token. Même si on a un identifiant unique, on doit s'enrôler.
            _activationState.value = ActivationState.FirstOpen
        }
    }

    fun startProvisioning() {
        if (provisioningState == ProvisioningState.PROVISIONED) {
            _activationState.value = ActivationState.ProvisioningSuccess
            return
        }

        CoroutineScope(Dispatchers.IO).launch {
            val identifiantUnique = identityManager.getIdentifiantUnique()
            
            LocationEngineState.emitEvent(EngineEnvelope(
                type = EngineEventType.BRACELET_IDENTIFIER_GENERATED,
                source = "RegistrationManager",
                payload = mapOf("identifiant_unique" to identifiantUnique)
            ))
            
            provisioningState = ProvisioningState.PENDING_ACTIVATION
            _activationState.value = ActivationState.WaitingForParentScan(identifiantUnique)
            LocationEngineLogger.d("Provisioning démarré, attente scan pour $identifiantUnique")
            
            LocationEngineState.emitEvent(EngineEnvelope(
                type = EngineEventType.QR_DISPLAYED,
                source = "RegistrationManager",
                payload = mapOf("identifiant_unique" to identifiantUnique)
            ))
            
            // Ici, on pourrait lancer un polling vers /api/bracelets/:identifiant_unique
            // Mais pour le PoC, on attendra que le Flutter appelle mockProvisioningSuccess()
        }
    }

    /**
     * Méthode de simulation pour le PoC. 
     * Invoquée quand l'utilisateur clique sur "SIMULER LE SCAN PARENT" côté Flutter.
     */
    fun mockProvisioningSuccess() {
        CoroutineScope(Dispatchers.IO).launch {
            LocationEngineLogger.d("Simulation du scan parent...")
            _activationState.value = ActivationState.ParentLinked
            
            LocationEngineState.emitEvent(EngineEnvelope(
                type = EngineEventType.PARENT_ASSOCIATED,
                source = "RegistrationManager"
            ))
            
            // Simuler un délai réseau
            delay(1500)
            
            // Simuler la réception des tokens
            val mockAccess = "mock_access_token_${identityManager.getIdentifiantUnique()}"
            val mockRefresh = "mock_refresh_token"
            
            tokenStore.saveTokens(mockAccess, mockRefresh)
            provisioningState = ProvisioningState.PROVISIONED
            
            LocationEngineLogger.d("Provisioning réussi avec succès (Simulé)")
            _activationState.value = ActivationState.ProvisioningSuccess
            
            LocationEngineState.emitEvent(EngineEnvelope(
                type = EngineEventType.PROVISIONING_COMPLETED,
                source = "RegistrationManager"
            ))
            
            // Dans l'architecture finale, c'est l'obtention des tokens qui déclenche
            // la synchronisation normale. L'engine (GPS) est déjà censé tourner.
        }
    }
}
