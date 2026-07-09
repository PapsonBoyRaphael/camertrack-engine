package com.camertrack.location_engine_poc.notification

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import com.camertrack.location_engine_poc.MainActivity
import com.camertrack.location_engine_poc.utils.LocationEngineLogger

/**
 * Gère la création des canaux de notification et la construction de la notification persistante
 * requise pour le Foreground Service.
 */
class NotificationHelper(private val context: Context) {

    companion object {
        const val CHANNEL_ID = "location_engine_channel"
        private const val CHANNEL_NAME = "Suivi Géolocalisation CamerTrack"
        private const val CHANNEL_DESCRIPTION = "Notification obligatoire indiquant que le suivi GPS est en cours."
        const val NOTIFICATION_ID = 4242
    }

    private val notificationManager: NotificationManager by lazy {
        context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    }

    init {
        createNotificationChannel()
    }

    /**
     * Crée le canal de notification requis pour Android 8.0+ (API 26+).
     */
    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            if (notificationManager.getNotificationChannel(CHANNEL_ID) == null) {
                LocationEngineLogger.d("Création du canal de notification Android...")
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    CHANNEL_NAME,
                    NotificationManager.IMPORTANCE_LOW // Faible importance pour éviter le son répétitif à chaque update
                ).apply {
                    description = CHANNEL_DESCRIPTION
                    setShowBadge(false)
                }
                notificationManager.createNotificationChannel(channel)
            }
        }
    }

    /**
     * Construit la notification persistante.
     */
    fun buildNotification(): Notification {
        // Intent pour ouvrir MainActivity lors d'un clic sur la notification
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
        }

        // Configuration du flag de PendingIntent selon la version d'Android
        val pendingIntentFlags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        } else {
            PendingIntent.FLAG_UPDATE_CURRENT
        }

        val pendingIntent = PendingIntent.getActivity(
            context,
            0,
            intent,
            pendingIntentFlags
        )

        // Icône de géolocalisation système par défaut si l'icône de l'app n'est pas encore prête
        val iconResId = android.R.drawable.ic_menu_mylocation

        return NotificationCompat.Builder(context, CHANNEL_ID)
            .setContentTitle("CamerTrack PoC")
            .setContentText("Le suivi de géolocalisation est actif en arrière-plan")
            .setSmallIcon(iconResId)
            .setOngoing(true) // Indique que la notification est persistante
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setContentIntent(pendingIntent)
            .build()
    }
}
