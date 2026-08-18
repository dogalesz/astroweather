package com.astroweather.work

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.astroweather.data.api.IssApi
import com.astroweather.data.api.OpenMeteoApi
import com.astroweather.data.local.AppSettingsStore
import com.astroweather.data.local.NotificationDedupeStore
import com.astroweather.data.local.WidgetDataStore
import com.astroweather.domain.EventCheckerUseCase
import com.astroweather.domain.ForecastProcessor
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import java.io.IOException
import java.time.LocalDateTime
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.tasks.await
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory

/**
 * The background check that decides whether to say anything about tonight.
 *
 * Runs twice a day (see [AstroWorkScheduler]) and does three things: refreshes
 * the home-screen widget so it is never showing yesterday, works out whether
 * anything tonight passes the bar for an alert, and posts at most one
 * notification per kind per day.
 *
 * Failure handling is deliberate. A network blip retries; a missing permission or
 * a missing location does not, because retrying will not conjure either and a
 * worker that retries forever is a battery complaint waiting to happen.
 */
class NightlyCheckWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val context = applicationContext

        val location = currentLocation(context)
            ?: return Result.success() // No location, nothing to say. Not an error.
        val (latitude, longitude) = location

        val forecast = try {
            val response = openMeteoApi(context).getForecast(latitude, longitude)
            ForecastProcessor.process(
                openMeteo = response,
                meteoblueSeeing = null,
                stormGlass = null,
                locationName = "",
                latitude = latitude,
                longitude = longitude
            )
        } catch (_: IOException) {
            return Result.retry() // A blip; the next attempt is cheap.
        } catch (_: Exception) {
            return Result.failure() // Malformed data will not fix itself on retry.
        }

        // Refresh the widget whether or not anything is worth notifying about:
        // a widget showing last night's numbers is worse than one showing none.
        runCatching { WidgetDataStore(context).writeFrom(forecast) }

        val settings = AppSettingsStore(context).read()
        if (!settings.allowsNotificationAt(LocalDateTime.now().toLocalTime())) {
            return Result.success()
        }

        val darkStart = forecast.darkStart ?: return Result.success()
        val darkEnd = forecast.darkEnd ?: return Result.success()

        val events = EventCheckerUseCase(issApi(context)).checkTonight(
            latitude = latitude,
            longitude = longitude,
            conditions = EventCheckerUseCase.TonightConditions(
                cloudPercent = forecast.darkCloudPercent,
                seeingScore = forecast.seeingScore,
                verdict = forecast.verdict,
                darkStart = darkStart,
                darkEnd = darkEnd,
                bestWindow = forecast.bestObservingWindow,
                moonPercent = forecast.moonPercent
            ),
            preferences = EventCheckerUseCase.AlertPreferences(
                clearSkyAlerts = settings.clearSkyAlerts,
                goodSeeingAlerts = settings.goodSeeingAlerts,
                issPasses = settings.issPasses,
                eventsShowers = settings.eventsShowers,
                newMoonReminder = settings.newMoonReminder,
                clearSkyCloudThreshold = settings.clearSkyCloudThreshold
            )
        )

        val dedupe = NotificationDedupeStore(context)
        events.forEach { event ->
            if (!dedupe.wasNotifiedToday(event.dedupeKey)) {
                if (AstroNotifier.notify(context, event)) {
                    dedupe.markNotified(event.dedupeKey)
                }
            }
        }

        return Result.success()
    }

    @SuppressLint("MissingPermission")
    private suspend fun currentLocation(context: Context): Pair<Double, Double>? {
        val granted = ContextCompat.checkSelfPermission(
            context, Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(
                context, Manifest.permission.ACCESS_COARSE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED
        if (!granted) return null

        val client = LocationServices.getFusedLocationProviderClient(context)
        return try {
            // Balanced accuracy is plenty: a forecast does not change over a few
            // hundred metres, and a GPS fix in a pocket costs far more battery.
            val fix = client.getCurrentLocation(
                Priority.PRIORITY_BALANCED_POWER_ACCURACY,
                CancellationTokenSource().token
            ).await()
            if (fix != null) return fix.latitude to fix.longitude
            client.lastLocation.await()?.let { it.latitude to it.longitude }
        } catch (_: Exception) {
            null
        }
    }

    private fun httpClient(): OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    private fun openMeteoApi(context: Context): OpenMeteoApi = Retrofit.Builder()
        .baseUrl(OPEN_METEO_BASE_URL)
        .client(httpClient())
        .addConverterFactory(MoshiConverterFactory.create(moshi))
        .build()
        .create(OpenMeteoApi::class.java)

    private fun issApi(context: Context): IssApi = Retrofit.Builder()
        .baseUrl(IssApi.BASE_URL)
        .client(httpClient())
        .addConverterFactory(MoshiConverterFactory.create(moshi))
        .build()
        .create(IssApi::class.java)

    private companion object {
        const val OPEN_METEO_BASE_URL = "https://api.open-meteo.com/"
        val moshi: Moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()
    }
}
