package com.astroweather.ui.format

import android.content.Context
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.astroweather.R
import com.astroweather.data.model.ConfidenceLevel
import com.astroweather.data.model.DewRisk
import com.astroweather.data.model.MoonImpact
import com.astroweather.data.model.MoonPhase
import com.astroweather.data.model.NightQuality
import com.astroweather.data.model.NightVerdict
import com.astroweather.data.model.SeeingQuality
import com.astroweather.data.model.TransparencyQuality
import com.astroweather.data.model.WindowQuality
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

/**
 * The single place where a value becomes words.
 *
 * Two rules hold here. Every qualitative value maps to a string resource, so a
 * translated build never leaks English. And every time is formatted from a
 * `LocalDateTime` against the device's clock preference, so an observer who reads
 * 24-hour time sees 24-hour time everywhere — screen, widget and notification
 * alike — instead of each surface inventing its own format.
 */

// ------------------------------------------------------------------ qualities --

@get:StringRes
val NightVerdict.labelRes: Int
    get() = when (this) {
        NightVerdict.CLEAR -> R.string.verdict_clear
        NightVerdict.FAIR -> R.string.verdict_fair
        NightVerdict.CLOUDY -> R.string.verdict_cloudy
        NightVerdict.SOCKED_IN -> R.string.verdict_socked_in
    }

@get:StringRes
val SeeingQuality.labelRes: Int
    get() = when (this) {
        SeeingQuality.POOR -> R.string.seeing_poor
        SeeingQuality.MEDIOCRE -> R.string.seeing_mediocre
        SeeingQuality.MODERATE -> R.string.seeing_moderate
        SeeingQuality.GOOD -> R.string.seeing_good
        SeeingQuality.EXCELLENT -> R.string.seeing_excellent
    }

@get:StringRes
val TransparencyQuality.labelRes: Int
    get() = when (this) {
        TransparencyQuality.POOR -> R.string.transparency_poor
        TransparencyQuality.BELOW_AVERAGE -> R.string.transparency_below_average
        TransparencyQuality.AVERAGE -> R.string.transparency_average
        TransparencyQuality.GOOD -> R.string.transparency_good
        TransparencyQuality.EXCELLENT -> R.string.transparency_excellent
    }

@get:StringRes
val DewRisk.labelRes: Int
    get() = when (this) {
        DewRisk.NONE -> R.string.dew_none
        DewRisk.LOW -> R.string.dew_low
        DewRisk.MODERATE -> R.string.dew_moderate
        DewRisk.HIGH -> R.string.dew_high
    }

@get:StringRes
val MoonImpact.labelRes: Int
    get() = when (this) {
        MoonImpact.NONE -> R.string.moon_impact_none
        MoonImpact.MINOR -> R.string.moon_impact_minor
        MoonImpact.MODERATE -> R.string.moon_impact_moderate
        MoonImpact.SEVERE -> R.string.moon_impact_severe
    }

@get:StringRes
val MoonPhase.labelRes: Int
    get() = when (this) {
        MoonPhase.NEW -> R.string.phase_new
        MoonPhase.WAXING_CRESCENT -> R.string.phase_waxing_crescent
        MoonPhase.FIRST_QUARTER -> R.string.phase_first_quarter
        MoonPhase.WAXING_GIBBOUS -> R.string.phase_waxing_gibbous
        MoonPhase.FULL -> R.string.phase_full
        MoonPhase.WANING_GIBBOUS -> R.string.phase_waning_gibbous
        MoonPhase.LAST_QUARTER -> R.string.phase_last_quarter
        MoonPhase.WANING_CRESCENT -> R.string.phase_waning_crescent
    }

@get:StringRes
val WindowQuality.labelRes: Int
    get() = when (this) {
        WindowQuality.EXCELLENT -> R.string.window_quality_excellent
        WindowQuality.GOOD -> R.string.window_quality_good
        WindowQuality.MIXED -> R.string.window_quality_mixed
        WindowQuality.POOR -> R.string.window_quality_poor
        WindowQuality.UNAVAILABLE -> R.string.window_quality_unavailable
    }

