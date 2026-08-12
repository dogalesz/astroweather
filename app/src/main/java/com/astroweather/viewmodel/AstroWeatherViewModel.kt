package com.astroweather.viewmodel

import android.Manifest
import android.annotation.SuppressLint
import android.app.Application
import android.content.pm.PackageManager
import android.location.Geocoder
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.astroweather.BuildConfig
import com.astroweather.data.api.*
import com.astroweather.data.local.NetworkMonitor
import com.astroweather.data.local.ObservingSiteCalibrationStore
import com.astroweather.data.model.AstroForecast
import com.astroweather.domain.ForecastProcessor
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.tasks.await
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import java.util.Locale
import java.util.concurrent.TimeUnit

data class AstroWeatherUiState(
    val forecast: AstroForecast? = null,
    val isLoading: Boolean = true,
    val error: String? = null,
    val isRefreshing: Boolean = false
)

class AstroWeatherViewModel(application: Application) : AndroidViewModel(application) {

    private val _uiState = MutableStateFlow(AstroWeatherUiState())
    val uiState: StateFlow<AstroWeatherUiState> = _uiState.asStateFlow()

    private val fusedLocationClient = LocationServices.getFusedLocationProviderClient(application)
    private val siteCalibrationStore = ObservingSiteCalibrationStore(application)

    private val moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val okHttpClient = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .addInterceptor(HttpLoggingInterceptor().apply {
            level = HttpLoggingInterceptor.Level.BASIC
        })
        .build()

    private val openMeteoApi: OpenMeteoApi = Retrofit.Builder()
        .baseUrl("https://api.open-meteo.com/")
        .client(okHttpClient)
        .addConverterFactory(MoshiConverterFactory.create(moshi))
        .build()
        .create(OpenMeteoApi::class.java)

    private val meteoblueApi: MeteoblueApi = Retrofit.Builder()
        .baseUrl("https://my.meteoblue.com/")
        .client(okHttpClient)
        .addConverterFactory(MoshiConverterFactory.create(moshi))
        .build()
        .create(MeteoblueApi::class.java)

    private val stormGlassApi: StormGlassApi = Retrofit.Builder()
        .baseUrl("https://api.stormglass.io/")
        .client(okHttpClient)
        .addConverterFactory(MoshiConverterFactory.create(moshi))
        .build()
        .create(StormGlassApi::class.java)

    private var refreshJob: Job? = null

    fun startPeriodicRefresh() {
        refreshJob?.cancel()
        refreshJob = viewModelScope.launch {
            while (isActive) {
                delay(30 * 60 * 1000L) // 30 minutes
                fetchForecast(isRefresh = true)
            }
        }
    }

