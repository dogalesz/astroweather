package com.astroweather.data.model

import com.astroweather.data.catalogue.DsoEntry
import com.astroweather.data.catalogue.StarEntry
import com.astroweather.domain.AstronomyCalculator

enum class SolarBody {
    SUN, MOON, MERCURY, VENUS, MARS, JUPITER, SATURN, URANUS, NEPTUNE
}

sealed class SearchResult {
    data class SolarSystemObject(val body: SolarBody, val info: AstronomyCalculator.CelestialInfo) : SearchResult()
    data class StarObject(val catalogue: StarEntry, val info: AstronomyCalculator.CelestialInfo) : SearchResult()
    data class DsoObject(val catalogue: DsoEntry, val info: AstronomyCalculator.CelestialInfo) : SearchResult()
    data class SimbadObject(val result: SimbadResult, val info: AstronomyCalculator.CelestialInfo) : SearchResult()
    object NotFound : SearchResult()
    object Loading : SearchResult()
}
