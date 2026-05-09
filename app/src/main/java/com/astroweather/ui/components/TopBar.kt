package com.astroweather.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import com.astroweather.data.model.AstroForecast
import com.astroweather.ui.settings.SettingsBottomSheet
import com.astroweather.ui.theme.*
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

@Composable
fun TopBar(forecast: AstroForecast) {
    val now = LocalDateTime.now()
    val dateStr = now.format(DateTimeFormatter.ofPattern("EEE, dd MMM yyyy")).lowercase()
    val timeStr = now.format(DateTimeFormatter.ofPattern("HH:mm"))
    val coordStr = String.format("%.4f, %.4f", forecast.latitude, forecast.longitude)
    var showSettings by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 16.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = forecast.locationName.uppercase(),
                style = LabelUppercase
            )
            Text(
                text = coordStr,
                style = MonoData.copy(fontSize = androidx.compose.ui.unit.TextUnit(10f, androidx.compose.ui.unit.TextUnitType.Sp), color = TextMuted)
            )
            Text(
                text = "$dateStr · $timeStr",
                style = LabelUppercase.copy(color = TextVeryMuted)
            )
        }
        Column(horizontalAlignment = Alignment.End) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "ASTRO DARK",
                    style = LabelUppercase
                )
                Icon(
                    imageVector = Icons.Default.Settings,
                    contentDescription = "settings",
                    tint = TextMuted,
                    modifier = Modifier
                        .padding(start = 8.dp)
                        .size(11.dp)
                        .clickable { showSettings = true }
                )
            }
            Text(
                text = "${forecast.astroDarkStart} – ${forecast.astroDarkEnd}",
                style = MonoData.copy(fontSize = androidx.compose.ui.unit.TextUnit(12f, androidx.compose.ui.unit.TextUnitType.Sp)),
                textAlign = TextAlign.End
            )
        }
    }

    if (showSettings) {
        SettingsBottomSheet(onDismiss = { showSettings = false })
    }
}
