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
import com.astroweather.data.model.DayOutlook
import com.astroweather.data.model.ObservingIcon
import com.astroweather.domain.ForecastProcessor
import com.astroweather.ui.theme.*

@Composable
fun FiveDayOutlook(forecast: AstroForecast) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 16.dp)
    ) {
        Text(
            text = "5-DAY OUTLOOK",
            style = SectionLabel
        )
        Spacer(modifier = Modifier.height(12.dp))

        forecast.fiveDayOutlook.forEachIndexed { index, day ->
            DayRow(day = day)
            if (index < forecast.fiveDayOutlook.lastIndex) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(0.5.dp)
                        .background(DividerSubtle)
                )
            }
        }
    }
}

@Composable
private fun DayRow(day: DayOutlook) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Day name
        Text(
            text = day.dayName,
            style = BodySmall.copy(fontSize = 12.sp),
            modifier = Modifier.width(36.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))

        // Cloud bar
        Box(
            modifier = Modifier
                .weight(1f)
                .height(4.dp)
                .background(BarBackground, shape = RectangleShape)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(fraction = (day.cloudPercent / 100f).coerceIn(0f, 1f))
                    .height(4.dp)
                    .background(
                        Color(ForecastProcessor.cloudBarColor(day.cloudPercent)),
                        shape = RectangleShape
                    )
            )
        }
        Spacer(modifier = Modifier.width(12.dp))

        // Observing icon
        val (iconChar, iconColor) = when (day.icon) {
            ObservingIcon.GREEN_CIRCLE -> "●" to AccentGreen
            ObservingIcon.AMBER_HALF -> "◑" to AccentAmber
            ObservingIcon.RED_CROSS -> "✕" to AccentRed
        }
        Text(
            text = iconChar,
            style = MonoData.copy(fontSize = 11.sp, color = iconColor),
            modifier = Modifier.width(20.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))

        // Max temperature
        Text(
            text = "${day.maxTemp.toInt()}°",
            style = MonoData.copy(fontSize = 11.sp, color = TextSecondary),
            modifier = Modifier.width(32.dp)
        )
    }
}
