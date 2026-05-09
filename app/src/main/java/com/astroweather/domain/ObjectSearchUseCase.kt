package com.astroweather.domain

import com.astroweather.data.api.SimbadApi
import com.astroweather.data.catalogue.CatalogueRepository
import com.astroweather.data.model.SearchResult
import com.astroweather.data.model.SimbadResult
import com.astroweather.data.model.SolarBody
import io.github.cosinekitty.astronomy.Body

class ObjectSearchUseCase(
    private val catalogueRepository: CatalogueRepository,
    private val simbadApi: SimbadApi,
    private val latitude: Double,
    private val longitude: Double
) {

    suspend fun search(query: String): SearchResult {
        val q = query.trim().lowercase()
        if (q.length < 2) return SearchResult.NotFound

        // 1. Check solar system bodies
        val solarBody = matchSolarBody(q)
        if (solarBody != null) {
            val body = solarBodyToAstronomy(solarBody)
            val info = AstronomyCalculator.getSolarBodyInfo(body, latitude, longitude)
            return SearchResult.SolarSystemObject(solarBody, info)
        }

        // 2. Search stars
        val star = catalogueRepository.searchStars(q)
        if (star != null) {
            val info = AstronomyCalculator.getStarInfo(star.ra, star.dec, latitude, longitude)
            return SearchResult.StarObject(star, info)
        }

        // 3. Search DSOs
        val dso = catalogueRepository.searchDso(q)
        if (dso != null) {
            val info = AstronomyCalculator.getStarInfoFromDegrees(dso.ra, dso.dec, latitude, longitude)
            return SearchResult.DsoObject(dso, info)
        }

        // 4. Simbad fallback
        return try {
            val simbadResult = querySimbad(query.trim())
            if (simbadResult != null) {
                val info = AstronomyCalculator.getStarInfoFromDegrees(simbadResult.ra, simbadResult.dec, latitude, longitude)
                SearchResult.SimbadObject(simbadResult, info)
            } else {
                SearchResult.NotFound
            }
        } catch (_: Exception) {
            SearchResult.NotFound
        }
    }

    private fun matchSolarBody(q: String): SolarBody? {
        return when (q) {
            "sun" -> SolarBody.SUN
            "moon" -> SolarBody.MOON
            "mercury" -> SolarBody.MERCURY
            "venus" -> SolarBody.VENUS
            "mars" -> SolarBody.MARS
            "jupiter" -> SolarBody.JUPITER
            "saturn" -> SolarBody.SATURN
            "uranus" -> SolarBody.URANUS
            "neptune" -> SolarBody.NEPTUNE
            else -> null
        }
    }

    private suspend fun querySimbad(query: String): SimbadResult? {
        val adql = "SELECT TOP 5 main_id, otype_txt, ra, dec, V, plx_value, z_value, sp_type FROM basic JOIN ident ON oidref = oid WHERE id = '$query'"
        val response = simbadApi.query(query = adql)
        val rows = response.data
        if (rows.isNullOrEmpty()) return null

        val row = rows.first()
        return SimbadResult(
            mainId = (row.getOrNull(0) as? String) ?: return null,
            objectType = (row.getOrNull(1) as? String) ?: "Unknown",
            ra = (row.getOrNull(2) as? Number)?.toDouble() ?: return null,
            dec = (row.getOrNull(3) as? Number)?.toDouble() ?: return null,
            magnitude = (row.getOrNull(4) as? Number)?.toDouble(),
            parallax = (row.getOrNull(5) as? Number)?.toDouble(),
            redshift = (row.getOrNull(6) as? Number)?.toDouble(),
            spectralType = row.getOrNull(7) as? String
        )
    }

    companion object {
        fun solarBodyToAstronomy(body: SolarBody): Body = when (body) {
            SolarBody.SUN -> Body.Sun
            SolarBody.MOON -> Body.Moon
            SolarBody.MERCURY -> Body.Mercury
            SolarBody.VENUS -> Body.Venus
            SolarBody.MARS -> Body.Mars
            SolarBody.JUPITER -> Body.Jupiter
            SolarBody.SATURN -> Body.Saturn
            SolarBody.URANUS -> Body.Uranus
            SolarBody.NEPTUNE -> Body.Neptune
        }
    }
}
