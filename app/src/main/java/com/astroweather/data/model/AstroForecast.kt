package com.astroweather.data.model

data class AstroForecast(
    val locationName: String = "",
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val hourly: HourlyForecast = HourlyForecast(),
    val daily: DailyForecast = DailyForecast(),
    val seeing: SeeingForecast? = null,
    val astronomy: StormGlassAstronomy? = null,
    // Computed fields
    val seeingScore: Int = 0,
    val seeingLabel: String = "",
    val tonightVerdict: String = "",
    val tonightConditionText: String = "",
    val tonightRainText: String = "",
    val currentCloudPercent: Int = 0,
    val currentHumidity: Int = 0,
    val currentWindKmh: Double = 0.0,
    val moonPercent: Int = 0,
    val moonPhaseText: String = "",
    val cloudHigh: Int = 0,
    val cloudMid: Int = 0,
    val cloudLow: Int = 0,
    val astroDarkStart: String = "",
    val astroDarkEnd: String = "",
    val bestObservingWindow: BestObservingWindow? = null,
    val forecastConfidence: ForecastConfidence = ForecastConfidence(),
    val siteCalibrationSamples: Int = 0,
    val siteCloudCorrectionPercent: Double = 0.0,
    val siteSeeingCorrection: Double = 0.0,
    val tonightHours: List<HourlyDataPoint> = emptyList(),
    val fiveDayOutlook: List<DayOutlook> = emptyList(),
    val lastUpdated: String = ""
)

data class HourlyDataPoint(
    val hour: String = "",
    val cloudPercent: Int = 0,
    val isCurrent: Boolean = false
)

data class DayOutlook(
    val dayName: String = "",
    val cloudPercent: Int = 0,
    val rainProbability: Int = 0,
    val maxTemp: Double = 0.0,
    val icon: ObservingIcon = ObservingIcon.RED_CROSS
)

enum class ObservingIcon {
    GREEN_CIRCLE,
    AMBER_HALF,
    RED_CROSS
}

data class StormGlassAstronomy(
    val moonFraction: Double = 0.0,
    val moonPhaseText: String = "",
    val moonrise: String = "",
    val moonset: String = ""
)
