package com.camertrack.location_engine_poc.provisioning

/**
 * Modélise l'état détaillé de l'enrôlement en temps réel pour l'UI (Flutter).
 */
sealed class ActivationState {
    object Unknown : ActivationState()
    object FirstOpen : ActivationState()
    data class WaitingForParentScan(val identifiantUnique: String) : ActivationState()
    object ParentLinked : ActivationState()
    object ProvisioningSuccess : ActivationState()
    data class ProvisioningFailed(val error: String) : ActivationState()
}
