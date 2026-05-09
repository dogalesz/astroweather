package com.astroweather

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager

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
        val manager = getSystemService(NotificationManager::class.java)
        listOf(
            NotificationChannel(
                NotificationChannels.CONDITIONS,
                "Conditions",
                NotificationManager.IMPORTANCE_DEFAULT
            ),
            NotificationChannel(
                NotificationChannels.EVENTS,
                "Events",
                NotificationManager.IMPORTANCE_DEFAULT
            ),
            NotificationChannel(
                NotificationChannels.REMINDERS,
                "Reminders",
                NotificationManager.IMPORTANCE_DEFAULT
            )
        ).forEach { manager.createNotificationChannel(it) }
    }
}
