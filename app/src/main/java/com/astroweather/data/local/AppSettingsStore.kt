package com.astroweather.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.astroweather.domain.AlertPolicy
import java.time.LocalTime
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

/**
 * Every user preference in one place.
 *
 * This replaces a store that only held notification switches. Keeping units,
 * language, appearance and alerting together means a screen that shows them
 * together reads one flow, and a default only has to be written once.
 *
 * The defaults are chosen so that a user who never opens this screen still gets a
 * working app: alerts on for the two things worth waking up for, quiet hours set
 * to sensible sleeping times, and everything else following the device.
 */
private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "notif_settings"
)

/** Which unit an observer reads temperature in. */
enum class TemperatureUnit { CELSIUS, FAHRENHEIT }

/** Which unit an observer reads wind speed in. */
enum class WindUnit { KMH, MPH, MS }

data class AppSettings(
    // ---- alerts ----
    val clearSkyAlerts: Boolean = true,
    val goodSeeingAlerts: Boolean = true,
    val issPasses: Boolean = false,
    val eventsShowers: Boolean = true,
    val newMoonReminder: Boolean = true,
    /** Alert only when cloud during darkness is below this percentage. */
    val clearSkyCloudThreshold: Int = 35,
    val quietHoursEnabled: Boolean = true,
    val quietHoursStartMinute: Int = 23 * 60,
    val quietHoursEndMinute: Int = 8 * 60,

    // ---- appearance ----
    val fieldModeEnabled: Boolean = false,
    val keepScreenOn: Boolean = false,

    // ---- units ----
    val temperatureUnit: TemperatureUnit = TemperatureUnit.CELSIUS,
    val windUnit: WindUnit = WindUnit.KMH,

    // ---- language ----
    /** BCP-47 tag, or empty to follow the device. */
    val languageTag: String = "",

    // ---- state ----
    val onboardingCompleted: Boolean = false,
    val supportCount: Int = 0
) {
    val quietHoursStart: LocalTime get() = LocalTime.ofSecondOfDay(quietHoursStartMinute * 60L)
    val quietHoursEnd: LocalTime get() = LocalTime.ofSecondOfDay(quietHoursEndMinute * 60L)

    /** Whether a notification may be shown at [at]. */
    fun allowsNotificationAt(at: LocalTime): Boolean =
        !quietHoursEnabled || !AlertPolicy.isWithinQuietHours(at, quietHoursStart, quietHoursEnd)
}

object SettingsKeys {
    val CLEAR_SKY_ALERTS = booleanPreferencesKey("clear_sky_alerts")
    val GOOD_SEEING_ALERTS = booleanPreferencesKey("good_seeing_alerts")
    val ISS_PASSES = booleanPreferencesKey("iss_passes")
    val EVENTS_SHOWERS = booleanPreferencesKey("events_showers")
    val NEW_MOON_REMINDER = booleanPreferencesKey("new_moon_reminder")
    val CLEAR_SKY_THRESHOLD = intPreferencesKey("clear_sky_threshold")
    val QUIET_HOURS_ENABLED = booleanPreferencesKey("quiet_hours_enabled")
    val QUIET_HOURS_START = intPreferencesKey("quiet_hours_start")
    val QUIET_HOURS_END = intPreferencesKey("quiet_hours_end")
    val FIELD_MODE = booleanPreferencesKey("field_mode")
    val KEEP_SCREEN_ON = booleanPreferencesKey("keep_screen_on")
    val TEMPERATURE_UNIT = stringPreferencesKey("temperature_unit")
    val WIND_UNIT = stringPreferencesKey("wind_unit")
    val LANGUAGE_TAG = stringPreferencesKey("language_tag")
    val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
    val SUPPORT_COUNT = intPreferencesKey("support_count")
}

class AppSettingsStore(private val context: Context) {

