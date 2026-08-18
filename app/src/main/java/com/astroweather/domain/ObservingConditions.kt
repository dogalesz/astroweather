package com.astroweather.domain

import com.astroweather.data.model.DewRisk
import com.astroweather.data.model.MoonImpact
import com.astroweather.data.model.TransparencyQuality
import io.github.cosinekitty.astronomy.Aberration
import io.github.cosinekitty.astronomy.Body
import io.github.cosinekitty.astronomy.EquatorEpoch
import io.github.cosinekitty.astronomy.Observer
import io.github.cosinekitty.astronomy.Refraction
import io.github.cosinekitty.astronomy.Time
import io.github.cosinekitty.astronomy.equator
import io.github.cosinekitty.astronomy.horizon
import io.github.cosinekitty.astronomy.illumination
import java.time.Duration
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * The measurements that decide whether a cloud-free night is actually worth
 * setting up for.
 *
 * A consumer forecast answers "will it be clear?". That question is necessary but
 * far from sufficient: a cloudless night can still be useless because the air is
 * too hazy to reach faint galaxies, because everything fogs over with dew an hour
 * in, or because a gibbous Moon is up for the whole dark window. Each of those has
 * a different remedy — wait for a drier airmass, bring a dew heater, or observe
 * targets the Moon cannot spoil — so they are reported separately instead of being
 * averaged into one number.
 *
 * Everything here is derived from data the app already downloads.
 */
object ObservingConditions {

    /** Transparency band plus the raw 1–5 score that produced it. */
    data class Transparency(
        val score: Int,
        val quality: TransparencyQuality,
        val relativeHumidityPercent: Int,
        val highCloudPercent: Int
    )

    /** Dew outlook plus the dew-point spread it was derived from, in °C. */
    data class DewAssessment(
        val risk: DewRisk,
        val spreadCelsius: Double,
        val temperatureCelsius: Double,
        val dewPointCelsius: Double
    )

    /**
     * The Moon's effect across a specific dark window.
     *
     * [moonlessStart]/[moonlessEnd] describe the longest stretch of the window with
     * the Moon below the horizon, which is when faint deep-sky work is possible.
     */
    data class MoonInterference(
        val impact: MoonImpact,
        val illuminationPercent: Int,
        val maxAltitudeDegrees: Double,
        val minutesAboveHorizon: Int,
        val moonlessStart: LocalDateTime?,
        val moonlessEnd: LocalDateTime?
    ) {
        val moonlessMinutes: Int
            get() = if (moonlessStart != null && moonlessEnd != null) {
                Duration.between(moonlessStart, moonlessEnd).toMinutes().toInt()
            } else {
                0
            }
    }

    // ------------------------------------------------------------ transparency --

    /**
     * Estimates transparency on the familiar 1–5 scale.
     *
     * Water vapour and aerosols scatter starlight, and thin cirrus does so while
     * being effectively invisible from the ground at night — which is why an
     * observer can be sure the sky is clear and still fail to find a galaxy they
     * saw easily the week before. Relative humidity stands in for water vapour,
     * model visibility for aerosol load, and high cloud for cirrus.
     *
     * This is an estimate from general-purpose weather data, not a measurement.
     * It is deliberately conservative: it will not promise an excellent night on
     * humid air.
     *
     * @param relativeHumidityPercent 2 m relative humidity, 0–100.
     * @param visibilityMetres horizontal visibility; Open-Meteo tops out near 24 km.
     * @param highCloudPercent cloud above roughly 8 km, 0–100.
     * @param totalCloudPercent total cloud cover, 0–100.
     */
    fun transparency(
        relativeHumidityPercent: Int,
        visibilityMetres: Double,
        highCloudPercent: Int,
        totalCloudPercent: Int
    ): Transparency {
        val humidity = relativeHumidityPercent.coerceIn(0, 100)
        val highCloud = highCloudPercent.coerceIn(0, 100)
        val totalCloud = totalCloudPercent.coerceIn(0, 100)

        // Humid air scatters; below about half saturation it stops mattering much.
        val humidityPenalty = ((humidity - 50) / 18.0).coerceIn(0.0, 3.0)

        // Visibility is reported in metres and saturates around 24 km in clean air.
        val visibilityPenalty = when {
            visibilityMetres <= 0.0 -> 0.0 // Not reported for this hour.
            visibilityMetres >= 20_000 -> 0.0
            visibilityMetres >= 15_000 -> 0.4
            visibilityMetres >= 10_000 -> 0.9
            visibilityMetres >= 5_000 -> 1.6
            else -> 2.4
        }

        // Cirrus is the classic transparency killer that looks like a clear sky.
        val cirrusPenalty = (highCloud / 40.0).coerceIn(0.0, 2.0)

        val raw = 5.0 - humidityPenalty - visibilityPenalty - cirrusPenalty
        // Under heavy cloud there is no sky to measure; do not imply otherwise.
        val score = if (totalCloud >= 80) 1 else raw.roundToInt().coerceIn(1, 5)

        return Transparency(
            score = score,
            quality = TransparencyQuality.fromScore(score),
            relativeHumidityPercent = humidity,
            highCloudPercent = highCloud
        )
    }

