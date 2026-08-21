package com.astroweather.data.model

import java.time.ZonedDateTime

data class SessionPlan(
    /**
     * One-line overview from the online planner. Blank for an on-device plan,
     * which the UI describes in the user's language instead.
     */
    val summary: String,
    val specialEvents: List<String>,
    val objects: List<PlannedObject>,
    val generatedAt: ZonedDateTime,
    val conditionsSnapshot: ConditionsSnapshot,
    val isAiFallback: Boolean = false
)

data class PlannedObject(
    val name: String,
    val type: String,
    /**
     * Why this target, in words.
     *
     * Only the online planner fills this in; it comes back as prose in the
     * language the request asked for. The on-device planner leaves it blank and
     * fills [scorePercent] and [moonSeparationDeg] instead, so the UI can word
     * the reason in whatever language the app is running in.
     */
    val reason: String = "",
    val bestTime: String,
    val priority: Priority,
    val peakAltitudeDeg: Double,
    val scorePercent: Int = 0,
    val moonSeparationDeg: Int = 0
) {
    /** True when the reason has to be composed from the numbers instead. */
    val needsLocalisedReason: Boolean get() = reason.isBlank()
}

enum class Priority { HIGH, MEDIUM, LOW }

data class ConditionsSnapshot(
    val seeingIndex: Int,
    val cloudPct: Int,
    val moonPct: Int,
    val astroStart: String,
    val astroEnd: String
)
