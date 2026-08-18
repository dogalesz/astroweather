package com.astroweather.domain

import com.astroweather.data.api.OpenMeteoResponse
import com.astroweather.data.api.StormGlassResponse
import com.astroweather.data.model.AstroForecast
import com.astroweather.data.model.DayOutlook
import com.astroweather.data.model.HourlyDataPoint
import com.astroweather.data.model.MoonPhase
import com.astroweather.data.model.NightQuality
import com.astroweather.data.model.NightVerdict
import com.astroweather.data.model.SeeingForecast
import com.astroweather.data.model.SeeingQuality
import com.astroweather.data.model.StormGlassAstronomy
import io.github.cosinekitty.astronomy.Body
import io.github.cosinekitty.astronomy.Time
import io.github.cosinekitty.astronomy.illumination
import io.github.cosinekitty.astronomy.moonPhase
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

/**
 * Turns raw provider responses into the night the app actually talks about.
 *
 * The organising idea is that everything is measured over the dark window. The
 * old behaviour — reading the current hour — produced a screen that at lunchtime
 * described lunchtime, which is of no use to someone deciding whether to pack the
 * car for tonight.
 */
object ForecastProcessor {

    fun process(
        openMeteo: OpenMeteoResponse,
        meteoblueSeeing: SeeingForecast?,
        stormGlass: StormGlassResponse?,
        locationName: String,
        latitude: Double,
        longitude: Double
    ): AstroForecast {
        val zone = runCatching { ZoneId.of(openMeteo.timezone) }
            .getOrElse { ZoneId.systemDefault() }
        val now = LocalDateTime.now(zone)
        val currentHourIndex = findCurrentHourIndex(openMeteo.hourly.time, now)

        val twilight = computeTwilight(openMeteo, latitude, longitude, zone, now)
        val darkStart = twilight.astronomicalDusk
        val darkEnd = twilight.astronomicalDawn

        // Every hour of tonight, each carrying the separate quantities that make
        // an hour good or bad rather than one blended score.
        val tonightHours = buildTonightHours(
            openMeteo = openMeteo,
            seeing = meteoblueSeeing,
            now = now,
            darkStart = darkStart,
            darkEnd = darkEnd
        )
        val darkHours = tonightHours.filter { it.isInDarkWindow }
        // Before dusk there are no dark hours yet in the returned range; fall back
        // to the whole night strip so the headline is never empty.
        val assessed = darkHours.ifEmpty { tonightHours }

        val darkCloud = assessed.map { it.cloudPercent }.averageOrZero()
        val darkRain = assessed.map { it.rainProbability }.averageOrZero()
        val darkWind = assessed.map { it.windKmh }.averageOrNull() ?: 0.0
        val darkTemperature = assessed.map { it.temperatureCelsius }.averageOrNull() ?: 0.0

        val darkMidIndex = indexNearest(openMeteo.hourly.time, midpoint(darkStart, darkEnd))
        val darkHumidity = openMeteo.hourly.relativeHumidity.getOrElse(darkMidIndex) { 0 }

        val transparency = ObservingConditions.transparency(
            relativeHumidityPercent = darkHumidity,
            visibilityMetres = openMeteo.hourly.visibility.getOrElse(darkMidIndex) { 0.0 },
            highCloudPercent = openMeteo.hourly.cloudCoverHigh.getOrElse(darkMidIndex) { 0 },
            totalCloudPercent = darkCloud
        )
        val dew = ObservingConditions.dewRisk(
            temperatureCelsius = openMeteo.hourly.temperature.getOrElse(darkMidIndex) { darkTemperature },
            dewPointCelsius = openMeteo.hourly.dewpoint.getOrElse(darkMidIndex) { darkTemperature },
            windSpeedKmh = openMeteo.hourly.windSpeed10m.getOrElse(darkMidIndex) { darkWind },
            cloudPercent = darkCloud
        )
        val moon = ObservingConditions.moonInterference(
            latitude = latitude,
            longitude = longitude,
            windowStart = darkStart,
            windowEnd = darkEnd,
            zoneId = zone
        )

        val seeingScore = computeSeeingScore(meteoblueSeeing, openMeteo, darkMidIndex)

        val bestObservingWindow = ForecastInsightCalculator.bestObservingWindow(
            openMeteo = openMeteo,
            seeing = meteoblueSeeing,
            twilight = twilight,
            moonPercent = moon.illuminationPercent
        )
        val forecastConfidence = ForecastInsightCalculator.forecastConfidence(
            openMeteo = openMeteo,
            hasMeteoblueSeeing = meteoblueSeeing != null,
            hasStormGlassAstronomy = stormGlass != null
        )

        val todayAstro = stormGlass?.data?.firstOrNull()

        return AstroForecast(
            locationName = locationName,
            latitude = latitude,
            longitude = longitude,
            hourly = openMeteo.hourly,
            daily = openMeteo.daily,
            seeing = meteoblueSeeing,
            astronomy = StormGlassAstronomy(
                moonFraction = todayAstro?.moonFraction ?: (moon.illuminationPercent / 100.0),
                moonPhaseText = todayAstro?.moonPhase?.closest?.text ?: "",
                moonrise = todayAstro?.moonrise ?: "",
                moonset = todayAstro?.moonset ?: ""
            ),
            darkStart = darkStart.takeIf { twilight.hasAstronomicalNight },
            darkEnd = darkEnd.takeIf { twilight.hasAstronomicalNight },
            verdict = NightVerdict.fromCloudPercent(darkCloud.toDouble()),
            seeingScore = seeingScore,
            transparency = transparency,
            dew = dew,
            moon = moon,
            moonPhase = currentMoonPhase(midpoint(darkStart, darkEnd), zone),
            moonPercent = moon.illuminationPercent,
            darkCloudPercent = darkCloud,
            darkRainProbability = darkRain,
            darkWindKmh = darkWind,
            darkTemperatureCelsius = darkTemperature,
            darkHumidityPercent = darkHumidity,
            currentCloudPercent = openMeteo.hourly.cloudCover.getOrElse(currentHourIndex) { 0 },
            currentHumidity = openMeteo.hourly.relativeHumidity.getOrElse(currentHourIndex) { 0 },
            currentWindKmh = openMeteo.hourly.windSpeed10m.getOrElse(currentHourIndex) { 0.0 },
            currentTemperatureCelsius = openMeteo.hourly.temperature.getOrElse(currentHourIndex) { 0.0 },
            cloudHigh = openMeteo.hourly.cloudCoverHigh.getOrElse(darkMidIndex) { 0 },
            cloudMid = openMeteo.hourly.cloudCoverMid.getOrElse(darkMidIndex) { 0 },
            cloudLow = openMeteo.hourly.cloudCoverLow.getOrElse(darkMidIndex) { 0 },
            bestObservingWindow = bestObservingWindow,
            forecastConfidence = forecastConfidence,
            tonightHours = tonightHours,
            fiveDayOutlook = computeOutlook(openMeteo, latitude, longitude, zone),
            updatedAt = now
        )
    }