    val settings: Flow<AppSettings> = context.settingsDataStore.data.map { prefs ->
        val defaults = AppSettings()
        AppSettings(
            clearSkyAlerts = prefs[SettingsKeys.CLEAR_SKY_ALERTS] ?: defaults.clearSkyAlerts,
            goodSeeingAlerts = prefs[SettingsKeys.GOOD_SEEING_ALERTS] ?: defaults.goodSeeingAlerts,
            issPasses = prefs[SettingsKeys.ISS_PASSES] ?: defaults.issPasses,
            eventsShowers = prefs[SettingsKeys.EVENTS_SHOWERS] ?: defaults.eventsShowers,
            newMoonReminder = prefs[SettingsKeys.NEW_MOON_REMINDER] ?: defaults.newMoonReminder,
            clearSkyCloudThreshold = (prefs[SettingsKeys.CLEAR_SKY_THRESHOLD]
                ?: defaults.clearSkyCloudThreshold).coerceIn(5, 90),
            quietHoursEnabled = prefs[SettingsKeys.QUIET_HOURS_ENABLED]
                ?: defaults.quietHoursEnabled,
            quietHoursStartMinute = (prefs[SettingsKeys.QUIET_HOURS_START]
                ?: defaults.quietHoursStartMinute).coerceIn(0, 24 * 60 - 1),
            quietHoursEndMinute = (prefs[SettingsKeys.QUIET_HOURS_END]
                ?: defaults.quietHoursEndMinute).coerceIn(0, 24 * 60 - 1),
            fieldModeEnabled = prefs[SettingsKeys.FIELD_MODE] ?: defaults.fieldModeEnabled,
            keepScreenOn = prefs[SettingsKeys.KEEP_SCREEN_ON] ?: defaults.keepScreenOn,
            temperatureUnit = prefs[SettingsKeys.TEMPERATURE_UNIT]
                ?.let { runCatching { TemperatureUnit.valueOf(it) }.getOrNull() }
                ?: defaults.temperatureUnit,
            windUnit = prefs[SettingsKeys.WIND_UNIT]
                ?.let { runCatching { WindUnit.valueOf(it) }.getOrNull() }
                ?: defaults.windUnit,
            languageTag = prefs[SettingsKeys.LANGUAGE_TAG] ?: defaults.languageTag,
            onboardingCompleted = prefs[SettingsKeys.ONBOARDING_COMPLETED]
                ?: defaults.onboardingCompleted,
            supportCount = prefs[SettingsKeys.SUPPORT_COUNT] ?: defaults.supportCount
        )
    }

    suspend fun read(): AppSettings = settings.first()

    suspend fun setBoolean(key: Preferences.Key<Boolean>, value: Boolean) {
        context.settingsDataStore.edit { it[key] = value }
    }

    suspend fun setInt(key: Preferences.Key<Int>, value: Int) {
        context.settingsDataStore.edit { it[key] = value }
    }

    suspend fun setString(key: Preferences.Key<String>, value: String) {
        context.settingsDataStore.edit { it[key] = value }
    }

    suspend fun setTemperatureUnit(unit: TemperatureUnit) =
        setString(SettingsKeys.TEMPERATURE_UNIT, unit.name)

    suspend fun setWindUnit(unit: WindUnit) = setString(SettingsKeys.WIND_UNIT, unit.name)

    suspend fun setLanguageTag(tag: String) = setString(SettingsKeys.LANGUAGE_TAG, tag)

    suspend fun setOnboardingCompleted(completed: Boolean) =
        setBoolean(SettingsKeys.ONBOARDING_COMPLETED, completed)

    /** Records one supported view. Returns the new total. */
    suspend fun recordSupport(): Int {
        var total = 0
        context.settingsDataStore.edit { prefs ->
            total = (prefs[SettingsKeys.SUPPORT_COUNT] ?: 0) + 1
            prefs[SettingsKeys.SUPPORT_COUNT] = total
        }
        return total
    }
}
