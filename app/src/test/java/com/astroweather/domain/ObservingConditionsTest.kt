package com.astroweather.domain

import com.astroweather.data.model.DewRisk
import com.astroweather.data.model.MoonImpact
import com.astroweather.data.model.TransparencyQuality
import java.time.LocalDateTime
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ObservingConditionsTest {

    private val utc = ZoneId.of("UTC")
    private val latitude = 47.5
    private val longitude = 19.0

    // ------------------------------------------------------------ transparency --

    @Test
    fun `dry clean air with no cirrus is excellent`() {
        val result = ObservingConditions.transparency(
            relativeHumidityPercent = 35,
            visibilityMetres = 24_000.0,
            highCloudPercent = 0,
            totalCloudPercent = 0
        )
        assertEquals(5, result.score)
        assertEquals(TransparencyQuality.EXCELLENT, result.quality)
    }

    @Test
    fun `humid hazy air with cirrus is poor`() {
        val result = ObservingConditions.transparency(
            relativeHumidityPercent = 95,
            visibilityMetres = 4_000.0,
            highCloudPercent = 90,
            totalCloudPercent = 30
        )
        assertEquals(1, result.score)
        assertEquals(TransparencyQuality.POOR, result.quality)
    }

    @Test
    fun `cirrus alone degrades an otherwise dry sky`() {
        val dry = ObservingConditions.transparency(40, 24_000.0, 0, 5)
        val cirrus = ObservingConditions.transparency(40, 24_000.0, 70, 5)
        assertTrue(
            "thin high cloud must reduce transparency even when the air is dry",
            cirrus.score < dry.score
        )
    }

    @Test
    fun `overcast sky reports the lowest transparency rather than a guess`() {
        val result = ObservingConditions.transparency(
            relativeHumidityPercent = 40,
            visibilityMetres = 24_000.0,
            highCloudPercent = 0,
            totalCloudPercent = 95
        )
        assertEquals(1, result.score)
    }

    @Test
    fun `unreported visibility is not treated as zero visibility`() {
        val missing = ObservingConditions.transparency(60, 0.0, 0, 10)
        val clean = ObservingConditions.transparency(60, 24_000.0, 0, 10)
        assertEquals(clean.score, missing.score)
    }

    @Test
    fun `transparency stays inside the one to five scale`() {
        for (humidity in 0..100 step 5) {
            for (highCloud in 0..100 step 25) {
                val score = ObservingConditions
                    .transparency(humidity, 12_000.0, highCloud, 10).score
                assertTrue("score $score out of range", score in 1..5)
            }
        }
    }

    // --------------------------------------------------------------------- dew --

    @Test
    fun `air close to saturation dews the optics`() {
        val result = ObservingConditions.dewRisk(
            temperatureCelsius = 10.0,
            dewPointCelsius = 9.5,
            windSpeedKmh = 2.0,
            cloudPercent = 5
        )
        assertEquals(DewRisk.HIGH, result.risk)
        assertEquals(0.5, result.spreadCelsius, 0.001)
    }

    @Test
    fun `a wide spread means no dew`() {
        val result = ObservingConditions.dewRisk(10.0, 0.0, 2.0, 5)
        assertEquals(DewRisk.NONE, result.risk)
    }

    @Test
    fun `wind holds dew off saturated air`() {
        val calm = ObservingConditions.dewRisk(10.0, 9.5, 2.0, 5)
        val breezy = ObservingConditions.dewRisk(10.0, 9.5, 20.0, 5)
        assertEquals(DewRisk.HIGH, calm.risk)
        assertEquals(DewRisk.MODERATE, breezy.risk)
    }

    @Test
    fun `cloud cover suppresses the radiative cooling that causes dew`() {
        val clear = ObservingConditions.dewRisk(10.0, 7.5, 8.0, 5)
        val cloudy = ObservingConditions.dewRisk(10.0, 7.5, 8.0, 90)
        assertTrue(
            "cloud should not increase dew risk",
            cloudy.risk.ordinal <= clear.risk.ordinal
        )
    }

    @Test
    fun `a clear calm night dews at a spread that looks safe`() {
        // This is the case that catches observers out: glass radiates to a clear
        // sky and drops below air temperature, so dew forms despite a 6 degree
        // spread that the simple rule would call safe.
        val result = ObservingConditions.dewRisk(
            temperatureCelsius = 12.0,
            dewPointCelsius = 6.0,
            windSpeedKmh = 1.0,
            cloudPercent = 0
        )
        assertEquals(DewRisk.LOW, result.risk)
    }

    @Test
    fun `spread is reported as measured`() {
        val result = ObservingConditions.dewRisk(14.2, 11.7, 3.0, 20)
        assertEquals(2.5, result.spreadCelsius, 0.0001)
    }

    // -------------------------------------------------------------------- moon --

    @Test
    fun `a new moon below the horizon does not interfere`() {
        // 11 January 2024 was a new Moon; from central Europe it stays down all night.
        val start = LocalDateTime.parse("2024-01-11T22:00")
        val result = ObservingConditions.moonInterference(
            latitude, longitude, start, start.plusHours(5), utc
        )
        assertEquals(MoonImpact.NONE, result.impact)
        assertEquals(0, result.minutesAboveHorizon)
        assertTrue("illumination should be near zero", result.illuminationPercent <= 2)
    }

    @Test
    fun `a full moon up all night is severe`() {
        // 25 January 2024 was a full Moon, high in the sky through the night.
        val start = LocalDateTime.parse("2024-01-25T22:00")
        val result = ObservingConditions.moonInterference(
            latitude, longitude, start, start.plusHours(5), utc
        )
        assertEquals(MoonImpact.SEVERE, result.impact)
        assertTrue(result.illuminationPercent >= 95)
        assertNull("there is no moonless stretch under a full Moon", result.moonlessStart)
    }

    @Test
    fun `moonset splits the night into a usable dark stretch`() {
        // First quarter on 18 January 2024: the Moon sets partway through the night.
        val start = LocalDateTime.parse("2024-01-18T22:00")
        val end = start.plusHours(5)
        val result = ObservingConditions.moonInterference(
            latitude, longitude, start, end, utc
        )
        assertNotNull("the stretch after moonset should be reported", result.moonlessStart)
        assertTrue(result.moonlessMinutes >= 60)
        assertTrue(
            "the moonless stretch must lie inside the window",
            !result.moonlessStart!!.isBefore(start) && !result.moonlessEnd!!.isAfter(end)
        )
    }

    @Test
    fun `moonlit and moonless time together do not exceed the window`() {
        val start = LocalDateTime.parse("2024-02-02T22:00")
        val end = start.plusHours(5)
        val result = ObservingConditions.moonInterference(
            latitude, longitude, start, end, utc
        )
        assertTrue(
            "reported ${result.minutesAboveHorizon} + ${result.moonlessMinutes} exceeds 300",
            result.minutesAboveHorizon + result.moonlessMinutes <= 300
        )
    }

    @Test
    fun `a moon low on the horizon interferes less than one overhead`() {
        // Both nights are close to full; the April Moon culminates far lower from
        // this latitude, so it scatters much less light into the sky.
        val high = ObservingConditions.moonInterference(
            latitude, longitude,
            LocalDateTime.parse("2024-01-25T22:00"),
            LocalDateTime.parse("2024-01-26T03:00"), utc
        )
        val low = ObservingConditions.moonInterference(
            latitude, longitude,
            LocalDateTime.parse("2026-04-02T22:00"),
            LocalDateTime.parse("2026-04-03T03:00"), utc
        )
        assertTrue(high.maxAltitudeDegrees > low.maxAltitudeDegrees)
        assertTrue(
            "a lower Moon of similar phase should not be graded worse",
            low.impact.ordinal <= high.impact.ordinal
        )
    }

    @Test
    fun `an empty window is handled without a result`() {
        val at = LocalDateTime.parse("2024-01-25T22:00")
        val result = ObservingConditions.moonInterference(latitude, longitude, at, at, utc)
        assertEquals(MoonImpact.NONE, result.impact)
        assertEquals(0, result.minutesAboveHorizon)
    }

    @Test
    fun `southern hemisphere locations are supported`() {
        val start = LocalDateTime.parse("2024-01-25T22:00")
        val result = ObservingConditions.moonInterference(
            latitude = -33.9,
            longitude = 151.2,
            windowStart = start,
            windowEnd = start.plusHours(5),
            zoneId = ZoneId.of("Australia/Sydney")
        )
        assertTrue(result.illuminationPercent in 0..100)
        assertTrue(result.minutesAboveHorizon in 0..300)
    }
}
