package com.astroweather.data.local

import android.content.Context
import android.location.Location
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.calibrationStore: DataStore<Preferences> by preferencesDataStore(name = "calibration_prefs")

class CalibrationStore(private val context: Context) {

    private val azOffsetKey = doublePreferencesKey("az_offset")
    private val altOffsetKey = doublePreferencesKey("alt_offset")
    private val calLatKey = doublePreferencesKey("cal_lat")
    private val calLonKey = doublePreferencesKey("cal_lon")

    val azOffset: Flow<Double> = context.calibrationStore.data.map { prefs ->
        prefs[azOffsetKey] ?: 0.0
    }

    val altOffset: Flow<Double> = context.calibrationStore.data.map { prefs ->
        prefs[altOffsetKey] ?: 0.0
    }

    suspend fun saveCalibration(azOffset: Double, altOffset: Double, lat: Double, lon: Double) {
        context.calibrationStore.edit { prefs ->
            prefs[azOffsetKey] = azOffset
            prefs[altOffsetKey] = altOffset
            prefs[calLatKey] = lat
            prefs[calLonKey] = lon
        }
    }

    suspend fun checkAndResetIfMoved(currentLat: Double, currentLon: Double) {
        context.calibrationStore.edit { prefs ->
            val calLat = prefs[calLatKey] ?: return@edit
            val calLon = prefs[calLonKey] ?: return@edit

            val results = FloatArray(1)
            Location.distanceBetween(calLat, calLon, currentLat, currentLon, results)
            val distanceKm = results[0] / 1000f

            if (distanceKm > 50) {
                prefs.remove(azOffsetKey)
                prefs.remove(altOffsetKey)
                prefs.remove(calLatKey)
                prefs.remove(calLonKey)
            }
        }
    }

    suspend fun clear() {
        context.calibrationStore.edit { it.clear() }
    }
}
