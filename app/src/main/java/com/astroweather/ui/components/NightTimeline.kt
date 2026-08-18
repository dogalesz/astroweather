package com.astroweather.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.astroweather.R
import com.astroweather.data.model.AstroForecast
import com.astroweather.data.model.HourlyDataPoint
import com.astroweather.ui.format.rememberClockFormatter
import com.astroweather.ui.theme.AccentAmber
import com.astroweather.ui.theme.BackgroundInset
import com.astroweather.ui.theme.BarBackground
import com.astroweather.ui.theme.BodySmall
import com.astroweather.ui.theme.MonoData
import com.astroweather.ui.theme.SectionLabel
import com.astroweather.ui.theme.TextMuted
import com.astroweather.ui.theme.TextPrimary
import com.astroweather.ui.theme.cloudFillColor
import com.astroweather.ui.theme.qualityColor
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue

/**
 * Tonight, hour by hour.
 *
 * Modelled on the clear-sky charts astronomers already read: one column per hour,
 * carrying cloud, transparency and seeing as separate rows rather than one
 * blended verdict, because the whole point is to see *which* of them fails and
 * when. The astronomically dark hours are shaded, so a run of clear hours that
 * falls in twilight is not mistaken for observing time.
 *
 * The strip scrolls to the start of darkness on first display, which is where
 * attention belongs — not at whatever hour the list happens to begin.
 */
@Composable
fun NightTimeline(
    forecast: AstroForecast,
    modifier: Modifier = Modifier
) {
    val hours = forecast.tonightHours
    val formatClock = rememberClockFormatter()

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        Text(
            text = stringResource(R.string.hourly_heading),
            style = SectionLabel,
            modifier = Modifier.semantics { heading() }
        )

        if (hours.isEmpty()) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.hourly_unavailable),
                style = BodySmall,
                color = TextMuted
            )
            return@Column
        }

        // Default to the first dark hour; fall back to the current hour.
        val initialIndex = remember(hours) {
            hours.indexOfFirst { it.isInDarkWindow }
                .takeIf { it >= 0 }
                ?: hours.indexOfFirst { it.isCurrent }.takeIf { it >= 0 }
                ?: 0
        }
        var selectedIndex by remember(hours) { mutableIntStateOf(initialIndex) }
        val selected = hours.getOrNull(selectedIndex)
        val listState = rememberLazyListState()

        LaunchedEffect(hours) {
            if (initialIndex > 0) {
                listState.scrollToItem(initialIndex)
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
        if (selected != null) {
            Text(
                text = stringResource(
                    R.string.hourly_selected,
                    formatClock(selected.time),
                    selected.cloudPercent,
                    selected.seeingScore,
                    selected.transparencyScore
                ),
                style = MonoData.copy(fontSize = 13.sp, color = TextPrimary)
            )
        }

        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = stringResource(R.string.hourly_legend_dark),
            style = BodySmall.copy(fontSize = 11.sp, color = TextMuted)
        )

        Spacer(modifier = Modifier.height(12.dp))
        val chartDescription = stringResource(
            R.string.hourly_chart_a11y,
            formatClock(hours.first().time),
            formatClock(hours.last().time)
        )
        LazyRow(
            state = listState,
            modifier = Modifier
                .fillMaxWidth()
                .semantics { contentDescription = chartDescription },
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            contentPadding = PaddingValues(horizontal = 2.dp)
        ) {
            itemsIndexed(hours) { index, hour ->
                HourColumn(
                    hour = hour,
                    label = formatClock(hour.time),
                    isSelected = index == selectedIndex,
                    onSelect = { selectedIndex = index }
                )
            }
        }
    }
}

@Composable
private fun HourColumn(
    hour: HourlyDataPoint,
    label: String,
    isSelected: Boolean,
    onSelect: () -> Unit
) {
    val description = stringResource(
        R.string.hourly_bar_a11y,
        label,
        hour.cloudPercent,
        hour.seeingScore,
        hour.transparencyScore
    )
    val cloudHeight = 78.dp
    val fraction = (hour.cloudPercent / 100f).coerceIn(0.03f, 1f)

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .width(46.dp)
            .background(
                color = when {
                    isSelected -> AccentAmber.copy(alpha = 0.12f)
                    hour.isInDarkWindow -> BackgroundInset
                    else -> Color.Transparent
                },
                shape = RoundedCornerShape(9.dp)
            )
            .semantics(mergeDescendants = true) {
                contentDescription = description
                role = Role.Button
                selected = isSelected
            }
            .clickable(onClick = onSelect)
            .padding(vertical = 8.dp)
    ) {
        Text(
            text = stringResource(R.string.value_percent, hour.cloudPercent),
            style = MonoData.copy(
                fontSize = 10.sp,
                color = if (hour.isCurrent) TextPrimary else TextMuted
            )
        )
        Spacer(modifier = Modifier.height(5.dp))

        // Cloud: the tall bar, because it dominates whether the night happens.
        Box(
            modifier = Modifier
                .width(20.dp)
                .height(cloudHeight)
                .background(BarBackground, RoundedCornerShape(5.dp)),
            contentAlignment = Alignment.BottomCenter
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(cloudHeight * fraction)
                    .background(cloudFillColor(hour.cloudPercent), RoundedCornerShape(5.dp))
            )
        }

        Spacer(modifier = Modifier.height(6.dp))
        // Transparency and seeing as short five-step gauges under the cloud bar.
        ScoreGauge(score = hour.transparencyScore)
        Spacer(modifier = Modifier.height(3.dp))
        ScoreGauge(score = hour.seeingScore)

        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = label,
            style = MonoData.copy(
                fontSize = 11.sp,
                color = if (hour.isCurrent) TextPrimary else TextMuted
            ),
            maxLines = 1
        )
        Spacer(modifier = Modifier.height(3.dp))
        Box(
            modifier = Modifier
                .width(if (hour.isCurrent) 16.dp else 4.dp)
                .height(3.dp)
                .background(
                    color = if (hour.isCurrent || isSelected) AccentAmber else Color.Transparent,
                    shape = RoundedCornerShape(99.dp)
                )
        )
    }
}

/** Five segments, filled to [score]. The whole column carries a spoken description. */
@Composable
private fun ScoreGauge(score: Int) {
    val filled = score.coerceIn(0, 5)
    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        repeat(5) { index ->
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .height(4.dp)
                    .background(
                        color = if (index < filled) qualityColor(filled) else BarBackground,
                        shape = RoundedCornerShape(1.dp)
                    )
            )
        }
    }
}