    // -------------------------------------------------------------------- dew --

    /**
     * Estimates whether optics will dew over.
     *
     * The driver is the dew-point spread: the closer the air is to saturation, the
     * sooner a cooling surface reaches the dew point. Two corrections matter enough
     * to include. Moving air keeps a surface near air temperature, so wind delays
     * dew. And glass pointed at a clear sky radiates heat away and drops *below*
     * air temperature, so a calm cloudless night can dew up at a spread that looks
     * safe on paper — the case that catches people out.
     *
     * @param temperatureCelsius 2 m air temperature.
     * @param dewPointCelsius 2 m dew point.
     * @param windSpeedKmh 10 m wind speed.
     * @param cloudPercent total cloud cover, 0–100.
     */
    fun dewRisk(
        temperatureCelsius: Double,
        dewPointCelsius: Double,
        windSpeedKmh: Double,
        cloudPercent: Int
    ): DewAssessment {
        val spread = temperatureCelsius - dewPointCelsius

        var level = when {
            spread <= 1.5 -> 3 // HIGH
            spread <= 3.0 -> 2 // MODERATE
            spread <= 5.0 -> 1 // LOW
            else -> 0 // NONE
        }

        // A breeze keeps optics at air temperature.
        if (windSpeedKmh >= 12.0) level -= 1
        // Cloud cover puts a lid on radiative cooling.
        if (cloudPercent >= 70) level -= 1
        // Clear and calm: glass radiates to space and undercuts the air temperature.
        if (cloudPercent <= 20 && windSpeedKmh < 5.0 && spread <= 8.0) level += 1

        val risk = when (level.coerceIn(0, 3)) {
            3 -> DewRisk.HIGH
            2 -> DewRisk.MODERATE
            1 -> DewRisk.LOW
            else -> DewRisk.NONE
        }

        return DewAssessment(
            risk = risk,
            spreadCelsius = spread,
            temperatureCelsius = temperatureCelsius,
            dewPointCelsius = dewPointCelsius
        )
    }

    // ------------------------------------------------------------------- moon --

