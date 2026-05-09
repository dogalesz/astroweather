package com.astroweather.data.model

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = false)
data class HourlyForecast(
    val time: List<String> = emptyList(),
    @Json(name = "cloudcover") val cloudCover: List<Int> = emptyList(),
    @Json(name = "cloudcover_low") val cloudCoverLow: List<Int> = emptyList(),
    @Json(name = "cloudcover_mid") val cloudCoverMid: List<Int> = emptyList(),
    @Json(name = "cloudcover_high") val cloudCoverHigh: List<Int> = emptyList(),
    @Json(name = "relativehumidity_2m") val relativeHumidity: List<Int> = emptyList(),
    @Json(name = "windspeed_10m") val windSpeed10m: List<Double> = emptyList(),
    @Json(name = "windspeed_120m") val windSpeed120m: List<Double> = emptyList(),
    @Json(name = "precipitation_probability") val precipitationProbability: List<Int> = emptyList(),
    @Json(name = "temperature_2m") val temperature: List<Double> = emptyList(),
    @Json(name = "dewpoint_2m") val dewpoint: List<Double> = emptyList(),
    val visibility: List<Double> = emptyList(),
    val cape: List<Double> = emptyList()
)
