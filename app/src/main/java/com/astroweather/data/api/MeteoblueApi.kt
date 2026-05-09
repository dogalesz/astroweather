package com.astroweather.data.api

import com.astroweather.data.model.MeteoblueResponse
import retrofit2.http.GET
import retrofit2.http.Query

interface MeteoblueApi {

    @GET("packages/seeing")
    suspend fun getSeeing(
        @Query("lat") latitude: Double,
        @Query("lon") longitude: Double,
        @Query("apikey") apiKey: String,
        @Query("format") format: String = "json"
    ): MeteoblueResponse
}
