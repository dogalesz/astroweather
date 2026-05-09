package com.astroweather.data.model

import java.time.ZonedDateTime

data class SessionPlan(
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
    val reason: String,
    val bestTime: String,
    val priority: Priority,
    val peakAltitudeDeg: Double
)

enum class Priority { HIGH, MEDIUM, LOW }

data class ConditionsSnapshot(
    val seeingIndex: Int,
    val cloudPct: Int,
    val moonPct: Int,
    val astroStart: String,
    val astroEnd: String
)
