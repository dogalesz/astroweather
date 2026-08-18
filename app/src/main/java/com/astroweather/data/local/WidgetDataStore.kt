package com.astroweather.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.glance.appwidget.GlanceAppWidgetManager
import com.astroweather.data.model.AstroForecast
import com.astroweather.data.model.DewRisk
import com.astroweather.data.model.MoonImpact
import com.astroweather.data.model.NightVerdict
import com.astroweather.widget.AstroWidget
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.widgetDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "widget_data"
)

/**
 * The snapshot the home-screen widget draws from.
 *
 * Everything here is stored as a value rather than as rendered text — enums by
 * name, times as ISO strings — so that the widget renders in the user's current
 * language and clock format even though it was written by a background worker
 * hours earlier, possibly before the language was changed.
 */
data class WidgetData(
    val verdict: NightVerdict? = null,
    val cloudPercent: Int = 0,
    val seeingScore: Int = 0,
    val transparencyScore: Int = 0,
    val moonPercent: Int = 0,
    val moonImpact: MoonImpact = MoonImpact.NONE,
    val dewRisk: DewRisk = DewRisk.NONE,
    val darkStart: LocalDateTime? = null,
    val darkEnd: LocalDateTime? = null,
    val windowStart: LocalDateTime? = null,
    val windowEnd: LocalDateTime? = null,
    val windowScore: Int = 0,
    val confidenceScore: Int = 0,
    val updatedAt: LocalDateTime? = null,
    val locationName: String = ""
) {
    /** False before the app has ever produced a forecast. */
    val hasData: Boolean get() = verdict != null
}

object WidgetDataKeys {
    val VERDICT = stringPreferencesKey("widget_verdict")
    val CLOUD_PERCENT = intPreferencesKey("widget_cloud_pct")
    val SEEING_SCORE = intPreferencesKey("widget_seeing_index")
    val TRANSPARENCY_SCORE = intPreferencesKey("widget_transparency")
    val MOON_PERCENT = intPreferencesKey("widget_moon_pct")
    val MOON_IMPACT = stringPreferencesKey("widget_moon_impact")
    val DEW_RISK = stringPreferencesKey("widget_dew_risk")
    val DARK_START = stringPreferencesKey("widget_dark_start")
    val DARK_END = stringPreferencesKey("widget_dark_end")
    val WINDOW_START = stringPreferencesKey("widget_window_start")
    val WINDOW_END = stringPreferencesKey("widget_window_end")
    val WINDOW_SCORE = intPreferencesKey("widget_window_score")
    val CONFIDENCE_SCORE = intPreferencesKey("widget_confidence_score")
    val UPDATED_AT = stringPreferencesKey("widget_updated_at")
    val LOCATION_NAME = stringPreferencesKey("widget_location")
}

class WidgetDataStore(private val context: Context) {

    val data: Flow<WidgetData> = context.widgetDataStore.data.map { prefs ->
        WidgetData(
            verdict = prefs[WidgetDataKeys.VERDICT]?.let(::enumOrNull),
            cloudPercent = prefs[WidgetDataKeys.CLOUD_PERCENT] ?: 0,
            seeingScore = prefs[WidgetDataKeys.SEEING_SCORE] ?: 0,
            transparencyScore = prefs[WidgetDataKeys.TRANSPARENCY_SCORE] ?: 0,
            moonPercent = prefs[WidgetDataKeys.MOON_PERCENT] ?: 0,
            moonImpact = prefs[WidgetDataKeys.MOON_IMPACT]
                ?.let { enumOrNull<MoonImpact>(it) } ?: MoonImpact.NONE,
            dewRisk = prefs[WidgetDataKeys.DEW_RISK]
                ?.let { enumOrNull<DewRisk>(it) } ?: DewRisk.NONE,
            darkStart = prefs[WidgetDataKeys.DARK_START]?.let(::parseOrNull),
            darkEnd = prefs[WidgetDataKeys.DARK_END]?.let(::parseOrNull),
            windowStart = prefs[WidgetDataKeys.WINDOW_START]?.let(::parseOrNull),
            windowEnd = prefs[WidgetDataKeys.WINDOW_END]?.let(::parseOrNull),
            windowScore = prefs[WidgetDataKeys.WINDOW_SCORE] ?: 0,
            confidenceScore = prefs[WidgetDataKeys.CONFIDENCE_SCORE] ?: 0,
            updatedAt = prefs[WidgetDataKeys.UPDATED_AT]?.let(::parseOrNull),
            locationName = prefs[WidgetDataKeys.LOCATION_NAME].orEmpty()
        )
    }

