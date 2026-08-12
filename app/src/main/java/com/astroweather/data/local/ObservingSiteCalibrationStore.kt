package com.astroweather.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.astroweather.data.model.SiteConditionReport
import com.astroweather.data.model.SiteForecastCorrection
import com.astroweather.domain.SiteCalibrationCalculator
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.siteConditionDataStore: DataStore<Preferences> by
    preferencesDataStore(name = "site_condition_calibration")

class ObservingSiteCalibrationStore(private val context: Context) {

    private val reportsKey = stringPreferencesKey("reports_json")

    val reports: Flow<List<SiteConditionReport>> = context.siteConditionDataStore.data.map { prefs ->
        decodeReports(prefs[reportsKey]).sortedByDescending { it.recordedAtEpochMillis }
    }

    suspend fun list(): List<SiteConditionReport> = reports.first()

    suspend fun append(report: SiteConditionReport) {
        context.siteConditionDataStore.edit { prefs ->
            val current = decodeReports(prefs[reportsKey])
            val updated = (listOf(report) + current.filterNot { it.id == report.id }).take(MAX_REPORTS)
            prefs[reportsKey] = encodeReports(updated)
        }
    }

    suspend fun delete(id: String) {
        context.siteConditionDataStore.edit { prefs ->
            prefs[reportsKey] = encodeReports(decodeReports(prefs[reportsKey]).filterNot { it.id == id })
        }
    }

    suspend fun clear() {
        context.siteConditionDataStore.edit { it.remove(reportsKey) }
    }

    suspend fun correctionFor(latitude: Double, longitude: Double): SiteForecastCorrection =
        SiteCalibrationCalculator.correctionFor(list(), latitude, longitude)

    private fun encodeReports(reports: List<SiteConditionReport>): String {
        val array = JSONArray()
        reports.forEach { report ->
            array.put(JSONObject().apply {
                put("id", report.id)
                put("recordedAt", report.recordedAtEpochMillis)
                put("locationName", report.locationName)
                put("latitude", report.latitude)
                put("longitude", report.longitude)
                put("forecastCloud", report.forecastCloudPercent)
                put("observedCloud", report.observedCloudPercent)
                put("forecastSeeing", report.forecastSeeingScore)
                put("observedSeeing", report.observedSeeingScore)
                put("notes", report.notes)
            })
        }
        return array.toString()
    }

    private fun decodeReports(raw: String?): List<SiteConditionReport> {
        if (raw.isNullOrBlank()) return emptyList()
        return try {
            val array = JSONArray(raw)
            buildList {
                for (index in 0 until array.length()) {
                    val item = array.optJSONObject(index) ?: continue
                    val id = item.optString("id")
                    if (id.isBlank()) continue
                    add(
                        SiteConditionReport(
                            id = id,
                            recordedAtEpochMillis = item.optLong("recordedAt", 0L),
                            locationName = item.optString("locationName", ""),
                            latitude = item.optDouble("latitude", 0.0),
                            longitude = item.optDouble("longitude", 0.0),
                            forecastCloudPercent = item.optInt("forecastCloud", 0).coerceIn(0, 100),
                            observedCloudPercent = item.optInt("observedCloud", 0).coerceIn(0, 100),
                            forecastSeeingScore = item.optInt("forecastSeeing", 3).coerceIn(1, 5),
                            observedSeeingScore = item.optInt("observedSeeing", 3).coerceIn(1, 5),
                            notes = item.optString("notes", "")
                        )
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private companion object {
        const val MAX_REPORTS = 200
    }
}
