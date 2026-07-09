package com.camertrack.location_engine_poc.data.remote.api

import com.camertrack.location_engine_poc.data.remote.dto.SosAcknowledgement
import com.camertrack.location_engine_poc.data.remote.dto.SosBatchPayload
import com.camertrack.location_engine_poc.data.remote.dto.SosPayload
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException

class SosApiServiceImpl(
    private val client: OkHttpClient,
    private val baseUrl: String
) : SosApiService {

    private val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val JSON = "application/json; charset=utf-8".toMediaType()

    private val syncRequestAdapter = moshi.adapter(SosBatchPayload::class.java)
    private val ackAdapter = moshi.adapter(SosAcknowledgement::class.java)

    override suspend fun syncSosBatch(payloads: List<SosPayload>): Result<SosAcknowledgement> {
        return try {
            val syncRequest = SosBatchPayload(alerts = payloads)
            val json = syncRequestAdapter.toJson(syncRequest)
            val body = json.toRequestBody(JSON)

            val request = Request.Builder()
                .url("$baseUrl/api/locations/sos/sync")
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
                    Result.failure(IOException("Recoverable client error: ${response.code}"))
                }
                response.code in 400..499 -> {
                    val allIds = payloads.map { it.id }
                    Result.success(SosAcknowledgement(status = "ERROR", message = "Client error", failed = allIds))
                }
                else -> {
                    Result.failure(IOException("Server error: ${response.code}"))
                }
            }
        } catch (e: IOException) {
            Result.failure(e)
        }
    }
}
