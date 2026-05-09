package com.astroweather.data.api

import com.squareup.moshi.JsonClass
import retrofit2.http.GET
import retrofit2.http.Query

@JsonClass(generateAdapter = false)
data class SimbadTapResponse(
    val data: List<List<Any?>>? = null
)

interface SimbadApi {

    @GET("simbad/sim-tap/sync")
    suspend fun query(
        @Query("REQUEST") request: String = "doQuery",
        @Query("LANG") lang: String = "ADQL",
        @Query("FORMAT") format: String = "json",
        @Query("QUERY") query: String
    ): SimbadTapResponse
}
