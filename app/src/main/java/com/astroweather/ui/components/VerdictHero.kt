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
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.astroweather.R
import com.astroweather.data.model.AstroForecast
import com.astroweather.data.model.NightVerdict
import com.astroweather.ui.format.formatDuration
import com.astroweather.ui.format.labelRes
import com.astroweather.ui.format.rememberClockFormatter
import com.astroweather.ui.theme.AccentAmber
import com.astroweather.ui.theme.BackgroundCard
import com.astroweather.ui.theme.BackgroundInset
import com.astroweather.ui.theme.BodySmall
import com.astroweather.ui.theme.Headline
import com.astroweather.ui.theme.LabelUppercase
import com.astroweather.ui.theme.MonoData
import com.astroweather.ui.theme.TextMuted
import com.astroweather.ui.theme.TextPrimary
import com.astroweather.ui.theme.VerdictBad
import com.astroweather.ui.theme.VerdictFair
import com.astroweather.ui.theme.VerdictGood
import com.astroweather.ui.theme.VerdictPoor

/**
 * The answer, before anything else.
 *
 * Someone opening this app usually wants one thing: is tonight worth it, and
 * when. That is what this card gives — the verdict as a word, the dark window,
 * and the best stretch inside it — so the question is settled without scrolling,
 * which matters on a phone held one-handed in the cold.
 */
@Composable
fun VerdictHero(
    forecast: AstroForecast,
    onPlanTonight: (() -> Unit)?,
    onOpenAlerts: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    val formatClock = rememberClockFormatter()
    val verdictColor = verdictColor(forecast.verdict)
    val verdictText = stringResource(forecast.verdict.labelRes)

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        color = BackgroundCard,
        shape = RoundedCornerShape(18.dp)
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Text(
                text = stringResource(R.string.verdict_heading),
                style = LabelUppercase,
                modifier = Modifier.semantics { heading() }
            )
            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = verdictText,
                style = Headline.copy(color = verdictColor),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.semantics {
                    heading()
                }
            )

            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = if (forecast.darkRainProbability >= 15) {
                    stringResource(
                        R.string.verdict_summary_with_rain,
                        forecast.darkCloudPercent,
                        forecast.darkRainProbability
                    )
                } else {
                    stringResource(R.string.verdict_summary, forecast.darkCloudPercent)
                },
                style = BodySmall,
                color = TextPrimary
            )

            Spacer(modifier = Modifier.height(16.dp))
            DarkWindowRow(
                forecast = forecast,
                formatClock = formatClock
            )

            Spacer(modifier = Modifier.height(10.dp))
            BestWindowBlock(forecast = forecast, formatClock = formatClock)

            if (onPlanTonight != null || onOpenAlerts != null) {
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
                            Text(
                                text = stringResource(R.string.action_plan_tonight),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    if (onOpenAlerts != null) {
                        OutlinedButton(
                            onClick = onOpenAlerts,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp),
                            border = BorderStroke(1.dp, TextMuted),
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = TextPrimary
                            )
                        ) {
                            Text(
                                text = stringResource(R.string.action_alerts),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * When it actually gets dark.
 *
 * At high latitudes in summer there is no astronomical darkness at all, and
 * saying so plainly is far more useful than printing a fabricated time.
 */
@Composable
private fun DarkWindowRow(
    forecast: AstroForecast,
    formatClock: (java.time.LocalDateTime?) -> String
) {
    if (!forecast.hasAstronomicalDarkness) {
        Text(
            text = stringResource(R.string.astro_dark_none),
            style = MonoData.copy(fontSize = 13.sp, color = AccentAmber)
        )
        return
    }

    val start = formatClock(forecast.darkStart)
    val end = formatClock(forecast.darkEnd)
    val description = stringResource(R.string.astro_dark_a11y, start, end)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) { contentDescription = description },
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = stringResource(R.string.astro_dark),
            style = LabelUppercase
        )
        Text(
            text = stringResource(R.string.astro_dark_range, start, end),
            style = MonoData,
            color = TextPrimary
        )
    }
}

/** The strongest stretch of the night, or an honest statement that there isn't one. */
@Composable
private fun BestWindowBlock(
    forecast: AstroForecast,
    formatClock: (java.time.LocalDateTime?) -> String
) {
    val window = forecast.bestObservingWindow

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(BackgroundInset, RoundedCornerShape(12.dp))
            .padding(horizontal = 14.dp, vertical = 12.dp)
    ) {
        Text(
            text = stringResource(R.string.best_window),
            style = LabelUppercase
        )
        Spacer(modifier = Modifier.height(4.dp))

        if (window == null || !window.isUsable) {
            Text(
                text = stringResource(R.string.best_window_none),
                style = MonoData,
                color = TextPrimary
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = stringResource(R.string.best_window_none_detail),
                style = BodySmall.copy(fontSize = 12.sp, color = TextMuted)
            )
            return@Column
        }

        val start = formatClock(window.start)
        val end = formatClock(window.end)
        val quality = stringResource(window.quality.labelRes)
        val description = stringResource(R.string.best_window_a11y, start, end, quality)

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .semantics(mergeDescendants = true) { contentDescription = description },
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.best_window_value, start, end),
                style = MonoData,
                color = TextPrimary
            )
            QualityPill(text = quality, color = windowColor(window.score))
        }
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = stringResource(
                R.string.format_dot_separator,
                formatDuration(window.durationMinutes),
                stringResource(R.string.best_window_cloud, window.averageCloudPercent)
            ),
            style = BodySmall.copy(fontSize = 12.sp, color = TextMuted)
        )
    }
}

/**
 * A small coloured chip. The colour repeats information the text already carries,
 * so it stays readable for anyone who cannot separate the hues.
 */
@Composable
private fun QualityPill(text: String, color: Color) {
    Surface(
        color = color.copy(alpha = 0.16f),
        shape = RoundedCornerShape(999.dp),
        modifier = Modifier.clearAndSetSemantics { }
    ) {
        Text(
            text = text,
            style = MonoData.copy(fontSize = 12.sp, color = color),
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

private fun verdictColor(verdict: NightVerdict): Color = when (verdict) {
    NightVerdict.CLEAR -> VerdictGood
    NightVerdict.FAIR -> VerdictFair
    NightVerdict.CLOUDY -> VerdictPoor
    NightVerdict.SOCKED_IN -> VerdictBad
}

private fun windowColor(score: Int): Color = when {
    score >= 65 -> VerdictGood
    score >= 55 -> VerdictFair
    else -> VerdictPoor
}
