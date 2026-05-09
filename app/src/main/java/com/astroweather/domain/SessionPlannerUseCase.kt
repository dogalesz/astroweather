package com.astroweather.domain

import com.astroweather.data.catalogue.CatalogueRepository
import com.astroweather.data.catalogue.DsoEntry
import com.astroweather.data.model.CandidateObject
import com.astroweather.data.model.SolarBody
import com.astroweather.data.model.TelescopeProfile
import io.github.cosinekitty.astronomy.*
import java.time.Duration
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.*

class SessionPlannerUseCase(
    private val catalogueRepository: CatalogueRepository
) {

    fun computeCandidates(
        latitude: Double,
        longitude: Double,
        elevation: Double = 0.0,
        profile: TelescopeProfile,
        twilight: TwilightCalculator.TwilightTimes
    ): List<CandidateObject> {
        val candidates = mutableListOf<CandidateObject>()
        val limMag = profile.limitingMagnitude - 1.0

        val astroStart = twilight.astronomicalDusk
        val astroEnd = twilight.astronomicalDawn

        // If no astronomical darkness, fall back to nautical
        val darkStart = astroStart
        val darkEnd = astroEnd

        // Moon position at dark midpoint for separation calc
        val darkMidpoint = darkStart.plusMinutes(Duration.between(darkStart, darkEnd).toMinutes() / 2)
        val moonInfo = getMoonPositionAt(darkMidpoint, latitude, longitude, elevation)

        // Solar system bodies (exclude Sun)
        val planets = listOf(
            SolarBody.MOON, SolarBody.MERCURY, SolarBody.VENUS, SolarBody.MARS,
            SolarBody.JUPITER, SolarBody.SATURN, SolarBody.URANUS, SolarBody.NEPTUNE
        )
        for (body in planets) {
            val astroBody = ObjectSearchUseCase.solarBodyToAstronomy(body)
            val candidate = evaluatePlanet(
                body, astroBody, latitude, longitude, elevation,
                darkStart, darkEnd, moonInfo, limMag
            )
            if (candidate != null) candidates.add(candidate)
        }

        // Stars from catalogue
        for (star in catalogueRepository.stars) {
            if (star.proper == null) continue
            if (star.mag > limMag) continue

            val candidate = evaluateStar(
                name = star.proper,
                raHours = star.ra,
                decDeg = star.dec,
                magnitude = star.mag,
                type = "STAR",
                commonName = star.proper,
                latitude = latitude,
                longitude = longitude,
                elevation = elevation,
                darkStart = darkStart,
                darkEnd = darkEnd,
                moonInfo = moonInfo
            )
            if (candidate != null) candidates.add(candidate)
        }

        // DSOs from catalogue
        for (dso in catalogueRepository.dsos) {
            val mag = dso.mag ?: continue
            if (mag > limMag) continue

            val raHours = dso.ra / 15.0 // DSO RA is in degrees
            val candidate = evaluateStar(
                name = dso.name,
                raHours = raHours,
                decDeg = dso.dec,
                magnitude = mag,
                type = classifyDsoType(dso),
                commonName = dso.commonName,
                latitude = latitude,
                longitude = longitude,
                elevation = elevation,
                darkStart = darkStart,
                darkEnd = darkEnd,
                moonInfo = moonInfo
            )
            if (candidate != null) candidates.add(candidate)
        }

        // Score and sort
        return candidates
            .map { it.copy(score = computeScore(it)) }
            .sortedByDescending { it.score }
            .take(30)
    }

    private fun evaluatePlanet(
        solarBody: SolarBody,
        body: Body,
        latitude: Double,
        longitude: Double,
        elevation: Double,
        darkStart: LocalDateTime,
        darkEnd: LocalDateTime,
        moonInfo: Pair<Double, Double>,
        limMag: Double
    ): CandidateObject? {
        val observer = Observer(latitude, longitude, elevation)

        // Compute position at multiple times during dark window and pick the best
        val darkDurationMin = Duration.between(darkStart, darkEnd).toMinutes()
        val steps = 12
        val stepMin = darkDurationMin / steps

        var peakAlt = -90.0
        var peakTime = darkStart
        var overlapMin = 0

        for (i in 0..steps) {
            val sampleTime = darkStart.plusMinutes(stepMin * i)
            val astroTime = localDateTimeToAstroTime(sampleTime)
            val eq = equator(body, astroTime, observer, EquatorEpoch.OfDate, Aberration.Corrected)
            val hz = horizon(astroTime, observer, eq.ra, eq.dec, Refraction.Normal)

            if (hz.altitude > 20.0) overlapMin += (stepMin).toInt()
            if (hz.altitude > peakAlt) {
                peakAlt = hz.altitude
                peakTime = sampleTime
            }
        }

        if (peakAlt < 20.0) return null
        if (overlapMin <= 0) return null

        // Planet magnitude approximation
        val magnitude = planetMagnitude(solarBody)
        if (magnitude != null && magnitude > limMag && solarBody != SolarBody.MOON) return null

        // Moon separation
        val astroTime = localDateTimeToAstroTime(peakTime)
        val eq = equator(body, astroTime, observer, EquatorEpoch.OfDate, Aberration.Corrected)
        val hz = horizon(astroTime, observer, eq.ra, eq.dec, Refraction.Normal)
        val moonSep = angularSeparation(hz.azimuth, hz.altitude, moonInfo.first, moonInfo.second)

        return CandidateObject(
            name = solarBody.name.lowercase().replaceFirstChar { it.uppercase() },
            commonName = null,
            type = "PLANET",
            magnitude = magnitude,
            peakAltitudeDeg = peakAlt,
            peakTimeTonightUtc = peakTime.format(DateTimeFormatter.ofPattern("HH:mm")),
            moonSeparationDeg = moonSep,
            darknessOverlapMinutes = overlapMin,
            score = 0.0
        )
    }

    private fun evaluateStar(
        name: String,
        raHours: Double,
        decDeg: Double,
        magnitude: Double,
        type: String,
        commonName: String?,
        latitude: Double,
        longitude: Double,
        elevation: Double,
        darkStart: LocalDateTime,
        darkEnd: LocalDateTime,
        moonInfo: Pair<Double, Double>
    ): CandidateObject? {
        val observer = Observer(latitude, longitude, elevation)
        val darkDurationMin = Duration.between(darkStart, darkEnd).toMinutes()
        val steps = 8
        val stepMin = darkDurationMin / steps

        var peakAlt = -90.0
        var peakTime = darkStart
        var overlapMin = 0

        for (i in 0..steps) {
            val sampleTime = darkStart.plusMinutes(stepMin * i)
            val astroTime = localDateTimeToAstroTime(sampleTime)
            val hz = horizon(astroTime, observer, raHours, decDeg, Refraction.Normal)

            if (hz.altitude > 20.0) overlapMin += stepMin.toInt()
            if (hz.altitude > peakAlt) {
                peakAlt = hz.altitude
                peakTime = sampleTime
            }
        }

        if (peakAlt < 20.0) return null
        if (overlapMin <= 0) return null

        // Moon separation at peak
        val peakAstroTime = localDateTimeToAstroTime(peakTime)
        val peakHz = horizon(peakAstroTime, observer, raHours, decDeg, Refraction.Normal)
        val moonSep = angularSeparation(peakHz.azimuth, peakHz.altitude, moonInfo.first, moonInfo.second)

        return CandidateObject(
            name = name,
            commonName = commonName,
            type = type,
            magnitude = magnitude,
            peakAltitudeDeg = peakAlt,
            peakTimeTonightUtc = peakTime.format(DateTimeFormatter.ofPattern("HH:mm")),
            moonSeparationDeg = moonSep,
            darknessOverlapMinutes = overlapMin,
            score = 0.0
        )
    }

    private fun computeScore(c: CandidateObject): Double {
        val altScore = (c.peakAltitudeDeg / 90.0) * 30.0
        val moonScore = (c.moonSeparationDeg / 180.0) * 25.0
        val overlapScore = (c.darknessOverlapMinutes / 480.0).coerceAtMost(1.0) * 25.0
        val magScore = when {
            c.magnitude == null -> 10.0
            c.magnitude < 4.0 -> 20.0
            c.magnitude < 7.0 -> 15.0
            c.magnitude < 10.0 -> 10.0
            else -> 5.0
        }
        return altScore + moonScore + overlapScore + magScore
    }

    private fun getMoonPositionAt(
        time: LocalDateTime,
        latitude: Double,
        longitude: Double,
        elevation: Double
    ): Pair<Double, Double> {
        val observer = Observer(latitude, longitude, elevation)
        val astroTime = localDateTimeToAstroTime(time)
        val eq = equator(Body.Moon, astroTime, observer, EquatorEpoch.OfDate, Aberration.Corrected)
        val hz = horizon(astroTime, observer, eq.ra, eq.dec, Refraction.Normal)
        return hz.azimuth to hz.altitude
    }

    private fun angularSeparation(
        az1: Double, alt1: Double,
        az2: Double, alt2: Double
    ): Double {
        val az1r = Math.toRadians(az1)
        val alt1r = Math.toRadians(alt1)
        val az2r = Math.toRadians(az2)
        val alt2r = Math.toRadians(alt2)
        val cosD = sin(alt1r) * sin(alt2r) + cos(alt1r) * cos(alt2r) * cos(az1r - az2r)
        return Math.toDegrees(acos(cosD.coerceIn(-1.0, 1.0)))
    }

    private fun localDateTimeToAstroTime(ldt: LocalDateTime): Time {
        val instant = ldt.atZone(ZoneId.systemDefault()).toInstant()
        return Time.fromMillisecondsSince1970(instant.toEpochMilli())
    }

    private fun planetMagnitude(body: SolarBody): Double? {
        return when (body) {
            SolarBody.MOON -> null // always visible
            SolarBody.MERCURY -> 0.0
            SolarBody.VENUS -> -4.0
            SolarBody.MARS -> 1.0
            SolarBody.JUPITER -> -2.0
            SolarBody.SATURN -> 0.5
            SolarBody.URANUS -> 5.7
            SolarBody.NEPTUNE -> 7.8
            else -> null
        }
    }

    private fun classifyDsoType(dso: DsoEntry): String {
        return when (dso.type?.uppercase()) {
            "GX", "GALXY", "GALAXY" -> "GALAXY"
            "OC", "OPEN CLUSTER" -> "OPEN_CLUSTER"
            "GC", "GLOBULAR CLUSTER" -> "GLOBULAR_CLUSTER"
            "PN", "PLANETARY NEBULA" -> "PLANETARY_NEBULA"
            "EN", "EMISSION NEBULA" -> "EMISSION_NEBULA"
            "RN", "REFLECTION NEBULA" -> "REFLECTION_NEBULA"
            "DN", "DARK NEBULA" -> "DARK_NEBULA"
            "SNR", "SUPERNOVA REMNANT" -> "SUPERNOVA_REMNANT"
            else -> dso.type?.uppercase() ?: "DSO"
        }
    }
}
