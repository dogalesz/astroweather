package com.astroweather.ui.components

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.astroweather.R
import com.astroweather.data.model.AstroForecast
import com.astroweather.data.model.DewRisk
import com.astroweather.data.model.MoonImpact
import com.astroweather.ui.format.cloudLabelRes
import com.astroweather.ui.format.labelRes
import com.astroweather.ui.format.rememberClockFormatter
import com.astroweather.ui.theme.AccentAmber
import com.astroweather.ui.theme.BackgroundCard
import com.astroweather.ui.theme.BodySmall
import com.astroweather.ui.theme.SectionLabel
import com.astroweather.ui.theme.StatNumber
import com.astroweather.ui.theme.TextMuted
import com.astroweather.ui.theme.TextPrimary
import com.astroweather.ui.theme.VerdictBad
import com.astroweather.ui.theme.VerdictFair
import com.astroweather.ui.theme.VerdictGood
import com.astroweather.ui.theme.VerdictPoor
import com.astroweather.ui.theme.cloudFillColor
import com.astroweather.ui.theme.qualityColor
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue

/**
 * The four numbers that decide a night, and the advice that follows from them.
 *
 * Cloud, seeing, transparency and Moon are shown side by side because they fail
 * independently: a night can be cloudless and still useless. They describe the
 * dark window rather than the current hour, which is the difference between a
 * forecast that helps at 3pm and one that does not.
 *
 * Each tile expands on tap to explain what the measurement means — the terms are
 * standard among astronomers but opaque to anyone newer, and hiding the
 * explanation behind a tap keeps the grid scannable for those who know them.
 */
@Composable
fun KeyMetrics(
    forecast: AstroForecast,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        Text(
            text = stringResource(R.string.conditions_during_darkness),
            style = SectionLabel,
            modifier = Modifier.semantics { heading() }
        )
        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            CloudTile(forecast = forecast, modifier = Modifier.weight(1f))
            SeeingTile(forecast = forecast, modifier = Modifier.weight(1f))
        }
        Spacer(modifier = Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            TransparencyTile(forecast = forecast, modifier = Modifier.weight(1f))
            MoonTile(forecast = forecast, modifier = Modifier.weight(1f))
        }

        DewAdvice(forecast = forecast)
        MoonlessAdvice(forecast = forecast)
    }
}

@Composable
private fun CloudTile(forecast: AstroForecast, modifier: Modifier) {
    val band = stringResource(cloudLabelRes(forecast.darkCloudPercent))
    MetricTile(
        modifier = modifier,
        label = stringResource(R.string.metric_cloud),
        value = stringResource(R.string.value_percent, forecast.darkCloudPercent),
        detail = band,
        valueColor = cloudFillColor(forecast.darkCloudPercent),
        description = stringResource(R.string.cloud_a11y, forecast.darkCloudPercent, band),
        explainer = null
    )
}

@Composable
private fun SeeingTile(forecast: AstroForecast, modifier: Modifier) {
    val band = stringResource(forecast.seeingQuality.labelRes)
    MetricTile(
        modifier = modifier,
        label = stringResource(R.string.metric_seeing),
        value = stringResource(R.string.value_out_of_five, forecast.seeingScore),
        detail = band,
        valueColor = qualityColor(forecast.seeingScore),
        description = stringResource(R.string.seeing_a11y, forecast.seeingScore, band),
        explainer = stringResource(R.string.seeing_explainer)
    )
}

@Composable
private fun TransparencyTile(forecast: AstroForecast, modifier: Modifier) {
    val transparency = forecast.transparency
    if (transparency == null) {
        MetricTile(
            modifier = modifier,
            label = stringResource(R.string.metric_transparency),
            value = "—",
            detail = stringResource(R.string.window_quality_unavailable),
            valueColor = TextMuted,
            description = stringResource(R.string.metric_transparency),
            explainer = stringResource(R.string.transparency_explainer)
        )
        return
    }
    val band = stringResource(transparency.quality.labelRes)
    MetricTile(
        modifier = modifier,
        label = stringResource(R.string.metric_transparency),
        value = stringResource(R.string.value_out_of_five, transparency.score),
        detail = band,
        valueColor = qualityColor(transparency.score),
        description = stringResource(R.string.transparency_a11y, transparency.score, band),
        explainer = stringResource(R.string.transparency_explainer) + " " +
            stringResource(R.string.transparency_estimated)
    )
}

