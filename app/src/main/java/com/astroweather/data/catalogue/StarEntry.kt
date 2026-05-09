package com.astroweather.data.catalogue

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = false)
data class StarEntry(
    val proper: String? = null,
    val hip: Int? = null,
    val ra: Double = 0.0,
    val dec: Double = 0.0,
    val mag: Double = 0.0,
    val spect: String? = null,
    val dist: Double = 0.0,
    val con: String? = null
)
