package com.astroweather.data.model

data class CandidateObject(
    val name: String,
    val commonName: String?,
    val type: String,
    val magnitude: Double?,
    val peakAltitudeDeg: Double,
    val peakTimeTonightUtc: String,
    val moonSeparationDeg: Double,
    val darknessOverlapMinutes: Int,
    val score: Double
)
