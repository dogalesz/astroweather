package com.astroweather.domain

import com.astroweather.data.api.OpenMeteoResponse
import com.astroweather.data.model.BestObservingWindow
import com.astroweather.data.model.ConfidenceLevel
import com.astroweather.data.model.ForecastConfidence
import com.astroweather.data.model.SeeingForecast
import com.astroweather.data.model.WindowQuality
import java.time.Duration
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

object ForecastInsightCalculator {

    private data class WindowSlot(
        val start: LocalDateTime,
        val end: LocalDateTime,
        val score: Int,
        val cloud: Int,
        val rain: Int,
        val wind: Double,
        val seeing: Int,
        val transparency: Int
    )

    /**
     * Finds the longest contiguous useful period inside astronomical darkness. If the night
     * never reaches the useful threshold, the strongest individual period is still returned so
     * the UI can explain the least-bad option instead of displaying an empty card.
     */
    fun bestObservingWindow(
        openMeteo: OpenMeteoResponse,
        seeing: SeeingForecast?,
        twilight: TwilightCalculator.TwilightTimes,
        moonPercent: Int
    ): BestObservingWindow? {
        val nightStart = twilight.astronomicalDusk
        val nightEnd = twilight.astronomicalDawn
        if (!nightEnd.isAfter(nightStart)) return null

        val slots = openMeteo.hourly.time.mapIndexedNotNull { index, rawTime ->
            val forecastStart = parseLocalDateTime(rawTime) ?: return@mapIndexedNotNull null
            val forecastEnd = openMeteo.hourly.time.getOrNull(index + 1)
                ?.let(::parseLocalDateTime)
                ?.takeIf { it.isAfter(forecastStart) }
                ?: forecastStart.plusHours(1)

            val start = maxOf(forecastStart, nightStart)
            val end = minOf(forecastEnd, nightEnd)
            if (!end.isAfter(start) || Duration.between(start, end).toMinutes() < 15) {
                return@mapIndexedNotNull null
            }

            val cloud = openMeteo.hourly.cloudCover.getOrElse(index) { 50 }.coerceIn(0, 100)
            val rain = openMeteo.hourly.precipitationProbability.getOrElse(index) { 0 }.coerceIn(0, 100)
            val wind = openMeteo.hourly.windSpeed10m.getOrElse(index) { 0.0 }.coerceAtLeast(0.0)
            val seeingScore = ForecastProcessor.computeSeeingScore(seeing, openMeteo, index)
            val transparencyScore = ObservingConditions.transparency(
                relativeHumidityPercent = openMeteo.hourly.relativeHumidity.getOrElse(index) { 60 },
                visibilityMetres = openMeteo.hourly.visibility.getOrElse(index) { 0.0 },
                highCloudPercent = openMeteo.hourly.cloudCoverHigh.getOrElse(index) { 0 },
                totalCloudPercent = cloud
            ).score

            WindowSlot(
                start = start,
                end = end,
                score = observingScore(
                    cloudPercent = cloud,
                    rainProbability = rain,
                    windKmh = wind,
                    seeingScore = seeingScore,
                    transparencyScore = transparencyScore,
                    moonPercent = moonPercent
                ),
                cloud = cloud,
                rain = rain,
                wind = wind,
                seeing = seeingScore,
                transparency = transparencyScore
            )
        }.sortedBy { it.start }

        if (slots.isEmpty()) return null

        val usefulThreshold = 55
        val candidates = mutableListOf<List<WindowSlot>>()
        var current = mutableListOf<WindowSlot>()
        slots.forEach { slot ->
            val isContiguous = current.lastOrNull()?.end == slot.start
            if (slot.score >= usefulThreshold) {
                if (current.isNotEmpty() && !isContiguous) {
                    candidates += current.toList()
                    current = mutableListOf()
                }
                current += slot
            } else if (current.isNotEmpty()) {
                candidates += current.toList()
                current = mutableListOf()
            }
        }
        if (current.isNotEmpty()) candidates += current.toList()

        val chosen = if (candidates.isNotEmpty()) {
            candidates.maxWithOrNull(
                compareBy<List<WindowSlot>> { durationMinutes(it) }
                    .thenBy { averageScore(it) }
            )
        } else {
            listOf(slots.maxBy { it.score })
        } ?: return null

        val score = averageScore(chosen)

        return BestObservingWindow(
            start = chosen.first().start,
            end = chosen.last().end,
            durationMinutes = durationMinutes(chosen),
            score = score,
            quality = WindowQuality.fromScore(score),
            averageCloudPercent = chosen.map { it.cloud }.average().roundToInt(),
            averageRainProbability = chosen.map { it.rain }.average().roundToInt(),
            averageWindKmh = chosen.map { it.wind }.average(),
            seeingScore = chosen.map { it.seeing }.average().roundToInt().coerceIn(1, 5),
            transparencyScore = chosen.map { it.transparency }.average().roundToInt().coerceIn(1, 5)
        )
    }

