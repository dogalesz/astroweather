package com.astroweather.domain

import io.github.cosinekitty.astronomy.*
import java.time.ZoneId
import java.time.ZonedDateTime

object AstronomyCalculator {

    data class CelestialInfo(
        val altitudeDeg: Double,
        val azimuthDeg: Double,
        val riseTime: ZonedDateTime?,
        val transitTime: ZonedDateTime?,
        val setTime: ZonedDateTime?,
        val isAboveHorizon: Boolean,
        val isCircumpolar: Boolean,
        val isNeverRises: Boolean,
        val risesBelowHorizon: Boolean,
        val distanceAU: Double?,
        val angularDiameterArcsec: Double?,
        val illuminationPct: Double?,
        val moonPhaseAngle: Double?,
        val moonPhaseName: String?,
        val elongationDeg: Double?,
        val constellation: String?
    )

    fun getSolarBodyInfo(body: Body, latitude: Double, longitude: Double, elevation: Double = 0.0): CelestialInfo {
        val observer = Observer(latitude, longitude, elevation)
        val time = Time.fromMillisecondsSince1970(System.currentTimeMillis())

        val equatorial = equator(body, time, observer, EquatorEpoch.OfDate, Aberration.Corrected)
        val horizontal = horizon(time, observer, equatorial.ra, equatorial.dec, Refraction.Normal)

        val riseTime = searchRiseSet(body, observer, time, Direction.Rise)
        val setTime = searchRiseSet(body, observer, time, Direction.Set)
        val transitTime = searchTransit(body, observer, time)

        val isCircumpolar = riseTime == null && setTime == null && horizontal.altitude > 0
        val isNeverRises = riseTime == null && setTime == null && horizontal.altitude <= 0

        // Distance
        val distanceAU = equatorial.dist

        // Angular diameter
        val angularDiameterArcsec = when (body) {
            Body.Moon -> {
                val moonRadiusKm = 1737.4
                val distKm = distanceAU * 1.496e8
                2.0 * Math.toDegrees(Math.atan(moonRadiusKm / distKm)) * 3600.0
            }
            Body.Sun -> {
                val sunRadiusKm = 696340.0
                val distKm = distanceAU * 1.496e8
                2.0 * Math.toDegrees(Math.atan(sunRadiusKm / distKm)) * 3600.0
            }
            else -> {
                val planetRadii = mapOf(
                    Body.Mercury to 2439.7,
                    Body.Venus to 6051.8,
                    Body.Mars to 3389.5,
                    Body.Jupiter to 69911.0,
                    Body.Saturn to 58232.0,
                    Body.Uranus to 25362.0,
                    Body.Neptune to 24622.0
                )
                val radius = planetRadii[body]
                if (radius != null) {
                    val distKm = distanceAU * 1.496e8
                    2.0 * Math.toDegrees(Math.atan(radius / distKm)) * 3600.0
                } else null
            }
        }

        // Illumination
        val illuminationPct = when (body) {
            Body.Moon -> {
                try {
                    val illum = illumination(body, time)
                    illum.phaseFraction * 100.0
                } catch (_: Exception) { null }
            }
            Body.Mercury, Body.Venus, Body.Mars, Body.Jupiter, Body.Saturn -> {
                try {
                    val illum = illumination(body, time)
                    illum.phaseFraction * 100.0
                } catch (_: Exception) { null }
            }
            else -> null
        }

        // Moon phase
        val moonPhaseAngle: Double?
        val moonPhaseName: String?
        if (body == Body.Moon) {
            try {
                val phase = moonPhase(time)
                moonPhaseAngle = phase
                moonPhaseName = getMoonPhaseName(phase)
            } catch (_: Exception) {
                return buildInfo(horizontal, riseTime, setTime, transitTime, isCircumpolar, isNeverRises, distanceAU, angularDiameterArcsec, illuminationPct, null, null, null, equatorial.ra, equatorial.dec)
            }
        } else {
            moonPhaseAngle = null
            moonPhaseName = null
        }

        // Elongation from Sun
        val elongationDeg = if (body != Body.Sun) {
            try {
                angleFromSun(body, time)
            } catch (_: Exception) { null }
        } else null

        // Constellation
        val constellationName = try {
            val constel = constellation(equatorial.ra, equatorial.dec)
            constel.name
        } catch (_: Exception) { null }

        return buildInfo(horizontal, riseTime, setTime, transitTime, isCircumpolar, isNeverRises, distanceAU, angularDiameterArcsec, illuminationPct, moonPhaseAngle, moonPhaseName, elongationDeg, equatorial.ra, equatorial.dec, constellationName)
    }

