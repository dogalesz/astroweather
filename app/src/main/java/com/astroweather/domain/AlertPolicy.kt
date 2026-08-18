package com.astroweather.domain

import com.astroweather.data.model.NightVerdict
import java.time.Duration
import java.time.LocalDateTime
import java.time.LocalTime

/**
 * When AstroWeather is allowed to speak, and when it is worth speaking.
 *
 * An observing-conditions app has exactly one way to lose a user's trust with
 * notifications: cry wolf. A "clear skies!" alert on a night that turns out
 * mediocre, or one that arrives at two in the morning, gets notifications turned
 * off permanently — and then the app is useless for the one thing it is best at.
 *
 * So the rules are deliberately conservative, and they live here, in plain
 * functions with no Android dependencies, because they are the part worth
 * testing.
 */
object AlertPolicy {

    /** What an alert is about, used to decide urgency and grouping. */
    enum class Kind {
        CLEAR_SKY,
        GOOD_SEEING,
        WINDOW_OPENING,
        ISS_PASS,
        METEOR_SHOWER,
        NEW_MOON
    }

    /**
     * Whether the clock allows a notification.
     *
     * Quiet hours normally wrap past midnight — which is precisely the stretch an
     * astronomy app is most tempted to interrupt — so the wrapping case is the
     * one that matters.
     *
     * @param at the time of day the notification would be shown.
     * @param start beginning of quiet hours.
     * @param end end of quiet hours.
     */
    fun isWithinQuietHours(at: LocalTime, start: LocalTime, end: LocalTime): Boolean {
        if (start == end) return false // A zero-length quiet period silences nothing.
        return if (start < end) {
            at >= start && at < end
        } else {
            at >= start || at < end
        }
    }

    /**
     * Whether tonight is clear enough to be worth an alert.
     *
     * Requires both a cloud figure under the user's threshold and a verdict that
     * is not merely "less bad than usual", so that a 34% night does not get
     * announced as clear just because the threshold happens to sit at 35%.
     */
    fun shouldAlertClearSky(
        cloudPercentDuringDarkness: Int,
        verdict: NightVerdict,
        thresholdPercent: Int
    ): Boolean {
        if (cloudPercentDuringDarkness > thresholdPercent) return false
        return verdict == NightVerdict.CLEAR || verdict == NightVerdict.FAIR
    }

    /**
     * Whether the air is steady enough to be worth an alert.
     *
     * Seeing alerts only make sense when there is a sky to look through, so a
     * steady but overcast night stays silent.
     */
    fun shouldAlertGoodSeeing(seeingScore: Int, cloudPercentDuringDarkness: Int): Boolean =
        seeingScore >= 4 && cloudPercentDuringDarkness <= 50

    /**
     * Whether to warn that a good window is about to open.
     *
     * Useful only with enough notice to get outside and set up, and pointless once
     * the window is nearly over.
     */
    fun shouldAlertWindowOpening(
        now: LocalDateTime,
        windowStart: LocalDateTime?,
        windowScore: Int,
        leadTimeMinutes: Int = 60
    ): Boolean {
        if (windowStart == null) return false
        if (windowScore < 65) return false
        val minutesAway = Duration.between(now, windowStart).toMinutes()
        return minutesAway in 0..leadTimeMinutes.toLong()
    }

    /**
     * The moment an evening check should run: shortly before darkness, but not so
     * late that there is no time to act on it.
     *
     * Returns null when darkness has already begun — a "get ready" alert after the
     * fact is worse than none.
     */
    fun eveningCheckTime(
        darkStart: LocalDateTime?,
        now: LocalDateTime,
        leadTimeMinutes: Long = 90L
    ): LocalDateTime? {
        if (darkStart == null) return null
        val target = darkStart.minusMinutes(leadTimeMinutes)
        return if (target.isAfter(now)) target else null
    }

    /**
     * A stable notification id per kind, so a new alert of the same kind replaces
     * the previous one instead of stacking up night after night.
     */
    fun notificationId(kind: Kind): Int = 4200 + kind.ordinal
}
