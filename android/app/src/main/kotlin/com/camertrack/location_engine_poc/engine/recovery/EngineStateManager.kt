package com.camertrack.location_engine_poc.engine.recovery

import android.content.Context
import android.content.SharedPreferences

object EngineStateManager {
    private const val PREFS_NAME = "location_engine_state_prefs"
    private const val KEY_VERSION = "version"
    private const val KEY_RUNNING = "running"
    private const val KEY_AUTO_START = "auto_start"
    private const val KEY_SESSION_ID = "session_id"
    private const val KEY_STARTED_AT = "started_at"
    private const val KEY_TRACKING_MODE = "tracking_mode"

    private fun getPrefs(context: Context): SharedPreferences {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    fun saveState(context: Context, state: EngineRuntimeState) {
        val editor = getPrefs(context).edit()
        editor.putInt(KEY_VERSION, state.version)
        editor.putBoolean(KEY_RUNNING, state.running)
        editor.putBoolean(KEY_AUTO_START, state.autoStartOnBoot)
        if (state.sessionId != null) {
            editor.putString(KEY_SESSION_ID, state.sessionId)
        } else {
            editor.remove(KEY_SESSION_ID)
        }
        editor.putLong(KEY_STARTED_AT, state.startedAt)
        editor.putString(KEY_TRACKING_MODE, state.trackingMode.name)
        editor.apply()
    }

    fun getState(context: Context): EngineRuntimeState {
        val prefs = getPrefs(context)
        val version = prefs.getInt(KEY_VERSION, 1)
        val running = prefs.getBoolean(KEY_RUNNING, false)
        val autoStart = prefs.getBoolean(KEY_AUTO_START, true)
        val sessionId = prefs.getString(KEY_SESSION_ID, null)
        val startedAt = prefs.getLong(KEY_STARTED_AT, 0L)
        val trackingModeStr = prefs.getString(KEY_TRACKING_MODE, "DEFAULT")
        val trackingMode = try {
            com.camertrack.location_engine_poc.engine.domain.TrackingMode.valueOf(trackingModeStr ?: "DEFAULT")
        } catch (e: Exception) {
            com.camertrack.location_engine_poc.engine.domain.TrackingMode.DEFAULT
        }
        return EngineRuntimeState(version, running, autoStart, sessionId, startedAt, trackingMode)
    }

    fun clearState(context: Context) {
        getPrefs(context).edit().clear().apply()
    }
}
