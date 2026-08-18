package com.astroweather.domain

import com.astroweather.data.api.IssApi
import com.astroweather.data.model.AstroEvent
import com.astroweather.data.model.BestObservingWindow
import com.astroweather.data.model.NightVerdict
import io.github.cosinekitty.astronomy.Time
import io.github.cosinekitty.astronomy.moonPhase
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/**
 * Decides what, if anything, is worth a notification tonight.
 *
 * The bar is deliberately high. Every alert this produces interrupts someone, and
 * an app that interrupts for a mediocre night gets silenced — after which it
 * cannot tell them about the good ones either. So the thresholds live in
 * [AlertPolicy], the user's own threshold is respected, and each check answers
 * "would I want to be told this?" rather than "is this technically true?".
 */
class EventCheckerUseCase(
    private val issApi: IssApi
) {

    /** What the checker needs to know about tonight. */
    data class TonightConditions(
        val cloudPercent: Int,
        val seeingScore: Int,
        val verdict: NightVerdict,
        val darkStart: LocalDateTime,
        val darkEnd: LocalDateTime,
        val bestWindow: BestObservingWindow? = null,
        val moonPercent: Int = 0
    )

    /** The switches and thresholds this check should honour. */
    data class AlertPreferences(
        val clearSkyAlerts: Boolean,
        val goodSeeingAlerts: Boolean,
        val issPasses: Boolean,
        val eventsShowers: Boolean,
        val newMoonReminder: Boolean,
        val clearSkyCloudThreshold: Int
    )

    suspend fun checkTonight(
        latitude: Double,
        longitude: Double,
        conditions: TonightConditions,
        preferences: AlertPreferences,
        now: LocalDateTime = LocalDateTime.now(),
        zoneId: ZoneId = ZoneId.systemDefault()
    ): List<AstroEvent> {
        val events = mutableListOf<AstroEvent>()

        if (preferences.clearSkyAlerts &&
            AlertPolicy.shouldAlertClearSky(
                cloudPercentDuringDarkness = conditions.cloudPercent,
                verdict = conditions.verdict,
                thresholdPercent = preferences.clearSkyCloudThreshold
            )
        ) {
            events += AstroEvent.ClearSky(
                cloudPercent = conditions.cloudPercent,
                seeingScore = conditions.seeingScore,
                darkStart = conditions.darkStart,
                darkEnd = conditions.darkEnd
            )
        }

        // Only worth its own alert when the clear-sky one did not already fire —
        // two notifications about the same night is one too many.
        if (preferences.goodSeeingAlerts &&
            events.none { it is AstroEvent.ClearSky } &&
            AlertPolicy.shouldAlertGoodSeeing(conditions.seeingScore, conditions.cloudPercent)
        ) {
            events += AstroEvent.GoodSeeing(conditions.seeingScore)
        }

        val window = conditions.bestWindow
        if (preferences.clearSkyAlerts && window != null && window.isUsable &&
            AlertPolicy.shouldAlertWindowOpening(now, window.start, window.score)
        ) {
            events += AstroEvent.WindowOpening(
                start = window.start!!,
                end = window.end!!,
                minutesAway = ChronoUnit.MINUTES.between(now, window.start).toInt()
                    .coerceAtLeast(0)
            )
        }

        if (preferences.issPasses) {
            events += issPassEvent(latitude, longitude, conditions, zoneId)
        }

        if (preferences.eventsShowers) {
            events += meteorShowerEvents(now.toLocalDate(), conditions.moonPercent)
        }

        if (preferences.newMoonReminder) {
            newMoonEvent(now, zoneId)?.let { events += it }
        }

        return events
    }

    /**
     * The best ISS pass inside tonight's darkness, if there is one worth going
     * outside for. Short or low passes are skipped: they are easy to miss and not
     * worth an interruption.
     */
    private suspend fun issPassEvent(
        latitude: Double,
        longitude: Double,
        conditions: TonightConditions,
        zoneId: ZoneId
    ): List<AstroEvent> = try {
        issApi.getPasses(latitude, longitude).response
            .asSequence()
            .map { pass ->
                pass to LocalDateTime.ofInstant(
                    Instant.ofEpochSecond(pass.risetime), zoneId
                )
            }
            .filter { (pass, at) ->
                pass.duration >= 180 &&
                    !at.isBefore(conditions.darkStart) &&
                    at.isBefore(conditions.darkEnd)
            }
            .sortedByDescending { (pass, _) -> pass.duration }
            .take(1)
            .map { (pass, at) ->
                AstroEvent.IssPass(
                    at = at,
                    durationSeconds = pass.duration,
                    // The endpoint reports duration but no elevation; a long pass
                    // is a high pass, which is close enough to be useful and is
                    // never presented as a measurement.
                    maxElevationDegrees = (pass.duration / 10).coerceIn(10, 90)
                )
            }
            .toList()
    } catch (_: Exception) {
        // A missing ISS feed is not worth failing the whole nightly check over.
        emptyList()
    }

    private fun meteorShowerEvents(today: LocalDate, moonPercent: Int): List<AstroEvent> =
        METEOR_SHOWERS.mapNotNull { shower ->
            val peak = runCatching {
                LocalDate.of(today.year, shower.peakMonth, shower.peakDay)
            }.getOrNull() ?: return@mapNotNull null
            if (ChronoUnit.DAYS.between(today, peak) !in 0..1) return@mapNotNull null
            AstroEvent.MeteorShowerPeak(
                showerName = shower.name,
                zenithHourlyRate = shower.zhr,
                moonPercent = moonPercent
            )
        }

    /**
     * A heads-up in the few days before new moon, which is when people arrange to
     * be somewhere dark. Announcing it on the night itself would be too late to
     * act on.
     */
    private fun newMoonEvent(now: LocalDateTime, zoneId: ZoneId): AstroEvent? = try {
        val time = Time.fromMillisecondsSince1970(
            now.atZone(zoneId).toInstant().toEpochMilli()
        )
        val phaseAngle = moonPhase(time)
        // The angle runs 0–360 from new to new, so both ends are near new moon.
        val degreesToNew = if (phaseAngle > 180.0) 360.0 - phaseAngle else phaseAngle
        val daysAway = (degreesToNew / 360.0 * SYNODIC_MONTH_DAYS).toInt()
        if (phaseAngle <= 180.0 && phaseAngle > 30.0) {
            null // Waxing away from new: the news has passed.
        } else if (daysAway <= 3) {
            AstroEvent.NewMoonWeek(daysAway)
        } else {
            null
        }
    } catch (_: Exception) {
        null
    }

    private companion object {
        const val SYNODIC_MONTH_DAYS = 29.53
    }
}