    /**
     * Works out how much the Moon spoils a given dark window.
     *
     * Phase alone is misleading: a full Moon that sets before darkness falls costs
     * nothing, and a thin crescent sitting in the target's part of the sky still
     * hurts. So the Moon's altitude is sampled across the window and weighted by
     * how bright it is — a high Moon scatters far more light into the sky than one
     * near the horizon.
     *
     * @param sampleMinutes spacing of altitude samples across the window.
     */
    fun moonInterference(
        latitude: Double,
        longitude: Double,
        windowStart: LocalDateTime,
        windowEnd: LocalDateTime,
        zoneId: ZoneId,
        sampleMinutes: Long = 15L
    ): MoonInterference {
        if (!windowEnd.isAfter(windowStart)) {
            return MoonInterference(
                impact = MoonImpact.NONE,
                illuminationPercent = 0,
                maxAltitudeDegrees = 0.0,
                minutesAboveHorizon = 0,
                moonlessStart = null,
                moonlessEnd = null
            )
        }

        val observer = Observer(latitude, longitude, 0.0)
        val totalMinutes = Duration.between(windowStart, windowEnd).toMinutes()
        val step = sampleMinutes.coerceAtLeast(1L)

        val samples = mutableListOf<Pair<LocalDateTime, Double>>()
        var offset = 0L
        while (offset <= totalMinutes) {
            val at = windowStart.plusMinutes(offset)
            samples += at to moonAltitudeDegrees(observer, at, zoneId)
            offset += step
        }
        if (samples.isEmpty()) {
            samples += windowStart to moonAltitudeDegrees(observer, windowStart, zoneId)
        }

        val illuminationPercent = moonIlluminationPercent(
            windowStart.plusMinutes(totalMinutes / 2), zoneId
        )
        val maxAltitude = samples.maxOf { it.second }
        val aboveCount = samples.count { it.second > 0.0 }
        // Count intervals, not samples: a run of n samples spans n-1 steps. An
        // interval counts as moonlit when either end is above the horizon, so
        // sampling error never understates the Moon or overstates dark time.
        val intervals = samples.zipWithNext()
        val minutesAboveHorizon = intervals
            .count { (a, b) -> a.second > 0.0 || b.second > 0.0 }
            .toLong()
            .times(step)
            .coerceAtMost(totalMinutes)
            .toInt()

        // Scattered moonlight scales with brightness and with how high the Moon
        // rides; sin(altitude) is a serviceable stand-in for the airmass effect.
        val meanGlare = samples
            .map { (_, altitude) -> if (altitude > 0) sin(Math.toRadians(altitude)) else 0.0 }
            .average()
        val interferenceIndex = illuminationPercent * meanGlare

        val impact = when {
            aboveCount == 0 || interferenceIndex < 3.0 -> MoonImpact.NONE
            interferenceIndex < 18.0 -> MoonImpact.MINOR
            interferenceIndex < 45.0 -> MoonImpact.MODERATE
            else -> MoonImpact.SEVERE
        }

        val (moonlessStart, moonlessEnd) = longestMoonlessStretch(intervals, step)

        return MoonInterference(
            impact = impact,
            illuminationPercent = illuminationPercent.roundToInt().coerceIn(0, 100),
            maxAltitudeDegrees = maxAltitude,
            minutesAboveHorizon = minutesAboveHorizon,
            moonlessStart = moonlessStart,
            moonlessEnd = moonlessEnd
        )
    }

    /**
     * Longest stretch with the Moon below the horizon, returned only when it is
     * long enough to be worth planning around.
     *
     * An interval counts as moonless only when both of its ends are below the
     * horizon, so the reported dark time is never longer than the real one.
     */
    private fun longestMoonlessStretch(
        intervals: List<Pair<Pair<LocalDateTime, Double>, Pair<LocalDateTime, Double>>>,
        stepMinutes: Long
    ): Pair<LocalDateTime?, LocalDateTime?> {
        var bestStart: LocalDateTime? = null
        var bestEnd: LocalDateTime? = null
        var bestLength = 0L

        var runStart: LocalDateTime? = null
        var runEnd: LocalDateTime? = null
        var runLength = 0L

        fun closeRun() {
            val start = runStart
            val end = runEnd
            if (start != null && end != null && runLength > bestLength) {
                bestLength = runLength
                bestStart = start
                bestEnd = end
            }
            runStart = null
            runEnd = null
            runLength = 0L
        }

        intervals.forEach { (from, to) ->
            if (from.second <= 0.0 && to.second <= 0.0) {
                if (runStart == null) runStart = from.first
                runEnd = to.first
                runLength += stepMinutes
            } else {
                closeRun()
            }
        }
        closeRun()

        // Under three quarters of an hour there is no session to plan.
        if (bestLength < 45L) return null to null
        return bestStart to bestEnd
    }

    private fun moonAltitudeDegrees(
        observer: Observer,
        at: LocalDateTime,
        zoneId: ZoneId
    ): Double = try {
        val time = at.toAstronomyTime(zoneId)
        val equatorial = equator(Body.Moon, time, observer, EquatorEpoch.OfDate, Aberration.Corrected)
        horizon(time, observer, equatorial.ra, equatorial.dec, Refraction.Normal).altitude
    } catch (_: Exception) {
        // A failed ephemeris lookup must not claim the Moon is up.
        -90.0
    }

    private fun moonIlluminationPercent(at: LocalDateTime, zoneId: ZoneId): Double = try {
        illumination(Body.Moon, at.toAstronomyTime(zoneId)).phaseFraction * 100.0
    } catch (_: Exception) {
        0.0
    }

    private fun LocalDateTime.toAstronomyTime(zoneId: ZoneId): Time =
        Time.fromMillisecondsSince1970(atZone(zoneId).toInstant().toEpochMilli())

    /** Wall-clock formatter shared by the surfaces that display these results. */
    fun formatTime(dateTime: LocalDateTime): String =
        dateTime.format(DateTimeFormatter.ofPattern("HH:mm"))
}
