package com.astroweather.data.model

data class SimbadResult(
    val mainId: String,
    val objectType: String,
    val ra: Double,
    val dec: Double,
    val magnitude: Double?,
    val parallax: Double?,
    val redshift: Double?,
    val spectralType: String?
)
