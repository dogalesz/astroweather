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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.astroweather.R
import com.astroweather.data.model.AstroForecast
import com.astroweather.data.model.DayOutlook
import com.astroweather.data.model.ObservingIcon
import com.astroweather.domain.ForecastProcessor
import com.astroweather.ui.theme.AccentAmber
import com.astroweather.ui.theme.AccentGreen
import com.astroweather.ui.theme.AccentRed
import com.astroweather.ui.theme.BackgroundCard
import com.astroweather.ui.theme.BarBackground
import com.astroweather.ui.theme.BodySmall
import com.astroweather.ui.theme.DividerSubtle
import com.astroweather.ui.theme.MonoData
import com.astroweather.ui.theme.SectionLabel
import com.astroweather.ui.theme.TextMuted
import java.util.Locale

@Composable
fun FiveDayOutlook(forecast: AstroForecast) {
    var expanded by remember { mutableStateOf(false) }
    val title = stringResource(R.string.five_day_outlook)
    val expandDescription = stringResource(
        if (expanded) R.string.action_collapse else R.string.action_expand,
        title
    )
    val bestDay = forecast.fiveDayOutlook.minByOrNull { it.cloudPercent }

    Surface(
        modifier = Modifier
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
                    .clickable { expanded = !expanded }
                    .semantics { contentDescription = expandDescription }
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title.uppercase(Locale.getDefault()),
                        style = SectionLabel
                    )
                    if (bestDay != null) {
                        Text(
                            text = stringResource(
                                R.string.outlook_best_night,
                                bestDay.dayName,
                                bestDay.cloudPercent
                            ),
                            style = BodySmall.copy(color = TextMuted)
                        )
                    }
                }
                Text(
                    text = if (expanded) "−" else "+",
                    style = MonoData,
                    modifier = Modifier.padding(start = 16.dp)
                )
            }

            if (expanded) {
                Column(
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 12.dp)
                ) {
                    if (forecast.fiveDayOutlook.isEmpty()) {
                        Text(
                            text = stringResource(R.string.best_window_unavailable),
                            style = BodySmall,
                            modifier = Modifier.padding(bottom = 8.dp)
                        )
                    } else {
                        forecast.fiveDayOutlook.forEachIndexed { index, day ->
                            DayRow(day = day)
                            if (index < forecast.fiveDayOutlook.lastIndex) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(1.dp)
                                        .background(DividerSubtle)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DayRow(day: DayOutlook) {
    val (status, statusColor) = when (day.icon) {
        ObservingIcon.GREEN_CIRCLE -> stringResource(R.string.observing_good) to AccentGreen
        ObservingIcon.AMBER_HALF -> stringResource(R.string.observing_mixed) to AccentAmber
        ObservingIcon.RED_CROSS -> stringResource(R.string.observing_poor) to AccentRed
    }
    val description = stringResource(
        R.string.day_outlook_value,
        day.dayName,
        status,
        day.cloudPercent,
        day.maxTemp.toInt()
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .padding(vertical = 8.dp)
            .semantics { contentDescription = description },
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = day.dayName,
            style = BodySmall,
            modifier = Modifier.width(44.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))

        Box(
            modifier = Modifier
                .weight(1f)
                .height(6.dp)
                .background(BarBackground, RoundedCornerShape(99.dp))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth((day.cloudPercent / 100f).coerceIn(0f, 1f))
                    .height(6.dp)
                    .background(
                        Color(ForecastProcessor.cloudBarColor(day.cloudPercent)),
                        RoundedCornerShape(99.dp)
                    )
            )
        }
        Spacer(modifier = Modifier.width(10.dp))

        Text(
            text = status,
            style = MonoData.copy(fontSize = 11.sp, color = statusColor),
            modifier = Modifier.width(46.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = "${day.maxTemp.toInt()}°",
            style = MonoData.copy(fontSize = 12.sp, color = TextMuted),
            modifier = Modifier.width(34.dp)
        )
    }
}
