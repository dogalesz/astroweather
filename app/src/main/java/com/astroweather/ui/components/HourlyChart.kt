package com.astroweather.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material3.Text
import com.astroweather.data.model.AstroForecast
import com.astroweather.data.model.HourlyDataPoint
import com.astroweather.domain.ForecastProcessor
import com.astroweather.ui.theme.*

@Composable
fun HourlyChart(forecast: AstroForecast) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 16.dp)
    ) {
        Text(
            text = "CLOUD COVER · TONIGHT (20:00–04:00)",
            style = SectionLabel
        )
        Spacer(modifier = Modifier.height(16.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.Bottom
        ) {
            forecast.tonightHours.forEach { dataPoint ->
                HourlyBar(dataPoint = dataPoint)
            }
        }
    }
}

@Composable
private fun HourlyBar(dataPoint: HourlyDataPoint) {
    val barColor = Color(ForecastProcessor.cloudBarColor(dataPoint.cloudPercent))
    val maxBarHeight = 48.dp
    val barHeight = maxBarHeight * (dataPoint.cloudPercent / 100f).coerceIn(0.02f, 1f)
    val labelColor = if (dataPoint.isCurrent) barColor else TextMuted

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.width(32.dp)
    ) {
        Box(
            modifier = Modifier
                .width(16.dp)
                .height(barHeight)
                .background(barColor, shape = RectangleShape)
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = dataPoint.hour.substringBefore(":"),
            style = MonoData.copy(
                fontSize = 9.sp,
                color = labelColor
            )
        )
    }
}
