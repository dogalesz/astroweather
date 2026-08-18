package com.astroweather.domain

import com.astroweather.data.model.SiteConditionReport
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import com.astroweather.data.model.SiteLearningLevel

class SiteCalibrationCalculatorTest {

    @Test
    fun `nearby reports create bounded local corrections`() {
        val now = 1_800_000_000_000L
        val reports = listOf(
            report(now, latitude = 47.50, longitude = 19.04, cloudDelta = 20, seeingDelta = -1),
            report(now - 86_400_000L, latitude = 47.49, longitude = 19.06, cloudDelta = 10, seeingDelta = -1)
        )

        val result = SiteCalibrationCalculator.correctionFor(
            reports = reports,
            latitude = 47.4979,
            longitude = 19.0402,
            nowEpochMillis = now
        )

        assertEquals(2, result.sampleCount)
        assertTrue(result.cloudOffsetPercent in 14.0..16.0)
        assertEquals(-1.0, result.seeingOffset, 0.01)
        assertEquals(65, result.correctedCloudPercent(50))
        assertEquals(2, result.correctedSeeingScore(3))
    }

    @Test
    fun `distant reports do not affect the current site`() {
        val result = SiteCalibrationCalculator.correctionFor(
            reports = listOf(
                report(
                    recordedAt = 1_800_000_000_000L,
                    latitude = 40.7128,
                    longitude = -74.006,
                    cloudDelta = 40,
                    seeingDelta = 2
                )
            ),
            latitude = 47.4979,
            longitude = 19.0402,
            nowEpochMillis = 1_800_000_000_000L
        )

        assertEquals(0, result.sampleCount)
        assertEquals(SiteLearningLevel.UNAVAILABLE, result.level)
    }

    private fun report(
        recordedAt: Long,
        latitude: Double,
        longitude: Double,
        cloudDelta: Int,
        seeingDelta: Int
    ) = SiteConditionReport(
        recordedAtEpochMillis = recordedAt,
        latitude = latitude,
        longitude = longitude,
        forecastCloudPercent = 50,
        observedCloudPercent = 50 + cloudDelta,
        forecastSeeingScore = 3,
        observedSeeingScore = 3 + seeingDelta
    )
}
