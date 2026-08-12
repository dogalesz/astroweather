package com.astroweather.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.notifSettingsStore: DataStore<Preferences> by preferencesDataStore(name = "notif_settings")

object NotificationSettingsKeys {
    val CLEAR_SKY_ALERTS = booleanPreferencesKey("clear_sky_alerts")
    val GOOD_SEEING_ALERTS = booleanPreferencesKey("good_seeing_alerts")
    val ISS_PASSES = booleanPreferencesKey("iss_passes")
    val EVENTS_SHOWERS = booleanPreferencesKey("events_showers")
    val NEW_MOON_REMINDER = booleanPreferencesKey("new_moon_reminder")
    val FIELD_MODE = booleanPreferencesKey("field_mode")
}

data class NotificationSettings(
    val clearSkyAlerts: Boolean = true,
    val goodSeeingAlerts: Boolean = true,
    val issPasses: Boolean = true,
    val eventsShowers: Boolean = true,
    val newMoonReminder: Boolean = true,
    val fieldModeEnabled: Boolean = false
)

class NotificationSettingsStore(private val context: Context) {

    val settings: Flow<NotificationSettings> = context.notifSettingsStore.data.map { prefs ->
        NotificationSettings(
            clearSkyAlerts = prefs[NotificationSettingsKeys.CLEAR_SKY_ALERTS] ?: true,
            goodSeeingAlerts = prefs[NotificationSettingsKeys.GOOD_SEEING_ALERTS] ?: true,
            issPasses = prefs[NotificationSettingsKeys.ISS_PASSES] ?: true,
            eventsShowers = prefs[NotificationSettingsKeys.EVENTS_SHOWERS] ?: true,
            newMoonReminder = prefs[NotificationSettingsKeys.NEW_MOON_REMINDER] ?: true,
            fieldModeEnabled = prefs[NotificationSettingsKeys.FIELD_MODE] ?: false
        )
    }

    suspend fun read(): NotificationSettings = settings.first()

    suspend fun update(key: Preferences.Key<Boolean>, value: Boolean) {
        context.notifSettingsStore.edit { prefs ->
            prefs[key] = value
        }
    }
}
