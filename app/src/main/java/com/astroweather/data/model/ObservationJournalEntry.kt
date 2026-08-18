package com.astroweather.data.model

import java.time.format.DateTimeFormatter
import java.util.UUID

data class ObservationJournalEntry(
    val id: String = UUID.randomUUID().toString(),
    val observedAtEpochMillis: Long = System.currentTimeMillis(),
    val title: String,
    val locationName: String,
    val latitude: Double,
    val longitude: Double,
    val forecastCloudPercent: Int,
    val forecastSeeingScore: Int,
    val forecastMoonPercent: Int,
    /** Wall-clock times as they were forecast, kept as HH:mm for the record. */
    val bestWindowStart: String,
    val bestWindowEnd: String,
    val forecastConfidenceLevel: ConfidenceLevel = ConfidenceLevel.UNAVAILABLE,
    val plannedTargets: List<String> = emptyList(),
    val completedTargets: List<String> = emptyList(),
    val notes: String = ""
) {
    companion object {
        /**
         * Builds an editable session record from the forecast currently on screen.
         *
         * [title] is supplied by the caller because only the UI layer can produce
         * one in the user's language.
         */
        fun prefilled(
            forecast: AstroForecast,
            title: String,
            plannedTargets: List<String> = emptyList(),
            observedAtEpochMillis: Long = System.currentTimeMillis()
        ): ObservationJournalEntry {
            val window = forecast.bestObservingWindow
            return ObservationJournalEntry(
                observedAtEpochMillis = observedAtEpochMillis,
                title = title,
                locationName = forecast.locationName,
                latitude = forecast.latitude,
                longitude = forecast.longitude,
                forecastCloudPercent = forecast.darkCloudPercent,
                forecastSeeingScore = forecast.seeingScore,
                forecastMoonPercent = forecast.moonPercent,
                bestWindowStart = formatClock(window?.start ?: forecast.darkStart),
                bestWindowEnd = formatClock(window?.end ?: forecast.darkEnd),
                forecastConfidenceLevel = forecast.forecastConfidence.level,
                plannedTargets = plannedTargets.distinct()
            )
        }

        private fun formatClock(at: java.time.LocalDateTime?): String =
            at?.format(DateTimeFormatter.ofPattern("HH:mm")) ?: "--:--"
    }
}