@Composable
private fun MoonTile(forecast: AstroForecast, modifier: Modifier) {
    val moon = forecast.moon
    val impact = moon?.impact ?: MoonImpact.NONE
    val band = stringResource(impact.labelRes)
    val phase = forecast.moonPhase?.let { stringResource(it.labelRes) }

    MetricTile(
        modifier = modifier,
        label = stringResource(R.string.metric_moon),
        value = stringResource(R.string.value_percent, forecast.moonPercent),
        detail = phase ?: band,
        valueColor = moonColor(impact),
        description = stringResource(R.string.moon_a11y, forecast.moonPercent, band),
        explainer = stringResource(R.string.moon_explainer),
        secondaryDetail = band
    )
}

/**
 * Dew is only mentioned when it is actually going to be a problem — an
 * always-present "dew: unlikely" row would be noise on most nights.
 */
@Composable
private fun DewAdvice(forecast: AstroForecast) {
    val dew = forecast.dew ?: return
    if (dew.risk == DewRisk.NONE || dew.risk == DewRisk.LOW) return

    val message = if (dew.risk == DewRisk.HIGH) {
        stringResource(R.string.dew_advice_high)
    } else {
        stringResource(R.string.dew_advice_moderate)
    }
    val riskLabel = stringResource(dew.risk.labelRes)

    Spacer(modifier = Modifier.height(12.dp))
    AdviceRow(
        text = message,
        detail = stringResource(R.string.dew_spread, dew.spreadCelsius),
        accent = if (dew.risk == DewRisk.HIGH) VerdictBad else AccentAmber,
        description = stringResource(R.string.dew_a11y, riskLabel, dew.spreadCelsius)
    )
}

/**
 * When the Moon sets partway through the night, the stretch after it is the part
 * worth saving faint targets for — that is planning information, not trivia.
 */
@Composable
private fun MoonlessAdvice(forecast: AstroForecast) {
    val moon = forecast.moon ?: return
    val start = moon.moonlessStart ?: return
    val end = moon.moonlessEnd ?: return
    if (moon.minutesAboveHorizon == 0) return
    if (moon.impact == MoonImpact.NONE) return

    val formatClock = rememberClockFormatter()
    val startText = formatClock(start)
    val endText = formatClock(end)

    Spacer(modifier = Modifier.height(12.dp))
    AdviceRow(
        text = stringResource(R.string.moon_dark_window_advice, startText, endText),
        detail = null,
        accent = VerdictGood,
        description = stringResource(R.string.moon_dark_window, startText, endText)
    )
}

@Composable
private fun AdviceRow(
    text: String,
    detail: String?,
    accent: Color,
    description: String
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) { contentDescription = description },
        color = accent.copy(alpha = 0.12f),
        shape = RoundedCornerShape(12.dp)
    ) {
        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
            Text(text = text, style = BodySmall, color = TextPrimary)
            if (detail != null) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = detail,
                    style = BodySmall.copy(fontSize = 12.sp, color = TextMuted)
                )
            }
        }
    }
}

/**
 * One measurement.
 *
 * Tapping a tile that has an [explainer] reveals it; tiles without one are inert
 * and are not announced as buttons, so nothing offers an interaction that does
 * nothing.
 */
@Composable
private fun MetricTile(
    modifier: Modifier,
    label: String,
    value: String,
    detail: String,
    valueColor: Color,
    description: String,
    explainer: String?,
    secondaryDetail: String? = null
) {
    var expanded by remember { mutableStateOf(false) }
    val expandLabel = stringResource(
        if (expanded) R.string.action_collapse else R.string.action_expand
    )

    Surface(
        modifier = modifier
            .heightIn(min = 104.dp)
            .animateContentSize()
            .then(
                if (explainer != null) {
                    Modifier
                        .semantics(mergeDescendants = true) {
                            contentDescription = "$description. $expandLabel"
                            role = Role.Button
                        }
                        .clickable { expanded = !expanded }
                } else {
                    Modifier.semantics(mergeDescendants = true) {
                        contentDescription = description
                    }
                }
            ),
        color = BackgroundCard,
        shape = RoundedCornerShape(14.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(text = label, style = SectionLabel)
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = value,
                style = StatNumber.copy(color = valueColor),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = detail,
                style = BodySmall.copy(color = TextMuted),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (secondaryDetail != null) {
                Text(
                    text = secondaryDetail,
                    style = BodySmall.copy(fontSize = 12.sp, color = TextMuted),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (expanded && explainer != null) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = explainer,
                    style = BodySmall.copy(fontSize = 12.sp, color = TextPrimary)
                )
            }
        }
    }
}

private fun moonColor(impact: MoonImpact): Color = when (impact) {
    MoonImpact.NONE -> VerdictGood
    MoonImpact.MINOR -> VerdictFair
    MoonImpact.MODERATE -> VerdictPoor
    MoonImpact.SEVERE -> VerdictBad
}