    fun fetchForecast(isRefresh: Boolean = false) {
        viewModelScope.launch {
            if (isRefresh) {
                _uiState.value = _uiState.value.copy(isRefreshing = true)
            } else {
                _uiState.value = _uiState.value.copy(isLoading = true, error = null)
            }

            try {
                val (lat, lon) = getLocation()
                val locationName = withContext(Dispatchers.IO) { reverseGeocode(lat, lon) }

                // Fetch all APIs in parallel
                val openMeteoDeferred = async { openMeteoApi.getForecast(lat, lon) }

                val meteoblueDeferred = async {
                    val key = BuildConfig.METEOBLUE_API_KEY
                    if (key.isNotEmpty()) {
                        try {
                            meteoblueApi.getSeeing(lat, lon, key)
                        } catch (_: Exception) {
                            null
                        }
                    } else null
                }

                val stormGlassDeferred = async {
                    val key = BuildConfig.STORMGLASS_API_KEY
                    if (key.isNotEmpty()) {
                        try {
                            stormGlassApi.getAstronomy(lat, lon, key)
                        } catch (_: Exception) {
                            null
                        }
                    } else null
                }

                val openMeteoResponse = openMeteoDeferred.await()
                val meteoblueResponse = meteoblueDeferred.await()
                val stormGlassResponse = stormGlassDeferred.await()

                val rawForecast = ForecastProcessor.process(
                    openMeteo = openMeteoResponse,
                    meteoblueSeeing = meteoblueResponse?.data1h,
                    stormGlass = stormGlassResponse,
                    locationName = locationName,
                    latitude = lat,
                    longitude = lon
                )
                val correction = siteCalibrationStore.correctionFor(lat, lon)
                val forecast = if (correction.sampleCount == 0) {
                    rawForecast
                } else {
                    val correctedSeeing = correction.correctedSeeingScore(rawForecast.seeingScore)
                    val correctedTonightHours = rawForecast.tonightHours.map { hour ->
                        hour.copy(cloudPercent = correction.correctedCloudPercent(hour.cloudPercent))
                    }
                    val correctedNightCloud = correctedTonightHours
                        .takeIf { it.isNotEmpty() }
                        ?.map { it.cloudPercent }
                        ?.average()
                        ?: correction.correctedCloudPercent(rawForecast.currentCloudPercent).toDouble()
                    val correctedVerdict = when {
                        correctedNightCloud <= 15 -> "Clear"
                        correctedNightCloud <= 40 -> "Fair"
                        correctedNightCloud <= 70 -> "Cloudy"
                        else -> "Socked in"
                    }
                    rawForecast.copy(
                        siteCalibrationSamples = correction.sampleCount,
                        siteCloudCorrectionPercent = correction.cloudOffsetPercent,
                        siteSeeingCorrection = correction.seeingOffset,
                        currentCloudPercent = correction.correctedCloudPercent(rawForecast.currentCloudPercent),
                        seeingScore = correctedSeeing,
                        seeingLabel = ForecastProcessor.seeingScoreLabel(correctedSeeing),
                        tonightVerdict = correctedVerdict,
                        tonightHours = correctedTonightHours,
                        bestObservingWindow = rawForecast.bestObservingWindow?.let { window ->
                            val correctedWindowSeeing = correction.correctedSeeingScore(window.seeingScore)
                            val correctedWindowCloud = correction.correctedCloudPercent(window.averageCloudPercent)
                            val correctedScore = (
                                window.score - correction.cloudOffsetPercent * 0.48 +
                                    correction.seeingOffset * 3.4
                                ).toInt().coerceIn(0, 100)
                            window.copy(
                                averageCloudPercent = correctedWindowCloud,
                                seeingScore = correctedWindowSeeing,
                                score = correctedScore,
                                label = when {
                                    correctedScore >= 80 -> "excellent"
                                    correctedScore >= 65 -> "good"
                                    correctedScore >= 55 -> "mixed"
                                    else -> "poor"
                                }
                            )
                        }
                    )
                }

                _uiState.value = AstroWeatherUiState(
                    forecast = forecast,
                    isLoading = false,
                    isRefreshing = false
                )
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    isRefreshing = false,
                    error = NetworkMonitor.friendlyMessage(e)
                )
            }
        }
    }

    @SuppressLint("MissingPermission")
    private suspend fun getLocation(): Pair<Double, Double> {
        val context = getApplication<Application>()
        val hasPermission = ContextCompat.checkSelfPermission(
            context, Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED || ContextCompat.checkSelfPermission(
            context, Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED

        if (!hasPermission) {
            throw SecurityException("location permission not granted")
        }

        return withTimeout(10_000L) {
            val cancellationToken = CancellationTokenSource()
            val location = fusedLocationClient.getCurrentLocation(
                Priority.PRIORITY_BALANCED_POWER_ACCURACY,
                cancellationToken.token
            ).await()

            if (location != null) {
                return@withTimeout location.latitude to location.longitude
            }

            // Fallback to last known location
            val lastLocation = fusedLocationClient.lastLocation.await()
            if (lastLocation != null) {
                return@withTimeout lastLocation.latitude to lastLocation.longitude
            }

            throw Exception("unable to determine location")
        }
    }

    @Suppress("DEPRECATION")
    private fun reverseGeocode(lat: Double, lon: Double): String {
        return try {
            val geocoder = Geocoder(getApplication(), Locale.getDefault())
            val addresses = geocoder.getFromLocation(lat, lon, 1)
            addresses?.firstOrNull()?.locality
                ?: addresses?.firstOrNull()?.subAdminArea
                ?: addresses?.firstOrNull()?.adminArea
                ?: "unknown location"
        } catch (_: Exception) {
            "unknown location"
        }
    }

    override fun onCleared() {
        super.onCleared()
        refreshJob?.cancel()
    }
}
