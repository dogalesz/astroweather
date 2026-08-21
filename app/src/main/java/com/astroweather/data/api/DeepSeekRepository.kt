package com.astroweather.data.api

import com.astroweather.BuildConfig
import com.astroweather.data.model.*
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import java.time.ZonedDateTime
import java.util.Locale

class DeepSeekRepository(private val api: DeepSeekApi) {

    private val moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()

    /**
     * @param languageName the language to answer in, written in English
     *   ("Hungarian"). The prompt itself stays in English because the model
     *   follows English instructions more reliably, but the prose it returns is
     *   shown to the user and so has to be in their language.
     */
    suspend fun getPlan(
        candidates: List<CandidateObject>,
        conditions: ConditionsSnapshot,
        profile: TelescopeProfile,
        latitude: Double,
        longitude: Double,
        moonSetTime: String?,
        languageName: String = "English"
    ): SessionPlan {
        val candidatesJson = buildCandidatesJson(candidates)

        val systemMessage = DeepSeekMessage(
            role = "system",
            content = "You are an expert observational astronomer helping plan a night session.\n" +
                    "You have deep knowledge of celestial objects, telescope capabilities, seasonal highlights, and what makes a night of observing memorable.\n" +
                    "Respond only with valid JSON — no markdown, no preamble."
        )

        val userMessage = DeepSeekMessage(
            role = "user",
            content = buildUserPrompt(
                candidates, candidatesJson, conditions, profile,
                latitude, longitude, moonSetTime, languageName
            )
        )

        val request = DeepSeekRequest(
            messages = listOf(systemMessage, userMessage)
        )

        val key = BuildConfig.DEEPSEEK_API_KEY
        val response = api.complete("Bearer $key", request)
        val content = response.choices.firstOrNull()?.message?.content
            ?: throw Exception("empty response from deepseek")

        return parseResponse(content, conditions)
    }

    private fun buildCandidatesJson(candidates: List<CandidateObject>): String {
        val sb = StringBuilder("[\n")
        candidates.forEachIndexed { i, c ->
            sb.append("  {")
            sb.append("\"name\":\"${c.name}\",")
            if (c.commonName != null) sb.append("\"common_name\":\"${c.commonName}\",")
            sb.append("\"type\":\"${c.type}\",")
            if (c.magnitude != null) sb.append("\"magnitude\":${String.format(Locale.ROOT, "%.1f", c.magnitude)},")
            sb.append("\"peak_altitude_deg\":${c.peakAltitudeDeg.toInt()},")
            sb.append("\"peak_time\":\"${c.peakTimeTonightUtc}\",")
            sb.append("\"moon_separation_deg\":${c.moonSeparationDeg.toInt()},")
            sb.append("\"darkness_overlap_minutes\":${c.darknessOverlapMinutes},")
            sb.append("\"score\":${String.format(Locale.ROOT, "%.1f", c.score)}")
            sb.append("}")
            if (i < candidates.lastIndex) sb.append(",")
            sb.append("\n")
        }
        sb.append("]")
        return sb.toString()
    }

    private fun buildUserPrompt(
        candidates: List<CandidateObject>,
        candidatesJson: String,
        conditions: ConditionsSnapshot,
        profile: TelescopeProfile,
        latitude: Double,
        longitude: Double,
        moonSetTime: String?,
        languageName: String
    ): String {
        val latDir = if (latitude >= 0) "N" else "S"
        val lonDir = if (longitude >= 0) "E" else "W"
        val date = java.time.LocalDate.now().toString()
        val moonSet = moonSetTime ?: "N/A"

        return """Tonight's conditions at ${String.format(Locale.ROOT, "%.1f", kotlin.math.abs(latitude))}°$latDir, ${String.format(Locale.ROOT, "%.1f", kotlin.math.abs(longitude))}°$lonDir:
- Date: $date
- Astronomical darkness: ${conditions.astroStart} – ${conditions.astroEnd} local time
- Seeing index: ${conditions.seeingIndex}/5
- Cloud cover at midnight: ${conditions.cloudPct}%
- Moon: ${conditions.moonPct}% illuminated, sets at $moonSet
- Telescope: ${profile.apertureMm}mm aperture

Candidate objects pre-filtered for tonight (above 20° altitude, within telescope limits):
$candidatesJson

Instructions:
1. Select the 10 best objects to observe tonight from the candidates.
2. Rank them by overall merit — balance visual impressiveness, current conditions, rarity of opportunity, and variety of object types.
3. For each object write a reason of maximum 12 words explaining why it is recommended tonight.
4. Flag any special events (oppositions, conjunctions, favorable elongations, seasonal peaks).
5. Add a one-sentence overall session summary at the top.
6. Write every reason and the summary in $languageName. Keep object names,
   catalogue designations and numbers exactly as given.

Return this exact JSON structure:
{
  "summary": "string",
  "special_events": ["string"],
  "objects": [
    {
      "name": "string",
      "type": "string",
      "reason": "string (max 12 words)",
      "best_time": "HH:MM",
      "priority": "high | medium | low",
      "peak_altitude": number
    }
  ]
}"""
    }

    private fun parseResponse(json: String, conditions: ConditionsSnapshot): SessionPlan {
        val root = org.json.JSONObject(json)

        val summary = root.optString("summary", "")
        val eventsArr = root.optJSONArray("special_events")
        val specialEvents = mutableListOf<String>()
        if (eventsArr != null) {
            for (i in 0 until eventsArr.length()) specialEvents.add(eventsArr.getString(i))
        }

        val objArr = root.optJSONArray("objects") ?: org.json.JSONArray()
        val objects = (0 until objArr.length()).mapNotNull { i ->
            val m = objArr.optJSONObject(i) ?: return@mapNotNull null
            PlannedObject(
                name = m.optString("name", "") .ifEmpty { return@mapNotNull null },
                type = m.optString("type", ""),
                reason = m.optString("reason", ""),
                bestTime = m.optString("best_time", ""),
                priority = when (m.optString("priority", "").lowercase()) {
                    "high" -> Priority.HIGH
                    "medium" -> Priority.MEDIUM
                    else -> Priority.LOW
                },
                peakAltitudeDeg = m.optDouble("peak_altitude", 0.0)
            )
        }

        return SessionPlan(
            summary = summary,
            specialEvents = specialEvents,
            objects = objects,
            generatedAt = ZonedDateTime.now(),
            conditionsSnapshot = conditions
        )
    }

    fun buildFallbackPlan(candidates: List<CandidateObject>, conditions: ConditionsSnapshot): SessionPlan {
        val top10 = candidates.take(10)
        val objects = top10.map { c ->
            PlannedObject(
                name = c.commonName ?: c.name,
                type = c.type,
                // Left blank on purpose: the UI words this from the numbers
                // below, so an on-device plan is not English in a Hungarian app.
                reason = "",
                bestTime = c.peakTimeTonightUtc,
                priority = when {
                    c.score >= 70 -> Priority.HIGH
                    c.score >= 50 -> Priority.MEDIUM
                    else -> Priority.LOW
                },
                peakAltitudeDeg = c.peakAltitudeDeg,
                scorePercent = c.score.toInt().coerceIn(0, 100),
                moonSeparationDeg = c.moonSeparationDeg.toInt().coerceIn(0, 180)
            )
        }

        return SessionPlan(
            summary = "",
            specialEvents = emptyList(),
            objects = objects,
            generatedAt = ZonedDateTime.now(),
            conditionsSnapshot = conditions,
            isAiFallback = true
        )
    }
}
