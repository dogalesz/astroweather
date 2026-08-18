package com.astroweather.work

import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.temporal.ChronoUnit
import java.util.concurrent.TimeUnit

/**
 * When AstroWeather wakes up to look at the sky.
 *
 * Two checks a day, for two different questions.
 *
 * The **midday** check answers "should I keep tonight free?" — early enough to
 * change plans, drive somewhere darker, or charge a battery. The **evening**
 * check answers "is it still on?", because a forecast made at noon is routinely
 * wrong by nightfall, and a clear-sky promise that quietly fell apart is the
 * single fastest way to lose a user's trust.
 *
 * Both are periodic work with a network constraint, so they cost nothing when the
 * device is offline and are batched by the system rather than holding wakelocks.
 */
object AstroWorkScheduler {

    private const val MIDDAY_WORK = "astro_midday_check"
    private const val EVENING_WORK = "astro_evening_check"

    private val MIDDAY = LocalTime.of(12, 0)
    private val EVENING = LocalTime.of(18, 30)

    fun scheduleAll(context: Context) {
        schedule(context, MIDDAY_WORK, MIDDAY)
        schedule(context, EVENING_WORK, EVENING)
    }

    private fun schedule(context: Context, name: String, at: LocalTime) {
        val request = PeriodicWorkRequestBuilder<NightlyCheckWorker>(24, TimeUnit.HOURS)
            .setInitialDelay(millisUntil(at), TimeUnit.MILLISECONDS)
            .setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build()
            )
            .addTag(name)
            .build()

        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            name,
            // KEEP so that opening the app does not reset the schedule every time,
            // which would push the check further away the more the app is used.
            ExistingPeriodicWorkPolicy.KEEP,
            request
        )
    }

    fun cancelAll(context: Context) {
        WorkManager.getInstance(context).apply {
            cancelUniqueWork(MIDDAY_WORK)
            cancelUniqueWork(EVENING_WORK)
        }
    }

    private fun millisUntil(target: LocalTime): Long {
        val now = LocalDateTime.now()
        var next = now.toLocalDate().atTime(target)
        if (!next.isAfter(now)) next = next.plusDays(1)
        return ChronoUnit.MILLIS.between(now, next).coerceAtLeast(0)
    }
}
