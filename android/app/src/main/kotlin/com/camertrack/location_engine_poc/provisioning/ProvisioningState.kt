package com.camertrack.location_engine_poc.provisioning

/**
 * État persistant du provisioning de l'appareil.
 */
enum class ProvisioningState {
    NOT_PROVISIONED,
    PENDING_ACTIVATION,
    PROVISIONED
}
