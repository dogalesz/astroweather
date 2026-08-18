package com.astroweather.data.model

/**
 * Qualitative results the app computes and the UI renders.
 *
 * These are enums rather than the English strings the app used to pass around so
 * that a translated build says the right thing, and so a stored value (widget
 * state, cached plan) keeps its meaning when the display language changes.
 */

/** The one-word answer to "is tonight worth going out for?". */
enum class NightVerdict {
    CLEAR,
    FAIR,
    CLOUDY,
    SOCKED_IN;

    companion object {
        /** Verdict from mean cloud cover across the observing hours, in percent. */
        fun fromCloudPercent(cloudPercent: Double): NightVerdict = when {
            cloudPercent <= 15 -> CLEAR
            cloudPercent <= 40 -> FAIR
            cloudPercent <= 70 -> CLOUDY
            else -> SOCKED_IN
        }
    }
}

/** How steady the atmosphere is — the limit on planetary and double-star detail. */
enum class SeeingQuality {
    POOR,
    MEDIOCRE,
    MODERATE,
    GOOD,
    EXCELLENT;

    companion object {
        /** Maps the app's 1–5 seeing score onto a quality band. */
        fun fromScore(score: Int): SeeingQuality = when (score.coerceIn(1, 5)) {
            1 -> POOR
            2 -> MEDIOCRE
            3 -> MODERATE
            4 -> GOOD
            else -> EXCELLENT
        }
    }
}

/**
 * How much starlight the atmosphere lets through — the limit on faint deep-sky
 * objects. Distinct from seeing: a crisp night after a cold front can have superb
 * transparency and terrible seeing, and a hazy night the reverse.
 */
enum class TransparencyQuality {
    POOR,
    BELOW_AVERAGE,
    AVERAGE,
    GOOD,
    EXCELLENT;

    companion object {
        fun fromScore(score: Int): TransparencyQuality = when (score.coerceIn(1, 5)) {
            1 -> POOR
            2 -> BELOW_AVERAGE
            3 -> AVERAGE
            4 -> GOOD
            else -> EXCELLENT
        }
    }
}

/** Whether the night will put dew on a corrector plate, eyepiece or finder. */
enum class DewRisk {
    NONE,
    LOW,
    MODERATE,
    HIGH
}

/** How much the Moon will wash out the sky during astronomical darkness. */
enum class MoonImpact {
    NONE,
    MINOR,
    MODERATE,
    SEVERE
}

/** The eight named lunar phases. */
enum class MoonPhase {
    NEW,
    WAXING_CRESCENT,
    FIRST_QUARTER,
    WAXING_GIBBOUS,
    FULL,
    WANING_GIBBOUS,
    LAST_QUARTER,
    WANING_CRESCENT;

    companion object {
        /**
         * Phase from the Sun–Moon elongation in degrees (0 = new, 180 = full),
         * using the conventional ±22.5° band around each quarter point.
         */
        fun fromPhaseAngle(degrees: Double): MoonPhase {
            val angle = ((degrees % 360) + 360) % 360
            return when {
                angle < 22.5 -> NEW
                angle < 67.5 -> WAXING_CRESCENT
                angle < 112.5 -> FIRST_QUARTER
                angle < 157.5 -> WAXING_GIBBOUS
                angle < 202.5 -> FULL
                angle < 247.5 -> WANING_GIBBOUS
                angle < 292.5 -> LAST_QUARTER
                angle < 337.5 -> WANING_CRESCENT
                else -> NEW
            }
        }
    }
}

/** Quality band for the best observing window of the night. */
enum class WindowQuality {
    UNAVAILABLE,
    POOR,
    MIXED,
    GOOD,
    EXCELLENT;

    companion object {
        fun fromScore(score: Int): WindowQuality = when {
            score >= 80 -> EXCELLENT
            score >= 65 -> GOOD
            score >= 55 -> MIXED
            else -> POOR
        }
    }
}

/** How much the forecast itself can be trusted. */
enum class ConfidenceLevel {
    UNAVAILABLE,
    LOW,
    MODERATE,
    HIGH
}
