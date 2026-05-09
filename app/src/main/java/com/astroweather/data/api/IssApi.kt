package com.astroweather.data.api

import com.astroweather.data.model.IssPassResponse
import retrofit2.http.GET
import retrofit2.http.Query

interface IssApi {
    @GET("iss-pass.json")
    suspend fun getPasses(
        @Query("lat") lat: Double,
        @Query("lon") lon: Double,
        @Query("n") n: Int = 3
    ): IssPassResponse
}
