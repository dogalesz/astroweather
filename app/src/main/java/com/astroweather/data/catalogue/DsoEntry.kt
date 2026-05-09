package com.astroweather.data.catalogue

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = false)
data class DsoEntry(
    val name: String = "",
    @Json(name = "common_name") val commonName: String? = null,
    val type: String? = null,
    val ra: Double = 0.0,
    val dec: Double = 0.0,
    val mag: Double? = null,
    @Json(name = "size_maj") val sizeMaj: Double? = null,
    val distance: Double? = null,
    val con: String? = null
)
