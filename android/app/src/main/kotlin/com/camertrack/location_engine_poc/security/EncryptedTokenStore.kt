package com.camertrack.location_engine_poc.security

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import com.camertrack.location_engine_poc.utils.LocationEngineLogger

/**
 * Implémentation sécurisée de TokenStore utilisant androidx.security:security-crypto.
 * Chiffre les tokens en utilisant le Keystore matériel Android.
 */
class EncryptedTokenStore(context: Context) : TokenStore {

    private var prefs: SharedPreferences? = null

    init {
        try {
            val masterKey = MasterKey.Builder(context)
                .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                .build()

            prefs = EncryptedSharedPreferences.create(
                context,
                "camertrack_secure_prefs",
                masterKey,
                EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
            )
        } catch (e: Exception) {
            LocationEngineLogger.e("Erreur lors de l'initialisation de EncryptedSharedPreferences", e)
            // Dans un cas réel, on pourrait fallback sur un InMemoryTokenStore ou effacer le Keystore
        }
    }

    override fun saveTokens(accessToken: String, refreshToken: String) {
        prefs?.edit()?.apply {
            putString(KEY_ACCESS_TOKEN, accessToken)
            putString(KEY_REFRESH_TOKEN, refreshToken)
            apply()
        }
    }

    override fun getAccessToken(): String? {
        return prefs?.getString(KEY_ACCESS_TOKEN, null)
    }

    override fun getRefreshToken(): String? {
        return prefs?.getString(KEY_REFRESH_TOKEN, null)
    }

    override fun clear() {
        prefs?.edit()?.apply {
            remove(KEY_ACCESS_TOKEN)
            remove(KEY_REFRESH_TOKEN)
            apply()
        }
    }

    companion object {
        private const val KEY_ACCESS_TOKEN = "access_token"
        private const val KEY_REFRESH_TOKEN = "refresh_token"
    }
}
