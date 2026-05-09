package com.astroweather.domain

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.tan

object TwilightCalculator {

    data class TwilightTimes(
        val civilDusk: LocalDateTime,
        val nauticalDusk: LocalDateTime,
        val astronomicalDusk: LocalDateTime,
        val astronomicalDawn: LocalDateTime,
        val nauticalDawn: LocalDateTime,
        val civilDawn: LocalDateTime
    )

    fun calculate(
        latitude: Double,
        longitude: Double,
        sunset: LocalDateTime,
        sunrise: LocalDateTime
    ): TwilightTimes {
        val date = sunset.toLocalDate()
        val dayOfYear = date.dayOfYear
        val lat = Math.toRadians(latitude)

        val civilDusk = computeTwilightTime(dayOfYear, lat, longitude, 96.0, evening = true, date)
        val nauticalDusk = computeTwilightTime(dayOfYear, lat, longitude, 102.0, evening = true, date)
        val astronomicalDusk = computeTwilightTime(dayOfYear, lat, longitude, 108.0, evening = true, date)

        val nextDate = date.plusDays(1)
        val nextDayOfYear = nextDate.dayOfYear
        val astronomicalDawn = computeTwilightTime(nextDayOfYear, lat, longitude, 108.0, evening = false, nextDate)
        val nauticalDawn = computeTwilightTime(nextDayOfYear, lat, longitude, 102.0, evening = false, nextDate)
        val civilDawn = computeTwilightTime(nextDayOfYear, lat, longitude, 96.0, evening = false, nextDate)

        return TwilightTimes(
            civilDusk = civilDusk ?: sunset.plusMinutes(30),
            nauticalDusk = nauticalDusk ?: sunset.plusMinutes(60),
            astronomicalDusk = astronomicalDusk ?: sunset.plusMinutes(90),
            astronomicalDawn = astronomicalDawn ?: sunrise.minusMinutes(90),
            nauticalDawn = nauticalDawn ?: sunrise.minusMinutes(60),
            civilDawn = civilDawn ?: sunrise.minusMinutes(30)
        )
    }

    private fun computeTwilightTime(
        dayOfYear: Int,
        latRad: Double,
        longitude: Double,
        zenith: Double,
        evening: Boolean,
        date: LocalDate
    ): LocalDateTime? {
        val zenithRad = Math.toRadians(zenith)

        // Approximate sun declination
        val declination = Math.toRadians(-23.44 * cos(Math.toRadians(360.0 / 365.0 * (dayOfYear + 10))))

        val cosHourAngle = (cos(zenithRad) - sin(latRad) * sin(declination)) / (cos(latRad) * cos(declination))

        if (cosHourAngle < -1.0 || cosHourAngle > 1.0) return null

        val hourAngle = Math.toDegrees(acos(cosHourAngle))
        val solarNoonLst = 12.0 - longitude / 15.0

        val timeHours = if (evening) {
            solarNoonLst + hourAngle / 15.0
        } else {
            solarNoonLst - hourAngle / 15.0
        }

        val utcHours = timeHours + longitude / 15.0
        val normalizedHours = ((utcHours % 24.0) + 24.0) % 24.0
        val hour = normalizedHours.toInt()
        val minute = ((normalizedHours - hour) * 60).toInt()

        return LocalDateTime.of(date, LocalTime.of(hour.coerceIn(0, 23), minute.coerceIn(0, 59)))
    }

    fun formatTime(dateTime: LocalDateTime): String {
        return dateTime.format(DateTimeFormatter.ofPattern("HH:mm"))
    }
}
