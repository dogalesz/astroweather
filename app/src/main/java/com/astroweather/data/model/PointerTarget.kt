package com.astroweather.data.model

/**
 * A stable sky target. The initial horizontal coordinates make the pointer usable immediately,
 * while RA/Dec or a solar-system identity lets it keep tracking as the sky moves.
 */
data class PointerTarget(
    val initialAzimuthDeg: Double,
    val initialAltitudeDeg: Double,
    val raHours: Double? = null,
    val declinationDeg: Double? = null,
    val solarBody: SolarBody? = null
)
