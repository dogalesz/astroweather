package com.astroweather.data.local

import android.content.Context
import android.location.Location
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.astroweather.data.model.*
import kotlinx.coroutines.flow.first
import java.time.LocalDate
import java.time.ZonedDateTime

private val Context.planCacheStore: DataStore<Preferences> by preferencesDataStore(name = "plan_cache_prefs")

class SessionPlanCache(private val context: Context) {

    private val planJsonKey = stringPreferencesKey("plan_json")
    private val planDateKey = stringPreferencesKey("plan_date")
    private val planLatKey = doublePreferencesKey("plan_lat")
    private val planLonKey = doublePreferencesKey("plan_lon")

    suspend fun getCachedPlan(currentLat: Double, currentLon: Double): SessionPlan? {
        val prefs = context.planCacheStore.data.first()

        val dateStr = prefs[planDateKey] ?: return null
        val cachedDate = LocalDate.parse(dateStr)
        if (cachedDate != LocalDate.now()) return null

        val cachedLat = prefs[planLatKey] ?: return null
        val cachedLon = prefs[planLonKey] ?: return null
        val results = FloatArray(1)
        Location.distanceBetween(cachedLat, cachedLon, currentLat, currentLon, results)
        if (results[0] / 1000f > 10) return null

        val json = prefs[planJsonKey] ?: return null
        return try {
            deserializePlan(json)
        } catch (_: Exception) {
            null
        }
    }

    suspend fun cachePlan(plan: SessionPlan, lat: Double, lon: Double) {
        val json = serializePlan(plan)
        context.planCacheStore.edit { prefs ->
            prefs[planJsonKey] = json
            prefs[planDateKey] = LocalDate.now().toString()
            prefs[planLatKey] = lat
            prefs[planLonKey] = lon
        }
    }

    suspend fun invalidate() {
        context.planCacheStore.edit { it.clear() }
    }

    private fun serializePlan(plan: SessionPlan): String {
        val root = org.json.JSONObject()
        root.put("summary", plan.summary)
        root.put("specialEvents", org.json.JSONArray(plan.specialEvents))
        val objArr = org.json.JSONArray()
        plan.objects.forEach { obj ->
            val o = org.json.JSONObject()
            o.put("name", obj.name)
            o.put("type", obj.type)
            o.put("reason", obj.reason)
            o.put("bestTime", obj.bestTime)
            o.put("priority", obj.priority.name)
            o.put("peakAltitudeDeg", obj.peakAltitudeDeg)
            objArr.put(o)
        }
        root.put("objects", objArr)
        root.put("generatedAt", plan.generatedAt.toString())
        root.put("isAiFallback", plan.isAiFallback)
        val cond = org.json.JSONObject()
        cond.put("seeingIndex", plan.conditionsSnapshot.seeingIndex)
        cond.put("cloudPct", plan.conditionsSnapshot.cloudPct)
        cond.put("moonPct", plan.conditionsSnapshot.moonPct)
        cond.put("astroStart", plan.conditionsSnapshot.astroStart)
        cond.put("astroEnd", plan.conditionsSnapshot.astroEnd)
        root.put("conditions", cond)
        return root.toString()
    }

    private fun deserializePlan(json: String): SessionPlan {
        val root = org.json.JSONObject(json)

        val condObj = root.getJSONObject("conditions")
        val conditions = ConditionsSnapshot(
            seeingIndex = condObj.optInt("seeingIndex", 0),
            cloudPct = condObj.optInt("cloudPct", 0),
            moonPct = condObj.optInt("moonPct", 0),
            astroStart = condObj.optString("astroStart", ""),
            astroEnd = condObj.optString("astroEnd", "")
        )

        val objArr = root.optJSONArray("objects") ?: org.json.JSONArray()
        val objects = (0 until objArr.length()).mapNotNull { i ->
            val m = objArr.optJSONObject(i) ?: return@mapNotNull null
            PlannedObject(
                name = m.optString("name", "").ifEmpty { return@mapNotNull null },
                type = m.optString("type", ""),
                reason = m.optString("reason", ""),
                bestTime = m.optString("bestTime", ""),
                priority = try {
                    Priority.valueOf(m.optString("priority", "LOW"))
                } catch (_: Exception) {
                    Priority.LOW
                },
                peakAltitudeDeg = m.optDouble("peakAltitudeDeg", 0.0)
            )
        }

        val eventsArr = root.optJSONArray("specialEvents")
        val specialEvents = mutableListOf<String>()
        if (eventsArr != null) {
            for (i in 0 until eventsArr.length()) specialEvents.add(eventsArr.getString(i))
        }

        return SessionPlan(
            summary = root.optString("summary", ""),
            specialEvents = specialEvents,
            objects = objects,
            generatedAt = try {
                ZonedDateTime.parse(root.optString("generatedAt"))
            } catch (_: Exception) {
                ZonedDateTime.now()
            },
            conditionsSnapshot = conditions,
            isAiFallback = root.optBoolean("isAiFallback", false)
        )
    }
}
