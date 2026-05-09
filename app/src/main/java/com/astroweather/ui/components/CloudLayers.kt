package com.astroweather.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.unit.dp
import androidx.compose.material3.Text
import com.astroweather.data.model.AstroForecast
import com.astroweather.ui.theme.*

@Composable
fun CloudLayers(forecast: AstroForecast) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 16.dp)
    ) {
        Text(
            text = "CLOUD LAYERS · TONIGHT (${forecast.astroDarkStart}–${forecast.astroDarkEnd})",
            style = SectionLabel
        )
        Spacer(modifier = Modifier.height(16.dp))

        CloudLayerRow(label = "HIGH · CIRRUS", percent = forecast.cloudHigh)
        Spacer(modifier = Modifier.height(12.dp))
        CloudLayerRow(label = "MID · ALTO", percent = forecast.cloudMid)
        Spacer(modifier = Modifier.height(12.dp))
        CloudLayerRow(label = "LOW · CUMULUS", percent = forecast.cloudLow)
    }
}

@Composable
private fun CloudLayerRow(label: String, percent: Int) {
    val fillColor = when {
        percent < 20 -> AccentGreen
        percent in 20..50 -> AccentAmber
        else -> TextMuted
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = SectionLabel
            )
            Text(
                text = "$percent%",
                style = MonoData
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(4.dp)
                .background(BarBackground, shape = RectangleShape)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(fraction = (percent / 100f).coerceIn(0f, 1f))
                    .height(4.dp)
                    .background(fillColor, shape = RectangleShape)
            )
        }
    }
}
