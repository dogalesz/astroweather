package com.astroweather.domain

import com.astroweather.AstroWeatherApplication.NotificationChannels
import com.astroweather.data.api.IssApi
import com.astroweather.data.local.NotificationSettings
import com.astroweather.data.model.AstroEvent
import io.github.cosinekitty.astronomy.*
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.temporal.ChronoUnit

class EventCheckerUseCase(
    private val issApi: IssApi
) {

    data class TonightConditions(
        val cloudPct: Int,
        val seeingIndex: Int,
        val astroDarkStart: LocalDateTime,
        val astroDarkEnd: LocalDateTime
    )

    suspend fun checkTonight(
        lat: Double,
        lon: Double,
        conditions: TonightConditions,
        settings: NotificationSettings
    ): List<AstroEvent> {
        val events = mutableListOf<AstroEvent>()
        val today = LocalDate.now()

        // 1. Good seeing
        if (settings.goodSeeingAlerts && conditions.seeingIndex >= 4) {
            events.add(
                AstroEvent(
                    title = "good seeing tonight",
                    body = "seeing index ${conditions.seeingIndex}/5 — worth setting up",
                    channel = NotificationChannels.CONDITIONS,
                    priority = 2
                )
            )
        }

        // 2. Clear night
        if (settings.clearSkyAlerts && conditions.cloudPct < 20) {
            events.add(
                AstroEvent(
                    title = "clear skies tonight",
                    body = "${conditions.cloudPct}% cloud cover during dark window",
                    channel = NotificationChannels.CONDITIONS,
                    priority = 3
                )
            )
        }

        // 3. ISS passes
        if (settings.issPasses) {
            try {
                val passes = issApi.getPasses(lat, lon)
                passes.response
                    .filter { pass ->
                        pass.duration >= 120 && isWithinDarkWindow(pass.risetime, conditions)
                    }
                    .take(1)
                    .forEach { pass ->
                        val time = formatUnixTime(pass.risetime)
                        val mins = pass.duration / 60
                        events.add(
                            AstroEvent(
                                title = "ISS pass tonight at $time",
                                body = "visible for $mins minutes",
                                channel = NotificationChannels.EVENTS,
                                priority = 4
                            )
                        )
                    }
            } catch (_: Exception) {
                // ISS API unavailable — skip
            }
        }

        // 4. Planet oppositions (elongation > 170° for outer planets)
        if (settings.eventsShowers) {
            listOf(Body.Mars, Body.Jupiter, Body.Saturn, Body.Uranus, Body.Neptune).forEach { body ->
                try {
                    val time = Time.fromMillisecondsSince1970(System.currentTimeMillis())
                    val elongation = angleFromSun(body, time)
                    if (elongation > 170.0) {
                        events.add(
                            AstroEvent(
                                title = "${body.name.lowercase()} near opposition",
                                body = "best viewing of the year — rises at sunset",
                                channel = NotificationChannels.EVENTS,
                                priority = 3
                            )
                        )
                    }
                } catch (_: Exception) {
                    // skip
                }
            }

            // 5. Meteor shower peaks
            METEOR_SHOWERS
                .filter { shower ->
                    val peak = LocalDate.of(today.year, shower.peakMonth, shower.peakDay)
                    ChronoUnit.DAYS.between(today, peak) in 0..1
                }
                .forEach { shower ->
                    events.add(
                        AstroEvent(
                            title = "${shower.name} peak",
                            body = "up to ${shower.zhr} meteors/hour — check dark window",
                            channel = NotificationChannels.EVENTS,
                            priority = 2
                        )
                    )
                }
        }

        // 6. New moon within 2 days
        if (settings.newMoonReminder) {
            try {
                val time = Time.fromMillisecondsSince1970(System.currentTimeMillis())
                val moonPhaseAngle = moonPhase(time)
                if (moonPhaseAngle < 15.0 || moonPhaseAngle > 345.0) {
                    val daysUntilNew = if (moonPhaseAngle < 15.0) {
                        (moonPhaseAngle / 360.0 * 29.5).toInt()
                    } else {
                        ((360.0 - moonPhaseAngle) / 360.0 * 29.5).toInt()
                    }
                    if (daysUntilNew <= 2) {
                        events.add(
                            AstroEvent(
                                title = "new moon in $daysUntilNew days",
                                body = "darkest skies of the month coming up",
                                channel = NotificationChannels.REMINDERS,
                                priority = 1
                            )
                        )
                    }
                }
            } catch (_: Exception) {
                // skip
            }
        }

        return events
    }

    private fun isWithinDarkWindow(riseTimeUnix: Long, conditions: TonightConditions): Boolean {
        val riseTime = LocalDateTime.ofInstant(
            Instant.ofEpochSecond(riseTimeUnix),
            ZoneId.systemDefault()
        )
        val now = LocalDateTime.now()
        val tomorrow = now.plusHours(24)
        return riseTime.isAfter(conditions.astroDarkStart) &&
                riseTime.isBefore(conditions.astroDarkEnd) &&
                riseTime.isBefore(tomorrow)
    }

    private fun formatUnixTime(unixSeconds: Long): String {
        val dt = LocalDateTime.ofInstant(
            Instant.ofEpochSecond(unixSeconds),
            ZoneId.systemDefault()
        )
        return "%02d:%02d".format(dt.hour, dt.minute)
    }
}