    fun getStarInfo(ra: Double, dec: Double, latitude: Double, longitude: Double, elevation: Double = 0.0): CelestialInfo {
        val observer = Observer(latitude, longitude, elevation)
        val time = Time.fromMillisecondsSince1970(System.currentTimeMillis())

        // RA is in hours for stars in our catalogue, Dec in degrees
        val horizontal = horizon(time, observer, ra, dec, Refraction.Normal)

        // For rise/set of fixed objects, compute from hour angle
        val riseTime = searchStarRiseSet(ra, dec, observer, time, isRise = true)
        val setTime = searchStarRiseSet(ra, dec, observer, time, isRise = false)
        val transitTime = searchStarTransit(ra, observer, time)

        val isCircumpolar = riseTime == null && setTime == null && horizontal.altitude > 0
        val isNeverRises = riseTime == null && setTime == null && horizontal.altitude <= 0

        val constellationName = try {
            val constel = constellation(ra, dec)
            constel.name
        } catch (_: Exception) { null }

        return buildInfo(horizontal, riseTime, setTime, transitTime, isCircumpolar, isNeverRises, null, null, null, null, null, null, ra, dec, constellationName)
    }

    fun getStarInfoFromDegrees(raDeg: Double, decDeg: Double, latitude: Double, longitude: Double, elevation: Double = 0.0): CelestialInfo {
        // Convert RA from degrees to hours
        val raHours = raDeg / 15.0
        return getStarInfo(raHours, decDeg, latitude, longitude, elevation)
    }

    private fun buildInfo(
        horizontal: Topocentric,
        riseTime: ZonedDateTime?,
        setTime: ZonedDateTime?,
        transitTime: ZonedDateTime?,
        isCircumpolar: Boolean,
        isNeverRises: Boolean,
        distanceAU: Double?,
        angularDiameterArcsec: Double?,
        illuminationPct: Double?,
        moonPhaseAngle: Double?,
        moonPhaseName: String?,
        elongationDeg: Double?,
        ra: Double,
        dec: Double,
        constellationParam: String? = null
    ): CelestialInfo {
        val constellationName = constellationParam ?: try {
            constellation(ra, dec).name
        } catch (_: Exception) { null }

        return CelestialInfo(
            altitudeDeg = horizontal.altitude,
            azimuthDeg = horizontal.azimuth,
            riseTime = riseTime,
            transitTime = transitTime,
            setTime = setTime,
            isAboveHorizon = horizontal.altitude > 0,
            isCircumpolar = isCircumpolar,
            isNeverRises = isNeverRises,
            risesBelowHorizon = false,
            distanceAU = distanceAU,
            angularDiameterArcsec = angularDiameterArcsec,
            illuminationPct = illuminationPct,
            moonPhaseAngle = moonPhaseAngle,
            moonPhaseName = moonPhaseName,
            elongationDeg = elongationDeg,
            constellation = constellationName
        )
    }

    private fun searchRiseSet(body: Body, observer: Observer, time: Time, direction: Direction): ZonedDateTime? {
        return try {
            val result = searchRiseSet(body, observer, direction, time, 1.0)
            result?.let { astroTimeToZoned(it) }
        } catch (_: Exception) { null }
    }

    private fun searchTransit(body: Body, observer: Observer, time: Time): ZonedDateTime? {
        return try {
            val result = searchHourAngle(body, observer, 0.0, time)
            astroTimeToZoned(result.time)
        } catch (_: Exception) { null }
    }

    private fun searchStarRiseSet(ra: Double, dec: Double, observer: Observer, time: Time, isRise: Boolean): ZonedDateTime? {
        // For a fixed star, rise/set depends on hour angle
        // cos(H) = -tan(lat) * tan(dec) for when altitude = 0
        val latRad = Math.toRadians(observer.latitude)
        val decRad = Math.toRadians(dec)

        val cosH = -Math.tan(latRad) * Math.tan(decRad)
        if (cosH < -1.0 || cosH > 1.0) return null // circumpolar or never rises

        val H = Math.toDegrees(Math.acos(cosH)) / 15.0 // in hours

        // LST at current time
        val gast = siderealTime(time)
        val lst = (gast + observer.longitude / 15.0 + 24.0) % 24.0

        val hourAngle = if (isRise) {
            ra - H
        } else {
            ra + H
        }

        var deltaHours = ((hourAngle - lst) + 24.0) % 24.0
        if (deltaHours > 24.0) deltaHours -= 24.0

        val eventTime = time.addDays(deltaHours / 24.0)
        return astroTimeToZoned(eventTime)
    }

