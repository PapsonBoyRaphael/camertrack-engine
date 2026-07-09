package com.camertrack.location_engine_poc.provisioning

import com.google.gson.annotations.SerializedName

data class BraceletRegistrationPayload(
    @SerializedName("identifiant_unique") val identifiantUnique: String,
    @SerializedName("modele") val modele: String,
    @SerializedName("version_app") val versionApp: String
)

data class BraceletRegistrationResponse(
    @SerializedName("status") val status: String,
    @SerializedName("bracelet_associe") val braceletAssocie: Boolean,
    @SerializedName("access_token") val accessToken: String?,
    @SerializedName("refresh_token") val refreshToken: String?
)
