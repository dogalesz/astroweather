package com.astroweather

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import com.astroweather.data.local.LocaleStore

/**
 * Application setup.
 *
 * The notification channels are created here, once, with descriptions and
 * importances that differ by purpose. That matters more than it looks: channels
 * are how Android lets someone silence the new-moon reminders while keeping the
 * "it is clear tonight" alerts, and a single undifferentiated channel forces an
 * all-or-nothing choice that usually ends in nothing.
 */
class AstroWeatherApplication : Application() {

    object NotificationChannels {
        const val CONDITIONS = "astro_conditions"
        const val EVENTS = "astro_events"
        const val REMINDERS = "astro_reminders"
    }

    override fun onCreate() {
        super.onCreate()
        createNotificationChannels()
    }

    private fun createNotificationChannels() {
        val manager = getSystemService(NotificationManager::class.java) ?: return
        // Channel names are user-visible, so they are resolved through the app's
        // chosen language rather than the system default.
        val context = LocaleStore.localisedContext(this)

        val channels = listOf(
            NotificationChannel(
                NotificationChannels.CONDITIONS,
                context.getString(R.string.channel_conditions),
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = context.getString(R.string.channel_conditions_detail)
            },
            NotificationChannel(
                NotificationChannels.EVENTS,
                context.getString(R.string.channel_events),
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = context.getString(R.string.channel_events_detail)
            },
            NotificationChannel(
                NotificationChannels.REMINDERS,
                context.getString(R.string.channel_reminders),
                // Low: a heads-up days in advance is information, not an interruption.
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = context.getString(R.string.channel_reminders_detail)
            }
        )
        channels.forEach(manager::createNotificationChannel)
    }
}
