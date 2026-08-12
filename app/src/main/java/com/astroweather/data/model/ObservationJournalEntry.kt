package com.astroweather.data.model

import java.time.Instant
import java.time.ZoneId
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
    val bestWindowStart: String,
    val bestWindowEnd: String,
    val forecastConfidenceLabel: String,
    val plannedTargets: List<String> = emptyList(),
    val completedTargets: List<String> = emptyList(),
    val notes: String = ""
) {
    companion object {
        /** Builds an editable session record from the forecast currently on screen. */
        fun prefilled(
            forecast: AstroForecast,
            plannedTargets: List<String> = emptyList(),
            observedAtEpochMillis: Long = System.currentTimeMillis()
        ): ObservationJournalEntry {
            val date = Instant.ofEpochMilli(observedAtEpochMillis)
                .atZone(ZoneId.systemDefault())
                .format(DateTimeFormatter.ofPattern("MMM d"))
            return ObservationJournalEntry(
                observedAtEpochMillis = observedAtEpochMillis,
                title = "Observing session · $date",
                locationName = forecast.locationName,
                latitude = forecast.latitude,
                longitude = forecast.longitude,
                forecastCloudPercent = forecast.currentCloudPercent,
                forecastSeeingScore = forecast.seeingScore,
                forecastMoonPercent = forecast.moonPercent,
                bestWindowStart = forecast.bestObservingWindow?.displayStart
                    ?: forecast.astroDarkStart,
                bestWindowEnd = forecast.bestObservingWindow?.displayEnd
                    ?: forecast.astroDarkEnd,
                forecastConfidenceLabel = forecast.forecastConfidence.label,
                plannedTargets = plannedTargets.distinct()
            )
        }
    }
}
