package com.astroweather.domain

import com.astroweather.data.model.SiteConditionReport
import com.astroweather.data.model.SiteForecastCorrection
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import com.astroweather.data.model.AstroForecast
import com.astroweather.data.model.NightVerdict
import com.astroweather.data.model.SiteLearningLevel
import com.astroweather.data.model.WindowQuality
import kotlin.math.roundToInt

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
            level = when {
                nearby.size >= 10 -> SiteLearningLevel.HIGH
                nearby.size >= 4 -> SiteLearningLevel.MODERATE
                else -> SiteLearningLevel.LEARNING
            }
        )
    }

    /**
     * Applies a learned correction to a forecast.
     *
     * This lives here rather than in the view model because it is arithmetic with
     * edge cases — a corrected cloud figure changes the verdict, the window score
     * and the seeing band, and all of them have to move together or the screen
     * contradicts itself. Returns [forecast] untouched when nothing has been
     * learned yet.
     */
    fun applyTo(forecast: AstroForecast, correction: SiteForecastCorrection): AstroForecast {
        if (correction.sampleCount == 0) return forecast

        val correctedHours = forecast.tonightHours.map { hour ->
            hour.copy(cloudPercent = correction.correctedCloudPercent(hour.cloudPercent))
        }
        val darkHours = correctedHours.filter { it.isInDarkWindow }.ifEmpty { correctedHours }
        val correctedDarkCloud = if (darkHours.isEmpty()) {
            correction.correctedCloudPercent(forecast.darkCloudPercent)
        } else {
            darkHours.map { it.cloudPercent }.average().roundToInt()
        }
        val correctedSeeing = correction.correctedSeeingScore(forecast.seeingScore)

        return forecast.copy(
            siteCalibrationSamples = correction.sampleCount,
            siteCloudCorrectionPercent = correction.cloudOffsetPercent,
            siteSeeingCorrection = correction.seeingOffset,
            darkCloudPercent = correctedDarkCloud,
            currentCloudPercent = correction.correctedCloudPercent(forecast.currentCloudPercent),
            seeingScore = correctedSeeing,
            verdict = NightVerdict.fromCloudPercent(correctedDarkCloud.toDouble()),
            tonightHours = correctedHours,
            bestObservingWindow = forecast.bestObservingWindow?.let { window ->
                val correctedScore = (
                    window.score -
                        correction.cloudOffsetPercent * 0.42 +
                        correction.seeingOffset * 2.8
                    ).roundToInt().coerceIn(0, 100)
                window.copy(
                    averageCloudPercent = correction.correctedCloudPercent(window.averageCloudPercent),
                    seeingScore = correction.correctedSeeingScore(window.seeingScore),
                    score = correctedScore,
                    quality = WindowQuality.fromScore(correctedScore)
                )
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
