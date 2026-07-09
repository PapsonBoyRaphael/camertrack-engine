package com.camertrack.location_engine_poc.security

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import com.camertrack.location_engine_poc.utils.LocationEngineLogger
import java.util.UUID

/**
 * Gère l'identité unique du bracelet (identifiant_unique).
 * Cet identifiant est généré une seule fois au premier démarrage
 * et conservé de manière sécurisée dans l'Android Keystore.
 */
class BraceletIdentityManager(context: Context) {

    private var prefs: SharedPreferences? = null

    init {
        try {
            val masterKey = MasterKey.Builder(context)
                .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                .build()

            prefs = EncryptedSharedPreferences.create(
                context,
                "camertrack_identity_prefs",
                masterKey,
                EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
            )
        } catch (e: Exception) {
            LocationEngineLogger.e("Erreur lors de l'initialisation de EncryptedSharedPreferences pour l'identité", e)
        }
    }

    /**
     * Retourne l'identifiant unique du bracelet. S'il n'existe pas, il est généré et sauvegardé.
     */
    fun getIdentifiantUnique(): String {
        val existingId = prefs?.getString(KEY_IDENTIFIANT_UNIQUE, null)
        if (existingId != null) {
            return existingId
        }

        val newId = UUID.randomUUID().toString()
        prefs?.edit()?.apply {
            putString(KEY_IDENTIFIANT_UNIQUE, newId)
            apply()
        }
        LocationEngineLogger.d("Nouvel identifiant_unique généré : $newId")
        return newId
    }

    companion object {
        private const val KEY_IDENTIFIANT_UNIQUE = "identifiant_unique"
    }
}
