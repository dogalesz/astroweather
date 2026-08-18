package com.astroweather.data.model

import java.time.LocalDateTime

/**
 * The strongest contiguous observing period inside tonight's astronomical darkness.
 *
 * Times are kept as `LocalDateTime` so every surface — screen, widget,
 * notification — formats them once, in the user's language and clock format,
 * instead of each reinterpreting a pre-rendered string.
 */
data class BestObservingWindow(
    val start: LocalDateTime? = null,
    val end: LocalDateTime? = null,
    val durationMinutes: Int = 0,
    val score: Int = 0,
    val quality: WindowQuality = WindowQuality.UNAVAILABLE,
    val averageCloudPercent: Int = 0,
    val averageRainProbability: Int = 0,
    val averageWindKmh: Double = 0.0,
    val seeingScore: Int = 0,
    val transparencyScore: Int = 0
) {
    val isUsable: Boolean
        get() = start != null && end != null && end.isAfter(start)
}

/**
 * A deliberately honest confidence estimate.
 *
 * AstroWeather has one weather model (Open-Meteo) plus optional specialist seeing
 * and astronomy sources, so it cannot claim cross-model agreement — the thing that
 * would actually justify high confidence. [isCrossModelAgreement] therefore stays
 * false, and the UI explains that limitation rather than implying more certainty
 * than the data supports.
 *
 * The reasons are structured rather than a pre-written sentence so the
 * explanation can be translated.
 */
data class ForecastConfidence(
    val score: Int = 0,
    val level: ConfidenceLevel = ConfidenceLevel.UNAVAILABLE,
    val hasSeeingSource: Boolean = false,
    val hasAstronomySource: Boolean = false,
    val weatherModelCount: Int = 0,
    val hourlyCoveragePercent: Int = 0,
    val isCrossModelAgreement: Boolean = false
) {
    /** Number of data sources that answered, out of the three the app can use. */
    val availableSourceCount: Int
        get() = weatherModelCount +
            (if (hasSeeingSource) 1 else 0) +
            (if (hasAstronomySource) 1 else 0)

    val isAvailable: Boolean
        get() = level != ConfidenceLevel.UNAVAILABLE
}
