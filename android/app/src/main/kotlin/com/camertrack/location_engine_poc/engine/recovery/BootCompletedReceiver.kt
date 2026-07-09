package com.camertrack.location_engine_poc.engine.recovery

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import com.camertrack.location_engine_poc.service.BackgroundLocationService
import com.camertrack.location_engine_poc.utils.LocationEngineLogger

class BootCompletedReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED) {
            LocationEngineLogger.d("BootCompletedReceiver: Système redémarré.")
            
            val state = EngineStateManager.getState(context)
            if (state.running || state.autoStartOnBoot) {
                LocationEngineLogger.i("Moteur était actif avant redémarrage. Relance en cours...")
                
                val serviceIntent = Intent(context, BackgroundLocationService::class.java).apply {
                    action = BackgroundLocationService.ACTION_RESTORE_ENGINE
                    // Le service restaurera le sessionId depuis les SharedPreferences.
                }

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.startForegroundService(serviceIntent)
                } else {
                    context.startService(serviceIntent)
                }
            } else {
                LocationEngineLogger.d("Moteur était inactif avant redémarrage. Aucune action.")
            }
        }
    }
}
