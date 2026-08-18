package com.astroweather.domain

import io.github.cosinekitty.astronomy.Body
import io.github.cosinekitty.astronomy.Direction
import io.github.cosinekitty.astronomy.Observer
import io.github.cosinekitty.astronomy.Time
import io.github.cosinekitty.astronomy.searchAltitude
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

object TwilightCalculator {

    data class TwilightTimes(
        val civilDusk: LocalDateTime,
        val nauticalDusk: LocalDateTime,
        val astronomicalDusk: LocalDateTime,
        val astronomicalDawn: LocalDateTime,
        val nauticalDawn: LocalDateTime,
        val civilDawn: LocalDateTime,
        /**
         * False when the Sun never reaches 18 degrees below the horizon, so the
         * astronomical values above are approximations rather than real times.
         * Above roughly 49 degrees latitude this happens every midsummer, and the
         * UI must say so instead of promising darkness that will not come.
         */
        val hasAstronomicalNight: Boolean = true,
        /** False when the Sun never reaches 12 degrees below the horizon either. */
        val hasNauticalNight: Boolean = true
    )

    fun calculate(
        latitude: Double,
        longitude: Double,
        sunset: LocalDateTime,
        sunrise: LocalDateTime
    ): TwilightTimes = calculate(
        latitude = latitude,
        longitude = longitude,
        sunset = sunset,
        sunrise = sunrise,
        zoneId = ZoneId.systemDefault()
    )

    /**
     * Calculates twilight using Astronomy Engine's topocentric solar altitude search.
     *
     * The forecast timestamps are local wall-clock times. Converting them through
     * [zoneId] before the UTC astronomy calculation prevents the time-zone shift and
     * longitude cancellation that affected the old approximation. The overload
     * without [zoneId] is appropriate for the app's current-location workflow; this
     * overload also supports deterministic tests and future manual locations.
     */
    fun calculate(
        latitude: Double,
        longitude: Double,
        sunset: LocalDateTime,
        sunrise: LocalDateTime,
        zoneId: ZoneId
    ): TwilightTimes {
        require(latitude.isFinite() && latitude in -90.0..90.0) {
            "latitude must be between -90 and 90 degrees"
        }
        require(longitude.isFinite() && longitude in -180.0..180.0) {
            "longitude must be between -180 and 180 degrees"
        }

        val observer = Observer(latitude, longitude, 0.0)
        val sunsetTime = sunset.toAstronomyTime(zoneId)
        val sunriseTime = sunrise.toAstronomyTime(zoneId)

        fun dusk(altitude: Double): LocalDateTime? = searchAltitude(
            body = Body.Sun,
            observer = observer,
            direction = Direction.Set,
            startTime = sunsetTime,
            limitDays = 1.0,
            altitude = altitude
        )?.toLocalDateTime(zoneId)

        // Search backwards from sunrise to select that morning's dawn rather than
        // the following morning. Astronomy Engine accepts a negative search window.
        fun dawn(altitude: Double): LocalDateTime? = searchAltitude(
            body = Body.Sun,
            observer = observer,
            direction = Direction.Rise,
            startTime = sunriseTime,
            limitDays = -1.0,
            altitude = altitude
        )?.toLocalDateTime(zoneId)

        val astronomicalDusk = dusk(ASTRONOMICAL_ALTITUDE)
        val astronomicalDawn = dawn(ASTRONOMICAL_ALTITUDE)
        val nauticalDusk = dusk(NAUTICAL_ALTITUDE)
        val nauticalDawn = dawn(NAUTICAL_ALTITUDE)

        return TwilightTimes(
            civilDusk = dusk(CIVIL_ALTITUDE) ?: sunset.plusMinutes(30),
            nauticalDusk = nauticalDusk ?: sunset.plusMinutes(60),
            astronomicalDusk = astronomicalDusk ?: sunset.plusMinutes(90),
            astronomicalDawn = astronomicalDawn ?: sunrise.minusMinutes(90),
            nauticalDawn = nauticalDawn ?: sunrise.minusMinutes(60),
            civilDawn = dawn(CIVIL_ALTITUDE) ?: sunrise.minusMinutes(30),
            hasAstronomicalNight = astronomicalDusk != null && astronomicalDawn != null,
            hasNauticalNight = nauticalDusk != null && nauticalDawn != null
        )
    }

    fun formatTime(dateTime: LocalDateTime): String =
        dateTime.format(DateTimeFormatter.ofPattern("HH:mm"))

    private fun LocalDateTime.toAstronomyTime(zoneId: ZoneId): Time =
        Time.fromMillisecondsSince1970(atZone(zoneId).toInstant().toEpochMilli())

    private fun Time.toLocalDateTime(zoneId: ZoneId): LocalDateTime =
        Instant.ofEpochMilli(toMillisecondsSince1970())
            .atZone(zoneId)
            .toLocalDateTime()

    private const val CIVIL_ALTITUDE = -6.0
    private const val NAUTICAL_ALTITUDE = -12.0
    private const val ASTRONOMICAL_ALTITUDE = -18.0
}
