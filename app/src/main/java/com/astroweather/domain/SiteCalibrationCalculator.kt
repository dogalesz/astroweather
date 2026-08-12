package com.astroweather.domain

import com.astroweather.data.model.SiteConditionReport
import com.astroweather.data.model.SiteForecastCorrection
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

object SiteCalibrationCalculator {

    fun correctionFor(
        reports: List<SiteConditionReport>,
        latitude: Double,
        longitude: Double,
        radiusKm: Double = 50.0,
        nowEpochMillis: Long = System.currentTimeMillis()
    ): SiteForecastCorrection {
        val nearby = reports
            .filter { distanceKm(latitude, longitude, it.latitude, it.longitude) <= radiusKm }
            .sortedByDescending { it.recordedAtEpochMillis }
            .take(30)

        if (nearby.isEmpty()) return SiteForecastCorrection()

        var totalWeight = 0.0
        var cloudDelta = 0.0
        var seeingDelta = 0.0
        nearby.forEach { report ->
            val ageDays = ((nowEpochMillis - report.recordedAtEpochMillis).coerceAtLeast(0L) /
                86_400_000.0)
            // Fresh observations count more, while old ones still retain a small influence.
            val weight = 1.0 / (1.0 + ageDays / 30.0)
            totalWeight += weight
            cloudDelta += (report.observedCloudPercent - report.forecastCloudPercent) * weight
            seeingDelta += (report.observedSeeingScore - report.forecastSeeingScore) * weight
        }

        return SiteForecastCorrection(
            sampleCount = nearby.size,
            cloudOffsetPercent = (cloudDelta / totalWeight).coerceIn(-40.0, 40.0),
            seeingOffset = (seeingDelta / totalWeight).coerceIn(-2.0, 2.0),
            confidenceLabel = when {
                nearby.size >= 10 -> "high"
                nearby.size >= 4 -> "moderate"
                else -> "learning"
            }
        )
    }

    private fun distanceKm(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val earthRadiusKm = 6_371.0
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = sin(dLat / 2).pow(2) +
            cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLon / 2).pow(2)
        return 2 * earthRadiusKm * asin(sqrt(a.coerceIn(0.0, 1.0)))
    }
}
