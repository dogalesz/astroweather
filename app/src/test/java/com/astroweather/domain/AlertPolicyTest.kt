package com.astroweather.domain

import com.astroweather.data.model.NightVerdict
import java.time.LocalDateTime
import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AlertPolicyTest {

    // ------------------------------------------------------------ quiet hours --

    @Test
    fun `quiet hours that wrap past midnight silence the small hours`() {
        val start = LocalTime.of(23, 0)
        val end = LocalTime.of(8, 0)

        assertTrue(AlertPolicy.isWithinQuietHours(LocalTime.of(23, 30), start, end))
        assertTrue(AlertPolicy.isWithinQuietHours(LocalTime.of(2, 0), start, end))
        assertTrue(AlertPolicy.isWithinQuietHours(LocalTime.of(7, 59), start, end))
        assertFalse(AlertPolicy.isWithinQuietHours(LocalTime.of(8, 0), start, end))
        assertFalse(AlertPolicy.isWithinQuietHours(LocalTime.of(20, 0), start, end))
        assertFalse(AlertPolicy.isWithinQuietHours(LocalTime.of(22, 59), start, end))
    }

    @Test
    fun `quiet hours inside one day silence only that stretch`() {
        val start = LocalTime.of(1, 0)
        val end = LocalTime.of(5, 0)

        assertTrue(AlertPolicy.isWithinQuietHours(LocalTime.of(3, 0), start, end))
        assertTrue(AlertPolicy.isWithinQuietHours(LocalTime.of(1, 0), start, end))
        assertFalse(AlertPolicy.isWithinQuietHours(LocalTime.of(5, 0), start, end))
        assertFalse(AlertPolicy.isWithinQuietHours(LocalTime.of(0, 30), start, end))
        assertFalse(AlertPolicy.isWithinQuietHours(LocalTime.of(23, 0), start, end))
    }

    @Test
    fun `a zero length quiet period silences nothing`() {
        val at = LocalTime.of(3, 0)
        assertFalse(AlertPolicy.isWithinQuietHours(at, LocalTime.of(3, 0), LocalTime.of(3, 0)))
    }

    // ------------------------------------------------------------- clear skies --

    @Test
    fun `a clear night under the threshold is worth an alert`() {
        assertTrue(
            AlertPolicy.shouldAlertClearSky(
                cloudPercentDuringDarkness = 10,
                verdict = NightVerdict.CLEAR,
                thresholdPercent = 35
            )
        )
    }

    @Test
    fun `cloud above the threshold is never announced as clear`() {
        assertFalse(
            AlertPolicy.shouldAlertClearSky(
                cloudPercentDuringDarkness = 40,
                verdict = NightVerdict.FAIR,
                thresholdPercent = 35
            )
        )
    }

    @Test
    fun `a poor verdict is not rescued by a generous threshold`() {
        // Someone who sets the bar at 90% still should not be told a socked-in
        // night is clear.
        assertFalse(
            AlertPolicy.shouldAlertClearSky(
                cloudPercentDuringDarkness = 85,
                verdict = NightVerdict.SOCKED_IN,
                thresholdPercent = 90
            )
        )
        assertFalse(
            AlertPolicy.shouldAlertClearSky(
                cloudPercentDuringDarkness = 60,
                verdict = NightVerdict.CLOUDY,
                thresholdPercent = 90
            )
        )
    }

    // -------------------------------------------------------------- good seeing --

    @Test
    fun `steady air under a clear sky is worth an alert`() {
        assertTrue(AlertPolicy.shouldAlertGoodSeeing(seeingScore = 4, cloudPercentDuringDarkness = 20))
        assertTrue(AlertPolicy.shouldAlertGoodSeeing(seeingScore = 5, cloudPercentDuringDarkness = 50))
    }

    @Test
    fun `steady air behind cloud is not worth waking anyone for`() {
        assertFalse(AlertPolicy.shouldAlertGoodSeeing(seeingScore = 5, cloudPercentDuringDarkness = 80))
    }

    @Test
    fun `average seeing is not announced`() {
        assertFalse(AlertPolicy.shouldAlertGoodSeeing(seeingScore = 3, cloudPercentDuringDarkness = 10))
    }

    // ------------------------------------------------------------ window timing --

    @Test
    fun `a good window an hour away is announced`() {
        val now = LocalDateTime.of(2026, 8, 18, 20, 0)
        assertTrue(
            AlertPolicy.shouldAlertWindowOpening(
                now = now,
                windowStart = now.plusMinutes(45),
                windowScore = 78
            )
        )
    }

    @Test
    fun `a window too far off is not announced yet`() {
        val now = LocalDateTime.of(2026, 8, 18, 14, 0)
        assertFalse(
            AlertPolicy.shouldAlertWindowOpening(
                now = now,
                windowStart = now.plusHours(6),
                windowScore = 90
            )
        )
    }

    @Test
    fun `a window already past is not announced`() {
        val now = LocalDateTime.of(2026, 8, 18, 23, 0)
        assertFalse(
            AlertPolicy.shouldAlertWindowOpening(
                now = now,
                windowStart = now.minusMinutes(30),
                windowScore = 90
            )
        )
    }

    @Test
    fun `a mediocre window is not announced at all`() {
        val now = LocalDateTime.of(2026, 8, 18, 20, 0)
        assertFalse(
            AlertPolicy.shouldAlertWindowOpening(
                now = now,
                windowStart = now.plusMinutes(30),
                windowScore = 50
            )
        )
    }

    @Test
    fun `no window means no alert`() {
        assertFalse(
            AlertPolicy.shouldAlertWindowOpening(
                now = LocalDateTime.of(2026, 8, 18, 20, 0),
                windowStart = null,
                windowScore = 90
            )
        )
    }

    // ------------------------------------------------------------ evening check --

    @Test
    fun `the evening check lands before darkness`() {
        val darkStart = LocalDateTime.of(2026, 8, 18, 22, 30)
        val now = LocalDateTime.of(2026, 8, 18, 17, 0)
        assertEquals(
            LocalDateTime.of(2026, 8, 18, 21, 0),
            AlertPolicy.eveningCheckTime(darkStart, now)
        )
    }

    @Test
    fun `no evening check once darkness has begun`() {
        val darkStart = LocalDateTime.of(2026, 8, 18, 22, 30)
        val now = LocalDateTime.of(2026, 8, 18, 22, 45)
        assertNull(AlertPolicy.eveningCheckTime(darkStart, now))
    }

    @Test
    fun `no darkness means no evening check`() {
        assertNull(
            AlertPolicy.eveningCheckTime(null, LocalDateTime.of(2026, 8, 18, 17, 0))
        )
    }

    // ---------------------------------------------------------- notification ids --

    @Test
    fun `each alert kind keeps a stable distinct id`() {
        val ids = AlertPolicy.Kind.entries.map { AlertPolicy.notificationId(it) }
        assertEquals(
            "ids must be unique so one kind never replaces another",
            ids.size,
            ids.toSet().size
        )
        // Stable across runs: a repeat of the same kind replaces the old alert
        // rather than stacking a new one every night.
        assertEquals(
            AlertPolicy.notificationId(AlertPolicy.Kind.CLEAR_SKY),
            AlertPolicy.notificationId(AlertPolicy.Kind.CLEAR_SKY)
        )
    }
}
