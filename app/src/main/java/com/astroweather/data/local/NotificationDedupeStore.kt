package com.astroweather.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.first
import java.time.LocalDate

private val Context.notifDedupeStore: DataStore<Preferences> by preferencesDataStore(name = "notif_dedupe")

class NotificationDedupeStore(private val context: Context) {

    private val dateKey = stringPreferencesKey("dedupe_date")

    suspend fun wasNotifiedToday(title: String): Boolean {
        val prefs = context.notifDedupeStore.data.first()
        val storedDate = prefs[dateKey] ?: ""
        val today = LocalDate.now().toString()
        if (storedDate != today) return false
        val key = stringPreferencesKey("notif_${title.hashCode()}")
        return prefs[key] == "1"
    }

    suspend fun markNotified(title: String) {
        val today = LocalDate.now().toString()
        context.notifDedupeStore.edit { prefs ->
            val storedDate = prefs[dateKey] ?: ""
            if (storedDate != today) {
                prefs.clear()
                prefs[dateKey] = today
            }
            val key = stringPreferencesKey("notif_${title.hashCode()}")
            prefs[key] = "1"
        }
    }
}
