package com.camertrack.location_engine_poc.data.remote.api

import com.camertrack.location_engine_poc.data.remote.dto.LocationPayload
import com.camertrack.location_engine_poc.data.remote.dto.LocationSyncRequest
import com.camertrack.location_engine_poc.data.remote.dto.SyncAcknowledgement
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException

/**
 * Implémentation HTTP du service de synchronisation.
 * Utilise OkHttp pour le transport et Moshi pour la sérialisation JSON.
 *
 * @param client Client OkHttp configuré (timeout, intercepteurs)
 * @param baseUrl URL de base de l'API (ex: "httpns://api.camertrack.cm")
 */
class LocationApiServiceImpl(
    private val client: OkHttpClient,
    private val baseUrl: String
) : LocationApiService {

    private val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val JSON = "application/json; charset=utf-8".toMediaType()

    private val syncRequestAdapter = moshi.adapter(LocationSyncRequest::class.java)

    private val ackAdapter = moshi.adapter(SyncAcknowledgement::class.java)

    override suspend fun syncBatch(locations: List<LocationPayload>): Result<SyncAcknowledgement> {
        return try {
            val syncRequest = LocationSyncRequest(locations = locations)
            val json = syncRequestAdapter.toJson(syncRequest)
            val body = json.toRequestBody(JSON)

            val request = Request.Builder()
                .url("$baseUrl/api/locations/location/sync")
                .post(body)
                .build()

            val response = client.newCall(request).execute()

            when {
                response.isSuccessful -> {
                    val responseBody = response.body?.string()
                        ?: return Result.failure(IOException("Empty response body"))
                    val ack = ackAdapter.fromJson(responseBody)
                        ?: return Result.failure(IOException("Failed to parse acknowledgement"))
                    Result.success(ack)
                }
                response.code == 401 || response.code == 429 -> {
                    // Erreur récupérable (auth expirée ou limitation de débit) → retry
                    Result.failure(IOException("Recoverable client error: ${response.code}"))
                }
                response.code in 400..499 -> {
                    // Erreur métier 4xx (autre que 401/429) : les positions sont définitivement invalides
                    val allIds = locations.map { it.id }
                    Result.success(SyncAcknowledgement(synced = emptyList(), failed = allIds))
                }
                else -> {
                    // Erreur serveur 5xx : erreur réseau récupérable → retry
                    Result.failure(IOException("Server error: ${response.code}"))
                }
            }
        } catch (e: IOException) {
            // Timeout, pas de réseau : erreur récupérable → retry
            Result.failure(e)
        }
    }
}
