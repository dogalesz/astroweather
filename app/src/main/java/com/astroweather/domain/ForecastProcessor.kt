package com.astroweather.domain

import com.astroweather.data.api.OpenMeteoResponse
import com.astroweather.data.api.StormGlassResponse
import com.astroweather.data.model.*
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.roundToInt

object ForecastProcessor {

    fun process(
        openMeteo: OpenMeteoResponse,
        meteoblueSeeing: SeeingForecast?,
        stormGlass: StormGlassResponse?,
        locationName: String,
        latitude: Double,
        longitude: Double
    ): AstroForecast {
        val forecastZone = runCatching { ZoneId.of(openMeteo.timezone) }
            .getOrElse { ZoneId.systemDefault() }
        val now = LocalDateTime.now(forecastZone)
        val currentHourIndex = findCurrentHourIndex(openMeteo.hourly.time, now)

        // Current values
        val currentCloud = openMeteo.hourly.cloudCover.getOrElse(currentHourIndex) { 0 }
        val currentHumidity = openMeteo.hourly.relativeHumidity.getOrElse(currentHourIndex) { 0 }
        val currentWind = openMeteo.hourly.windSpeed10m.getOrElse(currentHourIndex) { 0.0 }

        // Cloud layers at current hour
        val cloudHigh = openMeteo.hourly.cloudCoverHigh.getOrElse(currentHourIndex) { 0 }
        val cloudMid = openMeteo.hourly.cloudCoverMid.getOrElse(currentHourIndex) { 0 }
        val cloudLow = openMeteo.hourly.cloudCoverLow.getOrElse(currentHourIndex) { 0 }

        // Astronomy data
        val todayAstro = stormGlass?.data?.firstOrNull()
        val moonFraction = todayAstro?.moonFraction ?: 0.0
        val moonPhaseText = todayAstro?.moonPhase?.closest?.text ?: ""
        val moonPercent = (moonFraction * 100).roundToInt()

        // Twilight calculation
        val todaySunset = parseDateTimeFromDaily(
            openMeteo.daily.sunset.getOrElse(0) { now.toString() }
        )
        val tomorrowSunrise = parseDateTimeFromDaily(
            openMeteo.daily.sunrise.getOrElse(1) { now.plusDays(1).toString() }
        )

        val twilight = TwilightCalculator.calculate(
            latitude = latitude,
            longitude = longitude,
            sunset = todaySunset,
            sunrise = tomorrowSunrise,
            zoneId = forecastZone
        )
        val astroDarkStart = TwilightCalculator.formatTime(twilight.astronomicalDusk)
        val astroDarkEnd = TwilightCalculator.formatTime(twilight.astronomicalDawn)

        // Tonight's verdict (midnight ± 2h)
        val tonightVerdict = computeTonightVerdict(openMeteo, now)

        // Tonight condition + rain text
        val midnightIndex = findMidnightIndex(openMeteo.hourly.time, now)
        val midnightCloud = openMeteo.hourly.cloudCover.getOrElse(midnightIndex) { 0 }
        val midnightRain = openMeteo.hourly.precipitationProbability.getOrElse(midnightIndex) { 0 }
        val tonightConditionText = "cloud $midnightCloud% at midnight"
        val tonightRainText = "rain probability $midnightRain%"

        // Seeing score
        val seeingScore = computeSeeingScore(meteoblueSeeing, openMeteo, currentHourIndex)
        val seeingLabel = seeingScoreLabel(seeingScore)

        // Tonight hours for chart (20:00 to 04:00)
        val tonightHours = computeTonightHours(openMeteo, now)

        // Cloud layers at astro dark midpoint
        val astroDarkMidIndex = findAstroDarkMidIndex(openMeteo.hourly.time, twilight)
        val darkCloudHigh = openMeteo.hourly.cloudCoverHigh.getOrElse(astroDarkMidIndex) { cloudHigh }
        val darkCloudMid = openMeteo.hourly.cloudCoverMid.getOrElse(astroDarkMidIndex) { cloudMid }
        val darkCloudLow = openMeteo.hourly.cloudCoverLow.getOrElse(astroDarkMidIndex) { cloudLow }

        // 5-day outlook
        val fiveDayOutlook = computeFiveDayOutlook(openMeteo, now)

        val bestObservingWindow = ForecastInsightCalculator.bestObservingWindow(
            openMeteo = openMeteo,
            seeing = meteoblueSeeing,
            twilight = twilight,
            moonPercent = moonPercent
        )
        val forecastConfidence = ForecastInsightCalculator.forecastConfidence(
            openMeteo = openMeteo,
            hasMeteoblueSeeing = meteoblueSeeing != null,
            hasStormGlassAstronomy = stormGlass != null
        )

        // Last updated
        val lastUpdated = now.format(DateTimeFormatter.ofPattern("HH:mm"))

        return AstroForecast(
            locationName = locationName,
            latitude = latitude,
            longitude = longitude,
            hourly = openMeteo.hourly,
            daily = openMeteo.daily,
            seeing = meteoblueSeeing,
            astronomy = StormGlassAstronomy(
                moonFraction = moonFraction,
                moonPhaseText = moonPhaseText,
                moonrise = todayAstro?.moonrise ?: "",
                moonset = todayAstro?.moonset ?: ""
            ),
            seeingScore = seeingScore,
            seeingLabel = seeingLabel,
            tonightVerdict = tonightVerdict,
            tonightConditionText = tonightConditionText,
            tonightRainText = tonightRainText,
            currentCloudPercent = currentCloud,
            currentHumidity = currentHumidity,
            currentWindKmh = currentWind,
            moonPercent = moonPercent,
            moonPhaseText = moonPhaseText,
            cloudHigh = darkCloudHigh,
            cloudMid = darkCloudMid,
            cloudLow = darkCloudLow,
            astroDarkStart = astroDarkStart,
            astroDarkEnd = astroDarkEnd,
            bestObservingWindow = bestObservingWindow,
            forecastConfidence = forecastConfidence,
            tonightHours = tonightHours,
            fiveDayOutlook = fiveDayOutlook,
            lastUpdated = lastUpdated
        )
    }

