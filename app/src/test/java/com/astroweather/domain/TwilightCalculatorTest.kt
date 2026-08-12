package com.astroweather.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Duration
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset

class TwilightCalculatorTest {

    @Test
    fun `twilight events have the correct evening and morning order`() {
        val sunset = LocalDateTime.of(2026, 8, 12, 20, 2)
        val sunrise = LocalDateTime.of(2026, 8, 13, 5, 37)

        val result = TwilightCalculator.calculate(
            latitude = 47.4979,
            longitude = 19.0402,
            sunset = sunset,
            sunrise = sunrise,
            zoneId = ZoneId.of("Europe/Budapest")
        )

        assertTrue(result.civilDusk.isAfter(sunset))
        assertTrue(result.nauticalDusk.isAfter(result.civilDusk))
        assertTrue(result.astronomicalDusk.isAfter(result.nauticalDusk))
        assertTrue(result.astronomicalDawn.isBefore(result.nauticalDawn))
        assertTrue(result.nauticalDawn.isBefore(result.civilDawn))
        assertTrue(result.civilDawn.isBefore(sunrise))
        assertTrue(result.astronomicalDawn.isAfter(result.astronomicalDusk))
    }

    @Test
    fun `the same instants calculate identically in different time zones`() {
        val budapestZone = ZoneId.of("Europe/Budapest")
        val localSunset = LocalDateTime.of(2026, 8, 12, 20, 2)
        val localSunrise = LocalDateTime.of(2026, 8, 13, 5, 37)
        val utcSunset = localSunset.atZone(budapestZone)
            .withZoneSameInstant(ZoneOffset.UTC)
            .toLocalDateTime()
        val utcSunrise = localSunrise.atZone(budapestZone)
            .withZoneSameInstant(ZoneOffset.UTC)
            .toLocalDateTime()

        val local = TwilightCalculator.calculate(
            47.4979, 19.0402, localSunset, localSunrise, budapestZone
        )
        val utc = TwilightCalculator.calculate(
            47.4979, 19.0402, utcSunset, utcSunrise, ZoneOffset.UTC
        )

        assertSameInstant(local.civilDusk, budapestZone, utc.civilDusk, ZoneOffset.UTC)
        assertSameInstant(local.nauticalDusk, budapestZone, utc.nauticalDusk, ZoneOffset.UTC)
        assertSameInstant(local.astronomicalDusk, budapestZone, utc.astronomicalDusk, ZoneOffset.UTC)
        assertSameInstant(local.astronomicalDawn, budapestZone, utc.astronomicalDawn, ZoneOffset.UTC)
        assertSameInstant(local.nauticalDawn, budapestZone, utc.nauticalDawn, ZoneOffset.UTC)
        assertSameInstant(local.civilDawn, budapestZone, utc.civilDawn, ZoneOffset.UTC)
    }

    @Test
    fun `longitude changes twilight time instead of cancelling out`() {
        val greenwich = TwilightCalculator.calculate(
            latitude = 0.0,
            longitude = 0.0,
            sunset = LocalDateTime.of(2026, 3, 20, 18, 10),
            sunrise = LocalDateTime.of(2026, 3, 21, 6, 5),
            zoneId = ZoneOffset.UTC
        )
        val fifteenDegreesEast = TwilightCalculator.calculate(
            latitude = 0.0,
            longitude = 15.0,
            sunset = LocalDateTime.of(2026, 3, 20, 17, 10),
            sunrise = LocalDateTime.of(2026, 3, 21, 5, 5),
            zoneId = ZoneOffset.UTC
        )

        val differenceMinutes = Duration.between(
            fifteenDegreesEast.astronomicalDusk,
            greenwich.astronomicalDusk
        ).toMinutes()
        assertTrue("expected about one hour of longitude shift, got $differenceMinutes minutes",
            differenceMinutes in 55..65)
    }

    @Test
    fun `polar-day locations use stable forecast-relative fallbacks`() {
        val sunset = LocalDateTime.of(2026, 6, 21, 0, 0)
        val sunrise = LocalDateTime.of(2026, 6, 22, 0, 0)

        val result = TwilightCalculator.calculate(
            latitude = 78.2232,
            longitude = 15.6469,
            sunset = sunset,
            sunrise = sunrise,
            zoneId = ZoneId.of("Europe/Oslo")
        )

        assertEquals(sunset.plusMinutes(30), result.civilDusk)
        assertEquals(sunset.plusMinutes(60), result.nauticalDusk)
        assertEquals(sunset.plusMinutes(90), result.astronomicalDusk)
        assertEquals(sunrise.minusMinutes(90), result.astronomicalDawn)
        assertEquals(sunrise.minusMinutes(60), result.nauticalDawn)
        assertEquals(sunrise.minusMinutes(30), result.civilDawn)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `invalid coordinates are rejected`() {
        TwilightCalculator.calculate(
            latitude = 91.0,
            longitude = 0.0,
            sunset = LocalDateTime.of(2026, 1, 1, 18, 0),
            sunrise = LocalDateTime.of(2026, 1, 2, 6, 0),
            zoneId = ZoneOffset.UTC
        )
    }

    private fun assertSameInstant(
        first: LocalDateTime,
        firstZone: ZoneId,
        second: LocalDateTime,
        secondZone: ZoneId
    ) {
        assertEquals(
            first.atZone(firstZone).toInstant(),
            second.atZone(secondZone).toInstant()
        )
    }
}