    // ------------------------------------------------------------- night hours --

    /**
     * The hours of tonight worth showing, from an hour before dusk to an hour
     * after dawn, clipped to the data the provider returned.
     *
     * The strip deliberately starts before darkness so the observer can see the
     * sky clearing (or closing in) as the night begins.
     */
    fun buildTonightHours(
        openMeteo: OpenMeteoResponse,
        seeing: SeeingForecast?,
        now: LocalDateTime,
        darkStart: LocalDateTime,
        darkEnd: LocalDateTime
    ): List<HourlyDataPoint> {
        val from = darkStart.minusHours(1)
        val to = darkEnd.plusHours(1)

        return openMeteo.hourly.time.mapIndexedNotNull { index, raw ->
            val time = parseLocalDateTime(raw) ?: return@mapIndexedNotNull null
            if (time.isBefore(from) || time.isAfter(to)) return@mapIndexedNotNull null

            val cloud = openMeteo.hourly.cloudCover.getOrElse(index) { 0 }.coerceIn(0, 100)
            val highCloud = openMeteo.hourly.cloudCoverHigh.getOrElse(index) { 0 }.coerceIn(0, 100)
            val humidity = openMeteo.hourly.relativeHumidity.getOrElse(index) { 0 }
            val wind = openMeteo.hourly.windSpeed10m.getOrElse(index) { 0.0 }
            val temperature = openMeteo.hourly.temperature.getOrElse(index) { 0.0 }
            val dewPoint = openMeteo.hourly.dewpoint.getOrElse(index) { temperature }

            HourlyDataPoint(
                time = time,
                cloudPercent = cloud,
                highCloudPercent = highCloud,
                transparencyScore = ObservingConditions.transparency(
                    relativeHumidityPercent = humidity,
                    visibilityMetres = openMeteo.hourly.visibility.getOrElse(index) { 0.0 },
                    highCloudPercent = highCloud,
                    totalCloudPercent = cloud
                ).score,
                seeingScore = computeSeeingScore(seeing, openMeteo, index),
                windKmh = wind,
                temperatureCelsius = temperature,
                rainProbability = openMeteo.hourly.precipitationProbability
                    .getOrElse(index) { 0 }.coerceIn(0, 100),
                dewRisk = ObservingConditions.dewRisk(
                    temperatureCelsius = temperature,
                    dewPointCelsius = dewPoint,
                    windSpeedKmh = wind,
                    cloudPercent = cloud
                ).risk,
                isCurrent = time.hour == now.hour && time.toLocalDate() == now.toLocalDate(),
                isInDarkWindow = !time.isBefore(darkStart) && time.isBefore(darkEnd)
            )
        }
    }