    fun forecastConfidence(
        openMeteo: OpenMeteoResponse,
        hasMeteoblueSeeing: Boolean,
        hasStormGlassAstronomy: Boolean
    ): ForecastConfidence {
        val expectedHours = openMeteo.hourly.time.size
        if (expectedHours == 0) return ForecastConfidence()

        val requiredSeries = listOf(
            openMeteo.hourly.cloudCover.size,
            openMeteo.hourly.precipitationProbability.size,
            openMeteo.hourly.windSpeed10m.size
        )
        val completeness = requiredSeries
            .map { it.coerceAtMost(expectedHours).toDouble() / expectedHours }
            .average()

        // This measures usable coverage and specialist-source availability. It
        // intentionally does not pretend the three sources are comparable weather
        // models, and so it is capped below full confidence.
        val score = (
            45 +
                completeness * 20 +
                (if (hasMeteoblueSeeing) 12 else 0) +
                (if (hasStormGlassAstronomy) 8 else 0)
            ).roundToInt().coerceIn(0, 85)

        return ForecastConfidence(
            score = score,
            level = when {
                score >= 75 -> ConfidenceLevel.HIGH
                score >= 55 -> ConfidenceLevel.MODERATE
                else -> ConfidenceLevel.LOW
            },
            hasSeeingSource = hasMeteoblueSeeing,
            hasAstronomySource = hasStormGlassAstronomy,
            weatherModelCount = 1,
            hourlyCoveragePercent = (completeness * 100).roundToInt().coerceIn(0, 100),
            isCrossModelAgreement = false
        )
    }

    /**
     * Weighted score for one hour, 0–100.
     *
     * Cloud dominates because nothing else matters through cloud, but transparency
     * carries real weight: a hazy cloudless hour is a poor deep-sky hour and the
     * score should say so rather than calling it clear.
     */
    private fun observingScore(
        cloudPercent: Int,
        rainProbability: Int,
        windKmh: Double,
        seeingScore: Int,
        transparencyScore: Int,
        moonPercent: Int
    ): Int {
        val cloud = 100 - cloudPercent
        val rain = 100 - rainProbability
        val wind = (100.0 - windKmh * 3.0).coerceIn(0.0, 100.0)
        val seeing = (seeingScore.coerceIn(1, 5) / 5.0) * 100.0
        val transparency = (transparencyScore.coerceIn(1, 5) / 5.0) * 100.0
        // Illumination is useful but should not overpower a genuinely clear, steady night.
        val moon = (100.0 - moonPercent.coerceIn(0, 100) * 0.7).coerceAtLeast(30.0)

        return (
            cloud * 0.42 +
                rain * 0.10 +
                wind * 0.10 +
                seeing * 0.14 +
                transparency * 0.14 +
                moon * 0.10
            ).roundToInt().coerceIn(0, 100)
    }

    private fun averageScore(slots: List<WindowSlot>): Int =
        slots.map { it.score }.average().roundToInt()

    private fun durationMinutes(slots: List<WindowSlot>): Int =
        Duration.between(slots.first().start, slots.last().end).toMinutes().toInt()

    private fun parseLocalDateTime(value: String): LocalDateTime? = try {
        LocalDateTime.parse(value, DateTimeFormatter.ISO_LOCAL_DATE_TIME)
    } catch (_: Exception) {
        null
    }
}
