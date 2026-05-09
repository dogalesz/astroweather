package com.astroweather.data.model

import kotlin.math.log10

data class TelescopeProfile(
    val apertureMm: Int,
    val focalLengthMm: Int? = null,
    val eyepieceMm: Int? = null
) {
    val limitingMagnitude: Double
        get() = 2.1 + 5 * log10(apertureMm.toDouble())

    val focalRatio: Double?
        get() = if (focalLengthMm != null) focalLengthMm.toDouble() / apertureMm else null

    val magnification: Int?
        get() = if (focalLengthMm != null && eyepieceMm != null) focalLengthMm / eyepieceMm else null
}
