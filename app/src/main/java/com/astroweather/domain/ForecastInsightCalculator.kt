package com.astroweather.domain

import com.astroweather.data.api.OpenMeteoResponse
import com.astroweather.data.model.BestObservingWindow
import com.astroweather.data.model.ForecastConfidence
import com.astroweather.data.model.SeeingForecast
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
        val seeing: Int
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

            WindowSlot(
                start = start,
                end = end,
                score = observingScore(cloud, rain, wind, seeingScore, moonPercent),
                cloud = cloud,
                rain = rain,
                wind = wind,
                seeing = seeingScore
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

        val start = chosen.first().start
        val end = chosen.last().end
        val score = averageScore(chosen)
        val timeFormatter = DateTimeFormatter.ofPattern("HH:mm")

        return BestObservingWindow(
            startIso = start.format(DateTimeFormatter.ISO_LOCAL_DATE_TIME),
            endIso = end.format(DateTimeFormatter.ISO_LOCAL_DATE_TIME),
            displayStart = start.format(timeFormatter),
            displayEnd = end.format(timeFormatter),
            durationMinutes = durationMinutes(chosen),
            score = score,
            label = when {
                score >= 80 -> "excellent"
                score >= 65 -> "good"
                score >= 55 -> "mixed"
                else -> "poor"
            },
            averageCloudPercent = chosen.map { it.cloud }.average().roundToInt(),
            averageRainProbability = chosen.map { it.rain }.average().roundToInt(),
            averageWindKmh = chosen.map { it.wind }.average(),
            seeingScore = chosen.map { it.seeing }.average().roundToInt().coerceIn(1, 5)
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

        val sources = buildList {
            add("Open-Meteo weather")
            if (hasMeteoblueSeeing) add("Meteoblue seeing")
            if (hasStormGlassAstronomy) add("StormGlass astronomy")
        }

        // This measures usable coverage and specialist-source availability. It intentionally
        // does not pretend the three sources are comparable weather models.
        val score = (
            45 +
                completeness * 20 +
                (if (hasMeteoblueSeeing) 12 else 0) +
                (if (hasStormGlassAstronomy) 8 else 0)
            ).roundToInt().coerceIn(0, 85)
        val label = when {
            score >= 75 -> "high"
            score >= 55 -> "moderate"
            else -> "low"
        }
        val specialistText = when (sources.size) {
            1 -> "No specialist seeing or astronomy source is currently available."
            2 -> "One specialist source is available."
            else -> "Seeing and astronomy specialist sources are available."
        }

        return ForecastConfidence(
            score = score,
            label = label,
            availableSources = sources,
            expectedSources = 3,
            isCrossModelAgreement = false,
            summary = "$specialistText Weather comes from one model, so this is coverage confidence, not cross-model agreement."
        )
    }

    private fun observingScore(
        cloudPercent: Int,
        rainProbability: Int,
        windKmh: Double,
        seeingScore: Int,
        moonPercent: Int
    ): Int {
        val cloud = 100 - cloudPercent
        val rain = 100 - rainProbability
        val wind = (100.0 - windKmh * 3.0).coerceIn(0.0, 100.0)
        val seeing = (seeingScore.coerceIn(1, 5) / 5.0) * 100.0
        // Illumination is useful but should not overpower a genuinely clear, steady night.
        val moon = (100.0 - moonPercent.coerceIn(0, 100) * 0.7).coerceAtLeast(30.0)

        return (
            cloud * 0.48 +
                rain * 0.12 +
                wind * 0.13 +
                seeing * 0.17 +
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