@get:StringRes
val ConfidenceLevel.labelRes: Int
    get() = when (this) {
        ConfidenceLevel.HIGH -> R.string.confidence_high
        ConfidenceLevel.MODERATE -> R.string.confidence_moderate
        ConfidenceLevel.LOW -> R.string.confidence_low
        ConfidenceLevel.UNAVAILABLE -> R.string.confidence_unavailable
    }

@get:StringRes
val NightQuality.labelRes: Int
    get() = when (this) {
        NightQuality.GOOD -> R.string.outlook_quality_good
        NightQuality.MIXED -> R.string.outlook_quality_mixed
        NightQuality.POOR -> R.string.outlook_quality_poor
    }

/** Band name for a cloud percentage, for the detail line under a number. */
@StringRes
fun cloudLabelRes(percent: Int): Int = when {
    percent < 20 -> R.string.cloud_clear
    percent <= 50 -> R.string.cloud_partly_cloudy
    else -> R.string.cloud_cloudy
}

// ---------------------------------------------------------------------- time --

/**
 * Wall-clock time in the device's preferred 12- or 24-hour format.
 *
 * Composable so it can read the clock preference and the active locale; call
 * [formatClock] from non-composable code such as the widget and notifications.
 */
@Composable
fun rememberClockFormatter(): (LocalDateTime?) -> String {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    return remember(configuration) {
        { at -> formatClock(context, at) }
    }
}

/** Wall-clock time for a given context. Returns an em dash when there is no time. */
fun formatClock(context: Context, at: LocalDateTime?): String {
    if (at == null) return "—"
    val pattern = if (android.text.format.DateFormat.is24HourFormat(context)) {
        "HH:mm"
    } else {
        "h:mm a"
    }
    return at.format(DateTimeFormatter.ofPattern(pattern, currentLocale(context)))
}

/** Short weekday name — "Mon", "Hét" — in the app's language. */
fun formatWeekday(context: Context, date: LocalDate): String =
    date.dayOfWeek.getDisplayName(TextStyle.SHORT, currentLocale(context))

/** Day and month without a year, for headers: "18 Aug". */
fun formatDayMonth(context: Context, date: LocalDate): String =
    date.format(DateTimeFormatter.ofPattern("d MMM", currentLocale(context)))

/** Full date for a screen header: "Tue, 18 Aug 2026". */
fun formatFullDate(context: Context, date: LocalDate): String =
    date.format(DateTimeFormatter.ofPattern("EEE, d MMM yyyy", currentLocale(context)))

/**
 * A duration as "2h 15m" or "45m".
 *
 * Used for countdowns and window lengths, where a leading "0h" reads badly.
 */
@Composable
fun formatDuration(minutes: Int): String {
    val safe = minutes.coerceAtLeast(0)
    return if (safe >= 60) {
        stringResource(R.string.value_hours_minutes, safe / 60, safe % 60)
    } else {
        stringResource(R.string.value_minutes, safe)
    }
}

/** Non-composable duration formatting, for the widget and notifications. */
fun formatDuration(context: Context, minutes: Int): String {
    val safe = minutes.coerceAtLeast(0)
    return if (safe >= 60) {
        context.getString(R.string.value_hours_minutes, safe / 60, safe % 60)
    } else {
        context.getString(R.string.value_minutes, safe)
    }
}

/** Minutes from now until [target], or null when it has already passed. */
fun minutesUntil(target: LocalDateTime?, now: LocalDateTime = LocalDateTime.now()): Int? {
    if (target == null) return null
    val minutes = Duration.between(now, target).toMinutes()
    return if (minutes <= 0) null else minutes.toInt()
}

/** Coordinates as a fixed-precision pair, always with a dot for the decimal. */
fun formatCoordinates(latitude: Double, longitude: Double): String =
    String.format(Locale.US, "%.4f, %.4f", latitude, longitude)

@Suppress("DEPRECATION")
private fun currentLocale(context: Context): Locale =
    context.resources.configuration.locales.takeIf { !it.isEmpty }?.get(0)
        ?: Locale.getDefault()
