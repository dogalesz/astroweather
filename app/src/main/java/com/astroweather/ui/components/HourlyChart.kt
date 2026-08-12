package com.astroweather.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.astroweather.R
import com.astroweather.data.model.AstroForecast
import com.astroweather.data.model.HourlyDataPoint
import com.astroweather.domain.ForecastProcessor
import com.astroweather.ui.theme.AccentAmber
import com.astroweather.ui.theme.BarBackground
import com.astroweather.ui.theme.BodySmall
import com.astroweather.ui.theme.MonoData
import com.astroweather.ui.theme.SectionLabel
import com.astroweather.ui.theme.TextMuted
import com.astroweather.ui.theme.TextPrimary
import java.util.Locale

@Composable
fun HourlyChart(forecast: AstroForecast) {
    val firstHour = forecast.tonightHours.firstOrNull()?.hour.orEmpty()
    val lastHour = forecast.tonightHours.lastOrNull()?.hour.orEmpty()
    val chartDescription = stringResource(R.string.hourly_chart_summary, firstHour, lastHour)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 18.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.hourly_cloud_cover)
                    .uppercase(Locale.getDefault()),
                style = SectionLabel,
                modifier = Modifier.semantics { heading() }
            )
            if (firstHour.isNotBlank() && lastHour.isNotBlank()) {
                Text(
                    text = "$firstHour–$lastHour",
                    style = MonoData.copy(fontSize = 12.sp, color = TextMuted)
                )
            }
        }
        Spacer(modifier = Modifier.height(16.dp))

        if (forecast.tonightHours.isEmpty()) {
            Text(
                text = stringResource(R.string.best_window_unavailable),
                style = BodySmall
            )
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .semantics { contentDescription = chartDescription },
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                forecast.tonightHours.forEach { dataPoint ->
                    HourlyBar(dataPoint = dataPoint)
                }
            }
        }
    }
}

@Composable
private fun HourlyBar(dataPoint: HourlyDataPoint) {
    val barColor = Color(ForecastProcessor.cloudBarColor(dataPoint.cloudPercent))
    val maxBarHeight = 88.dp
    val fraction = (dataPoint.cloudPercent / 100f).coerceIn(0.04f, 1f)
    val itemDescription = stringResource(
        R.string.hourly_cloud_value,
        dataPoint.hour,
        dataPoint.cloudPercent
    )

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .width(52.dp)
            .semantics { contentDescription = itemDescription }
    ) {
        Text(
            text = "${dataPoint.cloudPercent}%",
            style = MonoData.copy(
                fontSize = 11.sp,
                color = if (dataPoint.isCurrent) TextPrimary else TextMuted
            )
        )
        Spacer(modifier = Modifier.height(6.dp))
        Box(
            modifier = Modifier
                .width(22.dp)
                .height(maxBarHeight)
                .background(BarBackground, RoundedCornerShape(5.dp)),
            contentAlignment = Alignment.BottomCenter
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(maxBarHeight * fraction)
                    .background(barColor, RoundedCornerShape(5.dp))
            )
        }
        Spacer(modifier = Modifier.height(7.dp))
        Text(
            text = dataPoint.hour.substringBefore(":"),
            style = MonoData.copy(
                fontSize = 12.sp,
                color = if (dataPoint.isCurrent) TextPrimary else TextMuted
            )
        )
        Spacer(modifier = Modifier.height(4.dp))
        Box(
            modifier = Modifier
                .width(if (dataPoint.isCurrent) 18.dp else 4.dp)
                .height(3.dp)
                .background(
                    if (dataPoint.isCurrent) AccentAmber else Color.Transparent,
                    RoundedCornerShape(99.dp)
                )
        )
    }
}
