package com.astroweather.domain

import com.astroweather.data.api.OpenMeteoResponse
import com.astroweather.data.model.ConfidenceLevel
import com.astroweather.data.model.HourlyForecast
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Test
import java.time.LocalDateTime

class ForecastInsightCalculatorTest {

    @Test
    fun `best window selects the longest contiguous useful period in darkness`() {
        val times = listOf(
            "2026-08-12T21:00", "2026-08-12T22:00", "2026-08-12T23:00",
            "2026-08-13T00:00", "2026-08-13T01:00", "2026-08-13T02:00",
            "2026-08-13T03:00", "2026-08-13T04:00"
        )
        val forecast = OpenMeteoResponse(
            hourly = HourlyForecast(
                time = times,
                cloudCover = listOf(100, 10, 10, 15, 100, 10, 10, 100),
                precipitationProbability = List(times.size) { 0 },
                windSpeed10m = List(times.size) { 5.0 },
                windSpeed120m = List(times.size) { 5.0 },
                cloudCoverHigh = List(times.size) { 0 },
                cape = List(times.size) { 0.0 }
            )
        )
        val twilight = TwilightCalculator.TwilightTimes(
            civilDusk = LocalDateTime.of(2026, 8, 12, 20, 30),
            nauticalDusk = LocalDateTime.of(2026, 8, 12, 21, 0),
            astronomicalDusk = LocalDateTime.of(2026, 8, 12, 21, 30),
            astronomicalDawn = LocalDateTime.of(2026, 8, 13, 3, 30),
            nauticalDawn = LocalDateTime.of(2026, 8, 13, 4, 0),
            civilDawn = LocalDateTime.of(2026, 8, 13, 4, 30)
        )

        val result = ForecastInsightCalculator.bestObservingWindow(
            openMeteo = forecast,
            seeing = null,
            twilight = twilight,
            moonPercent = 20
        )

        assertNotNull(result)
        assertEquals(LocalDateTime.of(2026, 8, 12, 22, 0), result?.start)
        assertEquals(LocalDateTime.of(2026, 8, 13, 1, 0), result?.end)
        assertEquals(180, result?.durationMinutes)
    }

    @Test
    fun `confidence distinguishes coverage from cross-model agreement`() {
        val times = List(6) { index -> "2026-08-12T${(18 + index).toString().padStart(2, '0')}:00" }
        val forecast = OpenMeteoResponse(
            hourly = HourlyForecast(
                time = times,
                cloudCover = List(6) { 20 },
                precipitationProbability = List(6) { 0 },
                windSpeed10m = List(6) { 5.0 }
            )
        )

        val result = ForecastInsightCalculator.forecastConfidence(
            openMeteo = forecast,
            hasMeteoblueSeeing = false,
            hasStormGlassAstronomy = false
        )

        assertEquals(65, result.score)
        assertEquals(ConfidenceLevel.MODERATE, result.level)
        assertFalse(result.isCrossModelAgreement)
        assertEquals(1, result.availableSourceCount)
        assertFalse(result.hasSeeingSource)
        assertFalse(result.hasAstronomySource)
    }
}