    suspend fun read(): WidgetData = data.first()

    /** Stores [forecast] and asks every placed widget to redraw. */
    suspend fun writeFrom(forecast: AstroForecast) {
        context.widgetDataStore.edit { prefs ->
            prefs[WidgetDataKeys.VERDICT] = forecast.verdict.name
            prefs[WidgetDataKeys.CLOUD_PERCENT] = forecast.darkCloudPercent.coerceIn(0, 100)
            prefs[WidgetDataKeys.SEEING_SCORE] = forecast.seeingScore.coerceIn(0, 5)
            prefs[WidgetDataKeys.TRANSPARENCY_SCORE] =
                (forecast.transparency?.score ?: 0).coerceIn(0, 5)
            prefs[WidgetDataKeys.MOON_PERCENT] = forecast.moonPercent.coerceIn(0, 100)
            prefs[WidgetDataKeys.MOON_IMPACT] =
                (forecast.moon?.impact ?: MoonImpact.NONE).name
            prefs[WidgetDataKeys.DEW_RISK] = (forecast.dew?.risk ?: DewRisk.NONE).name
            putOrRemove(prefs, WidgetDataKeys.DARK_START, forecast.darkStart)
            putOrRemove(prefs, WidgetDataKeys.DARK_END, forecast.darkEnd)
            putOrRemove(prefs, WidgetDataKeys.WINDOW_START, forecast.bestObservingWindow?.start)
            putOrRemove(prefs, WidgetDataKeys.WINDOW_END, forecast.bestObservingWindow?.end)
            prefs[WidgetDataKeys.WINDOW_SCORE] =
                (forecast.bestObservingWindow?.score ?: 0).coerceIn(0, 100)
            prefs[WidgetDataKeys.CONFIDENCE_SCORE] =
                forecast.forecastConfidence.score.coerceIn(0, 100)
            putOrRemove(prefs, WidgetDataKeys.UPDATED_AT, forecast.updatedAt)
            prefs[WidgetDataKeys.LOCATION_NAME] = forecast.locationName
        }
        refreshWidgets()
    }

    /** Redraws placed widgets. Silent when there are none, which is the normal case. */
    suspend fun refreshWidgets() {
        try {
            val manager = GlanceAppWidgetManager(context)
            manager.getGlanceIds(AstroWidget::class.java).forEach { id ->
                AstroWidget().update(context, id)
            }
        } catch (_: Exception) {
            // No widgets placed, or the host is unavailable. Neither is an error.
        }
    }

    private fun putOrRemove(
        prefs: androidx.datastore.preferences.core.MutablePreferences,
        key: Preferences.Key<String>,
        value: LocalDateTime?
    ) {
        if (value == null) {
            prefs.remove(key)
        } else {
            prefs[key] = value.format(DateTimeFormatter.ISO_LOCAL_DATE_TIME)
        }
    }

    private fun parseOrNull(value: String): LocalDateTime? =
        runCatching { LocalDateTime.parse(value, DateTimeFormatter.ISO_LOCAL_DATE_TIME) }
            .getOrNull()

    private inline fun <reified T : Enum<T>> enumOrNull(value: String): T? =
        runCatching { enumValueOf<T>(value) }.getOrNull()
}
