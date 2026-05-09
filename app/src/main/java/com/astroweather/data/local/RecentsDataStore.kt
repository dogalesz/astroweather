package com.astroweather.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "astroweather_prefs")

class RecentsDataStore(private val context: Context) {

    private val recentSearchesKey = stringSetPreferencesKey("recent_searches")

    val recentSearches: Flow<List<String>> = context.dataStore.data.map { prefs ->
        val set = prefs[recentSearchesKey] ?: emptySet()
        set.toList().takeLast(5)
    }

    suspend fun addRecent(query: String) {
        context.dataStore.edit { prefs ->
            val current = (prefs[recentSearchesKey] ?: emptySet()).toMutableList()
            current.remove(query)
            current.add(query)
            if (current.size > 5) {
                current.removeAt(0)
            }
            prefs[recentSearchesKey] = current.toSet()
        }
    }
}
