package com.astroweather.data.catalogue

import android.content.Context
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory

class CatalogueRepository(context: Context) {

    val stars: List<StarEntry>
    val dsos: List<DsoEntry>

    init {
        val moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()

        val starType = Types.newParameterizedType(List::class.java, StarEntry::class.java)
        val starAdapter = moshi.adapter<List<StarEntry>>(starType)
        val starsJson = context.assets.open("stars.json").bufferedReader().use { it.readText() }
        stars = starAdapter.fromJson(starsJson) ?: emptyList()

        val dsoType = Types.newParameterizedType(List::class.java, DsoEntry::class.java)
        val dsoAdapter = moshi.adapter<List<DsoEntry>>(dsoType)
        val dsoJson = context.assets.open("dso.json").bufferedReader().use { it.readText() }
        dsos = dsoAdapter.fromJson(dsoJson) ?: emptyList()
    }

    fun searchStars(query: String): StarEntry? {
        val q = query.trim().lowercase()
        return stars.firstOrNull { it.proper?.lowercase()?.contains(q) == true }
    }

    fun searchDso(query: String): DsoEntry? {
        val q = query.trim().lowercase()
        // Match common name first
        val byCommon = dsos.firstOrNull { it.commonName?.lowercase()?.contains(q) == true }
        if (byCommon != null) return byCommon
        // Match catalogue name (M42, NGC 224, etc.)
        return dsos.firstOrNull { it.name.lowercase() == q || it.name.lowercase().replace(" ", "") == q.replace(" ", "") }
    }
}
