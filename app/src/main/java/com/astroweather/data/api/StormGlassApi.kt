package com.astroweather.data.api

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.Query

@JsonClass(generateAdapter = false)
data class StormGlassResponse(
    val data: List<StormGlassDayData> = emptyList()
)

@JsonClass(generateAdapter = false)
data class StormGlassDayData(
    val time: String = "",
    val moonrise: String? = null,
    val moonset: String? = null,
    @Json(name = "moonFraction") val moonFraction: Double = 0.0,
    val moonPhase: StormGlassMoonPhase? = null
)

@JsonClass(generateAdapter = false)
data class StormGlassMoonPhase(
    val closest: StormGlassMoonPhaseClosest? = null
)

@JsonClass(generateAdapter = false)
data class StormGlassMoonPhaseClosest(
    val text: String = ""
)

interface StormGlassApi {

    @GET("v2/astronomy/point")
    suspend fun getAstronomy(
        @Query("lat") latitude: Double,
        @Query("lng") longitude: Double,
        @Header("Authorization") apiKey: String
    ): StormGlassResponse
}
