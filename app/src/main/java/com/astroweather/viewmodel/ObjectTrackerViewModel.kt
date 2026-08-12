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
import kotlinx.coroutines.channels.BufferOverflow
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

@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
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

    private data class SearchRequest(val value: String, val immediate: Boolean)

    private data class CompletedSearch(
        val query: String,
        val result: SearchResult,
        val latitude: Double,
        val longitude: Double
    )

    private val searchRequests = MutableSharedFlow<SearchRequest>(
        replay = 1,
        extraBufferCapacity = 1,
        onBufferOverflow = BufferOverflow.DROP_OLDEST
    ).apply {
        tryEmit(SearchRequest(value = "", immediate = true))
    }

    init {
        recentSearches = recentsDataStore.recentSearches
            .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

        // Suggestions are entirely local and stay responsive while a remote search
        // is being debounced or cancelled.
        viewModelScope.launch {
            query
                .map { it.trim() }
                .distinctUntilChanged()
                .collect(::updateSuggestions)
        }

        // A single latest-wins search pipeline. Keeping short queries in the flow is
        // deliberate: clearing/backspacing must also cancel an in-flight request.
        viewModelScope.launch {
            searchRequests
                .map { request -> request.copy(value = request.value.trim()) }
                .debounce { request ->
                    if (request.immediate || request.value.length < MIN_SEARCH_LENGTH) {
                        0L
                    } else {
                        SEARCH_DEBOUNCE_MS
                    }
                }
                .mapLatest { request ->
                    tickerJob?.cancel()

                    if (request.value.length < MIN_SEARCH_LENGTH) {
                        _result.value = null
                        null
                    } else {
                        _result.value = SearchResult.Loading
                        performSearch(request.value)
                    }
                }
                .collect { completed ->
                    if (completed == null) return@collect

                    _result.value = completed.result
                    if (completed.result.isResolvedObject()) {
                        recentsDataStore.addRecent(completed.query)
                        startPositionTicker(completed.latitude, completed.longitude)
                    }
                }
        }
    }

    fun search(queryText: String) {
        // Re-submitting unchanged text (for example, the keyboard Search action)
        // is an explicit retry and should not wait for another edit.
        submitSearch(queryText, immediate = query.value == queryText)
    }

    fun clearQuery() {
        submitSearch("", immediate = true)
        _result.value = null
        suggestions.value = emptyList()
        tickerJob?.cancel()
    }

    fun selectRecent(name: String) {
        submitSearch(name, immediate = true)
        suggestions.value = emptyList()
    }

    fun setInitialQuery(name: String) {
        submitSearch(name, immediate = true)
        suggestions.value = emptyList()
    }

    fun selectSuggestion(item: SuggestionItem) {
        suggestions.value = emptyList()
        submitSearch(item.displayName, immediate = true)
    }

    fun clearSuggestions() {
        suggestions.value = emptyList()
    }

    private fun submitSearch(value: String, immediate: Boolean) {
        query.value = value
        searchRequests.tryEmit(SearchRequest(value, immediate))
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

    private suspend fun performSearch(q: String): CompletedSearch {
        return try {
            val (lat, lon) = getLocation()
            val useCase = ObjectSearchUseCase(catalogueRepository, simbadApi, lat, lon)
            val searchResult = useCase.search(q)
            currentCoroutineContext().ensureActive()
            CompletedSearch(q, searchResult, lat, lon)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            // SearchResult currently has no error variant, so keep the existing UI
            // contract. Crucially, cancellation is not converted into "not found".
            CompletedSearch(q, SearchResult.NotFound, 0.0, 0.0)
        }
    }

    private fun SearchResult.isResolvedObject(): Boolean =
        this !is SearchResult.NotFound && this !is SearchResult.Loading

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
        val location = try {
            fusedLocationClient.getCurrentLocation(
                Priority.PRIORITY_BALANCED_POWER_ACCURACY,
                cancellationToken.token
            ).await()
        } finally {
            // Cancels the Play Services request too when mapLatest cancels this search.
            cancellationToken.cancel()
        }

        if (location != null) return location.latitude to location.longitude

        val lastLocation = fusedLocationClient.lastLocation.await()
        if (lastLocation != null) return lastLocation.latitude to lastLocation.longitude

        throw Exception("unable to determine location")
    }

    override fun onCleared() {
        super.onCleared()
        tickerJob?.cancel()
    }

    private companion object {
        const val MIN_SEARCH_LENGTH = 2
        const val SEARCH_DEBOUNCE_MS = 400L
    }
}
