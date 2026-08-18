package com.astroweather.data.model


data class IssPassResponse(val response: List<IssPassPrediction>)

data class IssPassPrediction(
    val duration: Int,
    val risetime: Long
)
