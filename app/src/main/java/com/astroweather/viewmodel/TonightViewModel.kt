package com.astroweather.viewmodel

import android.Manifest
import android.annotation.SuppressLint
import android.app.Application
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.astroweather.data.api.DeepSeekApi
import com.astroweather.data.api.DeepSeekRepository
import com.astroweather.data.api.OpenMeteoApi
import com.astroweather.data.local.NetworkMonitor
import com.astroweather.data.catalogue.CatalogueRepository
import com.astroweather.data.local.SessionPlanCache
import com.astroweather.data.local.TelescopeStore
import com.astroweather.data.model.*
import com.astroweather.domain.ForecastProcessor
import com.astroweather.domain.SessionPlannerUseCase
import com.astroweather.domain.TwilightCalculator
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeout
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.concurrent.TimeUnit

sealed class PlannerState {
    object Idle : PlannerState()
    object ComputingOnDevice : PlannerState()
    object WaitingForAI : PlannerState()
    data class Success(val plan: SessionPlan) : PlannerState()
    data class Error(val message: String) : PlannerState()
    object NoLocationPermission : PlannerState()
}

class TonightViewModel(application: Application) : AndroidViewModel(application) {

    val state = MutableStateFlow<PlannerState>(PlannerState.Idle)
    val telescopeProfile = MutableStateFlow<TelescopeProfile?>(null)

    private val telescopeStore = TelescopeStore(application)
    private val planCache = SessionPlanCache(application)
    private val catalogueRepository = CatalogueRepository(application)
    private val sessionPlanner = SessionPlannerUseCase(catalogueRepository)
    private val fusedLocationClient = LocationServices.getFusedLocationProviderClient(application)

    private val moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()
    private val okHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    private val openMeteoApi: OpenMeteoApi = Retrofit.Builder()
        .baseUrl("https://api.open-meteo.com/")
        .client(okHttpClient)
        .addConverterFactory(MoshiConverterFactory.create(moshi))
        .build()
        .create(OpenMeteoApi::class.java)

    private val deepSeekApi: DeepSeekApi = Retrofit.Builder()
        .baseUrl("https://api.deepseek.com/")
        .client(okHttpClient)
        .addConverterFactory(MoshiConverterFactory.create(moshi))
        .build()
        .create(DeepSeekApi::class.java)

    private val deepSeekRepo = DeepSeekRepository(deepSeekApi)

    private var lastLat = 0.0
    private var lastLon = 0.0

    init {
        viewModelScope.launch {
            telescopeStore.profile.collect { profile ->
                telescopeProfile.value = profile
            }
        }
    }

    /**
     * Shows tonight's plan, computing one if there is not a fresh one already.
     *
     * This used to sit behind a "plan tonight" button, which asked the user to
     * confirm the one thing they opened the screen for. Now the screen simply has
     * the answer on it: the cached plan appears immediately if there is one, and
     * otherwise the work starts without being asked. Regenerating is still
     * available for anyone who wants different targets.
     */
    fun ensurePlan() {
        if (state.value is PlannerState.ComputingOnDevice ||
            state.value is PlannerState.WaitingForAI
        ) {
            return
        }

        viewModelScope.launch {
            if (!hasLocationPermission()) {
                state.value = PlannerState.NoLocationPermission
                return@launch
            }

            val cached = try {
                val (lat, lon) = getLocation()
                lastLat = lat
                lastLon = lon
                planCache.getCachedPlan(lat, lon)
            } catch (_: Exception) {
                null
            }

            if (cached != null) {
                state.value = PlannerState.Success(cached)
                return@launch
            }
            if (state.value !is PlannerState.Success) {
                plan()
            }
        }
    }

