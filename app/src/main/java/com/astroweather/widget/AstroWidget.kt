package com.astroweather.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.text.FontFamily
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.astroweather.MainActivity
import com.astroweather.R
import com.astroweather.data.local.LocaleStore
import com.astroweather.data.local.WidgetData
import com.astroweather.data.local.WidgetDataStore
import com.astroweather.data.model.DewRisk
import com.astroweather.data.model.NightVerdict
import com.astroweather.ui.format.formatClock
import com.astroweather.ui.format.formatDuration
import com.astroweather.ui.format.minutesUntil
import java.time.LocalDateTime

/**
 * The home-screen widget: tonight's answer without opening anything.
 *
 * It adapts to the space it is given rather than showing one fixed layout at
 * every size. A user who places a 2×1 gets the verdict and how long until it
 * matters; one who gives it half the screen gets the reasons as well. Cramming
 * the large layout into a small widget just produces clipped text, and padding
 * the small one out to fill a large widget wastes the space someone deliberately
 * gave it.
 *
 * Every string is resolved through the app's chosen language at draw time, so the
 * widget follows a language change without waiting for the next forecast.
 */
class AstroWidget : GlanceAppWidget() {

    override val sizeMode = SizeMode.Responsive(
        setOf(SMALL, MEDIUM, LARGE)
    )

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val data = WidgetDataStore(context).read()
        provideContent { AstroWidgetContent(data) }
    }

    companion object {
        val SMALL = DpSize(140.dp, 70.dp)
        val MEDIUM = DpSize(250.dp, 70.dp)
        val LARGE = DpSize(250.dp, 150.dp)
    }
}

/** Reloads the forecast snapshot and redraws, from the widget's own refresh tap. */
class RefreshWidgetAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        WidgetDataStore(context).refreshWidgets()
    }
}

@Composable
private fun AstroWidgetContent(data: WidgetData) {
    val context = LocaleStore.localisedContext(LocalContext.current)
    val size = LocalSize.current

    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(BACKGROUND)
            .padding(12.dp)
            .clickable(actionStartActivity<MainActivity>())
    ) {
        if (!data.hasData) {
            // Never a blank rectangle: say what to do about it.
            Box(
                modifier = GlanceModifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = context.getString(R.string.widget_no_data),
                    style = TextStyle(color = MUTED, fontSize = 12.sp)
                )
            }
            return@Column
        }

        HeadlineRow(data = data, context = context)

        if (size.height >= AstroWidget.LARGE.height || size.width >= AstroWidget.MEDIUM.width) {
            Spacer(modifier = GlanceModifier.height(6.dp))
            WindowRow(data = data, context = context)
        }

        if (size.height >= AstroWidget.LARGE.height) {
            Spacer(modifier = GlanceModifier.height(8.dp))
            MetricsRow(data = data, context = context)
            Spacer(modifier = GlanceModifier.height(6.dp))
            FooterRow(data = data, context = context)
        }
    }
}

/** Verdict plus the single most useful number: how long until it matters. */
@Composable
private fun HeadlineRow(data: WidgetData, context: Context) {
    val verdict = data.verdict ?: return
    Row(
        modifier = GlanceModifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = context.getString(verdictLabel(verdict)),
            style = TextStyle(
                color = verdictColor(verdict),
                fontSize = 17.sp,
                fontWeight = FontWeight.Medium
            ),
            modifier = GlanceModifier.defaultWeight()
        )
        Text(
            text = countdownText(context, data),
            style = TextStyle(color = PRIMARY, fontSize = 12.sp, fontFamily = MONO)
        )
    }
}

/** The best stretch of the night, in plain clock times. */
@Composable
private fun WindowRow(data: WidgetData, context: Context) {
    val start = data.windowStart ?: data.darkStart
    val end = data.windowEnd ?: data.darkEnd
    if (start == null || end == null) return

    Text(
        text = context.getString(
            R.string.best_window_value,
            formatClock(context, start),
            formatClock(context, end)
        ),
        style = TextStyle(color = SUBTLE, fontSize = 13.sp, fontFamily = MONO)
    )
}

/** Cloud, seeing, transparency and Moon — the reasons behind the verdict. */
@Composable
private fun MetricsRow(data: WidgetData, context: Context) {
    Row(modifier = GlanceModifier.fillMaxWidth()) {
        WidgetMetric(
            label = context.getString(R.string.metric_cloud),
            value = context.getString(R.string.value_percent, data.cloudPercent)
        )
        WidgetMetric(
            label = context.getString(R.string.metric_seeing),
            value = context.getString(R.string.value_out_of_five, data.seeingScore)
        )
        WidgetMetric(
            label = context.getString(R.string.metric_transparency),
            value = context.getString(R.string.value_out_of_five, data.transparencyScore)
        )
        WidgetMetric(
            label = context.getString(R.string.metric_moon),
            value = context.getString(R.string.value_percent, data.moonPercent)
        )
    }
}

