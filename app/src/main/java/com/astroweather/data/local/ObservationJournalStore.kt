package com.astroweather.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.astroweather.data.model.ObservationJournalEntry
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject
import com.astroweather.data.model.ConfidenceLevel

private val Context.observationJournalDataStore: DataStore<Preferences> by
    preferencesDataStore(name = "observation_journal")

class ObservationJournalStore(private val context: Context) {

    private val entriesKey = stringPreferencesKey("entries_json")

    val entries: Flow<List<ObservationJournalEntry>> = context.observationJournalDataStore.data
        .map { prefs ->
            decodeEntries(prefs[entriesKey]).sortedByDescending { it.observedAtEpochMillis }
        }

    suspend fun list(): List<ObservationJournalEntry> = entries.first()

    suspend fun append(entry: ObservationJournalEntry) {
        context.observationJournalDataStore.edit { prefs ->
            val current = decodeEntries(prefs[entriesKey])
            val updated = (listOf(entry) + current.filterNot { it.id == entry.id }).take(MAX_ENTRIES)
            prefs[entriesKey] = encodeEntries(updated)
        }
    }

    suspend fun update(entry: ObservationJournalEntry) = append(entry)

    suspend fun delete(id: String) {
        context.observationJournalDataStore.edit { prefs ->
            prefs[entriesKey] = encodeEntries(decodeEntries(prefs[entriesKey]).filterNot { it.id == id })
        }
    }

    suspend fun clear() {
        context.observationJournalDataStore.edit { it.remove(entriesKey) }
    }

    private fun encodeEntries(entries: List<ObservationJournalEntry>): String {
        val array = JSONArray()
        entries.forEach { entry ->
            array.put(JSONObject().apply {
                put("id", entry.id)
                put("observedAt", entry.observedAtEpochMillis)
                put("title", entry.title)
                put("locationName", entry.locationName)
                put("latitude", entry.latitude)
                put("longitude", entry.longitude)
                put("forecastCloud", entry.forecastCloudPercent)
                put("forecastSeeing", entry.forecastSeeingScore)
                put("forecastMoon", entry.forecastMoonPercent)
                put("bestWindowStart", entry.bestWindowStart)
                put("bestWindowEnd", entry.bestWindowEnd)
                put("confidence", entry.forecastConfidenceLevel.name)
                put("plannedTargets", JSONArray(entry.plannedTargets))
                put("completedTargets", JSONArray(entry.completedTargets))
                put("notes", entry.notes)
            })
        }
        return array.toString()
    }

    private fun decodeEntries(raw: String?): List<ObservationJournalEntry> {
        if (raw.isNullOrBlank()) return emptyList()
        return try {
            val array = JSONArray(raw)
            buildList {
                for (index in 0 until array.length()) {
                    val item = array.optJSONObject(index) ?: continue
                    val id = item.optString("id")
                    if (id.isBlank()) continue
                    add(
                        ObservationJournalEntry(
                            id = id,
                            observedAtEpochMillis = item.optLong("observedAt", 0L),
                            title = item.optString("title", "Observing session"),
                            locationName = item.optString("locationName", ""),
                            latitude = item.optDouble("latitude", 0.0),
                            longitude = item.optDouble("longitude", 0.0),
                            forecastCloudPercent = item.optInt("forecastCloud", 0).coerceIn(0, 100),
                            forecastSeeingScore = item.optInt("forecastSeeing", 0).coerceIn(0, 5),
                            forecastMoonPercent = item.optInt("forecastMoon", 0).coerceIn(0, 100),
                            bestWindowStart = item.optString("bestWindowStart", "--:--"),
                            bestWindowEnd = item.optString("bestWindowEnd", "--:--"),
                            forecastConfidenceLevel = runCatching {
                                ConfidenceLevel.valueOf(item.optString("confidence", ""))
                            }.getOrDefault(ConfidenceLevel.UNAVAILABLE),
                            plannedTargets = item.optJSONArray("plannedTargets").toStringList(),
                            completedTargets = item.optJSONArray("completedTargets").toStringList(),
                            notes = item.optString("notes", "")
                        )
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun JSONArray?.toStringList(): List<String> {
        if (this == null) return emptyList()
        return buildList {
            for (index in 0 until length()) {
                optString(index).takeIf { it.isNotBlank() }?.let(::add)
            }
        }
    }

    private companion object {
        const val MAX_ENTRIES = 500
    }
}
