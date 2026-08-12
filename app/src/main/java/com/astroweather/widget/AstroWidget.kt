package com.astroweather.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.*
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.provideContent
import androidx.glance.layout.*
import androidx.glance.text.FontFamily
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.astroweather.MainActivity
import com.astroweather.data.local.WidgetData
import com.astroweather.data.local.WidgetDataStore
import java.time.Duration
import java.time.LocalTime
import java.time.format.DateTimeFormatter

class AstroWidget : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val store = WidgetDataStore(context)
        val data = store.read()

        provideContent {
            AstroWidgetContent(data)
        }
    }
}

@Composable
private fun AstroWidgetContent(data: WidgetData) {
    val hasBestWindow = data.bestWindowStart != "--:--" && data.bestWindowEnd != "--:--"
    val windowStart = if (hasBestWindow) data.bestWindowStart else data.astroStart
    val windowEnd = if (hasBestWindow) data.bestWindowEnd else data.astroEnd
    val subject = if (hasBestWindow) "best" else "dark"
    val countdown = computeCountdown(windowStart, windowEnd, subject)
    val verdictColor = when (data.verdict) {
        "Clear" -> ColorProvider(androidx.compose.ui.graphics.Color(0xFF639922))
        "Fair" -> ColorProvider(androidx.compose.ui.graphics.Color(0xFFEF9F27))
        "Cloudy" -> ColorProvider(androidx.compose.ui.graphics.Color(0xFFEF9F27))
        "Socked in" -> ColorProvider(androidx.compose.ui.graphics.Color(0xFFA32D2D))
        else -> ColorProvider(androidx.compose.ui.graphics.Color(0xFF888888))
    }

    val mutedColor = ColorProvider(androidx.compose.ui.graphics.Color(0xFF555555))
    val subtleColor = ColorProvider(androidx.compose.ui.graphics.Color(0xFF888888))
    val primaryColor = ColorProvider(androidx.compose.ui.graphics.Color(0xFFF0F0F0))
    val dividerColor = ColorProvider(androidx.compose.ui.graphics.Color(0xFF2E2E2E))
    val bgColor = ColorProvider(androidx.compose.ui.graphics.Color(0xFF111111))
    val mono = FontFamily("monospace")

    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(bgColor)
            .padding(12.dp)
            .clickable(onClick = actionStartActivity<MainActivity>())
    ) {
        // Top row: strongest window (or astronomical darkness before the next forecast refresh)
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            horizontalAlignment = Alignment.Horizontal.Start
        ) {
            Text(
                text = if (hasBestWindow) "BEST WINDOW" else "ASTRO DARK",
                style = TextStyle(
                    color = mutedColor,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Normal
                ),
                modifier = GlanceModifier.defaultWeight()
            )
            Text(
                text = countdown,
                style = TextStyle(
                    color = primaryColor,
                    fontSize = 13.sp,
                    fontFamily = mono,
                    fontWeight = FontWeight.Normal
                )
            )
        }

        // Second row: selected window times
        Text(
            text = "$windowStart – $windowEnd" +
                if (hasBestWindow && data.bestWindowScore > 0) "  ·  ${data.bestWindowScore}/100" else "",
            style = TextStyle(
                color = subtleColor,
                fontSize = 12.sp,
                fontFamily = mono,
                fontWeight = FontWeight.Normal
            ),
            modifier = GlanceModifier.padding(top = 2.dp)
        )

        // Divider
        Box(
            modifier = GlanceModifier
                .fillMaxWidth()
                .height(1.dp)
                .padding(vertical = 6.dp)
                .background(dividerColor)
        ) {}

        // Bottom row: verdict · cloud % · seeing
        Row(
            modifier = GlanceModifier.fillMaxWidth().padding(top = 4.dp),
            horizontalAlignment = Alignment.Horizontal.Start
        ) {
            Text(
                text = data.verdict,
                style = TextStyle(
                    color = verdictColor,
                    fontSize = 12.sp,
                    fontFamily = mono,
                    fontWeight = FontWeight.Normal
                )
            )
            Text(
                text = "  ·  ${data.cloudPct}%  ·  seeing ${data.seeingIndex}/5",
                style = TextStyle(
                    color = subtleColor,
                    fontSize = 12.sp,
                    fontFamily = mono,
                    fontWeight = FontWeight.Normal
                )
            )
        }

        if (data.confidenceScore > 0) {
            Text(
                text = "forecast confidence ${data.confidenceLabel} · ${data.confidenceScore}%",
                style = TextStyle(
                    color = mutedColor,
                    fontSize = 10.sp,
                    fontFamily = mono,
                    fontWeight = FontWeight.Normal
                ),
                modifier = GlanceModifier.padding(top = 3.dp)
            )
        }
    }
}

private fun computeCountdown(windowStart: String, windowEnd: String, subject: String): String {
    return try {
        val now = LocalTime.now()
        val start = LocalTime.parse(windowStart, DateTimeFormatter.ofPattern("HH:mm"))
        val end = LocalTime.parse(windowEnd, DateTimeFormatter.ofPattern("HH:mm"))
        val active = if (start <= end) {
            now >= start && now < end
        } else {
            now >= start || now < end
        }

        if (active) {
            "$subject now"
        } else {
            var minutes = Duration.between(now, start).toMinutes()
            if (minutes < 0) minutes += 24 * 60
            if (minutes < 60) {
                "$subject in ${minutes}m"
            } else {
                "$subject in ${minutes / 60}h ${minutes % 60}m"
            }
        }
    } catch (_: Exception) {
        "–"
    }
}
