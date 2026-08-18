package com.astroweather.ui.components

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.astroweather.R
import com.astroweather.data.model.AstroForecast
import com.astroweather.ui.format.rememberClockFormatter
import com.astroweather.ui.theme.BackgroundCard
import com.astroweather.ui.theme.BarBackground
import com.astroweather.ui.theme.BodySmall
import com.astroweather.ui.theme.MonoData
import com.astroweather.ui.theme.SectionLabel
import com.astroweather.ui.theme.TextMuted
import com.astroweather.ui.theme.TextPrimary
import com.astroweather.ui.theme.cloudFillColor
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue

/**
 * Cloud split by altitude, at the middle of the dark window.
 *
 * Worth its own section because the layers behave differently: low cloud simply
 * stops the session, while high cirrus can leave a sky that looks perfectly clear
 * and still swallow faint objects. An observer who knows which layer is
 * responsible knows whether to wait it out or pack up.
 *
 * Collapsed by default — it is diagnosis, not headline.
 */
@Composable
fun CloudLayers(
    forecast: AstroForecast,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }
    val formatClock = rememberClockFormatter()
    val title = stringResource(R.string.cloud_layers)
    val toggleDescription = stringResource(
        if (expanded) R.string.action_collapse else R.string.action_expand
    )

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .animateContentSize(),
        color = BackgroundCard,
        shape = RoundedCornerShape(14.dp)
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp)
                    .semantics(mergeDescendants = true) {
                        contentDescription = "$title. $toggleDescription"
                        role = Role.Button
                    }
                    .clickable { expanded = !expanded }
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.padding(end = 12.dp)) {
                    Text(text = title, style = SectionLabel)
                    Text(
                        text = midDarknessLabel(forecast, formatClock),
                        style = BodySmall.copy(fontSize = 12.sp, color = TextMuted)
                    )
                }
                Text(
                    text = if (expanded) "−" else "+",
                    style = MonoData.copy(color = TextMuted)
                )
            }

            if (expanded) {
                Column(modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 18.dp)) {
                    CloudLayerRow(
                        label = stringResource(R.string.cloud_high),
                        percent = forecast.cloudHigh
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    CloudLayerRow(
                        label = stringResource(R.string.cloud_mid),
                        percent = forecast.cloudMid
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    CloudLayerRow(
                        label = stringResource(R.string.cloud_low),
                        percent = forecast.cloudLow
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = stringResource(R.string.cloud_layers_explainer),
                        style = BodySmall.copy(fontSize = 12.sp, color = TextMuted)
                    )
                }
            }
        }
    }
}

@Composable
private fun midDarknessLabel(
    forecast: AstroForecast,
    formatClock: (java.time.LocalDateTime?) -> String
): String {
    val start = forecast.darkStart
    val end = forecast.darkEnd
    if (start == null || end == null) return stringResource(R.string.astro_dark_none)
    val minutes = java.time.Duration.between(start, end).toMinutes()
    val middle = if (minutes > 0) start.plusMinutes(minutes / 2) else start
    return stringResource(R.string.cloud_layers_period, formatClock(middle))
}

@Composable
private fun CloudLayerRow(label: String, percent: Int) {
    val safePercent = percent.coerceIn(0, 100)
    val description = stringResource(R.string.cloud_layer_a11y, label, safePercent)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {
                contentDescription = description
                progressBarRangeInfo = ProgressBarRangeInfo(
                    current = safePercent.toFloat(),
                    range = 0f..100f
                )
            }
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(text = label, style = BodySmall.copy(color = TextPrimary))
            Text(
                text = stringResource(R.string.value_percent, safePercent),
                style = MonoData.copy(fontSize = 13.sp, color = TextMuted)
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .background(BarBackground, RoundedCornerShape(3.dp))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(safePercent / 100f)
                    .height(6.dp)
                    .background(cloudFillColor(safePercent), RoundedCornerShape(3.dp))
            )
        }
    }
}