    // ----------------------------------------------------------------- scoring --

    /**
     * Seeing on the familiar 1–5 scale.
     *
     * Meteoblue's seeing index is used when a key is configured. Otherwise the
     * score falls back to the atmospheric indicators the free source does provide:
     * a fast jet stream aloft, thick cirrus, and convective instability all break
     * up the image.
     */
    fun computeSeeingScore(
        seeing: SeeingForecast?,
        openMeteo: OpenMeteoResponse,
        hourIndex: Int
    ): Int {
        val seeingSeries = seeing?.seeingIndex1
        val base = if (seeingSeries != null && seeingSeries.isNotEmpty()) {
            seeingSeries.getOrElse(hourIndex.coerceAtMost(seeingSeries.size - 1)) { 3.0 }
        } else {
            3.0
        }
        var score = base

        // Jet-stream wind aloft is the dominant cause of poor seeing.
        val wind120m = openMeteo.hourly.windSpeed120m.getOrElse(hourIndex) { 0.0 }
        if (wind120m > 35.0) score -= (wind120m - 35.0) / 20.0

        val highCloud = openMeteo.hourly.cloudCoverHigh.getOrElse(hourIndex) { 0 }
        if (highCloud > 20) score -= (highCloud - 20).toDouble() / 40.0

        val cape = openMeteo.hourly.cape.getOrElse(hourIndex) { 0.0 }
        if (cape > 500) score -= (cape - 500) / 500.0

        return score.roundToInt().coerceIn(1, 5)
    }

    /** Bar colour for an hour of cloud cover, as an ARGB value. */
    fun cloudBarColor(cloudPercent: Int): Long = when {
        cloudPercent <= 20 -> 0xFF639922
        cloudPercent <= 55 -> 0xFFEF9F27
        else -> 0xFFA32D2D
    }

    /** Verdict for a night, from the mean cloud cover across its dark hours. */
    fun computeTonightVerdict(openMeteo: OpenMeteoResponse, now: LocalDateTime): NightVerdict {
        val midnightIndex = findMidnightIndex(openMeteo.hourly.time, now)
        val indices = ((midnightIndex - 2)..(midnightIndex + 2))
            .filter { it in openMeteo.hourly.cloudCover.indices }
        if (indices.isEmpty()) return NightVerdict.CLOUDY
        return NightVerdict.fromCloudPercent(
            indices.map { openMeteo.hourly.cloudCover[it] }.average()
        )
    }

    fun seeingQuality(score: Int): SeeingQuality = SeeingQuality.fromScore(score)

    // ----------------------------------------------------------------- outlook --