    private fun searchStarTransit(ra: Double, observer: Observer, time: Time): ZonedDateTime? {
        val gast = siderealTime(time)
        val lst = (gast + observer.longitude / 15.0 + 24.0) % 24.0
        var deltaHours = ((ra - lst) + 24.0) % 24.0
        if (deltaHours > 24.0) deltaHours -= 24.0
        val transitTime = time.addDays(deltaHours / 24.0)
        return astroTimeToZoned(transitTime)
    }

    private fun astroTimeToZoned(time: Time): ZonedDateTime {
        val cal = time.toDateTime()
        return ZonedDateTime.of(
            cal.year, cal.month, cal.day,
            cal.hour, cal.minute, cal.second.toInt(),
            0,
            ZoneId.systemDefault()
        )
    }

    private fun getMoonPhaseName(phaseAngle: Double): String {
        return when {
            phaseAngle < 1.0 || phaseAngle > 359.0 -> "New Moon"
            phaseAngle < 89.0 -> "Waxing Crescent"
            phaseAngle < 91.0 -> "First Quarter"
            phaseAngle < 179.0 -> "Waxing Gibbous"
            phaseAngle < 181.0 -> "Full Moon"
            phaseAngle < 269.0 -> "Waning Gibbous"
            phaseAngle < 271.0 -> "Third Quarter"
            else -> "Waning Crescent"
        }
    }

    fun getConstellationFullName(abbrev: String?): String {
        if (abbrev == null) return "Unknown"
        return constellationNames[abbrev.uppercase()] ?: abbrev
    }

    private val constellationNames = mapOf(
        "AND" to "Andromeda", "ANT" to "Antlia", "APS" to "Apus", "AQR" to "Aquarius",
        "AQL" to "Aquila", "ARA" to "Ara", "ARI" to "Aries", "AUR" to "Auriga",
        "BOO" to "Boötes", "CAE" to "Caelum", "CAM" to "Camelopardalis", "CNC" to "Cancer",
        "CVN" to "Canes Venatici", "CMA" to "Canis Major", "CMI" to "Canis Minor",
        "CAP" to "Capricornus", "CAR" to "Carina", "CAS" to "Cassiopeia", "CEN" to "Centaurus",
        "CEP" to "Cepheus", "CET" to "Cetus", "CHA" to "Chamaeleon", "CIR" to "Circinus",
        "COL" to "Columba", "COM" to "Coma Berenices", "CRA" to "Corona Australis",
        "CRB" to "Corona Borealis", "CRV" to "Corvus", "CRT" to "Crater", "CRU" to "Crux",
        "CYG" to "Cygnus", "DEL" to "Delphinus", "DOR" to "Dorado", "DRA" to "Draco",
        "EQU" to "Equuleus", "ERI" to "Eridanus", "FOR" to "Fornax", "GEM" to "Gemini",
        "GRU" to "Grus", "HER" to "Hercules", "HOR" to "Horologium", "HYA" to "Hydra",
        "HYI" to "Hydrus", "IND" to "Indus", "LAC" to "Lacerta", "LEO" to "Leo",
        "LMI" to "Leo Minor", "LEP" to "Lepus", "LIB" to "Libra", "LUP" to "Lupus",
        "LYN" to "Lynx", "LYR" to "Lyra", "MEN" to "Mensa", "MIC" to "Microscopium",
        "MON" to "Monoceros", "MUS" to "Musca", "NOR" to "Norma", "OCT" to "Octans",
        "OPH" to "Ophiuchus", "ORI" to "Orion", "PAV" to "Pavo", "PEG" to "Pegasus",
        "PER" to "Perseus", "PHE" to "Phoenix", "PIC" to "Pictor", "PSC" to "Pisces",
        "PSA" to "Piscis Austrinus", "PUP" to "Puppis", "PYX" to "Pyxis",
        "RET" to "Reticulum", "SGE" to "Sagitta", "SGR" to "Sagittarius", "SCO" to "Scorpius",
        "SCL" to "Sculptor", "SCT" to "Scutum", "SER" to "Serpens", "SEX" to "Sextans",
        "TAU" to "Taurus", "TEL" to "Telescopium", "TRA" to "Triangulum Australe",
        "TRI" to "Triangulum", "TUC" to "Tucana", "UMA" to "Ursa Major", "UMI" to "Ursa Minor",
        "VEL" to "Vela", "VIR" to "Virgo", "VOL" to "Volans", "VUL" to "Vulpecula"
    )
}
