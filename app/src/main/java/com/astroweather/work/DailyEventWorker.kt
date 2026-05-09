package com.astroweather.work

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.astroweather.MainActivity
import com.astroweather.R
import com.astroweather.data.api.IssApi
import com.astroweather.data.api.OpenMeteoApi
import com.astroweather.data.local.NotificationDedupeStore
import com.astroweather.data.local.NotificationSettingsStore
import com.astroweather.data.local.WidgetDataStore
import com.astroweather.data.model.AstroEvent
import com.astroweather.domain.EventCheckerUseCase
import com.astroweather.domain.ForecastProcessor
import com.astroweather.domain.TwilightCalculator
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.tasks.await
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

class DailyEventWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    private val notifIdCounter = AtomicInteger(1000)

    override suspend fun doWork(): Result {
        return try {
            val context = applicationContext
            val (lat, lon) = getLocation(context) ?: return Result.success()

            val conditions = fetchTonightConditions(lat, lon)
            val settings = NotificationSettingsStore(context).read()

            val moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()
            val okHttp = OkHttpClient.Builder()
                .connectTimeout(15, TimeUnit.SECONDS)
                .readTimeout(15, TimeUnit.SECONDS)
                .build()

            val issApi: IssApi = Retrofit.Builder()
                .baseUrl("http://api.open-notify.org/")
                .client(okHttp)
                .addConverterFactory(MoshiConverterFactory.create(moshi))
                .build()
                .create(IssApi::class.java)

            val checker = EventCheckerUseCase(issApi)
            val events = checker.checkTonight(lat, lon, conditions, settings)

            val dedupeStore = NotificationDedupeStore(context)
            events.forEach { event ->
                if (!dedupeStore.wasNotifiedToday(event.title)) {
                    fireNotification(event)
                    dedupeStore.markNotified(event.title)
                }
            }

            // Also update widget data
            updateWidgetData(context, lat, lon, conditions)

            Result.success()
        } catch (_: Exception) {
            Result.retry()
        }
    }

    @SuppressLint("MissingPermission")
    private suspend fun getLocation(context: Context): Pair<Double, Double>? {
        val hasPerm = ContextCompat.checkSelfPermission(
            context, Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED || ContextCompat.checkSelfPermission(
            context, Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED

        if (!hasPerm) return null

        val client = LocationServices.getFusedLocationProviderClient(context)
        return try {
            val loc = client.getCurrentLocation(
                Priority.PRIORITY_BALANCED_POWER_ACCURACY,
                CancellationTokenSource().token
            ).await()
            if (loc != null) loc.latitude to loc.longitude
            else {
                val last = client.lastLocation.await()
                if (last != null) last.latitude to last.longitude else null
            }
        } catch (_: Exception) {
            null
        }
    }

    private suspend fun fetchTonightConditions(
        lat: Double,
        lon: Double
    ): EventCheckerUseCase.TonightConditions {
        val moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()
        val okHttp = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .build()

        val openMeteoApi: OpenMeteoApi = Retrofit.Builder()
            .baseUrl("https://api.open-meteo.com/")
            .client(okHttp)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(OpenMeteoApi::class.java)

        val response = openMeteoApi.getForecast(lat, lon)
        val now = LocalDateTime.now()

        val todaySunset = try {
            LocalDateTime.parse(response.daily.sunset.getOrElse(0) { now.toString() })
        } catch (_: Exception) { now.withHour(20).withMinute(0) }

        val tomorrowSunrise = try {
            LocalDateTime.parse(response.daily.sunrise.getOrElse(1) { now.plusDays(1).toString() })
        } catch (_: Exception) { now.plusDays(1).withHour(6).withMinute(0) }

        val twilight = TwilightCalculator.calculate(lat, lon, todaySunset, tomorrowSunrise)

        val verdict = ForecastProcessor.computeTonightVerdict(response, now)

        // Get cloud cover around midnight
        val midnightStr = if (now.hour >= 12) {
            "${now.toLocalDate().plusDays(1)}T00:00"
        } else {
            "${now.toLocalDate()}T00:00"
        }
        val midIdx = response.hourly.time.indexOfFirst { it == midnightStr }.coerceAtLeast(0)
        val cloudPct = response.hourly.cloudCover.getOrElse(midIdx) { 50 }

        // Estimate seeing from wind/cloud
        val wind120m = response.hourly.windSpeed120m.getOrElse(midIdx) { 0.0 }
        val highCloud = response.hourly.cloudCoverHigh.getOrElse(midIdx) { 0 }
        var seeing = 3.0
        if (wind120m > 35.0) seeing -= (wind120m - 35.0) / 20.0
        if (highCloud > 20) seeing -= (highCloud - 20).toDouble() / 40.0
        val seeingIndex = seeing.toInt().coerceIn(1, 5)

        return EventCheckerUseCase.TonightConditions(
            cloudPct = cloudPct,
            seeingIndex = seeingIndex,
            astroDarkStart = twilight.astronomicalDusk,
            astroDarkEnd = twilight.astronomicalDawn
        )
    }

    private suspend fun updateWidgetData(
        context: Context,
        lat: Double,
        lon: Double,
        conditions: EventCheckerUseCase.TonightConditions
    ) {
        val verdict = when {
            conditions.cloudPct <= 15 -> "Clear"
            conditions.cloudPct <= 40 -> "Fair"
            conditions.cloudPct <= 70 -> "Cloudy"
            else -> "Socked in"
        }
        val store = WidgetDataStore(context)
        store.write(
            cloudPct = conditions.cloudPct,
            seeingIndex = conditions.seeingIndex,
            astroStart = "%02d:%02d".format(conditions.astroDarkStart.hour, conditions.astroDarkStart.minute),
            astroEnd = "%02d:%02d".format(conditions.astroDarkEnd.hour, conditions.astroDarkEnd.minute),
            verdict = verdict,
            lastUpdate = LocalDateTime.now().format(DateTimeFormatter.ofPattern("HH:mm"))
        )
    }

    private fun fireNotification(event: AstroEvent) {
        val context = applicationContext

        if (ContextCompat.checkSelfPermission(
                context, "android.permission.POST_NOTIFICATIONS"
            ) != PackageManager.PERMISSION_GRANTED
        ) return

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context, 0, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, event.channel)
            .setSmallIcon(R.drawable.ic_star_notif)
            .setContentTitle(event.title)
            .setContentText(event.body)
            .setColor(0xFFEF9F27.toInt())
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        val manager = context.getSystemService(NotificationManager::class.java)
        manager.notify(notifIdCounter.getAndIncrement(), notification)
    }
}
