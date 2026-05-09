package com.astroweather.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.astroweather.data.model.TelescopeProfile
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.telescopeStore: DataStore<Preferences> by preferencesDataStore(name = "telescope_prefs")

class TelescopeStore(private val context: Context) {

    private val apertureKey = intPreferencesKey("aperture_mm")
    private val focalLengthKey = intPreferencesKey("focal_length_mm")
    private val eyepieceKey = intPreferencesKey("eyepiece_mm")

    val profile: Flow<TelescopeProfile?> = context.telescopeStore.data.map { prefs ->
        val aperture = prefs[apertureKey] ?: return@map null
        TelescopeProfile(
            apertureMm = aperture,
            focalLengthMm = prefs[focalLengthKey],
            eyepieceMm = prefs[eyepieceKey]
        )
    }

    suspend fun save(profile: TelescopeProfile) {
        context.telescopeStore.edit { prefs ->
            prefs[apertureKey] = profile.apertureMm
            if (profile.focalLengthMm != null) {
                prefs[focalLengthKey] = profile.focalLengthMm
            } else {
                prefs.remove(focalLengthKey)
            }
            if (profile.eyepieceMm != null) {
                prefs[eyepieceKey] = profile.eyepieceMm
            } else {
                prefs.remove(eyepieceKey)
            }
        }
    }
}
