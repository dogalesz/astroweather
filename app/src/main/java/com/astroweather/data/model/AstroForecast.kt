package com.astroweather.data.model

import com.astroweather.domain.ObservingConditions
import java.time.LocalDate
import java.time.LocalDateTime

/**
 * Everything the app knows about tonight at one location.
 *
 * Two deliberate choices shape this model.
 *
 * First, the headline numbers describe the **dark window**, not the current hour.
 * A forecast opened at two in the afternoon should not lead with the cloud cover
 * over the observer's head at two in the afternoon; what matters is the sky
 * between astronomical dusk and dawn. The `current*` fields are kept separately
 * for the narrower question of whether it is worth stepping outside right now.
 *
 * Second, nothing here is a display string. Qualities are enums and times are
 * `LocalDateTime`, so the same forecast renders correctly in any language and
 * under either clock format, and a cached forecast does not go stale in English
 * when the user switches language.
 */
data class AstroForecast(
    val locationName: String = "",
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val hourly: HourlyForecast = HourlyForecast(),
    val daily: DailyForecast = DailyForecast(),
    val seeing: SeeingForecast? = null,
    val astronomy: StormGlassAstronomy? = null,

    /** Astronomical darkness. Null at latitudes and dates where night never gets fully dark. */
    val darkStart: LocalDateTime? = null,
    val darkEnd: LocalDateTime? = null,

    // ---- headline assessment, measured across the dark window ----
    val verdict: NightVerdict = NightVerdict.CLOUDY,
    val seeingScore: Int = 0,
    val transparency: ObservingConditions.Transparency? = null,
    val dew: ObservingConditions.DewAssessment? = null,
    val moon: ObservingConditions.MoonInterference? = null,
    val moonPhase: MoonPhase? = null,
    val moonPercent: Int = 0,

    // ---- conditions during darkness ----
    val darkCloudPercent: Int = 0,
    val darkRainProbability: Int = 0,
    val darkWindKmh: Double = 0.0,
    val darkTemperatureCelsius: Double = 0.0,
    val darkHumidityPercent: Int = 0,

    // ---- conditions at this moment ----
    val currentCloudPercent: Int = 0,
    val currentHumidity: Int = 0,
    val currentWindKmh: Double = 0.0,
    val currentTemperatureCelsius: Double = 0.0,

    // ---- cloud structure at the middle of the dark window ----
    val cloudHigh: Int = 0,
    val cloudMid: Int = 0,
    val cloudLow: Int = 0,

    val bestObservingWindow: BestObservingWindow? = null,
    val forecastConfidence: ForecastConfidence = ForecastConfidence(),

    // ---- corrections learned from what the observer actually saw here ----
    val siteCalibrationSamples: Int = 0,
    val siteCloudCorrectionPercent: Double = 0.0,
    val siteSeeingCorrection: Double = 0.0,

    val tonightHours: List<HourlyDataPoint> = emptyList(),
    val fiveDayOutlook: List<DayOutlook> = emptyList(),
    val updatedAt: LocalDateTime? = null
) {
    /** The seeing score as a band the UI can name in the user's language. */
    val seeingQuality: SeeingQuality
        get() = SeeingQuality.fromScore(seeingScore)

    /** True when the location gets no astronomical darkness on this date. */
    val hasAstronomicalDarkness: Boolean
        get() = darkStart != null && darkEnd != null && darkEnd.isAfter(darkStart)
}

/**
 * One hour of the night.
 *
 * Carries the separate quantities an observer weighs rather than a single
 * "good/bad" figure, so the hourly strip can show why an hour is good or bad.
 */
data class HourlyDataPoint(
    val time: LocalDateTime,
    val cloudPercent: Int = 0,
    val highCloudPercent: Int = 0,
    val transparencyScore: Int = 0,
    val seeingScore: Int = 0,
    val windKmh: Double = 0.0,
    val temperatureCelsius: Double = 0.0,
    val rainProbability: Int = 0,
    val dewRisk: DewRisk = DewRisk.NONE,
    val isCurrent: Boolean = false,
    val isInDarkWindow: Boolean = false
)

/**
 * One night in the multi-day outlook.
 *
 * Moon illumination is included because choosing which night to drive out is
 * largely a question of cloud *and* Moon together.
 */
data class DayOutlook(
    val date: LocalDate,
    val cloudPercent: Int = 0,
    val rainProbability: Int = 0,
    val maxTempCelsius: Double = 0.0,
    val moonIlluminationPercent: Int = 0,
    val quality: NightQuality = NightQuality.POOR
)

/** Three-way grading used by the multi-day outlook. */
enum class NightQuality {
    GOOD,
    MIXED,
    POOR
}

data class StormGlassAstronomy(
    val moonFraction: Double = 0.0,
    val moonPhaseText: String = "",
    val moonrise: String = "",
    val moonset: String = ""
)
