package com.astroweather.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.astroweather.R
import com.astroweather.data.model.AstroForecast
import com.astroweather.data.model.HourlyDataPoint
import com.astroweather.ui.theme.AccentAmber
import com.astroweather.ui.theme.AccentGreen
import com.astroweather.ui.theme.AccentRed
import com.astroweather.ui.theme.BackgroundCard
import com.astroweather.ui.theme.BodySmall
import com.astroweather.ui.theme.Headline
import com.astroweather.ui.theme.LabelUppercase
import com.astroweather.ui.theme.MonoData
import com.astroweather.ui.theme.TextMuted
import com.astroweather.ui.theme.TextPrimary
import java.util.Locale

@Composable
fun VerdictSeeing(
    forecast: AstroForecast,
    onPlanTonight: (() -> Unit)? = null,
    onCreateAlert: (() -> Unit)? = null
) {
    val computedWindow = forecast.bestObservingWindow
    val window = if (
        computedWindow != null &&
        computedWindow.displayStart != "--:--" &&
        computedWindow.displayEnd != "--:--"
    ) {
        ObservingWindow(
            start = computedWindow.displayStart,
            end = computedWindow.displayEnd,
            averageCloud = computedWindow.averageCloudPercent,
            isSingleHour = computedWindow.durationMinutes <= 60
        )
    } else {
        bestObservingWindow(forecast.tonightHours)
    }
    val verdictColor = verdictColor(forecast.tonightVerdict)
    val seeingDescription = stringResource(
        R.string.seeing_score,
        forecast.seeingScore,
        forecast.seeingLabel
    )

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        color = BackgroundCard,
        shape = RoundedCornerShape(18.dp)
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.tonights_verdict)
                        .uppercase(Locale.getDefault()),
                    style = LabelUppercase,
                    modifier = Modifier.semantics { heading() }
                )
                Surface(
                    color = verdictColor.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(999.dp),
                    modifier = Modifier.semantics {
                        contentDescription = seeingDescription
                    }
                ) {
                    Text(
                        text = "${forecast.seeingScore}/5 · ${forecast.seeingLabel}",
                        style = MonoData.copy(fontSize = 12.sp, color = verdictColor),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = forecast.tonightVerdict.ifBlank { "—" },
                style = Headline.copy(color = verdictColor),
                modifier = Modifier.semantics { heading() }
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = listOf(
                    forecast.tonightConditionText,
                    forecast.tonightRainText
                ).filter { it.isNotBlank() }.joinToString(" · ").ifBlank { "—" },
                style = BodySmall,
                color = TextPrimary
            )

            Spacer(modifier = Modifier.height(20.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        color = Color.Black.copy(alpha = 0.18f),
                        shape = RoundedCornerShape(12.dp)
                    )
                    .padding(horizontal = 14.dp, vertical = 12.dp)
            ) {
                Text(
                    text = stringResource(R.string.best_observing_window)
                        .uppercase(Locale.getDefault()),
                    style = LabelUppercase
                )
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = when {
                        window == null -> stringResource(R.string.best_window_unavailable)
                        window.isSingleHour -> stringResource(
                            R.string.best_window_single,
                            window.start
                        )
                        else -> stringResource(
                            R.string.best_window_value,
                            window.start,
                            window.end
                        )
                    },
                    style = MonoData,
                    color = TextPrimary
                )
                if (window != null) {
                    Text(
                        text = stringResource(
                            R.string.average_cloud_cover,
                            window.averageCloud
                        ),
                        style = BodySmall.copy(fontSize = 12.sp, color = TextMuted)
                    )
                }
            }

            if (onPlanTonight != null || onCreateAlert != null) {
                Spacer(modifier = Modifier.height(18.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (onPlanTonight != null) {
                        Button(
                            onClick = onPlanTonight,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = AccentAmber,
                                contentColor = Color(0xFF15100A)
                            )
                        ) {
                            Text(text = stringResource(R.string.action_plan_tonight))
                        }
                    }
                    if (onCreateAlert != null) {
                        OutlinedButton(
                            onClick = onCreateAlert,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp),
                            border = BorderStroke(1.dp, TextMuted),
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = TextPrimary
                            )
                        ) {
                            Text(text = stringResource(R.string.action_alert_me))
                        }
                    }
                }
            }
        }
    }
}

private data class ObservingWindow(
    val start: String,
    val end: String,
    val averageCloud: Int,
    val isSingleHour: Boolean
)

private fun bestObservingWindow(hours: List<HourlyDataPoint>): ObservingWindow? {
    if (hours.isEmpty()) return null

    var bestStart = -1
    var bestEnd = -1
    var currentStart = -1

    hours.forEachIndexed { index, hour ->
        if (hour.cloudPercent <= 50) {
            if (currentStart == -1) currentStart = index
            val currentLength = index - currentStart + 1
            val bestLength = if (bestStart == -1) 0 else bestEnd - bestStart + 1
            if (currentLength > bestLength) {
                bestStart = currentStart
                bestEnd = index
            }
        } else {
            currentStart = -1
        }
    }

    if (bestStart == -1) {
        bestStart = hours.indices.minByOrNull { hours[it].cloudPercent } ?: return null
        bestEnd = bestStart
    }

    val selected = hours.subList(bestStart, bestEnd + 1)
    val start = selected.first().hour
    val end = hours.getOrNull(bestEnd + 1)?.hour ?: nextHour(selected.last().hour)
    return ObservingWindow(
        start = start,
        end = end,
        averageCloud = selected.map { it.cloudPercent }.average().toInt(),
        isSingleHour = selected.size == 1
    )
}

private fun nextHour(hour: String): String {
    val rawHour = hour.substringBefore(":").toIntOrNull() ?: return hour
    return "%02d:00".format(Locale.ROOT, (rawHour + 1) % 24)
}

private fun verdictColor(verdict: String) = when {
    verdict.contains("excellent", ignoreCase = true) ||
        verdict.contains("good", ignoreCase = true) -> AccentGreen
    verdict.contains("poor", ignoreCase = true) ||
        verdict.contains("bad", ignoreCase = true) -> AccentRed
    else -> AccentAmber
}
