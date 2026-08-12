package com.astroweather.data.model

/**
 * The strongest contiguous observing period in tonight's astronomical-darkness window.
 *
 * [startIso] and [endIso] are local date-times from the forecast provider. The display
 * values are intentionally also carried here so UI surfaces and the home-screen widget do
 * not each have to reinterpret dates and time zones.
 */
data class BestObservingWindow(
    val startIso: String = "",
    val endIso: String = "",
    val displayStart: String = "--:--",
    val displayEnd: String = "--:--",
    val durationMinutes: Int = 0,
    val score: Int = 0,
    val label: String = "unavailable",
    val averageCloudPercent: Int = 0,
    val averageRainProbability: Int = 0,
    val averageWindKmh: Double = 0.0,
    val seeingScore: Int = 0
)

/**
 * A deliberately honest confidence estimate.
 *
 * AstroWeather currently has one weather-model source (Open-Meteo), plus optional specialist
 * seeing and astronomy sources. Consequently [isCrossModelAgreement] stays false until two
 * comparable weather models are available; [summary] explains that limitation to the user.
 */
data class ForecastConfidence(
    val score: Int = 0,
    val label: String = "unavailable",
    val availableSources: List<String> = emptyList(),
    val expectedSources: Int = 3,
    val isCrossModelAgreement: Boolean = false,
    val summary: String = "No forecast data is available."
)