    /**
     * The nights ahead, graded on cloud and rain and annotated with Moon
     * illumination — the two things that decide which night is worth taking off
     * work for.
     */
    fun computeOutlook(
        openMeteo: OpenMeteoResponse,
        latitude: Double,
        longitude: Double,
        zone: ZoneId
    ): List<DayOutlook> {
        val daily = openMeteo.daily
        return (0 until minOf(7, daily.time.size)).mapNotNull { index ->
            val date = runCatching { LocalDate.parse(daily.time[index]) }.getOrNull()
                ?: return@mapNotNull null
            val rainProbability = daily.precipitationProbabilityMax.getOrElse(index) { 0 }
            val maxTemperature = daily.temperatureMax.getOrElse(index) { 0.0 }

            // Average the cloud over that night, not over the daylight hours.
            val nightStart = date.atTime(21, 0)
            val nightEnd = date.plusDays(1).atTime(4, 0)
            val nightClouds = openMeteo.hourly.time.mapIndexedNotNull { hourIndex, raw ->
                val time = parseLocalDateTime(raw) ?: return@mapIndexedNotNull null
                if (time.isBefore(nightStart) || time.isAfter(nightEnd)) return@mapIndexedNotNull null
                openMeteo.hourly.cloudCover.getOrElse(hourIndex) { return@mapIndexedNotNull null }
            }
            val averageCloud = if (nightClouds.isEmpty()) 50 else nightClouds.average().roundToInt()

            DayOutlook(
                date = date,
                cloudPercent = averageCloud,
                rainProbability = rainProbability,
                maxTempCelsius = maxTemperature,
                moonIlluminationPercent = moonIlluminationPercent(
                    date.plusDays(1).atStartOfDay(), zone
                ),
                quality = when {
                    averageCloud > 60 || rainProbability > 40 -> NightQuality.POOR
                    averageCloud in 30..60 -> NightQuality.MIXED
                    else -> NightQuality.GOOD
                }
            )
        }
    }

    // ------------------------------------------------------------------ shared --

    private fun computeTwilight(
        openMeteo: OpenMeteoResponse,
        latitude: Double,
        longitude: Double,
        zone: ZoneId,
        now: LocalDateTime
    ): TwilightCalculator.TwilightTimes {
        // Which night is "tonight" depends on the hour. After noon it is the one
        // about to start; in the small hours it is the one already under way, and
        // that night's sunset was yesterday. The provider's window begins today, so
        // yesterday's sunset is taken from today's shifted back a day — sunset moves
        // by a couple of minutes between consecutive days, well inside the accuracy
        // the twilight search needs from its starting point.
        val isAfterNoon = now.hour >= 12
        val sunset = parseLocalDateTime(openMeteo.daily.sunset.getOrElse(0) { "" })
            ?.let { if (isAfterNoon) it else it.minusDays(1) }
            ?: now.toLocalDate().atTime(20, 0).let { if (isAfterNoon) it else it.minusDays(1) }
        val sunriseIndex = if (isAfterNoon) 1 else 0
        val sunrise = parseLocalDateTime(openMeteo.daily.sunrise.getOrElse(sunriseIndex) { "" })
            ?: sunset.plusHours(10)
        return TwilightCalculator.calculate(latitude, longitude, sunset, sunrise, zone)
    }

    private fun currentMoonPhase(at: LocalDateTime, zone: ZoneId): MoonPhase? = try {
        MoonPhase.fromPhaseAngle(moonPhase(at.toAstronomyTime(zone)))
    } catch (_: Exception) {
        null
    }

    private fun moonIlluminationPercent(at: LocalDateTime, zone: ZoneId): Int = try {
        (illumination(Body.Moon, at.toAstronomyTime(zone)).phaseFraction * 100.0)
            .roundToInt()
            .coerceIn(0, 100)
    } catch (_: Exception) {
        0
    }

    private fun LocalDateTime.toAstronomyTime(zone: ZoneId): Time =
        Time.fromMillisecondsSince1970(atZone(zone).toInstant().toEpochMilli())

    private fun midpoint(start: LocalDateTime, end: LocalDateTime): LocalDateTime {
        val minutes = java.time.Duration.between(start, end).toMinutes()
        return if (minutes <= 0) start else start.plusMinutes(minutes / 2)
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

    /** Index of the forecast hour closest to [target], or 0 when nothing parses. */
    private fun indexNearest(times: List<String>, target: LocalDateTime): Int {
        var bestIndex = 0
        var bestDistance = Long.MAX_VALUE
        times.forEachIndexed { index, raw ->
            val time = parseLocalDateTime(raw) ?: return@forEachIndexed
            val distance = kotlin.math.abs(
                java.time.Duration.between(time, target).toMinutes()
            )
            if (distance < bestDistance) {
                bestDistance = distance
                bestIndex = index
            }
        }
        return bestIndex
    }

    private fun parseLocalDateTime(value: String): LocalDateTime? = try {
        LocalDateTime.parse(value, DateTimeFormatter.ISO_LOCAL_DATE_TIME)
    } catch (_: Exception) {
        try {
            LocalDateTime.parse(value)
        } catch (_: Exception) {
            null
        }
    }

    private fun List<Int>.averageOrZero(): Int =
        if (isEmpty()) 0 else average().roundToInt()

    private fun List<Double>.averageOrNull(): Double? =
        if (isEmpty()) null else average()
}
