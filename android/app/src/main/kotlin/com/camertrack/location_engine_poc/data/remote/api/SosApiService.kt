package com.camertrack.location_engine_poc.data.remote.api

import com.camertrack.location_engine_poc.data.remote.dto.SosAcknowledgement
import com.camertrack.location_engine_poc.data.remote.dto.SosPayload

interface SosApiService {
    suspend fun syncSosBatch(payloads: List<SosPayload>): Result<SosAcknowledgement>
}
