package com.astroweather.viewmodel

import android.Manifest
import android.annotation.SuppressLint
import android.app.Application
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.astroweather.data.api.SimbadApi
import com.astroweather.data.catalogue.CatalogueRepository
import com.astroweather.data.local.RecentsDataStore
import com.astroweather.data.model.SearchResult
import com.astroweather.domain.AstronomyCalculator
import com.astroweather.domain.ObjectSearchUseCase
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.tasks.await
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import java.util.concurrent.TimeUnit

data class SuggestionItem(
    val displayName: String,
    val commonName: String?,
    val type: String,
    val isSimbadFallback: Boolean = false
)

class ObjectTrackerViewModel(application: Application) : AndroidViewModel(application) {

    val query = MutableStateFlow("")
    private val _result = MutableStateFlow<SearchResult?>(null)
    val result: StateFlow<SearchResult?> = _result.asStateFlow()
    val recentSearches: StateFlow<List<String>>
    val suggestions = MutableStateFlow<List<SuggestionItem>>(emptyList())

    private val recentsDataStore = RecentsDataStore(application)
    private val catalogueRepository = CatalogueRepository(application)
    private val fusedLocationClient = LocationServices.getFusedLocationProviderClient(application)

    private val moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()
    private val okHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()
    private val simbadApi: SimbadApi = Retrofit.Builder()
        .baseUrl("https://simbad.cds.unistra.fr/")
        .client(okHttpClient)
        .addConverterFactory(MoshiConverterFactory.create(moshi))
        .build()
        .create(SimbadApi::class.java)

    private var tickerJob: Job? = null
    private var lastQuery: String = ""

    init {
        recentSearches = recentsDataStore.recentSearches
            .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

        // Suggestions — local only, no debounce
        viewModelScope.launch {
            query
                .filter { it.trim().length >= 1 }
                .collect { q -> updateSuggestions(q) }
        }

        // Actual search — debounced, hits Simbad if needed
        viewModelScope.launch {
            query
                .debounce(400L)
                .filter { it.trim().length >= 2 }
                .distinctUntilChanged()
                .collect { q -> search(q) }
        }
    }

    fun search(queryText: String) {
        query.value = queryText
        if (queryText.length >= 2) {
            viewModelScope.launch { performSearch(queryText) }
        }
    }

    fun clearQuery() {
        query.value = ""
        _result.value = null
        suggestions.value = emptyList()
        tickerJob?.cancel()
    }

    fun selectRecent(name: String) {
        query.value = name
        suggestions.value = emptyList()
        viewModelScope.launch { performSearch(name) }
    }

    fun setInitialQuery(name: String) {
        query.value = name
        suggestions.value = emptyList()
        viewModelScope.launch { performSearch(name) }
    }

    fun selectSuggestion(item: SuggestionItem) {
        suggestions.value = emptyList()
        if (item.isSimbadFallback) {
            viewModelScope.launch { search(item.displayName) }
        } else {
            query.value = item.displayName
            viewModelScope.launch { search(item.displayName) }
        }
    }

    fun clearSuggestions() {
        suggestions.value = emptyList()
    }

