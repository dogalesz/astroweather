package com.astroweather.data.api

import com.squareup.moshi.JsonClass
import com.astroweather.data.model.DailyForecast
import com.astroweather.data.model.HourlyForecast
import retrofit2.http.GET
import retrofit2.http.Query

@JsonClass(generateAdapter = false)
data class OpenMeteoResponse(
    val hourly: HourlyForecast = HourlyForecast(),
    val daily: DailyForecast = DailyForecast(),
    val timezone: String = ""
)

interface OpenMeteoApi {

    @GET("v1/forecast")
    suspend fun getForecast(
        @Query("latitude") latitude: Double,
        @Query("longitude") longitude: Double,
        @Query("hourly") hourly: String = "cloudcover,cloudcover_low,cloudcover_mid,cloudcover_high,relativehumidity_2m,windspeed_10m,windspeed_120m,precipitation_probability,temperature_2m,dewpoint_2m,visibility,cape",
        @Query("daily") daily: String = "sunrise,sunset,precipitation_probability_max,temperature_2m_max",
        @Query("timezone") timezone: String = "auto",
        @Query("forecast_days") forecastDays: Int = 7
    ): OpenMeteoResponse
}
