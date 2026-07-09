package com.camertrack.location_engine_poc.config

import com.google.android.gms.location.Priority

object LocationConfig {
    const val UPDATE_INTERVAL_MS = 5_000L
    const val FASTEST_INTERVAL_MS = 2_500L
    const val MIN_DISTANCE_METERS = 0f
    const val PRIORITY = Priority.PRIORITY_HIGH_ACCURACY
    
    // Logging & Notifications constants
    const val TAG = "LocationEngine"
    const val CHANNEL_ID = "location_engine_channel"
    const val NOTIFICATION_ID = 4242
}