    private fun updateSuggestions(q: String) {
        val trimmed = q.trim().lowercase()
        if (trimmed.isEmpty()) {
            suggestions.value = emptyList()
            return
        }

        val results = mutableListOf<SuggestionItem>()

        // 1. Solar system bodies
        val solarNames = listOf("Sun", "Moon", "Mercury", "Venus", "Mars",
                                "Jupiter", "Saturn", "Uranus", "Neptune")
        solarNames
            .filter { it.lowercase().contains(trimmed) }
            .forEach { results.add(SuggestionItem(it, null, "PLANET")) }

        // 2. Stars (match on proper name)
        catalogueRepository.stars
            .filter { star ->
                star.proper?.lowercase()?.contains(trimmed) == true
            }
            .take(3)
            .forEach { star ->
                results.add(SuggestionItem(
                    displayName = star.proper ?: star.hip.toString(),
                    commonName = null,
                    type = "STAR"
                ))
            }

        // 3. DSOs (match on common name first, then catalogue name e.g. "M42")
        catalogueRepository.dsos
            .filter { dso ->
                dso.commonName?.lowercase()?.contains(trimmed) == true ||
                dso.name.lowercase().contains(trimmed)
            }
            .take(3)
            .forEach { dso ->
                results.add(SuggestionItem(
                    displayName = dso.commonName ?: dso.name,
                    commonName = if (dso.commonName != null) dso.name else null,
                    type = dso.type ?: "DSO"
                ))
            }

        // 4. Simbad fallback row — always last
        results.add(SuggestionItem(
            displayName = q.trim(),
            commonName = null,
            type = "SIMBAD",
            isSimbadFallback = true
        ))

        suggestions.value = results.take(6) // max 5 real + 1 simbad row
    }

    private suspend fun performSearch(q: String) {
        _result.value = SearchResult.Loading
        lastQuery = q

        try {
            val (lat, lon) = getLocation()
            val useCase = ObjectSearchUseCase(catalogueRepository, simbadApi, lat, lon)
            val searchResult = useCase.search(q)
            _result.value = searchResult

            if (searchResult !is SearchResult.NotFound && searchResult !is SearchResult.Loading) {
                recentsDataStore.addRecent(q)
                startPositionTicker(lat, lon)
            }
        } catch (e: Exception) {
            _result.value = SearchResult.NotFound
        }
    }

    private fun startPositionTicker(lat: Double, lon: Double) {
        tickerJob?.cancel()
        tickerJob = viewModelScope.launch {
            while (isActive) {
                delay(60_000L) // 60 seconds
                val current = _result.value
                if (current != null && current !is SearchResult.NotFound && current !is SearchResult.Loading) {
                    refreshPosition(current, lat, lon)
                }
            }
        }
    }

    private fun refreshPosition(current: SearchResult, lat: Double, lon: Double) {
        val updated = when (current) {
            is SearchResult.SolarSystemObject -> {
                val body = ObjectSearchUseCase.solarBodyToAstronomy(current.body)
                val info = AstronomyCalculator.getSolarBodyInfo(body, lat, lon)
                current.copy(info = info)
            }
            is SearchResult.StarObject -> {
                val info = AstronomyCalculator.getStarInfo(current.catalogue.ra, current.catalogue.dec, lat, lon)
                current.copy(info = info)
            }
            is SearchResult.DsoObject -> {
                val info = AstronomyCalculator.getStarInfoFromDegrees(current.catalogue.ra, current.catalogue.dec, lat, lon)
                current.copy(info = info)
            }
            is SearchResult.SimbadObject -> {
                val info = AstronomyCalculator.getStarInfoFromDegrees(current.result.ra, current.result.dec, lat, lon)
                current.copy(info = info)
            }
            else -> current
        }
        _result.value = updated
    }

    @SuppressLint("MissingPermission")
    private suspend fun getLocation(): Pair<Double, Double> {
        val context = getApplication<Application>()
        val hasPermission = ContextCompat.checkSelfPermission(
            context, Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED || ContextCompat.checkSelfPermission(
            context, Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED

        if (!hasPermission) throw SecurityException("location permission not granted")

        val cancellationToken = CancellationTokenSource()
        val location = fusedLocationClient.getCurrentLocation(
            Priority.PRIORITY_BALANCED_POWER_ACCURACY,
            cancellationToken.token
        ).await()

        if (location != null) return location.latitude to location.longitude

        val lastLocation = fusedLocationClient.lastLocation.await()
        if (lastLocation != null) return lastLocation.latitude to lastLocation.longitude

        throw Exception("unable to determine location")
    }

    override fun onCleared() {
        super.onCleared()
        tickerJob?.cancel()
    }
}
