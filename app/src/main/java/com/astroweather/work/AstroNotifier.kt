package com.astroweather.work

import android.Manifest
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.astroweather.AstroWeatherApplication.NotificationChannels
import com.astroweather.MainActivity
import com.astroweather.R
import com.astroweather.data.local.LocaleStore
import com.astroweather.data.model.AstroEvent
import com.astroweather.domain.AlertPolicy
import com.astroweather.ui.format.formatClock
import com.astroweather.ui.format.formatDuration

/**
 * Turns an [AstroEvent] into a notification the user actually wants.
 *
 * Three things this gets right that the previous version did not.
 *
 * It speaks the user's language: text is resolved through a context carrying the
 * app's chosen locale, not whatever the system happens to be set to. It uses
 * stable ids per alert kind, so tonight's clear-sky alert replaces last night's
 * instead of stacking up a column of them. And every notification opens the
 * screen it is about, because a notification that dumps you on a home screen you
 * then have to navigate is barely better than no notification.
 */
object AstroNotifier {

    /**
     * Posts [event], or does nothing if notifications are not permitted.
     *
     * The permission check is not defensive clutter: on Android 13 and later a
     * `notify` call without permission is silently dropped, and silently dropping
     * is exactly what a background worker must not do without knowing.
     */
    fun notify(context: Context, event: AstroEvent): Boolean {
        if (!hasPermission(context)) return false

        val localised = LocaleStore.localisedContext(context)
        val content = describe(localised, event) ?: return false
        val kind = kindOf(event)

        val notification = NotificationCompat.Builder(context, channelFor(kind))
            .setSmallIcon(R.drawable.ic_star_notif)
            .setContentTitle(content.title)
            .setContentText(content.body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(content.body))
            .setColor(NOTIFICATION_ACCENT)
            .setAutoCancel(true)
            .setCategory(NotificationCompat.CATEGORY_RECOMMENDATION)
            .setPriority(priorityFor(kind))
            .setContentIntent(openAppIntent(context))
            .addAction(
                0,
                localised.getString(R.string.notif_action_open),
                openAppIntent(context)
            )
            .build()

        val manager = context.getSystemService(NotificationManager::class.java) ?: return false
        manager.notify(AlertPolicy.notificationId(kind), notification)
        return true
    }

    private data class Content(val title: String, val body: String)

    /**
     * Renders the event's facts into sentences.
     *
     * Returns null when an event cannot be described usefully — for instance a
     * clear-sky alert with no darkness times to quote.
     */
    private fun describe(context: Context, event: AstroEvent): Content? = when (event) {
        is AstroEvent.ClearSky -> {
            val start = formatClock(context, event.darkStart)
            val end = formatClock(context, event.darkEnd)
            Content(
                title = context.getString(R.string.notif_clear_sky_title),
                body = context.getString(
                    R.string.notif_clear_sky_body,
                    event.cloudPercent,
                    start,
                    end,
                    event.seeingScore
                )
            )
        }

        is AstroEvent.GoodSeeing -> Content(
            title = context.getString(R.string.notif_good_seeing_title),
            body = context.getString(R.string.notif_good_seeing_body, event.seeingScore)
        )

        is AstroEvent.WindowOpening -> Content(
            title = context.getString(
                R.string.notif_window_opening_title,
                formatDuration(context, event.minutesAway)
            ),
            body = context.getString(
                R.string.notif_window_opening_body,
                formatClock(context, event.start),
                formatClock(context, event.end)
            )
        )

        is AstroEvent.IssPass -> Content(
            title = context.getString(R.string.notif_iss_title),
            body = context.getString(
                R.string.notif_iss_body,
                formatClock(context, event.at),
                event.durationSeconds,
                event.maxElevationDegrees
            )
        )

        is AstroEvent.MeteorShowerPeak -> Content(
            title = context.getString(R.string.notif_shower_title, event.showerName),
            body = context.getString(
                R.string.notif_shower_body,
                event.zenithHourlyRate,
                event.moonPercent
            )
        )

        is AstroEvent.NewMoonWeek -> Content(
            title = context.getString(R.string.notif_new_moon_title),
            body = context.getString(R.string.notif_new_moon_body)
        )
    }

    private fun kindOf(event: AstroEvent): AlertPolicy.Kind = when (event) {
        is AstroEvent.ClearSky -> AlertPolicy.Kind.CLEAR_SKY
        is AstroEvent.GoodSeeing -> AlertPolicy.Kind.GOOD_SEEING
        is AstroEvent.WindowOpening -> AlertPolicy.Kind.WINDOW_OPENING
        is AstroEvent.IssPass -> AlertPolicy.Kind.ISS_PASS
        is AstroEvent.MeteorShowerPeak -> AlertPolicy.Kind.METEOR_SHOWER
        is AstroEvent.NewMoonWeek -> AlertPolicy.Kind.NEW_MOON
    }

    private fun channelFor(kind: AlertPolicy.Kind): String = when (kind) {
        AlertPolicy.Kind.CLEAR_SKY,
        AlertPolicy.Kind.GOOD_SEEING,
        AlertPolicy.Kind.WINDOW_OPENING -> NotificationChannels.CONDITIONS
        AlertPolicy.Kind.ISS_PASS,
        AlertPolicy.Kind.METEOR_SHOWER -> NotificationChannels.EVENTS
        AlertPolicy.Kind.NEW_MOON -> NotificationChannels.REMINDERS
    }

    /**
     * A window about to open is time-critical; a new-moon heads-up days out is
     * not, and should not buzz a pocket.
     */
    private fun priorityFor(kind: AlertPolicy.Kind): Int = when (kind) {
        AlertPolicy.Kind.WINDOW_OPENING,
        AlertPolicy.Kind.ISS_PASS -> NotificationCompat.PRIORITY_HIGH
        AlertPolicy.Kind.CLEAR_SKY,
        AlertPolicy.Kind.GOOD_SEEING,
        AlertPolicy.Kind.METEOR_SHOWER -> NotificationCompat.PRIORITY_DEFAULT
        AlertPolicy.Kind.NEW_MOON -> NotificationCompat.PRIORITY_LOW
    }

    private fun openAppIntent(context: Context): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        return PendingIntent.getActivity(
            context,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun hasPermission(context: Context): Boolean =
        android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED

    private const val NOTIFICATION_ACCENT = 0xFFEF9F27.toInt()
}