@Composable
private fun WidgetMetric(label: String, value: String) {
    Column(modifier = GlanceModifier.defaultWeight()) {
        Text(
            text = label,
            style = TextStyle(color = MUTED, fontSize = 9.sp),
            maxLines = 1
        )
        Text(
            text = value,
            style = TextStyle(color = PRIMARY, fontSize = 13.sp, fontFamily = MONO),
            maxLines = 1
        )
    }
}

/**
 * Dew warning where there is one — it is the piece of advice that changes what
 * gets packed — and a refresh control that says what it does.
 */
@Composable
private fun FooterRow(data: WidgetData, context: Context) {
    Row(
        modifier = GlanceModifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val dewText = when (data.dewRisk) {
            DewRisk.HIGH -> context.getString(R.string.dew_advice_high)
            DewRisk.MODERATE -> context.getString(R.string.dew_advice_moderate)
            else -> data.updatedAt?.let {
                context.getString(R.string.footer_updated, formatClock(context, it))
            }.orEmpty()
        }
        Text(
            text = dewText,
            style = TextStyle(color = MUTED, fontSize = 10.sp),
            maxLines = 1,
            modifier = GlanceModifier.defaultWeight()
        )
        Text(
            text = context.getString(R.string.widget_refresh),
            style = TextStyle(color = ACCENT, fontSize = 10.sp),
            modifier = GlanceModifier
                .padding(horizontal = 6.dp, vertical = 4.dp)
                .clickable(actionRunCallback<RefreshWidgetAction>())
        )
    }
}

/**
 * "Dark in 2h 15m", "Best window now" — whichever is the more useful thing to
 * know at this moment.
 */
private fun countdownText(context: Context, data: WidgetData): String {
    val now = LocalDateTime.now()
    val windowStart = data.windowStart
    val windowEnd = data.windowEnd

    if (windowStart != null && windowEnd != null) {
        if (!now.isBefore(windowStart) && now.isBefore(windowEnd)) {
            return context.getString(R.string.widget_window_now)
        }
        minutesUntil(windowStart, now)?.let { minutes ->
            return context.getString(
                R.string.widget_window_in,
                formatDuration(context, minutes)
            )
        }
    }

    val darkStart = data.darkStart
    val darkEnd = data.darkEnd
    if (darkStart != null && darkEnd != null) {
        if (!now.isBefore(darkStart) && now.isBefore(darkEnd)) {
            return context.getString(R.string.widget_dark_now)
        }
        minutesUntil(darkStart, now)?.let { minutes ->
            return context.getString(R.string.widget_dark_starts_in, formatDuration(context, minutes))
        }
    }
    return ""
}

private fun verdictLabel(verdict: NightVerdict): Int = when (verdict) {
    NightVerdict.CLEAR -> R.string.verdict_clear
    NightVerdict.FAIR -> R.string.verdict_fair
    NightVerdict.CLOUDY -> R.string.verdict_cloudy
    NightVerdict.SOCKED_IN -> R.string.verdict_socked_in
}

private fun verdictColor(verdict: NightVerdict): ColorProvider = when (verdict) {
    NightVerdict.CLEAR -> GOOD
    NightVerdict.FAIR -> FAIR
    NightVerdict.CLOUDY -> POOR
    NightVerdict.SOCKED_IN -> BAD
}

// Colours are literals rather than theme references: a widget draws in the
// launcher's process and cannot read the app's Compose theme.
private val BACKGROUND = ColorProvider(androidx.compose.ui.graphics.Color(0xFF111111))
private val PRIMARY = ColorProvider(androidx.compose.ui.graphics.Color(0xFFF0F0F0))
private val SUBTLE = ColorProvider(androidx.compose.ui.graphics.Color(0xFFA5A5A5))
private val MUTED = ColorProvider(androidx.compose.ui.graphics.Color(0xFF858585))
private val ACCENT = ColorProvider(androidx.compose.ui.graphics.Color(0xFFFFB74D))
private val GOOD = ColorProvider(androidx.compose.ui.graphics.Color(0xFF8BCF54))
private val FAIR = ColorProvider(androidx.compose.ui.graphics.Color(0xFFFFB74D))
private val POOR = ColorProvider(androidx.compose.ui.graphics.Color(0xFFE0803F))
private val BAD = ColorProvider(androidx.compose.ui.graphics.Color(0xFFFF6B6B))

private val MONO = FontFamily("monospace")
