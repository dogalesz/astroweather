package com.astroweather.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import com.astroweather.widget.AstroWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.widgetDataStore: DataStore<Preferences> by preferencesDataStore(name = "widget_data")

object WidgetDataKeys {
    val CLOUD_PCT = intPreferencesKey("widget_cloud_pct")
    val SEEING_INDEX = intPreferencesKey("widget_seeing_index")
    val ASTRO_START = stringPreferencesKey("widget_astro_start")
    val ASTRO_END = stringPreferencesKey("widget_astro_end")
    val VERDICT = stringPreferencesKey("widget_verdict")
    val LAST_UPDATE = stringPreferencesKey("widget_last_update")
    val BEST_WINDOW_START = stringPreferencesKey("widget_best_window_start")
    val BEST_WINDOW_END = stringPreferencesKey("widget_best_window_end")
    val BEST_WINDOW_SCORE = intPreferencesKey("widget_best_window_score")
    val CONFIDENCE_SCORE = intPreferencesKey("widget_confidence_score")
    val CONFIDENCE_LABEL = stringPreferencesKey("widget_confidence_label")
}

data class WidgetData(
    val cloudPct: Int = 0,
    val seeingIndex: Int = 0,
    val astroStart: String = "--:--",
    val astroEnd: String = "--:--",
    val verdict: String = "–",
    val lastUpdate: String = "--:--",
    val bestWindowStart: String = "--:--",
    val bestWindowEnd: String = "--:--",
    val bestWindowScore: Int = 0,
    val confidenceScore: Int = 0,
    val confidenceLabel: String = "unavailable"
)

class WidgetDataStore(private val context: Context) {

    val data: Flow<WidgetData> = context.widgetDataStore.data.map { prefs ->
        WidgetData(
            cloudPct = prefs[WidgetDataKeys.CLOUD_PCT] ?: 0,
            seeingIndex = prefs[WidgetDataKeys.SEEING_INDEX] ?: 0,
            astroStart = prefs[WidgetDataKeys.ASTRO_START] ?: "--:--",
            astroEnd = prefs[WidgetDataKeys.ASTRO_END] ?: "--:--",
            verdict = prefs[WidgetDataKeys.VERDICT] ?: "–",
            lastUpdate = prefs[WidgetDataKeys.LAST_UPDATE] ?: "--:--",
            bestWindowStart = prefs[WidgetDataKeys.BEST_WINDOW_START] ?: "--:--",
            bestWindowEnd = prefs[WidgetDataKeys.BEST_WINDOW_END] ?: "--:--",
            bestWindowScore = prefs[WidgetDataKeys.BEST_WINDOW_SCORE] ?: 0,
            confidenceScore = prefs[WidgetDataKeys.CONFIDENCE_SCORE] ?: 0,
            confidenceLabel = prefs[WidgetDataKeys.CONFIDENCE_LABEL] ?: "unavailable"
        )
    }

    suspend fun read(): WidgetData = data.first()

    suspend fun write(
        cloudPct: Int,
        seeingIndex: Int,
        astroStart: String,
        astroEnd: String,
        verdict: String,
        lastUpdate: String,
        bestWindowStart: String = "--:--",
        bestWindowEnd: String = "--:--",
        bestWindowScore: Int = 0,
        confidenceScore: Int = 0,
        confidenceLabel: String = "unavailable"
    ) {
        context.widgetDataStore.edit { prefs ->
            prefs[WidgetDataKeys.CLOUD_PCT] = cloudPct
            prefs[WidgetDataKeys.SEEING_INDEX] = seeingIndex
            prefs[WidgetDataKeys.ASTRO_START] = astroStart
            prefs[WidgetDataKeys.ASTRO_END] = astroEnd
            prefs[WidgetDataKeys.VERDICT] = verdict
            prefs[WidgetDataKeys.LAST_UPDATE] = lastUpdate
            prefs[WidgetDataKeys.BEST_WINDOW_START] = bestWindowStart
            prefs[WidgetDataKeys.BEST_WINDOW_END] = bestWindowEnd
            prefs[WidgetDataKeys.BEST_WINDOW_SCORE] = bestWindowScore.coerceIn(0, 100)
            prefs[WidgetDataKeys.CONFIDENCE_SCORE] = confidenceScore.coerceIn(0, 100)
            prefs[WidgetDataKeys.CONFIDENCE_LABEL] = confidenceLabel
        }
        // Trigger widget refresh
        try {
            val manager = GlanceAppWidgetManager(context)
            val ids = manager.getGlanceIds(AstroWidget::class.java)
            ids.forEach { id -> AstroWidget().update(context, id) }
        } catch (_: Exception) {
            // No widgets placed — ignore
        }
    }
}
