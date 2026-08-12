package com.astroweather.data.api

import com.astroweather.data.model.IssPassResponse
import retrofit2.http.GET
import retrofit2.http.Query

interface IssApi {
    /**
     * Open Notify now serves its API origin over TLS. The pass endpoint has been
     * retired upstream, so callers must continue to treat an unavailable response
     * as optional data (as EventCheckerUseCase already does).
     */
    @GET("iss-pass.json")
    suspend fun getPasses(
        @Query("lat") lat: Double,
        @Query("lon") lon: Double,
        @Query("n") n: Int = 3
    ): IssPassResponse

    companion object {
        const val BASE_URL = "https://api.open-notify.org/"
    }
}
