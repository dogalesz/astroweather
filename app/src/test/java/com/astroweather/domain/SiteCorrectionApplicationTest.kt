package com.astroweather.domain

import com.astroweather.data.model.AstroForecast
import com.astroweather.data.model.BestObservingWindow
import com.astroweather.data.model.HourlyDataPoint
import com.astroweather.data.model.NightVerdict
import com.astroweather.data.model.SiteForecastCorrection
import com.astroweather.data.model.SiteLearningLevel
import com.astroweather.data.model.WindowQuality
import java.time.LocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Applying a learned site correction has to move every dependent figure at once.
 *
 * The failure this guards against is subtle and very visible to a user: the
 * headline says one thing, the hourly strip another, and the best-window score a
 * third, because a correction was applied to some of them and not the rest.
 */
class SiteCorrectionApplicationTest {

    private val base = LocalDateTime.of(2026, 3, 15, 20, 0)

    private fun forecast(): AstroForecast {
        val hours = (0..7).map { index ->
            HourlyDataPoint(
                time = base.plusHours(index.toLong()),
                cloudPercent = 30,
                seeingScore = 3,
                transparencyScore = 3,
                isInDarkWindow = index in 2..6
            )
        }
        return AstroForecast(
            darkStart = base.plusHours(2),
            darkEnd = base.plusHours(7),
            verdict = NightVerdict.FAIR,
            seeingScore = 3,
            darkCloudPercent = 30,
            currentCloudPercent = 30,
            tonightHours = hours,
            bestObservingWindow = BestObservingWindow(
                start = base.plusHours(2),
                end = base.plusHours(5),
                durationMinutes = 180,
                score = 70,
                quality = WindowQuality.GOOD,
                averageCloudPercent = 30,
                seeingScore = 3
            )
        )
    }

    @Test
    fun `a forecast is untouched when nothing has been learned yet`() {
        val original = forecast()
        val result = SiteCalibrationCalculator.applyTo(original, SiteForecastCorrection())
        assertSame("no samples must mean no copy and no change", original, result)
    }

    @Test
    fun `a site that is cloudier than forecast moves every figure together`() {
        // This site reliably comes out 25 points cloudier than the forecast says.
        val correction = SiteForecastCorrection(
            sampleCount = 8,
            cloudOffsetPercent = 25.0,
            seeingOffset = 0.0,
            level = SiteLearningLevel.MODERATE
        )
        val result = SiteCalibrationCalculator.applyTo(forecast(), correction)

        assertEquals(55, result.darkCloudPercent)
        assertEquals(55, result.currentCloudPercent)
        result.tonightHours.forEach {
            assertEquals("every hour must carry the correction", 55, it.cloudPercent)
        }
        assertEquals(
            "the window's own cloud figure must move too",
            55,
            result.bestObservingWindow?.averageCloudPercent
        )
        assertEquals(
            "a 55 percent night is no longer Fair",
            NightVerdict.CLOUDY,
            result.verdict
        )
        assertTrue(
            "a cloudier site must not keep the same window score",
            (result.bestObservingWindow?.score ?: 0) < 70
        )
    }

    @Test
    fun `a site that is clearer than forecast improves the verdict`() {
        val correction = SiteForecastCorrection(
            sampleCount = 12,
            cloudOffsetPercent = -20.0,
            seeingOffset = 0.5,
            level = SiteLearningLevel.HIGH
        )
        val result = SiteCalibrationCalculator.applyTo(forecast(), correction)

        assertEquals(10, result.darkCloudPercent)
        assertEquals(NightVerdict.CLEAR, result.verdict)
        assertEquals(4, result.seeingScore)
        assertTrue((result.bestObservingWindow?.score ?: 0) > 70)
    }

    @Test
    fun `the window quality band follows its corrected score`() {
        val correction = SiteForecastCorrection(
            sampleCount = 10,
            cloudOffsetPercent = 40.0,
            seeingOffset = -2.0,
            level = SiteLearningLevel.HIGH
        )
        val window = SiteCalibrationCalculator.applyTo(forecast(), correction).bestObservingWindow
        assertEquals(
            "quality must be derived from the corrected score, not carried over",
            WindowQuality.fromScore(window!!.score),
            window.quality
        )
    }

    @Test
    fun `corrected values stay inside their valid ranges`() {
        // A wildly biased site must not push cloud past 100 or seeing outside 1-5.
        val correction = SiteForecastCorrection(
            sampleCount = 30,
            cloudOffsetPercent = 40.0,
            seeingOffset = 2.0,
            level = SiteLearningLevel.HIGH
        )
        val result = SiteCalibrationCalculator.applyTo(forecast(), correction)

        assertTrue(result.darkCloudPercent in 0..100)
        assertTrue(result.seeingScore in 1..5)
        result.tonightHours.forEach { assertTrue(it.cloudPercent in 0..100) }
        val window = result.bestObservingWindow!!
        assertTrue(window.score in 0..100)
        assertTrue(window.averageCloudPercent in 0..100)
        assertTrue(window.seeingScore in 1..5)
    }

    @Test
    fun `the correction itself is recorded on the forecast`() {
        val correction = SiteForecastCorrection(
            sampleCount = 5,
            cloudOffsetPercent = 12.0,
            seeingOffset = -0.5,
            level = SiteLearningLevel.MODERATE
        )
        val result = SiteCalibrationCalculator.applyTo(forecast(), correction)

        // The report builder subtracts these back out so repeated accurate
        // reports converge instead of compounding; they have to be present.
        assertEquals(5, result.siteCalibrationSamples)
        assertEquals(12.0, result.siteCloudCorrectionPercent, 0.001)
        assertEquals(-0.5, result.siteSeeingCorrection, 0.001)
    }

    @Test
    fun `a forecast with no hourly data still corrects its headline`() {
        val empty = forecast().copy(tonightHours = emptyList(), bestObservingWindow = null)
        val result = SiteCalibrationCalculator.applyTo(
            empty,
            SiteForecastCorrection(
                sampleCount = 4,
                cloudOffsetPercent = 20.0,
                level = SiteLearningLevel.MODERATE
            )
        )
        assertEquals(50, result.darkCloudPercent)
    }
}
