package com.astroweather.ui.objects.components

import androidx.compose.foundation.layout.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.material3.Text
import com.astroweather.domain.AstronomyCalculator
import com.astroweather.ui.theme.*
import java.time.format.DateTimeFormatter
import androidx.compose.ui.res.stringResource
import com.astroweather.R
import java.util.Locale

private val timeFmt = DateTimeFormatter.ofPattern("HH:mm")

@Composable
fun TransitInfo(info: AstronomyCalculator.CelestialInfo) {
    if (info.transitTime == null && info.isNeverRises) return

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column {
            Text(text = stringResource(R.string.objects_transit_heading), style = SectionLabel)
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = info.transitTime?.format(timeFmt) ?: "—",
                style = MonoData
            )
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(text = stringResource(R.string.objects_max_altitude), style = SectionLabel)
            Spacer(modifier = Modifier.height(4.dp))
            // Max altitude for transit: for fixed objects it's 90 - |lat - dec|
            // But we can approximate with the transit altitude data if available
            // For solar system objects, transit altitude ≈ current alt near transit
            Text(
                text = if (info.isCircumpolar || info.transitTime != null) {
                    String.format(Locale.getDefault(), "%.1f°", info.altitudeDeg.coerceAtLeast(0.0))
                } else "—",
                style = MonoData
            )
        }
    }
}
