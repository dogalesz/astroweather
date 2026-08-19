package com.astroweather.domain

import com.astroweather.data.api.OpenMeteoResponse
import com.astroweather.data.model.DailyForecast
import com.astroweather.data.model.HourlyForecast
import com.astroweather.data.model.NightVerdict
import java.time.LocalDate
import java.time.LocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ForecastProcessorTest {

    private val latitude = 47.5
    private val longitude = 19.0

    /**
     * A day whose daylight hours are clear and whose night is overcast.
     *
     * This is the shape that exposes the bug the rework was about: read the
     * current hour at noon and the forecast says "clear", when the night it is
     * supposed to describe is solid cloud.
     */
    private fun clearDayCloudyNight(): OpenMeteoResponse {
        val date = LocalDate.of(2026, 3, 15)
        val times = mutableListOf<String>()
        val cloud = mutableListOf<Int>()
        for (dayOffset in 0..2) {
            for (hour in 0..23) {
                times += "${date.plusDays(dayOffset.toLong())}T${"%02d".format(hour)}:00"
                // Daylight clear, night overcast.
                cloud += if (hour in 8..17) 5 else 95
            }
        }
        val size = times.size
        return OpenMeteoResponse(
            hourly = HourlyForecast(
                time = times,
                cloudCover = cloud,
                cloudCoverLow = List(size) { 10 },
                cloudCoverMid = List(size) { 10 },
                cloudCoverHigh = List(size) { 10 },
                relativeHumidity = List(size) { 60 },
                windSpeed10m = List(size) { 6.0 },
                windSpeed120m = List(size) { 20.0 },
                precipitationProbability = List(size) { 5 },
                temperature = List(size) { 9.0 },
                dewpoint = List(size) { 2.0 },
                visibility = List(size) { 24_000.0 },
                cape = List(size) { 0.0 }
            ),
            daily = DailyForecast(
                time = (0..2).map { date.plusDays(it.toLong()).toString() },
                sunrise = (0..2).map { "${date.plusDays(it.toLong())}T05:45" },
                sunset = (0..2).map { "${date.plusDays(it.toLong())}T17:45" },
                precipitationProbabilityMax = List(3) { 10 },
                temperatureMax = List(3) { 14.0 }
            ),
            timezone = "Europe/Budapest"
        )
    }

    @Test
    fun `the verdict describes the night, not whatever hour it is now`() {
        val forecast = ForecastProcessor.process(
            openMeteo = clearDayCloudyNight(),
            meteoblueSeeing = null,
            stormGlass = null,
            locationName = "Test",
            latitude = latitude,
            longitude = longitude
        )

        assertTrue(
            "dark-window cloud should reflect the overcast night, was " +
                forecast.darkCloudPercent,
            forecast.darkCloudPercent >= 80
        )
        assertEquals(NightVerdict.SOCKED_IN, forecast.verdict)
    }

    @Test
    fun `hourly points know which of them are astronomically dark`() {
        val forecast = ForecastProcessor.process(
            openMeteo = clearDayCloudyNight(),
            meteoblueSeeing = null,
            stormGlass = null,
            locationName = "Test",
            latitude = latitude,
            longitude = longitude
        )

        val hours = forecast.tonightHours
        assertTrue("expected a night strip", hours.isNotEmpty())
        assertTrue("some hours should be dark", hours.any { it.isInDarkWindow })
        assertTrue(
            "the strip should extend past the dark window at both ends",
            hours.any { !it.isInDarkWindow }
        )

        val darkStart = forecast.darkStart
        val darkEnd = forecast.darkEnd
        assertNotNull(darkStart)
        assertNotNull(darkEnd)
        hours.filter { it.isInDarkWindow }.forEach { hour ->
            assertTrue(
                "${hour.time} marked dark but lies outside $darkStart..$darkEnd",
                !hour.time.isBefore(darkStart) && hour.time.isBefore(darkEnd)
            )
        }
    }

    @Test
    fun `every hour carries transparency and seeing of its own`() {
        val forecast = ForecastProcessor.process(
            openMeteo = clearDayCloudyNight(),
            meteoblueSeeing = null,
            stormGlass = null,
            locationName = "Test",
            latitude = latitude,
            longitude = longitude
        )

        forecast.tonightHours.forEach { hour ->
            assertTrue("transparency out of range", hour.transparencyScore in 1..5)
            assertTrue("seeing out of range", hour.seeingScore in 1..5)
        }
    }

    @Test
    fun `dew and moon assessments are always produced`() {
        val forecast = ForecastProcessor.process(
            openMeteo = clearDayCloudyNight(),
            meteoblueSeeing = null,
            stormGlass = null,
            locationName = "Test",
            latitude = latitude,
            longitude = longitude
        )

        assertNotNull(forecast.transparency)
        assertNotNull(forecast.dew)
        assertNotNull(forecast.moon)
        assertNotNull(forecast.moonPhase)
        assertTrue(forecast.moonPercent in 0..100)
    }

    @Test
    fun `the outlook grades nights and reports Moon illumination`() {
        val forecast = ForecastProcessor.process(
            openMeteo = clearDayCloudyNight(),
            meteoblueSeeing = null,
            stormGlass = null,
            locationName = "Test",
            latitude = latitude,
            longitude = longitude
        )

        assertTrue(forecast.fiveDayOutlook.isNotEmpty())
        forecast.fiveDayOutlook.forEach { night ->
            assertTrue(night.cloudPercent in 0..100)
            assertTrue(night.moonIlluminationPercent in 0..100)
        }
    }

    @Test
    fun `an empty response does not throw`() {
        val forecast = ForecastProcessor.process(
            openMeteo = OpenMeteoResponse(),
            meteoblueSeeing = null,
            stormGlass = null,
            locationName = "",
            latitude = latitude,
            longitude = longitude
        )
        assertNotNull(forecast)
        assertTrue(forecast.tonightHours.isEmpty())
    }

    @Test
    fun `a polar summer night reports that there is no astronomical darkness`() {
        // Tromso in June: the Sun never gets 18 degrees below the horizon.
        val date = LocalDate.of(2026, 6, 21)
        val times = (0..47).map {
            val at = LocalDateTime.of(date, java.time.LocalTime.MIDNIGHT).plusHours(it.toLong())
            at.toString().substring(0, 16)
        }
        val response = OpenMeteoResponse(
            hourly = HourlyForecast(
                time = times,
                cloudCover = List(times.size) { 20 },
                relativeHumidity = List(times.size) { 60 },
                windSpeed10m = List(times.size) { 5.0 },
                precipitationProbability = List(times.size) { 0 },
                temperature = List(times.size) { 12.0 },
                dewpoint = List(times.size) { 6.0 },
                visibility = List(times.size) { 20_000.0 }
            ),
            daily = DailyForecast(
                time = listOf(date.toString(), date.plusDays(1).toString()),
                sunrise = listOf("${date}T01:00", "${date.plusDays(1)}T01:00"),
                sunset = listOf("${date}T23:30", "${date.plusDays(1)}T23:30"),
                precipitationProbabilityMax = listOf(0, 0),
                temperatureMax = listOf(16.0, 16.0)
            ),
            timezone = "Europe/Oslo"
        )

        val forecast = ForecastProcessor.process(
            openMeteo = response,
            meteoblueSeeing = null,
            stormGlass = null,
            locationName = "Tromso",
            latitude = 69.65,
            longitude = 18.96
        )

        assertFalse(
            "at this latitude and date there is no astronomical night to promise",
            forecast.hasAstronomicalDarkness
        )
    }
}
