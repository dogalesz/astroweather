package com.astroweather.data.model

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = false)
data class SeeingForecast(
    @Json(name = "seeing_index_1") val seeingIndex1: List<Double> = emptyList(),
    @Json(name = "seeing_index_2") val seeingIndex2: List<Double> = emptyList(),
    @Json(name = "bad_layers") val badLayers: List<Int> = emptyList(),
    @Json(name = "jet_stream_speed") val jetStreamSpeed: List<Double> = emptyList()
)

@JsonClass(generateAdapter = false)
data class MeteoblueResponse(
    @Json(name = "data_1h") val data1h: SeeingForecast? = null
)
