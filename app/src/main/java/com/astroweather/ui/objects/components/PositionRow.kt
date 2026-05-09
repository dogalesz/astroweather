package com.astroweather.ui.objects.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.material3.Text
import com.astroweather.domain.AstronomyCalculator
import com.astroweather.ui.theme.*
import java.time.format.DateTimeFormatter

private val timeFmt = DateTimeFormatter.ofPattern("HH:mm")

@Composable
fun PositionRow(info: AstronomyCalculator.CelestialInfo) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 16.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top
    ) {
        PosStatItem(
            label = "ALT",
            value = "%.1f".format(info.altitudeDeg),
            unit = "°",
            modifier = Modifier.weight(1f)
        )
        VerticalDiv()
        PosStatItem(
            label = "AZ",
            value = "%.1f".format(info.azimuthDeg),
            unit = "°",
            modifier = Modifier.weight(1f)
        )
        VerticalDiv()
        PosStatItem(
            label = "RISE",
            value = when {
                info.isCircumpolar -> "∞"
                info.isNeverRises -> "—"
                info.riseTime != null -> info.riseTime.format(timeFmt)
                else -> "—"
            },
            unit = "",
            modifier = Modifier.weight(1f)
        )
        VerticalDiv()
        PosStatItem(
            label = "SET",
            value = when {
                info.isCircumpolar -> "∞"
                info.isNeverRises -> "—"
                info.setTime != null -> info.setTime.format(timeFmt)
                else -> "—"
            },
            unit = "",
            modifier = Modifier.weight(1f)
        )
    }
    if (info.isNeverRises) {
        Text(
            text = "This object never rises from your location",
            style = BodySmall.copy(color = TextMuted),
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 0.dp)
        )
    }
}

@Composable
private fun PosStatItem(
    label: String,
    value: String,
    unit: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.padding(horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(text = label, style = SectionLabel)
        Spacer(modifier = Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.Bottom) {
            Text(text = value, style = StatNumber)
            if (unit.isNotEmpty()) {
                Spacer(modifier = Modifier.width(2.dp))
                Text(text = unit, style = StatUnit)
            }
        }
    }
}

@Composable
private fun VerticalDiv() {
    Box(
        modifier = Modifier
            .width(0.5.dp)
            .height(40.dp)
            .background(Divider)
    )
}
