package com.camertrack.location_engine_poc.utils

/**
 * Abstraction du temps pour faciliter les tests unitaires.
 */
interface Clock {
    fun now(): Long
}

/**
 * Implémentation par défaut basée sur le système.
 */
class SystemClock : Clock {
    override fun now(): Long = System.currentTimeMillis()
}
