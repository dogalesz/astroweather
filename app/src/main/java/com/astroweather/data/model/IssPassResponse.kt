package com.astroweather.data.model

import com.squareup.moshi.JsonClass

data class IssPassResponse(val response: List<IssPass>)

data class IssPass(
    val duration: Int,
    val risetime: Long
)