    fun plan() {
        viewModelScope.launch {
            if (!hasLocationPermission()) {
                state.value = PlannerState.NoLocationPermission
                return@launch
            }

            try {
                state.value = PlannerState.ComputingOnDevice

                val (lat, lon) = getLocation()
                lastLat = lat
                lastLon = lon

                val profile = telescopeProfile.value ?: TelescopeProfile(apertureMm = 100)

                // Get weather for conditions
                val openMeteo = openMeteoApi.getForecast(lat, lon)
                val now = LocalDateTime.now()

                // Compute twilight
                val todaySunset = parseDateTimeFromDaily(
                    openMeteo.daily.sunset.getOrElse(0) { now.toString() }
                )
                val tomorrowSunrise = parseDateTimeFromDaily(
                    openMeteo.daily.sunrise.getOrElse(1) { now.plusDays(1).toString() }
                )
                val twilight = TwilightCalculator.calculate(lat, lon, todaySunset, tomorrowSunrise)

                // Compute conditions snapshot
                val seeingScore = ForecastProcessor.computeSeeingScore(null, openMeteo, findMidnightIndex(openMeteo.hourly.time, now))
                val midnightIdx = findMidnightIndex(openMeteo.hourly.time, now)
                val cloudPct = openMeteo.hourly.cloudCover.getOrElse(midnightIdx) { 0 }

                // Moon info
                val moonInfo = com.astroweather.domain.AstronomyCalculator.getSolarBodyInfo(
                    io.github.cosinekitty.astronomy.Body.Moon, lat, lon
                )
                val moonPct = moonInfo.illuminationPct?.toInt() ?: 0
                val moonSetStr = moonInfo.setTime?.format(DateTimeFormatter.ofPattern("HH:mm"))

                val conditions = ConditionsSnapshot(
                    seeingIndex = seeingScore,
                    cloudPct = cloudPct,
                    moonPct = moonPct,
                    astroStart = TwilightCalculator.formatTime(twilight.astronomicalDusk),
                    astroEnd = TwilightCalculator.formatTime(twilight.astronomicalDawn)
                )

                // Compute candidates on-device
                val candidates = sessionPlanner.computeCandidates(
                    latitude = lat,
                    longitude = lon,
                    profile = profile,
                    twilight = twilight
                )

                if (candidates.isEmpty()) {
                    state.value = PlannerState.Error("no observable objects found for tonight")
                    return@launch
                }

                // Try DeepSeek API
                state.value = PlannerState.WaitingForAI

                val plan = try {
                    val key = com.astroweather.BuildConfig.DEEPSEEK_API_KEY
                    if (key.isEmpty()) throw Exception("no api key")

                    deepSeekRepo.getPlan(
                        candidates = candidates,
                        conditions = conditions,
                        profile = profile,
                        latitude = lat,
                        longitude = lon,
                        moonSetTime = moonSetStr,
                        // Written in English because the model follows English
                        // instructions best; the prose it returns is the user's.
                        languageName = java.util.Locale.getDefault()
                            .getDisplayLanguage(java.util.Locale.ENGLISH)
                            .ifBlank { "English" }
                    )
                } catch (_: Exception) {
                    // Fallback to on-device scoring
                    deepSeekRepo.buildFallbackPlan(candidates, conditions)
                }

                planCache.cachePlan(plan, lat, lon)
                state.value = PlannerState.Success(plan)

            } catch (e: Exception) {
                state.value = PlannerState.Error(NetworkMonitor.friendlyMessage(e))
            }
        }
    }

    fun regenerate() {
        viewModelScope.launch {
            planCache.invalidate()
            plan()
        }
    }

    fun saveTelescopeProfile(profile: TelescopeProfile) {
        viewModelScope.launch {
            telescopeStore.save(profile)
            telescopeProfile.value = profile
        }
    }

    private fun hasLocationPermission(): Boolean {
        val context = getApplication<Application>()
        return ContextCompat.checkSelfPermission(
            context, Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED || ContextCompat.checkSelfPermission(
            context, Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
    }

    @SuppressLint("MissingPermission")
    private suspend fun getLocation(): Pair<Double, Double> {
        return withTimeout(10_000L) {
            val location = fusedLocationClient.getCurrentLocation(
                Priority.PRIORITY_BALANCED_POWER_ACCURACY,
                CancellationTokenSource().token
            ).await()

            if (location != null) return@withTimeout location.latitude to location.longitude

            val last = fusedLocationClient.lastLocation.await()
            if (last != null) return@withTimeout last.latitude to last.longitude

            throw Exception("unable to determine location")
        }
    }

    private fun parseDateTimeFromDaily(value: String): LocalDateTime {
        return try {
            LocalDateTime.parse(value, DateTimeFormatter.ISO_LOCAL_DATE_TIME)
        } catch (_: Exception) {
            try { LocalDateTime.parse(value) } catch (_: Exception) { LocalDateTime.now() }
        }
    }

    private fun findMidnightIndex(times: List<String>, now: LocalDateTime): Int {
        val tonight = if (now.hour >= 12) now.toLocalDate().plusDays(1) else now.toLocalDate()
        val midnightStr = "${tonight.format(DateTimeFormatter.ISO_LOCAL_DATE)}T00:00"
        return times.indexOfFirst { it == midnightStr }.coerceAtLeast(0)
    }
}