    private fun findCurrentHourIndex(times: List<String>, now: LocalDateTime): Int {
        val nowStr = now.format(DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:00"))
        return times.indexOfFirst { it == nowStr }.coerceAtLeast(0)
    }

    private fun findMidnightIndex(times: List<String>, now: LocalDateTime): Int {
        val tonight = if (now.hour >= 12) now.toLocalDate().plusDays(1) else now.toLocalDate()
        val midnightStr = "${tonight.format(DateTimeFormatter.ISO_LOCAL_DATE)}T00:00"
        return times.indexOfFirst { it == midnightStr }.coerceAtLeast(0)
    }

    private fun findAstroDarkMidIndex(
        times: List<String>,
        twilight: TwilightCalculator.TwilightTimes
    ): Int {
        val midPoint = twilight.astronomicalDusk.plusMinutes(
            java.time.Duration.between(twilight.astronomicalDusk, twilight.astronomicalDawn).toMinutes() / 2
        )
        val midStr = midPoint.format(DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:00"))
        val idx = times.indexOfFirst { it == midStr }
        return if (idx >= 0) idx else {
            val fallback = midPoint.format(DateTimeFormatter.ofPattern("yyyy-MM-dd'T'")) + "00:00"
            times.indexOfFirst { it == fallback }.coerceAtLeast(0)
        }
    }

    private fun parseDateTimeFromDaily(value: String): LocalDateTime {
        return try {
            LocalDateTime.parse(value, DateTimeFormatter.ISO_LOCAL_DATE_TIME)
        } catch (_: Exception) {
            try {
                LocalDateTime.parse(value)
            } catch (_: Exception) {
                LocalDateTime.now()
            }
        }
    }

    fun computeTonightVerdict(openMeteo: OpenMeteoResponse, now: LocalDateTime): String {
        val midnightIndex = findMidnightIndex(openMeteo.hourly.time, now)
        val indices = ((midnightIndex - 2)..(midnightIndex + 2)).filter {
            it in openMeteo.hourly.cloudCover.indices
        }
        if (indices.isEmpty()) return "Cloudy"
        val avgCloud = indices.map { openMeteo.hourly.cloudCover[it] }.average()
        return when {
            avgCloud <= 15 -> "Clear"
            avgCloud <= 40 -> "Fair"
            avgCloud <= 70 -> "Cloudy"
            else -> "Socked in"
        }
    }

    fun computeSeeingScore(
        seeing: SeeingForecast?,
        openMeteo: OpenMeteoResponse,
        hourIndex: Int
    ): Int {
        val baseSeeing = seeing?.seeingIndex1?.getOrElse(hourIndex.coerceAtMost((seeing.seeingIndex1.size - 1).coerceAtLeast(0))) { 3.0 } ?: 3.0
        var score = baseSeeing

        // Wind at 120m penalty
        val wind120m = openMeteo.hourly.windSpeed120m.getOrElse(hourIndex) { 0.0 }
        if (wind120m > 35.0) {
            score -= (wind120m - 35.0) / 20.0
        }

        // High cloud cover penalty
        val highCloud = openMeteo.hourly.cloudCoverHigh.getOrElse(hourIndex) { 0 }
        if (highCloud > 20) {
            score -= (highCloud - 20).toDouble() / 40.0
        }

        // CAPE penalty
        val cape = openMeteo.hourly.cape.getOrElse(hourIndex) { 0.0 }
        if (cape > 500) {
            score -= (cape - 500) / 500.0
        }

        return score.roundToInt().coerceIn(1, 5)
    }

    fun seeingScoreLabel(score: Int): String = when (score) {
        1 -> "poor"
        2 -> "mediocre"
        3 -> "moderate"
        4 -> "good"
        5 -> "excellent"
        else -> "unknown"
    }

    fun cloudBarColor(cloudPercent: Int): Long = when {
        cloudPercent <= 20 -> 0xFF639922
        cloudPercent <= 55 -> 0xFFEF9F27
        else -> 0xFFA32D2D
    }

    fun computeTonightHours(openMeteo: OpenMeteoResponse, now: LocalDateTime): List<HourlyDataPoint> {
        val today = if (now.hour >= 12) now.toLocalDate() else now.toLocalDate().minusDays(1)
        val result = mutableListOf<HourlyDataPoint>()
        val currentHour = now.hour

        for (h in 20..28) {
            val actualHour = h % 24
            val date = if (h < 24) today else today.plusDays(1)
            val timeStr = "${date.format(DateTimeFormatter.ISO_LOCAL_DATE)}T${String.format("%02d", actualHour)}:00"
            val idx = openMeteo.hourly.time.indexOf(timeStr)
            val cloud = if (idx >= 0) openMeteo.hourly.cloudCover.getOrElse(idx) { 0 } else 0
            val isCurrent = (date == now.toLocalDate() && actualHour == currentHour) ||
                    (date == now.toLocalDate().plusDays(1) && actualHour == currentHour)

            result.add(
                HourlyDataPoint(
                    hour = String.format("%02d:00", actualHour),
                    cloudPercent = cloud,
                    isCurrent = isCurrent
                )
            )
        }
        return result
    }

    fun computeFiveDayOutlook(openMeteo: OpenMeteoResponse, now: LocalDateTime): List<DayOutlook> {
        val result = mutableListOf<DayOutlook>()
        val daily = openMeteo.daily
        for (i in 0 until minOf(5, daily.time.size)) {
            val date = LocalDate.parse(daily.time[i])
            val dayName = date.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.getDefault())
            val rainProb = daily.precipitationProbabilityMax.getOrElse(i) { 0 }
            val maxTemp = daily.temperatureMax.getOrElse(i) { 0.0 }

            // Compute avg nightly cloud for this day
            val nightStart = "${daily.time[i]}T20:00"
            val nextDay = date.plusDays(1)
            val nightEnd = "${nextDay.format(DateTimeFormatter.ISO_LOCAL_DATE)}T04:00"

            val nightIndices = openMeteo.hourly.time.indices.filter { idx ->
                val t = openMeteo.hourly.time[idx]
                t >= nightStart && t <= nightEnd
            }

            val avgNightCloud = if (nightIndices.isNotEmpty()) {
                nightIndices.map { openMeteo.hourly.cloudCover.getOrElse(it) { 0 } }.average().roundToInt()
            } else {
                50
            }

            val icon = when {
                avgNightCloud > 60 || rainProb > 40 -> ObservingIcon.RED_CROSS
                avgNightCloud in 30..60 -> ObservingIcon.AMBER_HALF
                else -> ObservingIcon.GREEN_CIRCLE
            }

            result.add(
                DayOutlook(
                    dayName = dayName,
                    cloudPercent = avgNightCloud,
                    rainProbability = rainProb,
                    maxTemp = maxTemp,
                    icon = icon
                )
            )
        }
        return result
    }
}
