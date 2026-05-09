package com.astroweather.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.material3.Text
import com.astroweather.data.model.AstroForecast
import com.astroweather.ui.theme.*

@Composable
fun StatRow(forecast: AstroForecast) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 16.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top
    ) {
        StatItem(
            label = "CLOUD",
            value = "${forecast.currentCloudPercent}",
            unit = "%",
            modifier = Modifier.weight(1f)
        )
        VerticalDivider()
        StatItem(
            label = "HUMIDITY",
            value = "${forecast.currentHumidity}",
            unit = "%",
            modifier = Modifier.weight(1f)
        )
        VerticalDivider()
        StatItem(
            label = "WIND",
            value = "${forecast.currentWindKmh.toInt()}",
            unit = "km/h",
            modifier = Modifier.weight(1f)
        )
        VerticalDivider()
        StatItem(
            label = "MOON",
            value = "${forecast.moonPercent}",
            unit = "%",
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun StatItem(
    label: String,
    value: String,
    unit: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.padding(horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = label,
            style = SectionLabel
        )
        Spacer(modifier = Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                text = value,
                style = StatNumber
            )
            Spacer(modifier = Modifier.width(2.dp))
            Text(
                text = unit,
                style = StatUnit
            )
        }
    }
}

@Composable
private fun VerticalDivider() {
    Box(
        modifier = Modifier
            .width(0.5.dp)
            .height(48.dp)
            .background(Divider)
    )
}
