package com.astroweather.data.model

import java.util.UUID
import kotlin.math.roundToInt

/** A private, on-device comparison between a forecast and what the observer saw. */
data class SiteConditionReport(
    val id: String = UUID.randomUUID().toString(),
    val recordedAtEpochMillis: Long = System.currentTimeMillis(),
    val locationName: String = "",
    val latitude: Double,
    val longitude: Double,
    val forecastCloudPercent: Int,
    val observedCloudPercent: Int,
    val forecastSeeingScore: Int,
    val observedSeeingScore: Int,
    val notes: String = ""
) {
    companion object {
        fun fromForecast(
            forecast: AstroForecast,
            observedCloudPercent: Int,
            observedSeeingScore: Int,
            notes: String = ""
        ): SiteConditionReport = SiteConditionReport(
            locationName = forecast.locationName,
            latitude = forecast.latitude,
            longitude = forecast.longitude,
            // Learn against the provider's raw value, not the already corrected value,
            // so repeated accurate reports converge instead of oscillating.
            forecastCloudPercent = (
                forecast.darkCloudPercent - forecast.siteCloudCorrectionPercent
                ).roundToInt().coerceIn(0, 100),
            observedCloudPercent = observedCloudPercent.coerceIn(0, 100),
            forecastSeeingScore = (
                forecast.seeingScore - forecast.siteSeeingCorrection
                ).roundToInt().coerceIn(1, 5),
            observedSeeingScore = observedSeeingScore.coerceIn(1, 5),
            notes = notes.trim()
        )
    }
}

/** How far the learned correction can be trusted, from how many reports back it. */
enum class SiteLearningLevel {
    UNAVAILABLE,
    LEARNING,
    MODERATE,
    HIGH
}

/** Location-specific offsets learned only from reports stored on this device. */
data class SiteForecastCorrection(
    val sampleCount: Int = 0,
    val cloudOffsetPercent: Double = 0.0,
    val seeingOffset: Double = 0.0,
    val level: SiteLearningLevel = SiteLearningLevel.UNAVAILABLE
) {
    fun correctedCloudPercent(forecastPercent: Int): Int =
        (forecastPercent + cloudOffsetPercent).roundToInt().coerceIn(0, 100)

    fun correctedSeeingScore(forecastScore: Int): Int =
        (forecastScore + seeingOffset).roundToInt().coerceIn(1, 5)
}
